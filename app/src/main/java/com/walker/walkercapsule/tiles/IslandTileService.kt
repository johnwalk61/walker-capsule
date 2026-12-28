package com.walker.walkercapsule.tiles

import com.walker.walkercapsule.R

class IslandTileService : SwitchTileService(R.string.island_title) {
    override var isOn: Boolean
        get() = settings.isIslandEnabled()
        set(value) = settings.setIslandEnabled(value)
}
