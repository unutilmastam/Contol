package uz.smy.familymonitor.monitoring

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.domain.AppInfo
import uz.smy.familymonitor.domain.Collector
import uz.smy.familymonitor.domain.DailyAggregator
import uz.smy.familymonitor.domain.Module
import uz.smy.familymonitor.domain.ModuleReport
import uz.smy.familymonitor.domain.ModuleStatus
import uz.smy.familymonitor.domain.SessionBuilder
import uz.smy.familymonitor.domain.UsageEvent
import uz.smy.familymonitor.domain.UsageEventType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * UsageStatsManager hodisalaridan aniq sessiyalarni oladi. queryUsageStats ning tayyor kunlik jamlamalari
 * ishlatilmaydi: ularning kun chegarasi mahalliy yarim tunga to'g'ri kelmasligi mumkin.
 */
class UsageCollector(
    private val context: Context,
    private val store: LocalStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : Collector {
    override val module = Module.USAGE

    override fun check(): ModuleReport =
        if (hasAccess(context)) ModuleReport(module, ModuleStatus.ACTIVE, true)
        else ModuleReport(module, ModuleStatus.PERMISSION_REQUIRED, false, "Foydalanish ma'lumotiga ruxsat berilmagan")

    override suspend fun collect(): ModuleReport {
        val report = check()
        if (report.status != ModuleStatus.ACTIVE) return report

        val now = clock()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val oldest = today.minusDays(MAX_BACKFILL_DAYS)
        val lastDay = store.device()?.usageCollectedAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        val from: LocalDate = lastDay?.coerceIn(oldest, today) ?: oldest
        val fromMs = DailyAggregator.startOfDay(from, zone)

        // Bir kun zaxira: yarim tunda ochiq turgan sessiyaning haqiqiy boshlanishini topish uchun
        val queryStart = fromMs - LOOKBACK_MS
        val events = readEvents(queryStart, now)
        val firstEvent = events.firstOrNull()?.timestamp
            ?: return report.copy(status = ModuleStatus.ERROR, detail = "Android foydalanish hodisalarini qaytarmadi")
        // Yaqinda yig'ilgan bo'lsa, oraliqda hodisa yo'qligi telefon ishlatilmaganini bildiradi, ma'lumot yo'qolganini emas
        val collectedRecently = lastDay != null && lastDay >= today.minusDays(RETENTION_SAFE_DAYS)
        val knownSince = if (collectedRecently) queryStart else firstEvent

        val launchers = launcherPackages()
        val sessions = SessionBuilder.build(events, now).filter { it.endedAt > fromMs && it.packageName !in launchers }
        val daily = DailyAggregator.aggregate(sessions, zone, knownSince).filter { it.date >= from }
        val installed = context.packageManager.getInstalledPackages(0)
        store.saveUsage(
            apps = applications(installed, sessions.mapTo(hashSetOf()) { it.packageName }),
            installedPackages = installed.mapTo(hashSetOf()) { it.packageName },
            sessions = sessions,
            daily = daily,
            collectedAt = now,
        )
        return report
    }

    private fun readEvents(from: Long, to: Long): List<UsageEvent> {
        val result = mutableListOf<UsageEvent>()
        val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, to) ?: return result
        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            val type = TYPES[event.eventType] ?: continue
            // Telefon yoqilayotganda Sozlamalar paketidagi vaqtinchalik bosh ekran; foydalanuvchi uni ochmagan
            if (event.className?.endsWith(".FallbackHome") == true) continue
            result += UsageEvent(type, event.timeStamp, event.packageName.orEmpty(), event.className.orEmpty())
        }
        return result
    }

    private fun launcherPackages(): Set<String> = context.packageManager
        .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        // Sozlamalar ham zaxira HOME sifatida ro'yxatdan o'tadi, lekin u oddiy ilova (priority < 0)
        .filter { it.priority >= 0 }
        .mapTo(hashSetOf()) { it.activityInfo.packageName }

    /** Ota-onaga tushunarli ilovalar: o'rnatilganlar, menyuda ko'rinadigan va ishlatilgan tizim ilovalari. */
    private fun applications(installed: List<PackageInfo>, used: Set<String>): List<AppInfo> {
        val pm = context.packageManager
        val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .mapTo(hashSetOf()) { it.activityInfo.packageName }
        return installed.mapNotNull { info ->
            val app = info.applicationInfo ?: return@mapNotNull null
            val system = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
            if (system && info.packageName !in launchable && info.packageName !in used) return@mapNotNull null
            AppInfo(info.packageName, app.loadLabel(pm).toString().ifBlank { info.packageName }.take(255), info.versionName?.take(100), system)
        }
    }

    companion object {
        private const val MAX_BACKFILL_DAYS = 7L
        /** Android hodisalarni "bir necha kun" saqlashni va'da qiladi. */
        private const val RETENTION_SAFE_DAYS = 3L
        private const val LOOKBACK_MS = 86_400_000L

        // SDK 28/29 da qo'shilgan konstantalar; raqamlari eski ACTIVITY/MOVE_TO qiymatlari bilan bir xil
        private val TYPES = mapOf(
            1 to UsageEventType.RESUMED,
            2 to UsageEventType.PAUSED,
            23 to UsageEventType.STOPPED,
            16 to UsageEventType.SCREEN_OFF,
            26 to UsageEventType.SHUTDOWN,
            27 to UsageEventType.STARTUP,
        )

        fun hasAccess(context: Context): Boolean {
            val ops = context.getSystemService(AppOpsManager::class.java)
            @Suppress("DEPRECATION")
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            return if (mode == AppOpsManager.MODE_DEFAULT) {
                context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
            } else {
                mode == AppOpsManager.MODE_ALLOWED
            }
        }
    }
}
