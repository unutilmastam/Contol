package uz.smy.familymonitor.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

enum class LinkState { PAIRED, REVOKED, TOKEN_EXPIRED }

/** Bitta qator (id = 1). Qator yo'q bo'lsa, telefon hali ulanmagan. */
@Entity(tableName = "device_info")
data class DeviceInfoEntity(
    val serverUrl: String,
    val deviceId: Long,
    val deviceName: String,
    val parentName: String,
    val encryptedToken: String,
    val pairedAt: Long,
    val linkState: LinkState = LinkState.PAIRED,
    val lastSyncAt: Long? = null,
    val lastError: String? = null,
    val clockSkewMs: Long = 0,
    val usageCollectedAt: Long? = null,
    val lastCallId: Long = 0,
    val lastSmsId: Long = 0,
    @PrimaryKey val id: Int = 1,
)

@Entity(tableName = "app_usage_sessions", primaryKeys = ["packageName", "startedAt"])
data class SessionEntity(val packageName: String, val startedAt: Long, val endedAt: Long)

@Entity(tableName = "daily_statistics", primaryKeys = ["date", "packageName"])
data class DailyEntity(
    val date: String,
    val packageName: String,
    val totalMs: Long,
    val firstUsedAt: Long,
    val lastUsedAt: Long,
    val isComplete: Boolean,
)

@Entity(tableName = "installed_applications")
data class AppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val versionName: String?,
    val isSystem: Boolean,
    val isInstalled: Boolean,
)

enum class QueueType { APPLICATION, SESSION, DAILY, CALL, MESSAGE }

/**
 * Serverga hali tasdiqlanmagan yozuvlar. (type, dedupKey) yagona: yozuv yangilansa, eskisi YANGI id bilan almashadi.
 * Tasdiq id bo'yicha o'chiradi, shuning uchun yuborish paytida yangilangan yozuv yo'qolmaydi.
 */
@Entity(tableName = "sync_queue", indices = [Index("type", "dedupKey", unique = true)])
data class QueueEntity(
    val type: QueueType,
    val dedupKey: String,
    val encryptedPayload: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

@Entity(tableName = "permission_status")
data class PermissionEntity(
    @PrimaryKey val module: String,
    val status: String,
    val granted: Boolean,
    val detail: String?,
    val checkedAt: Long,
)

@Entity(tableName = "sync_history")
data class HistoryEntity(
    val at: Long,
    val status: String,
    @ColumnInfo(defaultValue = "0") val sentCount: Int,
    val message: String?,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

@Dao
interface MonitorDao {
    @Query("SELECT * FROM device_info WHERE id = 1") suspend fun device(): DeviceInfoEntity?
    @Query("SELECT * FROM device_info WHERE id = 1") fun observeDevice(): Flow<DeviceInfoEntity?>
    @Upsert suspend fun saveDevice(device: DeviceInfoEntity)

    @Query("SELECT * FROM app_usage_sessions WHERE endedAt >= :since") suspend fun sessionsSince(since: Long): List<SessionEntity>
    @Upsert suspend fun saveSessions(items: List<SessionEntity>)
    @Query("DELETE FROM app_usage_sessions WHERE endedAt < :before") suspend fun pruneSessions(before: Long)
    @Query("DELETE FROM app_usage_sessions") suspend fun clearSessions()

    @Query("SELECT * FROM daily_statistics WHERE date >= :since") suspend fun dailySince(since: String): List<DailyEntity>
    @Upsert suspend fun saveDaily(items: List<DailyEntity>)
    @Query("DELETE FROM daily_statistics WHERE date < :before") suspend fun pruneDaily(before: String)
    @Query("DELETE FROM daily_statistics") suspend fun clearDaily()

    @Query("SELECT * FROM installed_applications") suspend fun applications(): List<AppEntity>
    @Upsert suspend fun saveApplications(items: List<AppEntity>)
    @Query("DELETE FROM installed_applications") suspend fun clearApplications()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun enqueue(items: List<QueueEntity>)
    @Query("SELECT * FROM sync_queue WHERE type = :type ORDER BY id LIMIT :limit") suspend fun queued(type: QueueType, limit: Int): List<QueueEntity>
    @Query("DELETE FROM sync_queue WHERE id IN (:ids)") suspend fun dequeue(ids: List<Long>)
    @Query("SELECT COUNT(*) FROM sync_queue") suspend fun queueSize(): Int
    @Query("SELECT COUNT(*) FROM sync_queue") fun observeQueueSize(): Flow<Int>
    @Query("DELETE FROM sync_queue") suspend fun clearQueue()

    @Upsert suspend fun savePermissions(items: List<PermissionEntity>)
    @Query("SELECT * FROM permission_status") suspend fun permissions(): List<PermissionEntity>
    @Query("SELECT * FROM permission_status") fun observePermissions(): Flow<List<PermissionEntity>>

    @Insert suspend fun addHistory(item: HistoryEntity)
    @Query("SELECT * FROM sync_history ORDER BY id DESC LIMIT :limit") fun observeHistory(limit: Int): Flow<List<HistoryEntity>>
    @Query("DELETE FROM sync_history WHERE id <= (SELECT MAX(id) FROM sync_history) - :keep") suspend fun pruneHistory(keep: Int)
}

/**
 * Sxema o'zgarganda version oshiriladi va Migration yoziladi (sxemalar data/schemas da saqlanadi).
 * fallbackToDestructiveMigration ataylab ishlatilmaydi: yuborilmagan ma'lumot yo'qolmasligi kerak.
 */
@Database(
    version = 1,
    exportSchema = true,
    entities = [
        DeviceInfoEntity::class, SessionEntity::class, DailyEntity::class, AppEntity::class,
        QueueEntity::class, PermissionEntity::class, HistoryEntity::class,
    ],
)
abstract class MonitorDatabase : RoomDatabase() {
    abstract fun dao(): MonitorDao

    companion object {
        fun open(context: Context): MonitorDatabase =
            Room.databaseBuilder(context, MonitorDatabase::class.java, "monitor.db").build()
    }
}
