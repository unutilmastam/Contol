package uz.smy.familymonitor.synchronization

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.smy.familymonitor.core.ServerUrl
import uz.smy.familymonitor.core.TextCipher
import uz.smy.familymonitor.data.ApiFactory
import uz.smy.familymonitor.data.LinkState
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.data.MonitorDatabase
import uz.smy.familymonitor.data.QueueType
import uz.smy.familymonitor.domain.CallRecord
import uz.smy.familymonitor.domain.Collector
import uz.smy.familymonitor.domain.Module
import uz.smy.familymonitor.domain.ModuleReport
import uz.smy.familymonitor.domain.ModuleStatus

private object ReversingCipher : TextCipher {
    override fun encrypt(plain: String) = plain.reversed()
    override fun decrypt(encrypted: String) = if (encrypted == "BUZUQ") null else encrypted.reversed()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SyncEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val store = LocalStore(Room.inMemoryDatabaseBuilder(context, MonitorDatabase::class.java).build(), ReversingCipher)
    private val server = MockWebServer()
    private val requests = mutableListOf<Pair<String, String>>()
    private var respond: suspend (path: String, body: String) -> MockResponse = { path, body -> ok(path, body) }
    private var collected = listOf<CallRecord>()
    private var collectorError: Exception? = null

    private val collector = object : Collector {
        override val module = Module.CALLS
        override fun check() = ModuleReport(module, ModuleStatus.ACTIVE, true)
        override suspend fun collect(): ModuleReport {
            collectorError?.let { throw it }
            store.saveCalls(collected, 1)
            collected = emptyList()
            return check()
        }
    }
    private val engine = SyncEngine(store, listOf(collector), PhoneInfo("u", "M", "X", "15", 35, "1"), ApiFactory::create)

    private fun json(code: Int, body: String) = MockResponse.Builder().code(code).body(body).build()
    private fun batchId(body: String) = Regex("\"batch_id\":\"([^\"]+)").find(body)!!.groupValues[1]
    private fun ok(path: String, body: String) = when {
        path.endsWith("pair") -> json(201, """{"device_id":7,"device_name":"Tel","parent_name":"Ota","token":"T1"}""")
        path.endsWith("status") -> json(200, """{"server_time":${System.currentTimeMillis()},"status":"ACTIVE"}""")
        else -> json(200, """{"batch_id":"${batchId(body)}","server_time":1,"accepted":{},"rejected":[]}""")
    }
    private fun calls(n: Int) = List(n) { CallRecord("missed", "+$it", 1_700_000_000_000 + it, 0) }

    @Before fun start(): Unit = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body?.utf8().orEmpty()
                requests += request.url.encodedPath to body
                return runBlocking { respond(request.url.encodedPath, body) }
            }
        }
        server.start()
        assertEquals(PairOutcome.Paired, engine.pair(server.url("/").toString(), "ABCD-EFGH"))
        requests.clear()
    }

    @After fun stop() = server.close()

    @Test fun queueIsSentInBatchesAndClearedOnlyAfterAck() = runBlocking {
        collected = calls(450)
        assertEquals(SyncOutcome.Success(450), engine.sync())
        assertEquals(3, requests.count { it.first.endsWith("calls/sync") })
        assertEquals(0, store.dao.queueSize())
        assertNull(store.device()!!.lastError)
        assertTrue(store.device()!!.lastSyncAt != null)
    }

    @Test fun serverFailureKeepsQueueAndIsReportedHonestly() = runBlocking {
        collected = calls(3)
        respond = { path, body -> if (path.endsWith("calls/sync")) json(500, "x") else ok(path, body) }
        assertEquals(SyncOutcome.Failed("Server javobi: HTTP 500"), engine.sync())
        assertEquals(3, store.dao.queueSize())
        assertNull("muvaffaqiyatsiz urinish sinxronizatsiya deb ko'rsatilmaydi", store.device()!!.lastSyncAt)
        val status = requests.single { it.first.endsWith("status") }.second
        assertTrue("\"pending_count\":3" in status && "HTTP 500" in status)

        respond = { path, body -> ok(path, body) }
        assertEquals(SyncOutcome.Success(3), engine.sync())
        assertEquals(0, store.dao.queueSize())
    }

    @Test fun offlineKeepsCollectingIntoQueue() = runBlocking {
        val url = server.url("/").toString()
        server.close()
        collected = calls(2)
        assertTrue(engine.sync() is SyncOutcome.Offline)
        collected = calls(5) // 2 tasi takror
        assertTrue(engine.sync() is SyncOutcome.Offline)
        assertEquals("takrorlar navbatga ikki marta tushmaydi", 5, store.dao.queueSize())
        assertEquals(url, store.device()!!.serverUrl)
    }

    @Test fun ackForAnotherBatchDoesNotClearQueue() = runBlocking {
        collected = calls(1)
        respond = { path, body -> if (path.endsWith("calls/sync")) json(200, """{"batch_id":"boshqa"}""") else ok(path, body) }
        assertTrue(engine.sync() is SyncOutcome.Failed)
        assertEquals(1, store.dao.queueSize())
    }

    @Test fun captivePortalHtmlIsNotTakenAsSuccess() = runBlocking {
        collected = calls(1)
        respond = { _, _ -> json(200, "<html>wifi login</html>") }
        assertTrue(engine.sync() is SyncOutcome.Failed)
        assertEquals(1, store.dao.queueSize())
    }

    @Test fun rowUpdatedDuringUploadIsNotLost() = runBlocking {
        collected = calls(1)
        var updated = false
        respond = { path, body ->
            if (path.endsWith("calls/sync") && !updated) {
                updated = true
                store.saveCalls(calls(1).map { it.copy(durationSeconds = 99) }, 1)
            }
            ok(path, body)
        }
        assertEquals(SyncOutcome.Success(2), engine.sync())
        assertTrue("\"duration_seconds\":99" in requests.last { it.first.endsWith("calls/sync") }.second)
    }

    @Test fun rejectedRecordIsDroppedButShown() = runBlocking {
        collected = calls(2)
        respond = { path, body ->
            if (path.endsWith("calls/sync")) json(200, """{"batch_id":"${batchId(body)}","rejected":[{"section":"calls","index":0,"reason":"vaqt"}]}""")
            else ok(path, body)
        }
        assertEquals(SyncOutcome.Success(1), engine.sync())
        assertEquals(0, store.dao.queueSize())
        assertTrue("rad etdi" in store.device()!!.lastError!!)
    }

    @Test fun revokedAndExpiredAreDistinguishedAndStopCollection() = runBlocking {
        respond = { _, _ -> json(403, "<html>hosting firewall</html>") }
        assertEquals(SyncOutcome.Failed("Server javobi: HTTP 403"), engine.sync())
        assertEquals(LinkState.PAIRED, store.device()!!.linkState)

        respond = { _, _ -> json(403, """{"message":"x","code":"DEVICE_REVOKED"}""") }
        assertEquals(SyncOutcome.Disconnected(LinkState.REVOKED), engine.sync())
        requests.clear()
        collected = calls(1)
        assertEquals(SyncOutcome.Disconnected(LinkState.REVOKED), engine.sync())
        assertTrue(requests.isEmpty())
        assertEquals(0, store.dao.queueSize())

        respond = { path, body -> ok(path, body) }
        engine.pair(server.url("/").toString(), "NEW")
        respond = { _, _ -> json(401, """{"message":"Unauthenticated."}""") }
        assertEquals(SyncOutcome.Disconnected(LinkState.TOKEN_EXPIRED), engine.sync())
    }

    @Test fun renewedTokenIsUsedNextTime() = runBlocking {
        respond = { path, body -> if (path.endsWith("status")) json(200, """{"server_time":1,"renewed_token":"T2"}""") else ok(path, body) }
        engine.sync()
        assertEquals("T2", store.token(store.device()!!))
        assertFalse("token ochiq saqlanmaydi", store.device()!!.encryptedToken == "T2")
    }

    @Test fun crashingCollectorReportsErrorAndDoesNotStopSync() = runBlocking {
        collectorError = IllegalStateException("buzildi")
        assertEquals(SyncOutcome.Success(0), engine.sync())
        val status = requests.single { it.first.endsWith("status") }.second
        assertTrue("\"status\":\"ERROR\"" in status && "buzildi" in status)
    }

    @Test fun newPairingDoesNotLeakOldFamilyQueue() = runBlocking {
        store.saveCalls(calls(4), 4)
        engine.pair(server.url("/").toString(), "NEW")
        assertEquals(0, store.dao.queueSize())
        assertEquals(0L, store.device()!!.lastCallId)
        assertEquals(0, store.dao.queued(QueueType.CALL, 10).size)
    }

    @Test fun wrongCodeShowsServerMessage() = runBlocking {
        respond = { _, _ -> json(422, """{"message":"Kod eskirgan","code":"INVALID_PAIRING_CODE"}""") }
        assertEquals(PairOutcome.Failed("Kod eskirgan"), engine.pair(server.url("/").toString(), "X"))
    }

    @Test fun serverUrlNormalization() {
        assertEquals("https://a.uz/", ServerUrl.normalize(" A.uz "))
        assertEquals("https://a.uz:8443/smy/", ServerUrl.normalize("https://a.uz:8443/smy/"))
        assertNull(ServerUrl.normalize("http://a.uz"))
        assertEquals("http://a.uz/", ServerUrl.normalize("http://a.uz", allowHttp = true))
        listOf("", "https://", "ftp://a.uz", "https://u:p@a.uz", "a b").forEach { assertNull(it, ServerUrl.normalize(it)) }
    }
}
