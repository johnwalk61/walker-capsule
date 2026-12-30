package com.walker.walkercapsule.widget

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.walker.walkercapsule.R
import com.walker.walkercapsule.service.IslandNotificationListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 2×2 utility widget (Capsule is a notification app, so the permissions
 *  fit): top tap arms, second tap within 3 s clears all notifications
 *  via the island listener; bottom tap arms, second tap within 3 s
 *  executes the choice saved in the Clear-call-log chooser (all
 *  entries / unnamed / one contact group). With no choice saved yet,
 *  a tap opens that chooser instead.
 * Long-press isn't delivered to widgets by Android, hence split targets.
 */
class ClearWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            ClearWidgetRoot()
        }
    }
}

class ClearWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClearWidget()
}

@Composable
private fun ClearWidgetRoot() {
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF1B1F27)))
            .cornerRadius(24.dp)
            .padding(10.dp),
    ) {
        Box(
            GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(ColorProvider(Color(0xFF2A3040)))
                .cornerRadius(16.dp)
                .clickable(actionRunCallback<ClearNotificationsAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.rounded_notifications_off_24),
                contentDescription = "Clear notifications",
                colorFilter = ColorFilter.tint(ColorProvider(Color.White)),
                modifier = GlanceModifier.size(36.dp),
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Box(
            GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(ColorProvider(Color(0xFF2A3040)))
                .cornerRadius(16.dp)
                .clickable(actionRunCallback<ClearCallLogAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.rounded_call_end_24),
                contentDescription = "Clear call log options",
                colorFilter = ColorFilter.tint(ColorProvider(Color.White)),
                modifier = GlanceModifier.size(36.dp),
            )
        }
    }
}

class ClearNotificationsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prefs = context.getSharedPreferences("clear_widget", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("notif_arm_ms", 0)
        if (now - last > 3000) {
            prefs.edit().putLong("notif_arm_ms", now).apply()
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Tap again to clear notifications", Toast.LENGTH_SHORT).show()
            }
            return
        }
        prefs.edit().putLong("notif_arm_ms", 0).apply()
        val count = IslandNotificationListener.cancelAllActiveNotifications()
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                if (count > 0) "Cleared $count notification(s)" else "No notifications to clear",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}

/**
 * Bottom half: executes the choice saved in ClearCallLogActivity
 * (all / unnamed / one contact group). First tap arms with a
 * describing toast; second tap within 3 s deletes. No choice saved
 * yet → opens the chooser. The chooser itself never deletes.
 */
class ClearCallLogAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prefs = context.getSharedPreferences("clear_widget", Context.MODE_PRIVATE)
        val choices = prefs.getStringSet("calllog_choices", null)?.toSet()
            ?: prefs.getString("calllog_choice", null)?.let { setOf(it) }
            ?: emptySet()
        if (choices.isEmpty()) {
            val intent = Intent(context, com.walker.walkercapsule.ClearCallLogActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                PendingIntent.getActivity(
                    context, 7102, intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ).send()
            }.onFailure {
                runCatching { context.startActivity(intent) }
            }
            return
        }
        if (!com.walker.walkercapsule.hasPerm(context, Manifest.permission.WRITE_CALL_LOG)) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Grant Call Log in Capsule Settings → Permissions", Toast.LENGTH_LONG).show()
            }
            return
        }
        val labels = withContext(Dispatchers.IO) {
            choices.mapNotNull { choice ->
                runCatching { com.walker.walkercapsule.labelForChoice(context, choice) }.getOrNull()
                    ?.let { choice to it }
            }
        }
        if (labels.isEmpty()) {
            prefs.edit().remove("calllog_choices").remove("calllog_choice").apply()
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.widget_choice_missing, Toast.LENGTH_SHORT).show()
            }
            return
        }
        val validChoices = labels.map { it.first }.toSet()
        if (validChoices != choices) {
            prefs.edit().putStringSet("calllog_choices", validChoices).remove("calllog_choice").apply()
        }
        val label = labels.joinToString(", ") { it.second }
        val now = System.currentTimeMillis()
        val last = prefs.getLong("calllog_arm_ms", 0)
        if (now - last > 3000) {
            prefs.edit().putLong("calllog_arm_ms", now).apply()
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    context.getString(R.string.widget_arm_format, label),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return
        }
        prefs.edit().putLong("calllog_arm_ms", 0).apply()
        val result = withContext(Dispatchers.IO) {
            val ids = validChoices.flatMap { choice ->
                runCatching { com.walker.walkercapsule.idsForChoice(context, choice) }.getOrNull().orEmpty()
            }.distinct()
            if (ids.isEmpty()) {
                0 to ids
            } else {
                runCatching { com.walker.walkercapsule.deleteCallIds(context, ids) }.getOrDefault(-1) to ids
            }
        }
        withContext(Dispatchers.Main) {
            val (deleted, ids) = result
            val msg = when {
                ids.isNullOrEmpty() -> context.getString(R.string.widget_no_entries)
                deleted < 0 -> context.getString(R.string.widget_choice_missing)
                else -> context.getString(R.string.clear_call_log_deleted, deleted)
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}
