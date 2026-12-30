package com.walker.walkercapsule.ui.screens

import com.walker.walkercapsule.ui.core.pickers.LanguagePicker
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.R
import com.walker.walkercapsule.bridge.BridgeState
import com.walker.walkercapsule.bridge.SystemBridge
import com.walker.walkercapsule.data.IslandSettings
import com.walker.walkercapsule.data.config.ConfigGallery
import com.walker.walkercapsule.ui.components.AboutCard
import com.walker.walkercapsule.ui.components.TranslatableText
import com.walker.walkercapsule.ui.components.openUrl
import com.walker.walkercapsule.ui.core.cards.FeatureCard
import com.walker.walkercapsule.ui.core.cards.IconToggleItem
import com.walker.walkercapsule.ui.core.cards.LocalPastelIcons
import com.walker.walkercapsule.ui.core.cards.PermissionCard
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.ui.core.sheets.ImportSettingsSheet
import com.walker.walkercapsule.ui.core.sheets.QuickSettingsTilesSheet
import com.walker.walkercapsule.ui.links.LinkOpener
import com.walker.walkercapsule.ui.links.link
import com.walker.walkercapsule.ui.modifiers.AppRipple
import com.walker.walkercapsule.ui.state.AppAppearance
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.utils.IslandPermission
import com.walker.walkercapsule.utils.ShizukuGrants
import com.walker.walkercapsule.viewmodels.IslandViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val DUO_LINK_KEY = "duo"
private const val CONFIG_FILE_NAME = "island-config.json"
private const val CONFIG_MIME = "application/json"

@Composable
fun SettingsTab(viewModel: IslandViewModel, onOpenPermissions: () -> Unit, onOpenLink: (List<String>) -> Unit = {}) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var choosingTile by remember { mutableStateOf(false) }
    val bridge by SystemBridge.current.status.collectAsState()
    val approval = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { SystemBridge.current.connect() }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(CONFIG_MIME)) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = write(context, uri, viewModel.exportJson())
                toast(context, if (saved) R.string.setup_config_exported else R.string.settings_config_export_failed)
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val json = read(context, uri)
                if (json == null) toast(context, R.string.settings_config_import_failed) else pendingImport = json
            }
        }
    }

    SettingsColumn {
        SettingsSearchField(onOpenLink)
        RoundedCardContainer {
            FeatureCard(
                title = stringResource(R.string.settings_section_permissions),
                modifier = Modifier.link("permissions"),
                iconRes = R.drawable.rounded_shield_24,
                onClick = onOpenPermissions,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                FeatureCard(
                    title = stringResource(R.string.feat_qs_tiles_title),
                    modifier = Modifier.link("qs_tiles", LinkOpener.CLICK),
                    iconRes = R.drawable.rounded_widgets_24,
                    onClick = { choosingTile = true },
                )
                CompositionLocalProvider(LocalPastelIcons provides true) { LanguagePicker(Modifier.link("language")) }
            }
        }
        CompositionLocalProvider(LocalPastelIcons provides true) {
            RoundedCardContainer {
                IconToggleItem(
                    iconRes = R.drawable.rounded_duo_24,
                    title = stringResource(R.string.duo_title),
                    modifier = Modifier.link(DUO_LINK_KEY),
                    isChecked = AppAppearance.settings.duo,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        AppAppearance.edit { putBoolean(IslandSettings.KEY_SHOW_DUO, it) }
                    },
                )
            }
        }
        TranslatableText(
            stringResId = R.string.settings_section_customizations,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        CustomizationSettings()
        RoundedCardContainer {
            FeatureCard(
                title = stringResource(R.string.btn_export_config),
                modifier = Modifier.link("export_config"),
                iconRes = R.drawable.rounded_save_24,
                onClick = { runCatching { exporter.launch(CONFIG_FILE_NAME) } },
            )
            FeatureCard(
                title = stringResource(R.string.btn_import_config),
                modifier = Modifier.link("import_config"),
                iconRes = R.drawable.rounded_download_24,
                onClick = { runCatching { importer.launch(arrayOf(CONFIG_MIME, "text/plain", "application/octet-stream")) } },
            )
        }
        RoundedCardContainer {
            AboutCard(
                onAvatarLongClick = { center ->
                    val enabled = !viewModel.isDeveloperModeEnabled.value
                    HapticUtil.performHeavyHaptic(view)
                    AppRipple.fire(center)
                    viewModel.setDeveloperModeEnabled(enabled)
                    toast(context, if (enabled) R.string.developer_options_enabled_toast else R.string.developer_options_disabled_toast)
                },
            )
        }
        if (viewModel.isDeveloperModeEnabled.value) {
            TranslatableText(
                stringResId = R.string.label_developer_options,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer {
                FeatureCard(
                    title = stringResource(R.string.btn_reset_onboarding),
                    modifier = Modifier.link("reset_onboarding"),
                    iconRes = R.drawable.rounded_refresh_24,
                    onClick = viewModel::resetOnboarding,
                )
                FeatureCard(
                    title = stringResource(R.string.btn_clear_search_history),
                    modifier = Modifier.link("clear_search_history"),
                    iconRes = R.drawable.rounded_search_24,
                    onClick = {
                        viewModel.clearRecentApps()
                        toast(context, R.string.toast_search_history_cleared)
                    },
                )
            }
        }
    }

    if (choosingTile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        QuickSettingsTilesSheet(onDismissRequest = { choosingTile = false })
    }
    pendingImport?.let { json ->
        ImportSettingsSheet(json = json, viewModel = viewModel, onDismissRequest = { pendingImport = null })
    }
}

@Composable
fun PermissionsContent(viewModel: IslandViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var shizukuBusy by remember { mutableStateOf(false) }
    var shizukuDone by remember { mutableStateOf(false) }
    val shizukuInstalled = remember { ShizukuGrants.isInstalled(context) }
    fun shizukuReady(): Boolean = when {
        !ShizukuGrants.isInstalled(context) -> { toast(context, R.string.shizuku_not_installed); false }
        !ShizukuGrants.isRunning() -> {
            if (ShizukuGrants.recoverBinderByRestart(context)) toast(context, R.string.shizuku_restarting) else toast(context, R.string.shizuku_not_running)
            false
        }
        !ShizukuGrants.hasPermission() -> { ShizukuGrants.requestPermission(context); false }
        else -> true
    }
    SettingsColumn {
        if (shizukuInstalled) {
            val needed = IslandPermission.entries.filter { it.isNeeded }
            val allGranted = needed.isNotEmpty() && needed.all { viewModel.has(it) }
            RoundedCardContainer {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.shizuku_setup_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.shizuku_setup_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            if (shizukuReady()) {
                                scope.launch {
                                    shizukuBusy = true
                                    val result = ShizukuGrants.autoGrantSetup(context)
                                    shizukuBusy = false
                                    if (result.isSuccess) shizukuDone = true
                                    toast(context, if (result.isSuccess) R.string.shizuku_setup_done else R.string.shizuku_setup_failed)
                                    viewModel.refreshPermissions()
                                }
                            }
                        },
                        enabled = !shizukuBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (allGranted || shizukuDone) {
                            Icon(painterResource(R.drawable.rounded_check_24), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.shizuku_grant_all))
                    }
                    OutlinedButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            if (shizukuReady()) {
                                scope.launch {
                                    shizukuBusy = true
                                    val result = ShizukuGrants.repairAccessibility(context)
                                    shizukuBusy = false
                                    toast(context, if (result.isSuccess) R.string.shizuku_setup_done else R.string.shizuku_setup_failed)
                                    viewModel.refreshPermissions()
                                }
                            }
                        },
                        enabled = !shizukuBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.shizuku_repair)) }
                }
            }
        }
        RoundedCardContainer {
            IslandPermission.entries.filter { it.isNeeded }.forEach { permission ->
                PermissionCard(
                    permission = permission,
                    modifier = Modifier.link(permission.name.lowercase()),
                    isGranted = viewModel.has(permission),
                    onChanged = viewModel::refreshPermissions,
                )
            }
        }
        RoundedCardContainer {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        HapticUtil.performUIHaptic(view)
                        runCatching {
                            context.startActivity(
                                Intent().setComponent(
                                    ComponentName(
                                        context.packageName,
                                        "com.walker.walkercapsule.ClearCallLogActivity"
                                    )
                                )
                            )
                        }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painterResource(R.drawable.rounded_call_end_24), contentDescription = null)
                Column {
                    Text(
                        stringResource(R.string.clear_call_log_open_settings),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.clear_call_log_open_settings_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

private fun toast(context: Context, @StringRes message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

private suspend fun write(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(text.toByteArray()) }
    }.isSuccess
}

private suspend fun read(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
}
