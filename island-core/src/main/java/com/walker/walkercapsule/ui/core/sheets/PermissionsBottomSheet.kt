package com.walker.walkercapsule.ui.core.sheets

import android.widget.Toast
import com.walker.walkercapsule.ui.components.TranslatableText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.walker.walkercapsule.R
import com.walker.walkercapsule.ui.core.cards.PermissionCard
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.utils.IslandPermission
import com.walker.walkercapsule.utils.ShizukuGrants
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsBottomSheet(
    permissions: List<IslandPermission>,
    onGranted: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var granted by remember { mutableStateOf(emptySet<IslandPermission>()) }

    fun refresh() {
        granted = permissions.filter { it.isGranted(context) }.toSet()
        if (granted.size == permissions.size) {
            onGranted()
            onDismissRequest()
        }
    }

    LifecycleResumeEffect(permissions) {
        refresh()
        onPauseOrDispose {}
    }

    IslandBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                text = stringResource(R.string.settings_section_permissions),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
            RoundedCardContainer {
                permissions.forEach { permission ->
                    PermissionCard(permission = permission, isGranted = permission in granted, onChanged = ::refresh)
                }
            }
            var shizukuBusy by remember { mutableStateOf(false) }
            var shizukuDone by remember { mutableStateOf(false) }
            val sheetScope = rememberCoroutineScope()

            fun toast(res: Int) {
                Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
            }

            fun shizukuReady(): Boolean = when {
                !ShizukuGrants.isInstalled(context) -> { toast(R.string.shizuku_not_installed); false }
                !ShizukuGrants.isRunning() -> {
                    if (ShizukuGrants.recoverBinderByRestart(context)) toast(R.string.shizuku_restarting) else toast(R.string.shizuku_not_running)
                    false
                }
                !ShizukuGrants.hasPermission() -> { ShizukuGrants.requestPermission(context); false }
                else -> true
            }

            RoundedCardContainer {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.shizuku_setup_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.shizuku_setup_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val showShizukuCheck = shizukuDone || (permissions.isNotEmpty() && granted.size == permissions.size)
                    Button(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            if (shizukuReady()) {
                                sheetScope.launch {
                                    shizukuBusy = true
                                    val result = ShizukuGrants.autoGrantSetup(context)
                                    shizukuBusy = false
                                    if (result.isSuccess) shizukuDone = true
                                    toast(if (result.isSuccess) R.string.shizuku_setup_done else R.string.shizuku_setup_failed)
                                    refresh()
                                }
                            }
                        },
                        enabled = !shizukuBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (showShizukuCheck) {
                            Icon(painterResource(R.drawable.rounded_check_24), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.shizuku_grant_all))
                    }
                    OutlinedButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            if (shizukuReady()) {
                                sheetScope.launch {
                                    shizukuBusy = true
                                    val result = ShizukuGrants.repairAccessibility(context)
                                    shizukuBusy = false
                                    toast(if (result.isSuccess) R.string.shizuku_setup_done else R.string.shizuku_setup_failed)
                                    refresh()
                                }
                            }
                        },
                        enabled = !shizukuBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.shizuku_repair)) }
                }
            }
            TextButton(
                onClick = {
                    HapticUtil.performUIHaptic(view)
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { TranslatableText(text = stringResource(R.string.mode_confirm_decline)) }
        }
    }
}
