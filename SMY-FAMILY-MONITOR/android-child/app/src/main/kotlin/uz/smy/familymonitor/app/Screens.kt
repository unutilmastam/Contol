package uz.smy.familymonitor.app

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.smy.familymonitor.R
import uz.smy.familymonitor.data.LinkState
import uz.smy.familymonitor.data.PermissionEntity
import uz.smy.familymonitor.domain.Module
import uz.smy.familymonitor.domain.ModuleStatus

@Composable
fun AppScreen(
    state: UiState,
    onPair: (String, String) -> Unit,
    onRepair: () -> Unit,
    onSync: () -> Unit,
    onGrant: (Module) -> Unit,
    onAppSettings: () -> Unit,
    onBattery: () -> Unit,
) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val stored = state.stored ?: return@Surface
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                stored.device != null && !state.repairing -> Home(stored, state.busy, onRepair, onSync, onGrant, onAppSettings, onBattery)
                agreed -> Pairing(state, onPair)
                else -> Intro { agreed = true }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

@Composable
private fun Disclosure() {
    Text(stringResource(R.string.intro_body))
    listOf(R.string.intro_usage, R.string.intro_calls, R.string.intro_sms, R.string.intro_device).forEach {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("•"); Text(stringResource(it)) }
    }
    Text(stringResource(R.string.intro_choice))
}

@Composable
private fun Intro(onAgree: () -> Unit) {
    Title(stringResource(R.string.intro_title))
    Disclosure()
    Button(onAgree, Modifier.fillMaxWidth()) { Text(stringResource(R.string.intro_agree)) }
}

@Composable
private fun Pairing(state: UiState, onPair: (String, String) -> Unit) {
    var server by rememberSaveable { mutableStateOf(state.stored?.device?.serverUrl ?: "https://") }
    var code by rememberSaveable { mutableStateOf("") }
    Title(stringResource(R.string.pair_title))
    Text(stringResource(R.string.pair_body))
    OutlinedTextField(
        server, { server = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.pair_server)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
    )
    OutlinedTextField(
        code, { code = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.pair_code)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
    )
    state.pairError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button({ onPair(server, code) }, Modifier.fillMaxWidth(), enabled = !state.busy && code.isNotBlank()) {
        Text(stringResource(if (state.busy) R.string.pair_busy else R.string.pair_button))
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun Home(
    stored: Stored, busy: Boolean, onRepair: () -> Unit, onSync: () -> Unit, onGrant: (Module) -> Unit, onAppSettings: () -> Unit, onBattery: () -> Unit,
) {
    val device = stored.device ?: return
    val linked = device.linkState == LinkState.PAIRED
    Title(stringResource(R.string.app_name))
    Section(device.deviceName) {
        Text(stringResource(R.string.home_parent, device.parentName))
        if (!linked) {
            Text(
                stringResource(if (device.linkState == LinkState.REVOKED) R.string.home_revoked else R.string.home_expired),
                color = MaterialTheme.colorScheme.error,
            )
            Button(onRepair) { Text(stringResource(R.string.home_repair)) }
        }
        Text(stringResource(R.string.home_last_sync, device.lastSyncAt?.let { time(it) } ?: stringResource(R.string.home_never)))
        Text(stringResource(R.string.home_pending, stored.queueSize))
        if (linked) {
            device.lastError?.let { Text(stringResource(R.string.home_error, it), color = MaterialTheme.colorScheme.error) }
            Button(onSync, enabled = !busy) { Text(stringResource(if (busy) R.string.home_syncing else R.string.home_sync)) }
        }
    }
    if (linked) {
        Section(stringResource(R.string.home_permissions)) {
            Module.entries.forEach { module ->
                stored.permissions.find { it.module == module.apiName }?.let { PermissionRow(module, it) { onGrant(module) } }
            }
            if (stored.permissions.any { it.status == ModuleStatus.PERMISSION_REQUIRED.name }) {
                Text(stringResource(R.string.home_restricted), style = MaterialTheme.typography.bodySmall)
                TextButton(onAppSettings) { Text(stringResource(R.string.home_app_settings)) }
            }
        }
        Section(stringResource(R.string.home_history)) {
            if (stored.history.isEmpty()) Text(stringResource(R.string.home_never))
            stored.history.forEach { item ->
                Column {
                    Text(time(item.at), style = MaterialTheme.typography.labelMedium)
                    if (item.status == "OK") Text(stringResource(R.string.home_history_ok, item.sentCount))
                    item.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
            Text(stringResource(R.string.home_battery), style = MaterialTheme.typography.bodySmall)
            TextButton(onBattery) { Text(stringResource(R.string.home_battery_button)) }
        }
    }
    Section(stringResource(R.string.home_what)) { Disclosure() }
}

@Composable
private fun PermissionRow(module: Module, permission: PermissionEntity, onGrant: () -> Unit) {
    val status = ModuleStatus.entries.find { it.name == permission.status } ?: ModuleStatus.ERROR
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    when (module) {
                        Module.USAGE -> R.string.module_usage
                        Module.CALLS -> R.string.module_calls
                        Module.MESSAGES -> R.string.module_messages
                        Module.NOTIFICATIONS -> R.string.module_notifications
                    },
                ),
                fontWeight = FontWeight.Medium,
            )
            Text(
                stringResource(statusText(status)),
                style = MaterialTheme.typography.bodySmall,
                color = if (status == ModuleStatus.ACTIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            if (status != ModuleStatus.PERMISSION_REQUIRED) permission.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (status == ModuleStatus.PERMISSION_REQUIRED) OutlinedButton(onGrant) { Text(stringResource(R.string.home_grant)) }
    }
}

private fun statusText(status: ModuleStatus) = when (status) {
    ModuleStatus.ACTIVE -> R.string.status_active
    ModuleStatus.PERMISSION_REQUIRED -> R.string.status_permission
    ModuleStatus.UNSUPPORTED -> R.string.status_unsupported
    ModuleStatus.SYNC_PENDING -> R.string.status_pending
    ModuleStatus.SYNC_FAILED -> R.string.status_failed
    ModuleStatus.OFFLINE -> R.string.status_offline
    ModuleStatus.ERROR -> R.string.status_error
}

@Composable
private fun time(at: Long): String =
    DateUtils.formatDateTime(LocalContext.current, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_NUMERIC_DATE)
