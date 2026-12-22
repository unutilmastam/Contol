package uz.smy.familymonitor.domain

import java.time.LocalDate

/** Server va ilova uchun umumiy holatlar. Nomlari API da aynan shunday yuboriladi. */
enum class ModuleStatus { ACTIVE, PERMISSION_REQUIRED, UNSUPPORTED, SYNC_PENDING, SYNC_FAILED, OFFLINE, ERROR }

enum class Module(val apiName: String) {
    USAGE("usage"), CALLS("calls"), MESSAGES("messages"), NOTIFICATIONS("notifications")
}

data class ModuleReport(
    val module: Module,
    val status: ModuleStatus,
    val granted: Boolean,
    val detail: String? = null,
)

enum class UsageEventType { RESUMED, PAUSED, STOPPED, SCREEN_OFF, SHUTDOWN, STARTUP }

data class UsageEvent(
    val type: UsageEventType,
    val timestamp: Long,
    val packageName: String = "",
    val className: String = "",
)

/** Vaqtlar: Unix millisekund, UTC. */
data class UsageSession(val packageName: String, val startedAt: Long, val endedAt: Long)

data class DailyStat(
    val date: LocalDate,
    val packageName: String,
    val totalMs: Long,
    val firstUsedAt: Long,
    val lastUsedAt: Long,
    /** false: Android bu kun boshidagi hodisalarni saqlamagan, jami haqiqiydan kam bo'lishi mumkin. */
    val isComplete: Boolean,
)

data class AppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String?,
    val isSystem: Boolean,
    val isInstalled: Boolean = true,
)

data class CallRecord(val type: String, val phoneNumber: String?, val timestamp: Long, val durationSeconds: Long)

/** SMS matni ataylab yo'q: ilova uni o'qimaydi. */
data class SmsRecord(val direction: String, val address: String?, val timestamp: Long)
