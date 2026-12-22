package uz.smy.familymonitor.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

val ApiJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable data class PairRequest(
    val code: String,
    @SerialName("device_uuid") val deviceUuid: String,
    val manufacturer: String,
    val model: String,
    @SerialName("android_version") val androidVersion: String,
    @SerialName("sdk_int") val sdkInt: Int,
    @SerialName("app_version") val appVersion: String,
    val timezone: String,
)

@Serializable data class PairResponse(
    @SerialName("device_id") val deviceId: Long,
    @SerialName("device_name") val deviceName: String,
    @SerialName("parent_name") val parentName: String,
    val token: String,
)

@Serializable data class ApplicationDto(
    @SerialName("package_name") val packageName: String,
    @SerialName("app_name") val appName: String,
    @SerialName("version_name") val versionName: String?,
    @SerialName("is_system") val isSystem: Boolean,
    @SerialName("is_installed") val isInstalled: Boolean,
)

@Serializable data class SessionDto(
    @SerialName("package_name") val packageName: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("ended_at") val endedAt: Long,
)

@Serializable data class DailyDto(
    val date: String,
    @SerialName("package_name") val packageName: String,
    @SerialName("total_ms") val totalMs: Long,
    @SerialName("first_used_at") val firstUsedAt: Long,
    @SerialName("last_used_at") val lastUsedAt: Long,
    @SerialName("is_complete") val isComplete: Boolean,
)

@Serializable data class CallDto(
    val type: String,
    @SerialName("phone_number") val phoneNumber: String?,
    val timestamp: Long,
    @SerialName("duration_seconds") val durationSeconds: Long,
)

@Serializable data class MessageDto(val direction: String, val address: String?, val timestamp: Long)

@Serializable data class UsageSyncRequest(
    @SerialName("batch_id") val batchId: String,
    val applications: List<ApplicationDto>,
    val sessions: List<SessionDto>,
    val daily: List<DailyDto>,
)

@Serializable data class CallSyncRequest(@SerialName("batch_id") val batchId: String, val calls: List<CallDto>)
@Serializable data class MessageSyncRequest(@SerialName("batch_id") val batchId: String, val messages: List<MessageDto>)

@Serializable data class Rejection(val section: String, val index: Int, val reason: String)
@Serializable data class SyncAck(@SerialName("batch_id") val batchId: String, val rejected: List<Rejection> = emptyList())

@Serializable data class ModuleDto(val module: String, val status: String, val granted: Boolean, val detail: String?)

@Serializable data class StatusRequest(
    @SerialName("android_version") val androidVersion: String,
    @SerialName("sdk_int") val sdkInt: Int,
    @SerialName("app_version") val appVersion: String,
    val timezone: String,
    @SerialName("pending_count") val pendingCount: Int,
    @SerialName("last_error") val lastError: String?,
    val modules: List<ModuleDto>,
)

@Serializable data class StatusResponse(
    @SerialName("server_time") val serverTime: Long,
    @SerialName("renewed_token") val renewedToken: String? = null,
)

@Serializable data class ApiError(val message: String? = null, val code: String? = null)

interface MonitorApi {
    @POST("api/v1/devices/pair") suspend fun pair(@Body body: PairRequest): PairResponse
    @POST("api/v1/usage/sync") suspend fun usage(@Header("Authorization") auth: String, @Body body: UsageSyncRequest): SyncAck
    @POST("api/v1/calls/sync") suspend fun calls(@Header("Authorization") auth: String, @Body body: CallSyncRequest): SyncAck
    @POST("api/v1/messages/sync") suspend fun messages(@Header("Authorization") auth: String, @Body body: MessageSyncRequest): SyncAck
    @POST("api/v1/sync/status") suspend fun status(@Header("Authorization") auth: String, @Body body: StatusRequest): StatusResponse
}

object ApiFactory {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        // Yo'naltirish POST ni GET ga aylantirib yuborishi mumkin; server manzili aniq bo'lishi kerak
        .followRedirects(false)
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("Accept", "application/json").build()) }
        .build()

    fun create(baseUrl: String): MonitorApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(MonitorApi::class.java)
}
