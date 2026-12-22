package uz.smy.familymonitor.app

import android.app.Application
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.smy.familymonitor.BuildConfig
import uz.smy.familymonitor.core.DeviceIdentity
import uz.smy.familymonitor.core.KeystoreCipher
import uz.smy.familymonitor.data.ApiFactory
import uz.smy.familymonitor.data.LinkState
import uz.smy.familymonitor.data.LocalStore
import uz.smy.familymonitor.data.MonitorDatabase
import uz.smy.familymonitor.monitoring.CallCollector
import uz.smy.familymonitor.monitoring.NotificationCheck
import uz.smy.familymonitor.monitoring.SmsCollector
import uz.smy.familymonitor.monitoring.UsageCollector
import uz.smy.familymonitor.synchronization.PhoneInfo
import uz.smy.familymonitor.synchronization.SyncEngine
import uz.smy.familymonitor.synchronization.SyncHost
import uz.smy.familymonitor.synchronization.SyncOutcome
import uz.smy.familymonitor.synchronization.SyncScheduler

class MonitorApp : Application(), SyncHost {
    val store by lazy { LocalStore(MonitorDatabase.open(this), KeystoreCipher()) }

    override val syncEngine by lazy {
        SyncEngine(
            store = store,
            collectors = listOf(UsageCollector(this, store), CallCollector(this, store), SmsCollector(this, store), NotificationCheck(this)),
            phone = PhoneInfo(
                DeviceIdentity.uuid(this), Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, BuildConfig.VERSION_NAME,
            ),
            apiFor = ApiFactory::create,
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch { refreshMonitoringState() }
    }

    /** Telefon ulangan bo'lsa reja va bildirishnoma yoqiq, aks holda ikkalasi ham o'chiq. */
    suspend fun refreshMonitoringState() {
        val device = store.device()
        if (device?.linkState == LinkState.PAIRED) {
            SyncScheduler.start(this)
            MonitoringNotification.show(this, device.parentName)
        } else {
            MonitoringNotification.hide(this)
        }
    }

    override fun onSyncFinished(outcome: SyncOutcome) {
        // Tarmoq qaytishi bilan navbat 15 daqiqa kutmasdan yuboriladi
        if (outcome is SyncOutcome.Offline) SyncScheduler.syncWhenOnline(this)
        scope.launch { refreshMonitoringState() }
    }
}
