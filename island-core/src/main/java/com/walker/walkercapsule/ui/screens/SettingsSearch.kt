package com.walker.walkercapsule.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.R
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.ui.navigation.LinkPlace

// One searchable setting: its title and the deep link that opens it
// (place slug plus the row key registered with Modifier.link).
private data class SettingsSearchEntry(val titleRes: Int, val place: LinkPlace, val key: String? = null, val keywords: String = "") {
    val path: List<String> get() = place.path + listOfNotNull(key)
}

private val SETTINGS_SEARCH_INDEX = listOf(
    SettingsSearchEntry(R.string.tab_plugins, LinkPlace.PLUGINS),
    SettingsSearchEntry(R.string.island_section_behavior, LinkPlace.PAGES),
    SettingsSearchEntry(R.string.island_brief_title, LinkPlace.BRIEF),
    SettingsSearchEntry(R.string.island_section_notifications, LinkPlace.NOTIFICATIONS),
    SettingsSearchEntry(R.string.duo_show_media_title, LinkPlace.MEDIA),
    SettingsSearchEntry(R.string.island_section_placement, LinkPlace.PLACEMENT),
    SettingsSearchEntry(R.string.island_secondary_bubble_title, LinkPlace.SECONDARY_BUBBLES),
    SettingsSearchEntry(R.string.island_section_notch, LinkPlace.NOTCH),
    SettingsSearchEntry(R.string.island_section_visuals, LinkPlace.VISUALS),
    SettingsSearchEntry(R.string.island_section_duration, LinkPlace.DURATION),
    SettingsSearchEntry(R.string.island_section_behavior, LinkPlace.BEHAVIOR),
    SettingsSearchEntry(R.string.island_section_interactions, LinkPlace.INTERACTIONS),
    SettingsSearchEntry(R.string.duo_title, LinkPlace.DUO),
    SettingsSearchEntry(R.string.label_settings, LinkPlace.SETTINGS),
    SettingsSearchEntry(R.string.settings_section_permissions, LinkPlace.PERMISSIONS, keywords = "grant access allow shizuku permission permissions"),
    SettingsSearchEntry(R.string.island_dynamic_hide_status_bar_title, LinkPlace.BEHAVIOR, "dynamic_hide_status_bar"),
    SettingsSearchEntry(R.string.island_hide_in_fullscreen_title, LinkPlace.BEHAVIOR, "hide_in_fullscreen"),
    SettingsSearchEntry(R.string.island_hide_in_owner_app_title, LinkPlace.BEHAVIOR, "hide_in_owner_app"),
    SettingsSearchEntry(R.string.island_hide_live_updates_title, LinkPlace.BEHAVIOR, "hide_live_updates"),
    SettingsSearchEntry(R.string.island_hide_media_in_owner_app_title, LinkPlace.BEHAVIOR, "hide_media_in_owner_app"),
    SettingsSearchEntry(R.string.island_hide_on_shade_title, LinkPlace.BEHAVIOR, "hide_on_shade", keywords = "shade hide pull down panel notification"),
    SettingsSearchEntry(R.string.island_hide_on_screensaver_title, LinkPlace.BEHAVIOR, "hide_on_screensaver", keywords = "screensaver dream idle dock clock"),
    SettingsSearchEntry(R.string.island_inline_peek_title, LinkPlace.BEHAVIOR, "inline_peek"),
    SettingsSearchEntry(R.string.island_suppress_system_heads_up_title, LinkPlace.BEHAVIOR, "suppress_system_heads_up"),
    SettingsSearchEntry(R.string.island_brief_app_search_title, LinkPlace.BRIEF, "brief_app_search"),
    SettingsSearchEntry(R.string.island_brief_carousel_prefers_title, LinkPlace.BRIEF, "brief_carousel_prefers"),
    SettingsSearchEntry(R.string.island_brief_event_count_title, LinkPlace.BRIEF, "brief_event_count"),
    SettingsSearchEntry(R.string.island_brief_show_alarm_title, LinkPlace.BRIEF, "brief_show_alarm"),
    SettingsSearchEntry(R.string.duo_action_horizontal_slide_title, LinkPlace.DUO, "action_horizontal_slide"),
    SettingsSearchEntry(R.string.duo_auto_detect_title, LinkPlace.DUO, "auto_detect"),
    SettingsSearchEntry(R.string.duo_enable_title, LinkPlace.DUO, "enable"),
    SettingsSearchEntry(R.string.foldable_hide_current_orientation_title, LinkPlace.DUO, "foldable_hide_current_orientation"),
    SettingsSearchEntry(R.string.island_expanded_timeout_title, LinkPlace.DURATION, "expanded_timeout"),
    SettingsSearchEntry(R.string.island_timeout_title, LinkPlace.DURATION, "timeout"),
    SettingsSearchEntry(R.string.island_timeout_after_marquee_title, LinkPlace.DURATION, "timeout_after_marquee"),
    SettingsSearchEntry(R.string.duo_action_horizontal_slide_title, LinkPlace.INTERACTIONS, "action_horizontal_slide"),
    SettingsSearchEntry(R.string.duo_action_horizontal_slide_track, LinkPlace.INTERACTIONS, "action_horizontal_slide_track"),
    SettingsSearchEntry(R.string.duo_action_long_press_title, LinkPlace.INTERACTIONS, "action_long_press"),
    SettingsSearchEntry(R.string.island_always_gestures_title, LinkPlace.INTERACTIONS, "always_gestures"),
    SettingsSearchEntry(R.string.island_always_gestures_portrait_only_title, LinkPlace.INTERACTIONS, "always_gestures_portrait_only"),
    SettingsSearchEntry(R.string.disable_interactions_in_full_screen_title, LinkPlace.INTERACTIONS, "disable_interactions_in_full_screen"),
    SettingsSearchEntry(R.string.island_dismiss_on_outside_title, LinkPlace.INTERACTIONS, "dismiss_on_outside"),
    SettingsSearchEntry(R.string.island_dismissible_title, LinkPlace.INTERACTIONS, "dismissible"),
    SettingsSearchEntry(R.string.island_gesture_hints_title, LinkPlace.INTERACTIONS, "gesture_hints"),
    SettingsSearchEntry(R.string.island_like_while_playing_title, LinkPlace.INTERACTIONS, "like_while_playing"),
    SettingsSearchEntry(R.string.duo_slide_mirror_direction_title, LinkPlace.INTERACTIONS, "slide_mirror_direction"),
    SettingsSearchEntry(R.string.island_swipe_switch_bubbles_title, LinkPlace.INTERACTIONS, "swipe_switch_bubbles"),
    SettingsSearchEntry(R.string.island_tap_to_open_expanded_title, LinkPlace.INTERACTIONS, "tap_to_open_expanded"),
    SettingsSearchEntry(R.string.island_media_bubble_title, LinkPlace.MEDIA, "media_bubble"),
    SettingsSearchEntry(R.string.island_media_bubble_fill_art_title, LinkPlace.MEDIA, "media_bubble_fill_art"),
    SettingsSearchEntry(R.string.island_media_keep_expanded_title, LinkPlace.MEDIA, "media_keep_expanded"),
    SettingsSearchEntry(R.string.island_media_keep_when_paused_title, LinkPlace.MEDIA, "media_keep_when_paused"),
    SettingsSearchEntry(R.string.island_media_peek_song_change_title, LinkPlace.MEDIA, "media_peek_song_change"),
    SettingsSearchEntry(R.string.island_media_peek_song_change_title, LinkPlace.MEDIA, "media_player_style"),
    SettingsSearchEntry(R.string.duo_media_skip_apps_title, LinkPlace.MEDIA, "media_skip_apps"),
    SettingsSearchEntry(R.string.island_media_use_art_color_title, LinkPlace.MEDIA, "media_use_art_color"),
    SettingsSearchEntry(R.string.island_always_bond_title, LinkPlace.NOTCH, "always_bond"),
    SettingsSearchEntry(R.string.island_bond_edge_title, LinkPlace.NOTCH, "bond_edge"),
    SettingsSearchEntry(R.string.island_bond_keep_gap_title, LinkPlace.NOTCH, "bond_keep_gap"),
    SettingsSearchEntry(R.string.island_bond_scale_title, LinkPlace.NOTCH, "bond_scale"),
    SettingsSearchEntry(R.string.action_select_apps, LinkPlace.NOTIFICATIONS, "action_select_apps"),
    SettingsSearchEntry(R.string.island_catch_up_title, LinkPlace.NOTIFICATIONS, "catch_up"),
    SettingsSearchEntry(R.string.island_catch_up_timeout_title, LinkPlace.NOTIFICATIONS, "catch_up_timeout"),
    SettingsSearchEntry(R.string.island_notif_expand_apps_title, LinkPlace.NOTIFICATIONS, "notif_expand_apps"),
    SettingsSearchEntry(R.string.island_notif_filter_apps_title, LinkPlace.NOTIFICATIONS, "notif_filter_apps"),
    SettingsSearchEntry(R.string.island_notif_follow_dnd_title, LinkPlace.NOTIFICATIONS, "notif_follow_dnd", keywords = "do not disturb dnd focus mode"),
    SettingsSearchEntry(R.string.island_notif_hold_now_playing_title, LinkPlace.NOTIFICATIONS, "notif_hold_now_playing", keywords = "hold pin persistent sticky stay keep screen song music"),
    SettingsSearchEntry(R.string.island_notif_hub_title, LinkPlace.NOTIFICATIONS, "notif_hub"),
    SettingsSearchEntry(R.string.island_notif_hub_double_click_clear, LinkPlace.NOTIFICATIONS, "notif_hub_double_click_clear", keywords = "double click tap clear all hub dismiss"),
    SettingsSearchEntry(R.string.island_notif_now_playing_title, LinkPlace.NOTIFICATIONS, "notif_now_playing", keywords = "song songs music recognised recognized recognition np ambient google"),
    SettingsSearchEntry(R.string.island_notif_queue_title, LinkPlace.NOTIFICATIONS, "notif_queue"),
    SettingsSearchEntry(R.string.island_notif_show_title, LinkPlace.NOTIFICATIONS, "notif_show"),
    SettingsSearchEntry(R.string.island_notif_show_time_title, LinkPlace.NOTIFICATIONS, "notif_show_time", keywords = "clock timestamp ago time"),
    SettingsSearchEntry(R.string.island_notif_skip_chat_pictures_title, LinkPlace.NOTIFICATIONS, "notif_skip_chat_pictures"),
    SettingsSearchEntry(R.string.island_notif_skip_silent_title, LinkPlace.NOTIFICATIONS, "notif_skip_silent", keywords = "silent mute quiet sound"),
    SettingsSearchEntry(R.string.island_otp_enabled_title, LinkPlace.NOTIFICATIONS, "otp_enabled"),
    SettingsSearchEntry(R.string.island_otp_timeout_title, LinkPlace.NOTIFICATIONS, "otp_timeout"),
    SettingsSearchEntry(R.string.island_attachments_title, LinkPlace.PLACEMENT, "attachments"),
    SettingsSearchEntry(R.string.island_camera_gap_toggle_title, LinkPlace.PLACEMENT, "camera_gap_toggle"),
    SettingsSearchEntry(R.string.island_camera_offset_x_title, LinkPlace.PLACEMENT, "camera_offset_x"),
    SettingsSearchEntry(R.string.island_camera_offset_y_title, LinkPlace.PLACEMENT, "camera_offset_y"),
    SettingsSearchEntry(R.string.island_camera_size_title, LinkPlace.PLACEMENT, "camera_size"),
    SettingsSearchEntry(R.string.island_carousel_scale_title, LinkPlace.PLACEMENT, "carousel_scale"),
    SettingsSearchEntry(R.string.island_cutout_gap_title, LinkPlace.PLACEMENT, "cutout_gap"),
    SettingsSearchEntry(R.string.island_expanded_bottom_padding_title, LinkPlace.PLACEMENT, "expanded_bottom_padding"),
    SettingsSearchEntry(R.string.island_expanded_offset_y_title, LinkPlace.PLACEMENT, "expanded_offset_y"),
    SettingsSearchEntry(R.string.island_expanded_padding_title, LinkPlace.PLACEMENT, "expanded_padding"),
    SettingsSearchEntry(R.string.island_expanded_roundness_title, LinkPlace.PLACEMENT, "expanded_roundness"),
    SettingsSearchEntry(R.string.island_expanded_scale_title, LinkPlace.PLACEMENT, "expanded_scale"),
    SettingsSearchEntry(R.string.island_expanded_top_padding_title, LinkPlace.PLACEMENT, "expanded_top_padding"),
    SettingsSearchEntry(R.string.island_expanded_width_title, LinkPlace.PLACEMENT, "expanded_width"),
    SettingsSearchEntry(R.string.foldable_hide_current_orientation_title, LinkPlace.PLACEMENT, "foldable_hide_current_orientation"),
    SettingsSearchEntry(R.string.foldable_orientation_profiles_title, LinkPlace.PLACEMENT, "foldable_orientation_profiles"),
    SettingsSearchEntry(R.string.island_keep_on_landscape_title, LinkPlace.PLACEMENT, "keep_on_landscape"),
    SettingsSearchEntry(R.string.island_landscape_top_spacing_title, LinkPlace.PLACEMENT, "landscape_top_spacing"),
    SettingsSearchEntry(R.string.island_max_width_title, LinkPlace.PLACEMENT, "max_width"),
    SettingsSearchEntry(R.string.island_padding_around_title, LinkPlace.PLACEMENT, "padding_around"),
    SettingsSearchEntry(R.string.island_peek_width_title, LinkPlace.PLACEMENT, "peek_width"),
    SettingsSearchEntry(R.string.island_statusbar_aware_width_title, LinkPlace.PLACEMENT, "statusbar_aware_width"),
    SettingsSearchEntry(R.string.island_statusbar_ignore_notifications_title, LinkPlace.PLACEMENT, "statusbar_ignore_notifications"),
    SettingsSearchEntry(R.string.island_brief_title, LinkPlace.PLUGINS, "brief"),
    SettingsSearchEntry(R.string.island_title, LinkPlace.PLUGINS, "enable", keywords = "enable disable on off capsule walker start stop"),
    SettingsSearchEntry(R.string.island_secondary_bubble_title, LinkPlace.SECONDARY_BUBBLES, "secondary_bubble"),
    SettingsSearchEntry(R.string.island_secondary_bubbles_count_title, LinkPlace.SECONDARY_BUBBLES, "secondary_bubbles_count"),
    SettingsSearchEntry(R.string.label_ui_design, LinkPlace.SETTINGS, "app_color"),
    SettingsSearchEntry(R.string.btn_clear_search_history, LinkPlace.SETTINGS, "clear_search_history"),
    SettingsSearchEntry(R.string.btn_export_config, LinkPlace.SETTINGS, "export_config"),
    SettingsSearchEntry(R.string.btn_import_config, LinkPlace.SETTINGS, "import_config"),
    SettingsSearchEntry(R.string.duo_title, LinkPlace.SETTINGS, "language"),
    SettingsSearchEntry(R.string.label_marquee_speed, LinkPlace.SETTINGS, "marquee_speed"),
    SettingsSearchEntry(R.string.label_motion_blur_amount, LinkPlace.SETTINGS, "motion_blur_amount"),
    SettingsSearchEntry(R.string.settings_section_permissions, LinkPlace.SETTINGS, "permissions", keywords = "grant access allow shizuku permission"),
    SettingsSearchEntry(R.string.btn_reset_onboarding, LinkPlace.SETTINGS, "reset_onboarding"),
    SettingsSearchEntry(R.string.label_ui_design, LinkPlace.SETTINGS, "ui_design"),
    SettingsSearchEntry(R.string.island_animation_speed_title, LinkPlace.VISUALS, "animation_speed"),
    SettingsSearchEntry(R.string.island_backdrop_blur_title, LinkPlace.VISUALS, "backdrop_blur"),
    SettingsSearchEntry(R.string.island_backdrop_blur_radius_title, LinkPlace.VISUALS, "backdrop_blur_radius"),
    SettingsSearchEntry(R.string.island_balance_compact_title, LinkPlace.VISUALS, "balance_compact"),
    SettingsSearchEntry(R.string.island_border_outline_title, LinkPlace.VISUALS, "border_outline"),
    SettingsSearchEntry(R.string.island_themed_text_title, LinkPlace.VISUALS, "custom_color"),
    SettingsSearchEntry(R.string.island_font_scale_title, LinkPlace.VISUALS, "font_scale"),
    SettingsSearchEntry(R.string.island_icon_material_you_title, LinkPlace.VISUALS, "icon_material_you"),
    SettingsSearchEntry(R.string.label_motion_blur, LinkPlace.VISUALS, "motion_blur"),
    SettingsSearchEntry(R.string.island_neural_expressive_title, LinkPlace.VISUALS, "neural_expressive"),
    SettingsSearchEntry(R.string.island_neural_expressive_always_title, LinkPlace.VISUALS, "neural_expressive_always"),
    SettingsSearchEntry(R.string.island_persistent_order_title, LinkPlace.VISUALS, "persistent_order"),
    SettingsSearchEntry(R.string.island_prefer_still_title, LinkPlace.VISUALS, "prefer_still"),
    SettingsSearchEntry(R.string.island_progressive_blur_title, LinkPlace.VISUALS, "progressive_blur"),
    SettingsSearchEntry(R.string.island_pulse_shadow_title, LinkPlace.VISUALS, "pulse_shadow"),
    SettingsSearchEntry(R.string.island_shadow_title, LinkPlace.VISUALS, "shadow"),
    SettingsSearchEntry(R.string.island_show_glow_title, LinkPlace.VISUALS, "show_glow"),
    SettingsSearchEntry(R.string.island_still_hide_media_icon_title, LinkPlace.VISUALS, "still_hide_media_icon"),
    SettingsSearchEntry(R.string.island_themed_app_icons_title, LinkPlace.VISUALS, "themed_app_icons"),
    SettingsSearchEntry(R.string.island_themed_text_title, LinkPlace.VISUALS, "themed_text"),
    SettingsSearchEntry(R.string.island_transparency_title, LinkPlace.VISUALS, "transparency"),
    SettingsSearchEntry(R.string.island_transparency_intensity_title, LinkPlace.VISUALS, "transparency_intensity"),
)

@Composable
fun SettingsSearchField(onOpenLink: (List<String>) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
            leadingIcon = { Icon(painterResource(R.drawable.rounded_search_24), contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (query.isNotBlank()) {
            val matches = SETTINGS_SEARCH_INDEX.filter { entry ->
                stringResource(entry.titleRes).contains(query, ignoreCase = true) || entry.keywords.contains(query, ignoreCase = true)
            }.take(15)
            RoundedCardContainer {
                if (matches.isEmpty()) {
                    Text(
                        stringResource(R.string.settings_search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    matches.forEach { entry ->
                        Text(
                            stringResource(entry.titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    query = ""
                                    onOpenLink(entry.path)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}
