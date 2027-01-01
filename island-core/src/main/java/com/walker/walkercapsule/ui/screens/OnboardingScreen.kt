package com.walker.walkercapsule.ui.screens

import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import android.os.Build
import com.walker.walkercapsule.ui.core.pickers.LanguagePicker
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.R
import com.walker.walkercapsule.bridge.BridgeState
import com.walker.walkercapsule.bridge.SystemBridge
import com.walker.walkercapsule.ui.core.sheets.ImportSettingsSheet
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.utils.IslandPermission
import com.walker.walkercapsule.utils.ShizukuGrants
import com.walker.walkercapsule.viewmodels.IslandViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SetupStep(val permission: IslandPermission? = null) {
    WELCOME,
    SHIZUKU,
    ACCESSIBILITY(IslandPermission.ACCESSIBILITY),
    NOTIFICATIONS(IslandPermission.NOTIFICATIONS),
    ;

    val title: Int get() = when (this) {
        SHIZUKU -> R.string.shizuku_setup_title
        else -> permission?.title ?: R.string.setup_welcome_title
    }
    val text: Int get() = when (this) {
        SHIZUKU -> R.string.shizuku_setup_body
        else -> permission?.reason ?: R.string.setup_welcome_text
    }
}

@Composable
fun OnboardingScreen(
    viewModel: IslandViewModel,
    onLogoPlaced: (Rect) -> Unit,
    logoAlpha: () -> Float,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(SetupStep.WELCOME) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var shizukuBusy by remember { mutableStateOf(false) }
    var shizukuDone by remember { mutableStateOf(false) }
    val shizukuInstalled = remember { ShizukuGrants.isInstalled(context) }

    fun shizukuReady(): Boolean = when {
        !ShizukuGrants.isInstalled(context) -> {
            Toast.makeText(context, R.string.shizuku_not_installed, Toast.LENGTH_SHORT).show(); false
        }
        !ShizukuGrants.isRunning() -> {
            val msg = if (ShizukuGrants.recoverBinderByRestart(context)) R.string.shizuku_restarting else R.string.shizuku_not_running
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show(); false
        }
        !ShizukuGrants.hasPermission() -> { ShizukuGrants.requestPermission(context); false }
        else -> true
    }
    val permission = step.permission
    val granted = permission != null && viewModel.has(permission)

    val next: () -> Unit = {
        // Skip permission steps Shizuku (or manual grants) already satisfied.
        val following = SetupStep.entries.drop(step.ordinal + 1)
            .firstOrNull { it.permission == null || !viewModel.has(it.permission) }
        if (following == null) onFinish() else step = following
    }
    val onPrimary: () -> Unit = {
        when {
            permission != null && !granted -> permission.openSettings(context)
            else -> next()
        }
    }

    LaunchedEffect(step, granted) {
        if (granted && step == SetupStep.ACCESSIBILITY) viewModel.enableIsland()
    }
    BackHandler(enabled = step != SetupStep.WELCOME) { step = SetupStep.WELCOME }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        onPrimary()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            when {
                                step == SetupStep.WELCOME -> R.string.action_get_started
                                step == SetupStep.SHIZUKU -> if (shizukuDone) R.string.action_done else R.string.setup_continue
                                granted -> R.string.action_done
                                else -> R.string.island_provider_allow
                            },
                        ),
                    )
                }
                if (step != SetupStep.WELCOME && step != SetupStep.SHIZUKU && !granted) {
                    TextButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            next()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.mode_confirm_decline))
                    }
                }
            }
        },
    ) { padding ->
        AnimatedContent(targetState = step, modifier = Modifier.padding(padding), label = "onboarding") { shown ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                if (shown == SetupStep.WELCOME) {
                    Icon(
                        painter = painterResource(R.drawable.ic_island_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(180.dp)
                            .onGloballyPositioned { onLogoPlaced(it.boundsInWindow()) }
                            .graphicsLayer { alpha = logoAlpha() },
                    )
                } else {
                    Icon(
                        painter = painterResource(shown.permission?.icon ?: R.drawable.rounded_shield_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(72.dp),
                    )
                }
                Text(
                    text = stringResource(shown.title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(shown.text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = if (shown.permission == null) TextAlign.Center else TextAlign.Start,
                )
                if (shown == SetupStep.SHIZUKU) {
                    RoundedCardContainer {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!shizukuInstalled) {
                                Text(
                                    stringResource(R.string.shizuku_not_installed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    HapticUtil.performUIHaptic(view)
                                    if (shizukuReady()) {
                                        scope.launch {
                                            shizukuBusy = true
                                            val result = ShizukuGrants.autoGrantSetup(context)
                                            shizukuBusy = false
                                            if (result.isSuccess) shizukuDone = true
                                            Toast.makeText(
                                                context,
                                                if (result.isSuccess) R.string.shizuku_setup_done else R.string.shizuku_setup_failed,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                                enabled = !shizukuBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (shizukuDone) {
                                    Icon(painterResource(R.drawable.rounded_check_24), contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(stringResource(R.string.shizuku_grant_all))
                            }
                        }
                    }
                }
                if (shown == SetupStep.WELCOME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    RoundedCardContainer { LanguagePicker() }
                }
            }
        }
    }
}
