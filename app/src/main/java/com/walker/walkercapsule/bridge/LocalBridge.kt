package com.walker.walkercapsule.bridge

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.wifi.WifiManager
import android.view.SurfaceControl
import com.walker.walkercapsule.utils.BluetoothBatteryUtils.BluetoothDeviceBattery
import com.walker.walkercapsule.utils.ShizukuGrants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Capsule-native stand-in for the Essentials SystemBridge: everything
 * that can be done locally (or via Shizuku shell, which Capsule already
 * uses for its one-tap grants) is implemented here; the rest stays
 * no-op/false so existing local fallbacks in plugins keep working and
 * Essentials-only settings sections stay hidden (no features advertised).
 *
 * Implemented locally: hotspot state + connected-client count,
 * freeze/unfreeze apps (pm suspend state via one cached shell sweep).
 */
object LocalBridge : SystemBridge {

    override val status = MutableStateFlow(BridgeStatus(BridgeState.CONNECTED)).asStateFlow()
    override val connected: Boolean get() = true
    override val longPressLabel: String? get() = null
    override val duoActions: Map<String, String> get() = emptyMap()

    override fun connect() = Unit
    override fun showStatus(status: BridgeStatus) = Unit
    override fun approvalIntent(): Intent? = null
    override fun longPressSettingsIntent(): Intent? = null
    override fun duoSettingsIntent(gesture: String): Intent? = null
    override fun exportConfig(): String? = null
    override fun supports(feature: String): Boolean = false
    override fun openMediaOutput(): Boolean = false
    override fun runLongPressAction() = Unit
    override fun runDuoAction(gesture: String) = Unit
    override fun reportDuo(running: Boolean, available: Boolean) = Unit
    override fun watchBackdrop(displayId: Int, layer: SurfaceControl?, area: Rect, onChanged: (Boolean?) -> Unit) = Unit
    override fun stopWatchingBackdrop() = Unit
    override fun hideStatusBar(flags: Set<String>) = Unit
    override fun suppressHeadsUp(suppressed: Boolean) = Unit
    override fun setBrightness(value: Float): Boolean = false
    override fun setRingerMode(mode: Int): Boolean = false
    override fun isChargeLimited(): Boolean = false
    override fun bluetoothBatteries(): List<BluetoothDeviceBattery> = emptyList()
    override fun openAsBubble(packageName: String): Boolean = false
    override fun activeMode(): ActiveMode? = null
    override fun vpnOwnerPackage(): String? = null

    // -- Hotspot (state via hidden WifiManager APIs, clients via Shizuku dumpsys) --

    override fun isHotspotEnabled(): Boolean {
        // Context-free reflection path needs a WifiManager: use the app instance.
        val context = appContext ?: return false
        val wifi = context.getSystemService(WifiManager::class.java) ?: return false
        runCatching {
            val m = wifi.javaClass.getMethod("isWifiApEnabled")
            if (m.invoke(wifi) as? Boolean == true) return true
        }
        runCatching {
            val m = wifi.javaClass.getMethod("getWifiApState")
            if ((m.invoke(wifi) as? Int) == 13) return true
        }
        return false
    }

    override fun hotspotUsage(): HotspotUsage? = runBlocking(Dispatchers.IO) {
        if (!ShizukuGrants.hasPermission()) return@runBlocking null
        val out = ShizukuGrants.runShell(
            "dumpsys wifi | grep -i -E 'softap|connected clients|clients' | head -80"
        ).getOrNull() ?: return@runBlocking null
        val macs = Regex("[0-9a-fA-F]{2}(:[0-9a-fA-F]{2}){5}")
            .findAll(out).map { it.value.lowercase() }.toSet()
        HotspotUsage(clients = macs.size, bytes = null)
    }

    // -- Freeze (pm suspend state via one cached shell sweep) --

    @Volatile private var frozenCache: Set<String>? = null
    @Volatile private var frozenCacheAt = 0L

    override fun isAppFrozen(packageName: String): Boolean {
        val now = System.currentTimeMillis()
        val cached = frozenCache
        if (cached != null && now - frozenCacheAt < 30_000L && packageName in cached) return true
        // Single-package probe first: deterministic for the tap path even
        // if the bulk sweep is slow or races Shizuku binder readiness.
        val single = singleSuspendedCheck(packageName)
        if (single != null) {
            if (single) {
                frozenCache = (cached ?: emptySet()) + packageName
                frozenCacheAt = now
            }
            return single
        }
        if (cached != null && now - frozenCacheAt < 30_000L) return packageName in cached
        val fresh = runBlocking(Dispatchers.IO) { loadSuspendedApps() } ?: return cached?.contains(packageName) ?: false
        frozenCache = fresh
        frozenCacheAt = now
        return packageName in fresh
    }

    private fun singleSuspendedCheck(packageName: String): Boolean? {
        if (!ShizukuGrants.hasPermission()) return null
        val uid = android.os.Process.myUid() / 100000
        val out = runBlocking(Dispatchers.IO) {
            ShizukuGrants.runShell("dumpsys package $packageName | grep -m1 'User $uid:.*suspended='").getOrNull()
        } ?: return null
        return out.contains("suspended=true")
    }

    private suspend fun loadSuspendedApps(): Set<String>? {
        if (!ShizukuGrants.hasPermission()) return null
        // One full dump (~6s) parsed by package segment beats a
        // per-package dumpsys loop, which blows any shell timeout.
        // Null (not empty) on failure so callers don't cache a bad empty result.
        val out = ShizukuGrants.runShell("dumpsys package").getOrNull() ?: return null
        val uid = android.os.Process.myUid()
        val userTag = "User ${uid / 100000}:"
        val headers = Regex("\n  Package \\[([^\\]]+)\\]").findAll(out).toList()
        val suspended = mutableSetOf<String>()
        headers.forEachIndexed { index, match ->
            val start = match.range.first
            val end = headers.getOrNull(index + 1)?.range?.first ?: out.length
            val segment = out.substring(start, end)
            if (segment.lines().any { it.trimStart().startsWith(userTag) && it.contains("suspended=true") }) {
                suspended += match.groupValues[1]
            }
        }
        return suspended
    }

    override fun unfreezeApp(packageName: String): Boolean {
        val ok = runBlocking(Dispatchers.IO) {
            ShizukuGrants.runShell("pm unsuspend $packageName").isSuccess
        }
        if (ok) {
            frozenCache = frozenCache?.minus(packageName)
        }
        return ok
    }

    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
