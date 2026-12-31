package com.walker.walkercapsule.utils

import android.content.ComponentName
import android.os.Looper
import android.os.Handler
import android.content.Intent
import android.app.PendingIntent
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import java.util.concurrent.CompletableFuture

/**
 * Shizuku permission flow: ask for Shizuku access, then grant everything the island needs in one tap
 * (accessibility + notification listener + appops + battery whitelist) through a Shizuku shell.
 * Adapted from Walker Island's ShizukuGrants to Walker Capsule's component names.
 */
object ShizukuGrants {
    private const val TAG = "WalkerCapsule"
    private const val REQUEST_CODE = 1001
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var listenerRegistered = false

    @Volatile private var appContextRef: Context? = null


    private val newProcessMethod by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    fun isInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess || isRunning()

    fun isRunning(): Boolean {
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) return true
        // The UI runs in a non-provider process that never receives the binder
        // push; fetch it from the provider process (no-op in the provider process).
        val ctx = appContextRef ?: return false
        runCatching { ShizukuProvider.requestBinderForNonProviderProcess(ctx) }
        return runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    }

    /**
     * Recovers a stale binder after the Shizuku server restarted while this
     * process was already running (the server only pushes fresh binders to
     * newly started client processes, so pingBinder stays false until then).
     * Restarts the process once (rate-limited) so it re-receives the binder.
     * Returns true when a restart was scheduled.
     */
    fun recoverBinderByRestart(context: Context): Boolean {
        val prefs = context.getSharedPreferences("shizuku_recovery", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("last_restart_at", 0L) < 10 * 60 * 1000L) return false
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return false
        prefs.edit().putLong("last_restart_at", now).apply()
        val pi = PendingIntent.getActivity(
            context, 7101,
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        alarms.set(AlarmManager.RTC_WAKEUP, now + 800, pi)
        Handler(Looper.getMainLooper()).postDelayed({ kotlin.system.exitProcess(0) }, 700)
        return true
    }


    fun hasPermission(): Boolean =
        isRunning() && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    /** Registers the grant-result listener once; on grant it runs the full setup and the secure-settings grant. */
    fun ensureListener(context: Context) {
        if (listenerRegistered) return
        synchronized(this) {
            if (listenerRegistered) return
            listenerRegistered = true
        }
        val app = context.applicationContext
        appContextRef = app
        runCatching {
            Shizuku.addRequestPermissionResultListener { _, grantResult ->
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    scope.launch {
                        runCatching { autoGrantSetup(app) }
                        runCatching { grantWriteSecureSettings(app) }
                    }
                }
            }
        }.onFailure { Log.w(TAG, "could not register Shizuku permission listener: ${it.message}") }
    }

    fun requestPermission(context: Context) {
        ensureListener(context)
        if (!isRunning()) return
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            .onFailure { Log.w(TAG, "Shizuku permission request failed: ${it.message}") }
    }

    suspend fun runShell(command: String): Result<String> = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            return@withContext Result.failure(IllegalStateException("Shizuku permission not granted"))
        }
        runCatching {
            val process = newProcessMethod.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val stdout = CompletableFuture.supplyAsync { process.inputStream.bufferedReader().use { it.readText() } }
            val stderr = CompletableFuture.supplyAsync { process.errorStream.bufferedReader().use { it.readText() } }
            val exit = process.waitFor()
            val out = stdout.get().trim()
            val err = stderr.get().trim()
            if (exit != 0) throw RuntimeException("shell exit $exit: $err $out".trim())
            out
        }
    }

    /** Grants WRITE_SECURE_SETTINGS through Shizuku when possible, so secure-setting writes need no manual adb step. */
    suspend fun grantWriteSecureSettings(context: Context): Boolean {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
        ) return true
        if (!hasPermission()) return false
        val granted = runShell("pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS").isSuccess &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) Log.d(TAG, "WRITE_SECURE_SETTINGS granted via Shizuku")
        return granted
    }

    /** Grants sensitive-notification access (permission + appop) so marked notifications are not redacted. */
    suspend fun grantSensitiveNotifications(context: Context): Boolean {
        if (!hasPermission()) return false
        val pkg = context.packageName
        return runShell(
            "pm grant $pkg android.permission.RECEIVE_SENSITIVE_NOTIFICATIONS; " +
                "appops set $pkg RECEIVE_SENSITIVE_NOTIFICATIONS allow"
        ).isSuccess
    }

    fun grantSensitiveNotificationsAsync(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { grantSensitiveNotifications(app) } }
    }

    /**
     * Repairs a stale accessibility binding by switching the service off and back on through secure settings,
     * keeping every other enabled service. Useful after updates that revoke or wedge the binding.
     */
    suspend fun repairAccessibility(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            return@withContext Result.failure(IllegalStateException("Shizuku permission not granted"))
        }
        val pkg = context.packageName
        val full = "$pkg/com.walker.walkercapsule.service.IslandAccessibilityService"
        val short = ComponentName(pkg, "com.walker.walkercapsule.service.IslandAccessibilityService").flattenToShortString()
        val current = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull().orEmpty()
        val without = current.split(':')
            .filter { it.isNotBlank() && it != "null" && it != full && it != short }
            .joinToString(":")
        val withOurs = mergeColonSeparated(without, full)
        val commands = listOf(
            "settings put secure accessibility_enabled 0",
            "sleep 2",
            if (without.isEmpty()) {
                "settings delete secure enabled_accessibility_services"
            } else {
                "settings put secure enabled_accessibility_services $without"
            },
            "settings put secure enabled_accessibility_services $withOurs",
            "settings put secure accessibility_enabled 1"
        )
        runShell(commands.joinToString("; "))
    }

    fun grantWriteSecureSettingsAsync(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { grantWriteSecureSettings(app) } }
    }

    internal fun mergeColonSeparated(current: String?, entry: String): String {
        val parts = current.orEmpty().split(':').filter { it.isNotBlank() && it != "null" }.toMutableList()
        if (entry !in parts) parts += entry
        return parts.joinToString(":")
    }

    /**
     * Force-stops and relaunches the island through the Shizuku shell, restoring its accessibility and
     * notification-listener enables first so the relaunch rebinds cleanly.
     */
    suspend fun restartIsland(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            return@withContext Result.failure(IllegalStateException("Shizuku permission not granted"))
        }
        val pkg = context.packageName
        val accessibility = "$pkg/com.walker.walkercapsule.service.IslandAccessibilityService"
        val listener = "$pkg/com.walker.walkercapsule.service.IslandNotificationListener"
        val a11yEnabled = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull().orEmpty().split(':').contains(accessibility)
        val listenerEnabled = runCatching {
            androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(pkg)
        }.getOrDefault(false)
        val mergedA11y = mergeColonSeparated(
            runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull(),
            accessibility
        )
        val commands = buildList {
            add("am force-stop $pkg")
            if (a11yEnabled) {
                add("settings put secure enabled_accessibility_services $mergedA11y")
                add("settings put secure accessibility_enabled 1")
            }
            if (listenerEnabled) add("cmd notification allow_listener $listener")
            add("sleep 1")
            add("am start -n $pkg/com.walker.walkercapsule.MainActivity")
        }
        runShell(commands.joinToString("; "))
    }

    /** The one-tap setup: appops, accessibility + notification listener switches, standby/battery, runtime grants. */
    suspend fun autoGrantSetup(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            return@withContext Result.failure(IllegalStateException("Shizuku permission not granted"))
        }
        val pkg = context.packageName
        val accessibility = "$pkg/com.walker.walkercapsule.service.IslandAccessibilityService"
        val listener = "$pkg/com.walker.walkercapsule.service.IslandNotificationListener"
        val mergedAccessibility = mergeColonSeparated(
            runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull(),
            accessibility
        )
        val mergedListeners = mergeColonSeparated(
            runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull(),
            listener
        )
        // Grant-all covers every runtime permission declared by all Walker
        // apps (Capsule, Climate com.walker.walkerclimate, FrigDroid
        // com.walker.walkerfrigdroid, Walker Call Answer com.walker.callanswer)
        // — keep in sync with all the manifests.
        // Cross-app grants run mid-chain (`;`-joined): failures for a
        // not-installed app don't abort, and our own grants end the list.
        val commands = listOf(
            "appops set $pkg ACCESS_RESTRICTED_SETTINGS allow",
            "appops set $pkg SYSTEM_ALERT_WINDOW allow",
            "appops set $pkg WRITE_SETTINGS allow",
            "appops set $pkg BIND_ACCESSIBILITY_SERVICE allow",
            "appops set $pkg POST_NOTIFICATION allow",
            "appops set $pkg AUTO_START allow",
            "appops set $pkg RUN_IN_BACKGROUND allow",
            "appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "settings put secure enabled_accessibility_services $mergedAccessibility",
            "settings put secure accessibility_enabled 1",
            "cmd notification allow_listener $listener",
            "cmd notification allow_dnd $pkg",
            "settings put secure enabled_notification_listeners $mergedListeners",
            "am set-standby-bucket $pkg active",
            "dumpsys deviceidle whitelist +$pkg",
            "pm grant $pkg android.permission.POST_NOTIFICATIONS",
            "pm grant $pkg android.permission.READ_CALENDAR",
            "pm grant $pkg android.permission.READ_CONTACTS",
            "pm grant $pkg android.permission.READ_CALL_LOG",
            "pm grant $pkg android.permission.READ_PHONE_STATE",
            "pm grant $pkg android.permission.WRITE_CALL_LOG",
            "pm grant $pkg android.permission.BLUETOOTH_CONNECT",
            "pm grant $pkg android.permission.ACCESS_LOCAL_NETWORK",
            "pm grant $pkg com.walker.walkerclimate.permission.READ_WEATHER",
            "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS",
            "pm grant $pkg android.permission.RECEIVE_SENSITIVE_NOTIFICATIONS",
            // Climate (declared runtime perms in its manifest)
            "pm grant com.walker.walkerclimate android.permission.POST_NOTIFICATIONS",
            "pm grant com.walker.walkerclimate android.permission.ACCESS_COARSE_LOCATION",
            "pm grant com.walker.walkerclimate android.permission.ACCESS_FINE_LOCATION",
            "pm grant com.walker.walkerclimate android.permission.ACCESS_BACKGROUND_LOCATION",
            "pm grant com.walker.walkerclimate android.permission.CAMERA",
            "appops set com.walker.walkerclimate POST_NOTIFICATION allow",
            "appops set com.walker.walkerclimate SCHEDULE_EXACT_ALARM allow",
            "appops set com.walker.walkerclimate REQUEST_INSTALL_PACKAGES allow",
            // FrigDroid (declared runtime perms in its manifest)
            "pm grant com.walker.walkerfrigdroid android.permission.ACCESS_LOCAL_NETWORK",
            "pm grant com.walker.walkerfrigdroid android.permission.RECORD_AUDIO",
            "appops set com.walker.walkerfrigdroid REQUEST_INSTALL_PACKAGES allow",
            // Walker Call Answer (declared runtime perms in its manifest)
            "pm grant com.walker.callanswer android.permission.POST_NOTIFICATIONS",
            "pm grant com.walker.callanswer android.permission.READ_PHONE_STATE",
            "pm grant com.walker.callanswer android.permission.READ_CALL_LOG",
            "pm grant com.walker.callanswer android.permission.READ_CONTACTS",
            "pm grant com.walker.callanswer android.permission.READ_MEDIA_AUDIO",
            "pm grant com.walker.callanswer android.permission.READ_EXTERNAL_STORAGE",
            "pm grant com.walker.callanswer android.permission.WRITE_EXTERNAL_STORAGE",
            "pm grant com.walker.callanswer android.permission.WRITE_SECURE_SETTINGS",
            "appops set com.walker.callanswer POST_NOTIFICATION allow",
            "appops set com.walker.callanswer REQUEST_INSTALL_PACKAGES allow",
            // Call Valet (declared runtime perms in its manifest)
            "pm grant com.walker.callvalet android.permission.ANSWER_PHONE_CALLS",
            "pm grant com.walker.callvalet android.permission.POST_NOTIFICATIONS",
            "pm grant com.walker.callvalet android.permission.READ_CALENDAR",
            "pm grant com.walker.callvalet android.permission.READ_CALL_LOG",
            "pm grant com.walker.callvalet android.permission.READ_CONTACTS",
            "pm grant com.walker.callvalet android.permission.READ_PHONE_NUMBERS",
            "pm grant com.walker.callvalet android.permission.READ_PHONE_STATE",
            "pm grant com.walker.callvalet android.permission.READ_SMS",
            "pm grant com.walker.callvalet android.permission.RECEIVE_MMS",
            "pm grant com.walker.callvalet android.permission.RECEIVE_SMS",
            "pm grant com.walker.callvalet android.permission.SEND_SMS",
            "appops set com.walker.callvalet REQUEST_INSTALL_PACKAGES allow",
            "appops set com.walker.callvalet SCHEDULE_EXACT_ALARM allow",
            // Walker Info (declared runtime perms in its manifest)
            "pm grant com.walker.walkerinfo android.permission.POST_NOTIFICATIONS",
            "pm grant com.walker.walkerinfo android.permission.READ_CONTACTS",
            "pm grant com.walker.walkerinfo com.walker.walkerclimate.permission.READ_WEATHER",
            "appops set com.walker.walkerinfo REQUEST_INSTALL_PACKAGES allow",
            // Walker PKM (declared runtime perms in its manifest)
            "pm grant com.walker.walkerpkm android.permission.RECORD_AUDIO",
            "appops set com.walker.walkerpkm REQUEST_INSTALL_PACKAGES allow",
            "appops set $pkg RECEIVE_SENSITIVE_NOTIFICATIONS allow"
        )
        runShell(commands.joinToString("; "))
    }
}
