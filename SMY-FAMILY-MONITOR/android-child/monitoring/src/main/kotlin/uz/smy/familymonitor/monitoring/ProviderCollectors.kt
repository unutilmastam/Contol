package uz.smy.familymonitor.monitoring

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import android.provider.Telephony
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.domain.CallRecord
import uz.smy.familymonitor.domain.Collector
import uz.smy.familymonitor.domain.Module
import uz.smy.familymonitor.domain.ModuleReport
import uz.smy.familymonitor.domain.ModuleStatus
import uz.smy.familymonitor.domain.SmsRecord

private const val FIRST_RUN_WINDOW_MS = 30 * 86_400_000L

private fun Context.checkTelephony(module: Module, permission: String, denied: String): ModuleReport = when {
    !packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) ->
        ModuleReport(module, ModuleStatus.UNSUPPORTED, false, "Bu qurilmada telefon aloqasi yo'q")
    checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED ->
        ModuleReport(module, ModuleStatus.PERMISSION_REQUIRED, false, denied)
    else -> ModuleReport(module, ModuleStatus.ACTIVE, true)
}

/** Yozuv _ID si faqat o'sadi. Maksimal _ID kamaygan bo'lsa jurnal tozalangan yoki tiklangan: boshidan o'qiladi. */
private fun Context.startId(uri: Uri, lastId: Long): Long {
    if (lastId == 0L) return 0
    val maxId = contentResolver.query(uri, arrayOf("_id"), null, null, "_id DESC")?.use { if (it.moveToFirst()) it.getLong(0) else 0 } ?: 0
    return if (maxId < lastId) 0 else lastId
}

private fun Cursor.textOrNull(index: Int): String? = getString(index)?.trim()?.takeIf { it.isNotEmpty() }

class CallCollector(
    private val context: Context,
    private val store: LocalStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : Collector {
    override val module = Module.CALLS

    override fun check() = context.checkTelephony(module, Manifest.permission.READ_CALL_LOG, "Qo'ng'iroqlar jurnaliga ruxsat berilmagan")

    override suspend fun collect(): ModuleReport {
        val report = check()
        if (report.status != ModuleStatus.ACTIVE) return report

        val after = context.startId(CallLog.Calls.CONTENT_URI, store.device()?.lastCallId ?: 0)
        var lastId = after
        val calls = mutableListOf<CallRecord>()
        val columns = arrayOf(CallLog.Calls._ID, CallLog.Calls.TYPE, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.NUMBER_PRESENTATION)
        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI, columns, "${CallLog.Calls._ID} > ? AND ${CallLog.Calls.DATE} > ?",
            arrayOf(after.toString(), (clock() - FIRST_RUN_WINDOW_MS).toString()), "${CallLog.Calls._ID} ASC",
        ) ?: return report.copy(status = ModuleStatus.ERROR, detail = "Android qo'ng'iroqlar jurnalini qaytarmadi")
        cursor.use {
            while (it.moveToNext()) {
                lastId = it.getLong(0)
                val visible = it.getInt(5) == CallLog.Calls.PRESENTATION_ALLOWED
                calls += CallRecord(typeName(it.getInt(1)), if (visible) it.textOrNull(2)?.take(64) else null, it.getLong(3), it.getLong(4).coerceAtLeast(0))
            }
        }
        store.saveCalls(calls, lastId)
        return report
    }

    private fun typeName(type: Int) = when (type) {
        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> "incoming"
        CallLog.Calls.OUTGOING_TYPE -> "outgoing"
        CallLog.Calls.MISSED_TYPE -> "missed"
        CallLog.Calls.REJECTED_TYPE -> "rejected"
        CallLog.Calls.BLOCKED_TYPE -> "blocked"
        CallLog.Calls.VOICEMAIL_TYPE -> "voicemail"
        else -> "other"
    }
}

/** Faqat metama'lumot: so'rov ustunlarida BODY yo'q, ya'ni SMS matni ilova xotirasiga ham tushmaydi. */
class SmsCollector(
    private val context: Context,
    private val store: LocalStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : Collector {
    override val module = Module.MESSAGES

    override fun check() = context.checkTelephony(module, Manifest.permission.READ_SMS, "SMS ma'lumotiga ruxsat berilmagan")

    override suspend fun collect(): ModuleReport {
        val report = check()
        if (report.status != ModuleStatus.ACTIVE) return report

        val now = clock()
        val after = context.startId(Telephony.Sms.CONTENT_URI, store.device()?.lastSmsId ?: 0)
        var lastId = after
        var firstUnsent: Long? = null
        val messages = mutableListOf<SmsRecord>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.TYPE, Telephony.Sms.ADDRESS, Telephony.Sms.DATE),
            "${Telephony.Sms._ID} > ? AND ${Telephony.Sms.DATE} > ?",
            arrayOf(after.toString(), (now - FIRST_RUN_WINDOW_MS).toString()), "${Telephony.Sms._ID} ASC",
        ) ?: return report.copy(status = ModuleStatus.ERROR, detail = "Android SMS ma'lumotini qaytarmadi")
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getLong(0)
                val date = it.getLong(3)
                lastId = id
                when (it.getInt(1)) {
                    Telephony.Sms.MESSAGE_TYPE_INBOX -> messages += SmsRecord("incoming", it.textOrNull(2)?.take(255), date)
                    Telephony.Sms.MESSAGE_TYPE_SENT -> messages += SmsRecord("outgoing", it.textOrNull(2)?.take(255), date)
                    // Yuborilayotgan SMS keyinroq SENT bo'ladi, shuning uchun nazorat nuqtasi undan o'tmaydi
                    Telephony.Sms.MESSAGE_TYPE_OUTBOX, Telephony.Sms.MESSAGE_TYPE_QUEUED ->
                        if (firstUnsent == null && now - date < 86_400_000L) firstUnsent = id
                }
            }
        }
        store.saveMessages(messages, firstUnsent?.let { it - 1 } ?: lastId)
        return report
    }
}

/** Kuzatuv yoqilganini bolaga ko'rsatib turadigan doimiy bildirishnoma holati. */
class NotificationCheck(private val context: Context) : Collector {
    override val module = Module.NOTIFICATIONS

    override fun check(): ModuleReport =
        if (context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            ModuleReport(module, ModuleStatus.ACTIVE, true)
        } else {
            ModuleReport(module, ModuleStatus.PERMISSION_REQUIRED, false, "Bildirishnomalar o'chirilgan")
        }

    override suspend fun collect() = check()
}
