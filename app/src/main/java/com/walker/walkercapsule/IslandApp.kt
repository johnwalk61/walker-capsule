package com.walker.walkercapsule

import android.app.Application
import com.walker.walkercapsule.app.BuildConfig
import com.walker.walkercapsule.bridge.LocalBridge
import com.walker.walkercapsule.bridge.SystemBridge
import com.walker.walkercapsule.link.AppProcess
import com.walker.walkercapsule.link.IslandLink
import com.walker.walkercapsule.link.IslandLinkProvider
import com.walker.walkercapsule.service.IslandNotificationListener
import com.walker.walkercapsule.tiles.DuoTileService
import com.walker.walkercapsule.tiles.IslandTileService
import com.walker.walkercapsule.ui.state.AppAppearance
import com.walker.walkercapsule.ui.state.MarqueeSpeed
import com.walker.walkercapsule.ui.theme.SystemFontState
import com.walker.walkercapsule.utils.CarConnectionMonitor
import com.walker.walkercapsule.utils.ShizukuGrants
import com.walker.walkercapsule.utils.StatusBarManager
import com.walker.walkercapsule.utils.HapticUtil
import com.walker.walkercapsule.utils.OwnAppForeground

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        IslandHost.current = IslandHost(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            mainActivity = MainActivity::class.java,
            notificationListener = IslandNotificationListener::class.java,
            islandTile = IslandTileService::class.java,
            duoTile = DuoTileService::class.java,
        )
        LocalBridge.init(this)
        SystemBridge.current = LocalBridge
        ShizukuGrants.ensureListener(this)
        StatusBarManager.registerShizukuListeners()
        StatusBarManager.forceClear()
        ShizukuGrants.grantWriteSecureSettingsAsync(this)
        ShizukuGrants.grantSensitiveNotificationsAsync(this)
        if (AppProcess.isSettingsApp) IslandLink.start(this) else IslandLinkProvider.publishState(this)
        OwnAppForeground.register(this)
        SystemFontState.init(this)
        MarqueeSpeed.init(this)
        AppAppearance.init(this)
        HapticUtil.initialize(this)
        if (!AppProcess.isSettingsApp) CarConnectionMonitor.initialize(this)
    }
}
