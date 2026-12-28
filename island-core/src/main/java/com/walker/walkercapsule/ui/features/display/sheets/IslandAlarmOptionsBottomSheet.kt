package com.walker.walkercapsule.ui.features.display.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.R
import com.walker.walkercapsule.data.IslandSettings
import com.walker.walkercapsule.ui.components.TranslatableText
import com.walker.walkercapsule.ui.components.menus.SegmentedDropdownMenuItem
import com.walker.walkercapsule.ui.core.cards.ConfigPickerItem
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.ui.core.sheets.IslandBottomSheet
import com.walker.walkercapsule.ui.links.link
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.viewmodels.IslandViewModel

private val ALARM_WINDOW_OPTIONS = listOf(4, 8, 12, 24)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandAlarmOptionsBottomSheet(
    viewModel: IslandViewModel,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current

    IslandBottomSheet(
        onDismissRequest = onDismissRequest,
        scrollState = rememberScrollState(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TranslatableText(
                stringResId = R.string.island_alarm_options_title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )

            RoundedCardContainer(
                spacing = 2.dp,
                cornerRadius = 24.dp,
            ) {
                ConfigPickerItem(
                    title = stringResource(R.string.island_alarm_window_title),
                    selectedValue = stringResource(R.string.island_alarm_window_hours, viewModel.islandAlarmWindowHours.intValue),
                    iconRes = R.drawable.rounded_schedule_24,
                    modifier = Modifier.fillMaxWidth().link("alarm_window"),
                ) {
                    ALARM_WINDOW_OPTIONS.forEach { hours ->
                        SegmentedDropdownMenuItem(
                            text = { TranslatableText(R.string.island_alarm_window_hours, formatArgs = listOf(hours)) },
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                viewModel.setIslandAlarmWindowHours(hours)
                            },
                        )
                    }
                }
                IslandPrefToggle(
                    settingKey = IslandSettings.KEY_ISLAND_ALARM_HIDE_TIME,
                    iconRes = R.drawable.rounded_schedule_24,
                    title = stringResource(R.string.island_alarm_hide_time_title),
                )
                IslandPrefToggle(
                    settingKey = IslandSettings.KEY_ISLAND_ALARM_SHOW_REMAINING,
                    iconRes = R.drawable.rounded_timer_24,
                    title = stringResource(R.string.island_alarm_show_remaining_title),
                )
            }

            IslandVisibilityOptions("alarm")
        }
    }
}
