package uz.smy.familymonitor.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.smy.familymonitor.BuildConfig
import uz.smy.familymonitor.R
import uz.smy.familymonitor.core.ServerUrl
import uz.smy.familymonitor.data.DeviceInfoEntity
import uz.smy.familymonitor.data.HistoryEntity
import uz.smy.familymonitor.data.LinkState
import uz.smy.familymonitor.data.PermissionEntity
import uz.smy.familymonitor.synchronization.PairOutcome

data class Stored(
    val device: DeviceInfoEntity?,
    val permissions: List<PermissionEntity>,
    val queueSize: Int,
    val history: List<HistoryEntity>,
)

data class UiState(
    val stored: Stored? = null, // null: baza hali o'qilmagan
    val busy: Boolean = false,
    val pairError: String? = null,
    val repairing: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MonitorApp
    private val local = MutableStateFlow(UiState())

    private val stored = with(app.store.dao) {
        combine(observeDevice(), observePermissions(), observeQueueSize(), observeHistory(10), ::Stored)
    }

    val state = combine(stored, local) { stored, ui -> ui.copy(stored = stored) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun pair(server: String, code: String) {
        val url = ServerUrl.normalize(server, allowHttp = BuildConfig.DEBUG)
        if (url == null) {
            local.update { it.copy(pairError = app.getString(R.string.pair_bad_url)) }
            return
        }
        work {
            when (val result = app.syncEngine.pair(url, code.trim())) {
                is PairOutcome.Failed -> local.update { it.copy(pairError = result.message) }
                PairOutcome.Paired -> {
                    local.update { it.copy(pairError = null, repairing = false) }
                    app.refreshMonitoringState()
                    app.syncEngine.sync()
                }
            }
        }
    }

    fun startRepairing() = local.update { it.copy(repairing = true, pairError = null) }

    fun sync() = work { app.onSyncFinished(app.syncEngine.sync()) }

    /** Ekranga qaytilganda: ruxsat Sozlamalarda o'zgargan bo'lishi mumkin. */
    fun onResume() {
        viewModelScope.launch {
            if (app.store.device()?.linkState != LinkState.PAIRED) return@launch
            if (app.syncEngine.refreshPermissions()) sync()
            app.refreshMonitoringState()
        }
    }

    private fun work(block: suspend () -> Unit) {
        if (local.value.busy) return
        local.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } finally {
                local.update { it.copy(busy = false) }
            }
        }
    }
}
