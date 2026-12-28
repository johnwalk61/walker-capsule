package com.walker.walkercapsule.utils

import android.content.Context
import com.walker.walkercapsule.bridge.SystemBridge

object FreezeManager {
    fun isAppFrozen(context: Context, packageName: String): Boolean = SystemBridge.current.isAppFrozen(packageName)

    fun unfreezeApp(context: Context, packageName: String): Boolean = SystemBridge.current.unfreezeApp(packageName)
}
