package com.walker.walkercapsule.utils

import android.content.Context
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * Tracks per-requester status-bar icon hide flags and applies their union
 * through Shizuku (hidden IStatusBarService disable masks), like Walker
 * Island. The binder path is primary; it no-ops gracefully when Shizuku
 * isn't running or permission is missing (previously this delegated to
 * the Essentials bridge, which Walker Capsule doesn't use).
 */
object StatusBarManager {
    const val FLAG_SYSTEM_ICONS = "system-icons"
    const val FLAG_CLOCK = "clock"
    const val FLAG_NOTIFICATION_ICONS = "notification-icons"

    private const val TAG = "WalkerCapsule"

    // IStatusBarService disable() primary flags (StatusBarManager constants).
    private const val DISABLE_NOTIFICATION_ICONS = 0x00020000
    private const val DISABLE_SYSTEM_INFO = 0x00100000
    private const val DISABLE_CLOCK = 0x00800000
    private const val ALL_KNOWN_MASK = DISABLE_NOTIFICATION_ICONS or DISABLE_SYSTEM_INFO or DISABLE_CLOCK

    private val requests = HashMap<String, Set<String>>()
    private var appliedFlags = emptySet<String>()
    private var appliedMask = 0
    private val token = Binder()
    private val lock = Any()
    private var listenersRegistered = false

    fun requestDisable(context: Context, requesterId: String, flags: Set<String>) {
        synchronized(lock) {
            requests[requesterId] = flags
            applyLocked()
        }
    }

    fun requestRestore(context: Context, requesterId: String) {
        synchronized(lock) {
            requests.remove(requesterId)
            applyLocked()
        }
    }

    /** Re-applies the current mask when Shizuku (re)connects, and forgets
     *  applied masks when it dies (its server takes them with it). */
    fun registerShizukuListeners() {
        synchronized(lock) {
            if (listenersRegistered) return
            listenersRegistered = true
        }
        runCatching {
            Shizuku.addBinderReceivedListenerSticky {
                synchronized(lock) {
                    appliedMask = 0
                    applyLocked()
                }
            }
            Shizuku.addBinderDeadListener {
                synchronized(lock) { appliedMask = 0 }
            }
        }.onFailure { Log.w(TAG, "could not register Shizuku listeners: ${it.message}") }
    }

    /** Clears any masks a previous process instance may have left applied
     *  (our in-memory state resets on process death but SystemUI state can
     *  lag). Called at app start. */
    fun forceClear() {
        synchronized(lock) {
            // Clearing with our own token removes only our masks, leaving
            // any other app's untouched.
            appliedMask = ALL_KNOWN_MASK
            requests.clear()
            appliedFlags = emptySet()
            if (applyMask(0)) appliedMask = 0
        }
    }

    private fun applyLocked() {
        val flags = requests.values.flatten().toSet()
        if (flags == appliedFlags) return
        appliedFlags = flags
        val mask = flags.mask()
        if (mask == appliedMask) return
        if (applyMask(mask)) {
            appliedMask = mask
        }
    }

    private fun Set<String>.mask(): Int {
        var mask = 0
        if (FLAG_SYSTEM_ICONS in this) mask = mask or DISABLE_SYSTEM_INFO
        if (FLAG_NOTIFICATION_ICONS in this) mask = mask or DISABLE_NOTIFICATION_ICONS
        if (FLAG_CLOCK in this) mask = mask or DISABLE_CLOCK
        return mask
    }

    private fun applyMask(mask: Int): Boolean {
        if (!ShizukuGrants.hasPermission()) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                HiddenApiBypass.addHiddenApiExemptions("Lcom/android/internal/statusbar/")
            }
            val raw = SystemServiceHelper.getSystemService("statusbar") ?: return false
            val stubClass = Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
            val service = stubClass.getMethod("asInterface", IBinder::class.java)
                .invoke(null, ShizukuBinderWrapper(raw)) ?: return false
            val serviceClass = Class.forName("com.android.internal.statusbar.IStatusBarService")
            val callerPkg = if (runCatching { Shizuku.getUid() }.getOrDefault(2000) == 0) "root" else "com.android.shell"
            val userId = Process.myUid() / 100000
            try {
                serviceClass
                    .getMethod(
                        "disable",
                        Int::class.javaPrimitiveType, IBinder::class.java, String::class.java
                    )
                    .invoke(service, mask, token, callerPkg)
            } catch (_: NoSuchMethodException) {
                serviceClass
                    .getMethod(
                        "disableForUser",
                        Int::class.javaPrimitiveType, IBinder::class.java, String::class.java, Int::class.javaPrimitiveType
                    )
                    .invoke(service, mask, token, callerPkg, userId)
            }
            true
        }.onFailure {
            Log.w(TAG, "binder disable(mask=$mask) failed: ${it.javaClass.simpleName}: ${it.message}")
        }.getOrDefault(false)
    }
}
