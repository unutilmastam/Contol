package uz.smy.familymonitor.synchronization

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import uz.smy.familymonitor.data.ApiError
import uz.smy.familymonitor.data.ApiJson
import uz.smy.familymonitor.data.CallSyncRequest
import uz.smy.familymonitor.data.DeviceInfoEntity
import uz.smy.familymonitor.data.LinkState
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.data.MessageSyncRequest
import uz.smy.familymonitor.data.ModuleDto
import uz.smy.familymonitor.data.MonitorApi
import uz.smy.familymonitor.data.PairRequest
import uz.smy.familymonitor.data.QueueEntity
import uz.smy.familymonitor.data.QueueType
import uz.smy.familymonitor.data.StatusRequest
import uz.smy.familymonitor.data.SyncAck
import uz.smy.familymonitor.data.UsageSyncRequest
import uz.smy.familymonitor.domain.Collector
import uz.smy.familymonitor.domain.ModuleReport
import uz.smy.familymonitor.domain.ModuleStatus
import java.io.IOException
import java.time.ZoneId
import java.util.UUID

data class PhoneInfo(
    val uuid: String, val manufacturer: String, val model: String,
    val androidVersion: String, val sdkInt: Int, val appVersion: String,
)

sealed interface SyncOutcome {
    data class Success(val sent: Int) : SyncOutcome
    data object NotPaired : SyncOutcome

    /** Internet yo'q yoki server topilmadi: tarmoq paydo bo'lganda qayta uriniladi. */
    data class Offline(val message: String) : SyncOutcome
    data class Failed(val message: String) : SyncOutcome
    data class Disconnected(val state: LinkState) : SyncOutcome
}

sealed interface PairOutcome {
    data object Paired : PairOutcome
    data class Failed(val message: String) : PairOutcome
}

class SyncEngine(
    private val store: LocalStore,
    private val collectors: List<Collector>,
    private val phone: PhoneInfo,
    private val apiFor: (String) -> MonitorApi,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    suspend fun pair(serverUrl: String, code: String): PairOutcome = mutex.withLock {
        try {
            val response = apiFor(serverUrl).pair(
                PairRequest(code, phone.uuid, phone.manufacturer, phone.model, phone.androidVersion, phone.sdkInt, phone.appVersion, ZoneId.systemDefault().id),
            )
            store.savePairing(serverUrl, response, clock())
            PairOutcome.Paired
        } catch (e: HttpException) {
            PairOutcome.Failed(
                when {
                    e.code() == 429 -> "Juda ko'p urinish. Bir daqiqadan keyin qayta urinib ko'ring."
                    e.code() == 404 || e.code() in 300..399 -> "Bu manzilda SMY Family Monitor serveri topilmadi."
                    else -> e.apiError()?.message ?: "Server xatosi: HTTP ${e.code()}"
                },
            )
        } catch (e: IOException) {
            PairOutcome.Failed("Serverga ulanib bo'lmadi. Internet va server manzilini tekshiring.")
        } catch (e: SerializationException) {
            PairOutcome.Failed("Bu manzilda SMY Family Monitor serveri topilmadi.")
        }
    }

    /** Ruxsatlar holatini ma'lumot yig'masdan yangilaydi (sozlamalardan qaytganda). Yangi ruxsat berilgan bo'lsa true. */
    suspend fun refreshPermissions(): Boolean {
        val before = store.dao.permissions().associateBy { it.module }
        val changed = collectors.map { it.check() }.filter { before[it.module.apiName]?.granted != it.granted }
        store.savePermissions(changed, clock())
        return changed.any { it.granted }
    }

    suspend fun sync(): SyncOutcome = mutex.withLock {
        val device = store.device() ?: return SyncOutcome.NotPaired
        if (device.linkState != LinkState.PAIRED) return SyncOutcome.Disconnected(device.linkState)
        val token = store.token(device) ?: return disconnect(LinkState.TOKEN_EXPIRED, 0)

        val reports = collectors.map { collect(it) }
        store.savePermissions(reports, clock())

        val api = apiFor(device.serverUrl)
        val uploader = Uploader(api, "Bearer $token")
        var failure: Exception? = null
        try {
            uploader.uploadAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure = e
        }

        // Yuklash server xatosi bilan to'xtagan bo'lsa ham, ota-ona haqiqiy holatni ko'rishi uchun holat yuboriladi
        if (failure == null || (failure is HttpException && linkStateOf(failure) == null)) {
            try {
                sendStatus(api, "Bearer $token", device, reports, failure?.let(::describe) ?: uploader.warning)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = failure?.takeIf { linkStateOf(e) == null } ?: e
            }
        }
        finish(failure, uploader)
    }

    private suspend fun collect(collector: Collector): ModuleReport = try {
        collector.collect()
    } catch (e: CancellationException) {
        throw e
    } catch (e: SecurityException) {
        ModuleReport(collector.module, ModuleStatus.PERMISSION_REQUIRED, false, "Android ruxsatni rad etdi")
    } catch (e: Exception) {
        ModuleReport(collector.module, ModuleStatus.ERROR, collector.check().granted, "${e.javaClass.simpleName}: ${e.message}".take(500))
    }

    private suspend fun sendStatus(api: MonitorApi, auth: String, device: DeviceInfoEntity, reports: List<ModuleReport>, error: String?) {
        val response = api.status(
            auth,
            StatusRequest(
                phone.androidVersion, phone.sdkInt, phone.appVersion, ZoneId.systemDefault().id, store.dao.queueSize(), error?.take(500),
                reports.map { ModuleDto(it.module.apiName, it.status.name, it.granted, withClockWarning(it, device.clockSkewMs)) },
            ),
        )
        response.renewedToken?.let { store.saveRenewedToken(it) }
        store.updateDevice { it.copy(clockSkewMs = clock() - response.serverTime) }
    }

    private fun withClockWarning(report: ModuleReport, skewMs: Long): String? =
        if (report.detail == null && report.granted && kotlin.math.abs(skewMs) > MAX_SKEW_MS && report.module.apiName != "notifications") {
            "Telefon soati ${kotlin.math.abs(skewMs) / 60_000} daqiqaga noto'g'ri, vaqtlar siljigan bo'lishi mumkin"
        } else {
            report.detail
        }

    private suspend fun finish(failure: Exception?, uploader: Uploader): SyncOutcome {
        val now = clock()
        if (failure == null) {
            store.updateDevice { it.copy(lastSyncAt = now, lastError = uploader.warning) }
            store.addHistory("OK", uploader.sent, uploader.warning, now)
            return SyncOutcome.Success(uploader.sent)
        }
        linkStateOf(failure)?.let { return disconnect(it, uploader.sent) }

        val message = describe(failure)
        val offline = failure is IOException
        store.updateDevice { it.copy(lastError = message) }
        store.addHistory((if (offline) ModuleStatus.OFFLINE else ModuleStatus.SYNC_FAILED).name, uploader.sent, message, now)
        return if (offline) SyncOutcome.Offline(message) else SyncOutcome.Failed(message)
    }

    private suspend fun disconnect(state: LinkState, sent: Int): SyncOutcome {
        val message = if (state == LinkState.REVOKED) "Ota-ona bu qurilmani uzgan" else "Ulanish muddati tugagan, qayta ulash kerak"
        store.updateDevice { it.copy(linkState = state, lastError = message) }
        store.addHistory(ModuleStatus.SYNC_FAILED.name, sent, message, clock())
        return SyncOutcome.Disconnected(state)
    }

    private fun linkStateOf(e: Exception): LinkState? = when {
        e !is HttpException -> null
        e.code() == 401 -> LinkState.TOKEN_EXPIRED
        // Hosting himoyasi ham 403 qaytarishi mumkin, shuning uchun faqat o'z kodimizga ishonamiz
        e.code() == 403 && e.apiError()?.code == "DEVICE_REVOKED" -> LinkState.REVOKED
        else -> null
    }

    private fun describe(e: Exception): String = when (e) {
        is HttpException -> "Server javobi: HTTP ${e.code()}"
        is IOException -> "Serverga ulanib bo'lmadi"
        is SerializationException -> "Server kutilmagan javob qaytardi"
        else -> "${e.javaClass.simpleName}: ${e.message}"
    }

    /** Navbatni paketlab yuboradi. Yozuv faqat server aynan shu paketni tasdiqlagandan keyin o'chiriladi. */
    private inner class Uploader(private val api: MonitorApi, private val auth: String) {
        var sent = 0
        var warning: String? = null

        suspend fun uploadAll() {
            while (true) {
                val apps = next(QueueType.APPLICATION)
                val sessions = next(QueueType.SESSION)
                val daily = next(QueueType.DAILY)
                if (apps.isEmpty() && sessions.isEmpty() && daily.isEmpty()) break
                upload(mapOf("applications" to apps, "sessions" to sessions, "daily" to daily)) { id ->
                    api.usage(auth, UsageSyncRequest(id, decode(apps), decode(sessions), decode(daily)))
                }
            }
            while (true) {
                val calls = next(QueueType.CALL).ifEmpty { break }
                upload(mapOf("calls" to calls)) { api.calls(auth, CallSyncRequest(it, decode(calls))) }
            }
            while (true) {
                val messages = next(QueueType.MESSAGE).ifEmpty { break }
                upload(mapOf("messages" to messages)) { api.messages(auth, MessageSyncRequest(it, decode(messages))) }
            }
        }

        private suspend fun next(type: QueueType): List<QueueEntity> {
            val rows = store.dao.queued(type, BATCH_SIZE)
            val broken = rows.filter { store.payload(it) == null }
            if (broken.isNotEmpty()) {
                store.dao.dequeue(broken.map { it.id })
                warning = "${broken.size} ta mahalliy yozuvni o'qib bo'lmadi"
            }
            return rows - broken.toSet()
        }

        private suspend fun upload(sections: Map<String, List<QueueEntity>>, call: suspend (String) -> SyncAck) {
            val batchId = UUID.randomUUID().toString()
            val ack = call(batchId)
            if (ack.batchId != batchId) throw SerializationException("batch_id mos emas")
            val rows = sections.values.flatten()
            store.dao.dequeue(rows.map { it.id })
            // Rad etilgan yozuv qayta yuborilsa yana rad etiladi: navbatdan olinadi, lekin yashirilmaydi
            ack.rejected.firstOrNull()?.let { warning = "Server ${ack.rejected.size} ta yozuvni rad etdi: ${it.section}: ${it.reason}".take(500) }
            sent += rows.size - ack.rejected.size
        }

        private inline fun <reified T> decode(rows: List<QueueEntity>): List<T> =
            rows.map { ApiJson.decodeFromString<T>(checkNotNull(store.payload(it))) }
    }

    private companion object {
        const val BATCH_SIZE = 200
        const val MAX_SKEW_MS = 5 * 60_000L
    }
}

private val errorCache = java.util.WeakHashMap<HttpException, ApiError?>()

/** errorBody faqat bir marta o'qiladi, shuning uchun natija eslab qolinadi. */
private fun HttpException.apiError(): ApiError? = synchronized(errorCache) {
    errorCache.getOrPut(this) {
        runCatching { ApiJson.decodeFromString<ApiError>(response()?.errorBody()?.string().orEmpty()) }.getOrNull()
    }
}
