package uz.smy.familymonitor.monitoring

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Process
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder
import uz.smy.familymonitor.core.TextCipher
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.data.MonitorDatabase
import uz.smy.familymonitor.data.PairResponse
import uz.smy.familymonitor.data.QueueType
import uz.smy.familymonitor.domain.ModuleStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private object PlainCipher : TextCipher {
    override fun encrypt(plain: String) = plain
    override fun decrypt(encrypted: String) = encrypted
}

/** Tizim provayderi o'rnini bosadi va so'ralgan ustunlarni eslab qoladi. */
class RowsProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor {
        requestedColumns += projection!!.toList()
        val after = args?.get(0)?.toLong() ?: 0
        val cursor = MatrixCursor(projection)
        val visible = rows.filter { (it.getValue("_id") as Number).toLong() > after }.sortedBy { (it.getValue("_id") as Number).toLong() }
        (if (order!!.endsWith("DESC")) visible.reversed() else visible).forEach { row -> cursor.addRow(projection.map { row[it] }) }
        return cursor
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object {
        var rows = listOf<Map<String, Any?>>()
        val requestedColumns = mutableSetOf<String>()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35])
class CollectorsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val store = LocalStore(Room.inMemoryDatabaseBuilder(app, MonitorDatabase::class.java).build(), PlainCipher)
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val noon = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    @Before fun pair() = runBlocking {
        store.savePairing("https://x/", PairResponse(1, "Tel", "Ota", "t"), noon)
        RowsProvider.rows = emptyList()
        RowsProvider.requestedColumns.clear()
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_TELEPHONY, true)
    }

    private fun allowUsage() = shadowOf(app.getSystemService(AppOpsManager::class.java))
        .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)

    private fun event(type: Int, at: Long, pkg: String, cls: String = "Main") = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        .addEvent(EventBuilder.buildEvent().setEventType(type).setTimeStamp(at).setPackage(pkg).setClass(cls).build())

    private suspend fun queue(type: QueueType) = store.dao.queued(type, 1000).map { store.payload(it)!! }

    @Test fun usageWithoutPermissionReportsItAndStoresNothing() = runBlocking {
        shadowOf(app.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_IGNORED)
        assertEquals(ModuleStatus.PERMISSION_REQUIRED, UsageCollector(app, store) { noon }.collect().status)
        assertEquals(0, store.dao.queueSize())
    }

    @Test fun emptyEventsAreAnErrorNotZeroUsage() = runBlocking {
        allowUsage()
        assertEquals(ModuleStatus.ERROR, UsageCollector(app, store) { noon }.collect().status)
        assertEquals(0, store.dao.queueSize())
    }

    @Test fun usageIsCollectedOnceAndGrowsWithoutDuplicates() = runBlocking {
        allowUsage()
        event(Event.ACTIVITY_RESUMED, noon - 3 * 86_400_000L, "old")
        event(Event.ACTIVITY_PAUSED, noon - 3 * 86_400_000L + 1000, "old")
        event(Event.ACTIVITY_RESUMED, noon - 600_000, "com.a")

        assertEquals(ModuleStatus.ACTIVE, UsageCollector(app, store) { noon }.collect().status)
        val stats = store.dao.dailySince("0000").associateBy { it.packageName }
        assertEquals(600_000L, stats.getValue("com.a").totalMs)
        assertTrue(stats.getValue("com.a").isComplete)
        assertEquals("birinchi ma'lum kun to'liq emas", false, stats.getValue("old").isComplete)

        // Ilova hali ochiq: o'sha sessiya uzayadi, yangisi qo'shilmaydi
        store.dao.clearQueue()
        UsageCollector(app, store) { noon + 60_000 }.collect()
        assertEquals(660_000L, store.dao.dailySince("0000").single { it.packageName == "com.a" }.totalMs)
        assertEquals(1, queue(QueueType.SESSION).size)
        assertEquals(1, queue(QueueType.DAILY).size)

        // O'zgarish bo'lmasa, navbatga hech narsa tushmaydi
        event(Event.ACTIVITY_PAUSED, noon + 60_000, "com.a")
        store.dao.clearQueue()
        UsageCollector(app, store) { noon + 120_000 }.collect()
        assertEquals(0, store.dao.queueSize())
    }

    @Test fun bootScreenIsNotCountedAsSettingsUsage() = runBlocking {
        allowUsage()
        event(Event.ACTIVITY_RESUMED, noon - 600_000, "com.android.settings", "com.android.settings.FallbackHome")
        event(Event.ACTIVITY_PAUSED, noon - 500_000, "com.android.settings", "com.android.settings.FallbackHome")
        event(Event.ACTIVITY_RESUMED, noon - 60_000, "com.android.settings", "com.android.settings.Settings")
        event(Event.ACTIVITY_PAUSED, noon - 30_000, "com.android.settings", "com.android.settings.Settings")
        UsageCollector(app, store) { noon }.collect()
        assertEquals(30_000L, store.dao.dailySince("0000").single().totalMs)
    }

    @Test fun partialDayStaysPartialAndForgottenEventsDoNotShrinkIt() = runBlocking {
        allowUsage()
        event(Event.ACTIVITY_RESUMED, noon - 600_000, "com.a")
        event(Event.ACTIVITY_PAUSED, noon - 300_000, "com.a")
        UsageCollector(app, store) { noon }.collect()
        assertEquals("kun boshi noma'lum", false, store.dao.dailySince("0000").single().isComplete)
        event(Event.ACTIVITY_RESUMED, noon + 1_000, "com.a")
        event(Event.ACTIVITY_PAUSED, noon + 2_000, "com.a")
        UsageCollector(app, store) { noon + 5_000 }.collect()
        val stat = store.dao.dailySince("0000").single()
        assertEquals(false, stat.isComplete)
        assertEquals(301_000L, stat.totalMs)
    }

    @Test fun callsAreReadIncrementallyAndHiddenNumbersStayHidden() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALL_LOG)
        Robolectric.buildContentProvider(RowsProvider::class.java).create("call_log")
        fun row(id: Int, type: Int, number: String, shown: Int = 1) =
            mapOf("_id" to id, "type" to type, "number" to number, "date" to noon + id, "duration" to 5, "presentation" to shown)
        RowsProvider.rows = listOf(row(1, 1, "+998901112233"), row(2, 3, "-1", shown = 2))
        val collector = CallCollector(app, store) { noon }

        assertEquals(ModuleStatus.ACTIVE, collector.collect().status)
        val first = queue(QueueType.CALL)
        assertEquals(2, first.size)
        assertTrue("\"type\":\"incoming\",\"phone_number\":\"+998901112233\"" in first[0])
        assertTrue("\"type\":\"missed\",\"phone_number\":null" in first[1])

        store.dao.clearQueue()
        RowsProvider.rows += row(3, 2, "100")
        collector.collect()
        assertEquals(1, queue(QueueType.CALL).size)
        assertEquals(3L, store.device()!!.lastCallId)
    }

    @Test fun smsBodyIsNeverRequestedAndOutboxMessageIsNotLost() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS)
        Robolectric.buildContentProvider(RowsProvider::class.java).create("sms")
        fun row(id: Int, type: Int) = mapOf("_id" to id, "type" to type, "address" to "BANK", "date" to noon - 1000 + id, "body" to "sir")
        RowsProvider.rows = listOf(row(1, 1), row(2, 4), row(3, 1))
        val collector = SmsCollector(app, store) { noon }

        collector.collect()
        assertEquals(2, queue(QueueType.MESSAGE).size)
        assertTrue("body" !in RowsProvider.requestedColumns)
        assertTrue(queue(QueueType.MESSAGE).none { "sir" in it })

        RowsProvider.rows = listOf(row(1, 1), row(2, 2), row(3, 1))
        collector.collect()
        assertEquals(1, queue(QueueType.MESSAGE).count { "outgoing" in it })
        assertEquals("3-yozuv takrorlanmaydi", 3, queue(QueueType.MESSAGE).size)
    }

    @Test fun missingTelephonyIsUnsupportedAndMissingPermissionIsReported() {
        assertEquals(ModuleStatus.PERMISSION_REQUIRED, CallCollector(app, store).check().status)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_TELEPHONY, false)
        assertEquals(ModuleStatus.UNSUPPORTED, CallCollector(app, store).check().status)
        assertEquals(ModuleStatus.UNSUPPORTED, SmsCollector(app, store).check().status)
        assertNull(CallCollector(app, store).check().detail?.takeIf { it.isBlank() })
    }
}
