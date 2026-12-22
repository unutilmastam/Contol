package uz.smy.familymonitor.data

import androidx.room.withTransaction
import kotlinx.serialization.encodeToString
import uz.smy.familymonitor.core.TextCipher
import uz.smy.familymonitor.domain.AppInfo
import uz.smy.familymonitor.domain.CallRecord
import uz.smy.familymonitor.domain.DailyStat
import uz.smy.familymonitor.domain.ModuleReport
import uz.smy.familymonitor.domain.SmsRecord
import uz.smy.familymonitor.domain.UsageSession
import java.time.LocalDate

/** Yig'ilgan ma'lumot, navbat va nazorat nuqtalari doim bitta tranzaksiyada yoziladi. */
class LocalStore(private val db: MonitorDatabase, private val cipher: TextCipher) {
    val dao = db.dao()

    suspend fun device(): DeviceInfoEntity? = dao.device()

    fun token(device: DeviceInfoEntity): String? = cipher.decrypt(device.encryptedToken)

    suspend fun updateDevice(change: (DeviceInfoEntity) -> DeviceInfoEntity) = db.withTransaction {
        dao.device()?.let { dao.saveDevice(change(it)) }
        Unit
    }

    /** Yangi ulanish: avvalgi oilaga tegishli yuborilmagan ma'lumot yangi akkauntga o'tib ketmasligi uchun tozalanadi. */
    suspend fun savePairing(serverUrl: String, response: PairResponse, now: Long) = db.withTransaction {
        dao.clearQueue()
        dao.clearSessions()
        dao.clearDaily()
        dao.clearApplications()
        dao.saveDevice(
            DeviceInfoEntity(serverUrl, response.deviceId, response.deviceName, response.parentName, cipher.encrypt(response.token), now),
        )
    }

    suspend fun saveRenewedToken(token: String) = updateDevice { it.copy(encryptedToken = cipher.encrypt(token)) }

    suspend fun saveUsage(
        apps: List<AppInfo>,
        installedPackages: Set<String>,
        sessions: List<UsageSession>,
        daily: List<DailyStat>,
        collectedAt: Long,
    ) = db.withTransaction {
        val knownApps = dao.applications().associateBy { it.packageName }
        val current = apps.map { AppEntity(it.packageName, it.appName, it.versionName, it.isSystem, it.isInstalled) }
        val removed = knownApps.values.filter { it.isInstalled && it.packageName !in installedPackages }.map { it.copy(isInstalled = false) }
        val changedApps = current.filter { knownApps[it.packageName] != it } + removed
        dao.saveApplications(changedApps)
        enqueue(QueueType.APPLICATION, changedApps, { it.packageName }) {
            ApiJson.encodeToString(ApplicationDto(it.packageName, it.appName, it.versionName, it.isSystem, it.isInstalled))
        }

        val knownSessions = sessions.minOfOrNull { it.startedAt }?.let { dao.sessionsSince(it) }.orEmpty().toHashSet()
        val changedSessions = sessions.map { SessionEntity(it.packageName, it.startedAt, it.endedAt) }.filter { it !in knownSessions }
        dao.saveSessions(changedSessions)
        enqueue(QueueType.SESSION, changedSessions, { "${it.packageName}|${it.startedAt}" }) {
            ApiJson.encodeToString(SessionDto(it.packageName, it.startedAt, it.endedAt))
        }

        val oldDaily = daily.minOfOrNull { it.date }?.let { dao.dailySince(it.toString()) }.orEmpty()
        val oldByKey = oldDaily.associateBy { it.date to it.packageName }
        // Kunning to'liqligi birinchi yig'ishda aniqlanadi: hodisalar keyin faqat o'chadi, qayta paydo bo'lmaydi
        val completeness = oldDaily.associate { it.date to it.isComplete }
        val changedDaily = daily
            .map {
                val date = it.date.toString()
                DailyEntity(date, it.packageName, it.totalMs, it.firstUsedAt, it.lastUsedAt, completeness[date] ?: it.isComplete)
            }
            .filter { new ->
                val old = oldByKey[new.date to new.packageName]
                // Jami faqat o'sadi: kichikroq qiymat Android eski hodisalarni o'chirganini bildiradi
                old == null || (old != new && new.totalMs >= old.totalMs)
            }
        dao.saveDaily(changedDaily)
        enqueue(QueueType.DAILY, changedDaily, { "${it.date}|${it.packageName}" }) {
            ApiJson.encodeToString(DailyDto(it.date, it.packageName, it.totalMs, it.firstUsedAt, it.lastUsedAt, it.isComplete))
        }

        dao.pruneSessions(collectedAt - KEEP_DAYS * 86_400_000L)
        dao.pruneDaily(LocalDate.now().minusDays(KEEP_DAYS).toString())
        updateDevice { it.copy(usageCollectedAt = collectedAt) }
    }

    suspend fun saveCalls(calls: List<CallRecord>, lastId: Long) = db.withTransaction {
        enqueue(QueueType.CALL, calls, { "${it.type}|${it.phoneNumber}|${it.timestamp}" }) {
            ApiJson.encodeToString(CallDto(it.type, it.phoneNumber, it.timestamp, it.durationSeconds))
        }
        updateDevice { it.copy(lastCallId = lastId) }
    }

    suspend fun saveMessages(messages: List<SmsRecord>, lastId: Long) = db.withTransaction {
        enqueue(QueueType.MESSAGE, messages, { "${it.direction}|${it.address}|${it.timestamp}" }) {
            ApiJson.encodeToString(MessageDto(it.direction, it.address, it.timestamp))
        }
        updateDevice { it.copy(lastSmsId = lastId) }
    }

    fun payload(item: QueueEntity): String? = cipher.decrypt(item.encryptedPayload)

    suspend fun savePermissions(reports: List<ModuleReport>, now: Long) =
        dao.savePermissions(reports.map { PermissionEntity(it.module.apiName, it.status.name, it.granted, it.detail, now) })

    suspend fun addHistory(status: String, sent: Int, message: String?, now: Long) = db.withTransaction {
        dao.addHistory(HistoryEntity(now, status, sent, message))
        dao.pruneHistory(100)
    }

    /** Kalit telefon raqamini o'z ichiga olishi mumkin, shuning uchun ochiq holda emas, xesh sifatida saqlanadi. */
    private suspend fun <T> enqueue(type: QueueType, items: List<T>, key: (T) -> String, json: (T) -> String) {
        if (items.isNotEmpty()) dao.enqueue(items.map { QueueEntity(type, sha256(key(it)), cipher.encrypt(json(it))) })
    }

    private fun sha256(text: String) =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val KEEP_DAYS = 40L
    }
}
