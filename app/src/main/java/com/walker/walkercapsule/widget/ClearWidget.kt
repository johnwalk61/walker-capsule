package com.walker.walkercapsule.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
 *  wipes the call log (needs the Call Log permission from Capsule
 *  Settings → Permissions).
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
                contentDescription = "Clear call log",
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

class ClearCallLogAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Grant Call Log in Capsule Settings → Permissions", Toast.LENGTH_LONG).show()
            }
            return
        }
        val prefs = context.getSharedPreferences("clear_widget", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("calllog_arm_ms", 0)
        if (now - last > 3000) {
            prefs.edit().putLong("calllog_arm_ms", now).apply()
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Tap again to clear the call log", Toast.LENGTH_SHORT).show()
            }
            return
        }
        prefs.edit().putLong("calllog_arm_ms", 0).apply()
        val count = runCatching {
            context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null)
        }.getOrDefault(0)
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Call log cleared ($count)", Toast.LENGTH_SHORT).show()
        }
    }
}
