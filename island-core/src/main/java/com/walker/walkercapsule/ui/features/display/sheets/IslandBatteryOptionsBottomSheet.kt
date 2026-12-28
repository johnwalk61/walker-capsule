package com.walker.walkercapsule.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.R
import com.walker.walkercapsule.data.IslandSettings
import com.walker.walkercapsule.ui.core.cards.IconToggleItem
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.ui.core.sheets.IslandBottomSheet
import com.walker.walkercapsule.ui.links.link
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.viewmodels.IslandViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandBatteryOptionsBottomSheet(
    viewModel: IslandViewModel,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current

    IslandBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_battery_alert_24,
                    title = stringResource(R.string.island_battery_peek_alerts_title),
                    modifier = Modifier.link("battery_peek_alerts"),
                    isChecked = viewModel.isIslandBatteryPeekAlerts.value,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        viewModel.setIslandBatteryPeekAlerts(checked)
                    },
                )
                IslandPrefToggle(
                    settingKey = IslandSettings.KEY_ISLAND_BATTERY_CHARGING_ANIM,
                    iconRes = R.drawable.rounded_battery_charging_60_24,
                    title = stringResource(R.string.island_battery_charging_anim_title),
                    defaultValue = false,
                )
                IslandPrefToggle(
                    settingKey = IslandSettings.KEY_ISLAND_BATTERY_CRITICAL_ANIM,
                    iconRes = R.drawable.rounded_battery_alert_24,
                    title = stringResource(R.string.island_battery_critical_anim_title),
                    defaultValue = false,
                )
            }

            IslandBatteryOptions(
                viewModel = viewModel,
                onlyLow = viewModel.isIslandBatteryOnlyLow.value,
                onOnlyLowChange = viewModel::setIslandBatteryOnlyLow,
                showIconConditional = true,
            )
            IslandVisibilityOptions("battery")
        }
    }
}
