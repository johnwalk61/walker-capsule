package com.walker.walkercapsule.utils

import android.content.Context
import com.walker.walkercapsule.bridge.SystemBridge
import com.walker.walkercapsule.bridge.api.IslandBridgeContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppBubble {
    fun isAvailable(context: Context): Boolean =
        SystemBridge.current.supports(IslandBridgeContract.FEATURE_BUBBLES)

    suspend fun open(context: Context, packageName: String): Boolean =
        withContext(Dispatchers.IO) { SystemBridge.current.openAsBubble(packageName) }
}
