package com.walker.walkercapsule.tiles

import com.walker.walkercapsule.R

class DuoTileService : SwitchTileService(R.string.duo_title) {
    override var isOn: Boolean
        get() = settings.isDuoEnabled()
        set(value) = settings.setDuoEnabled(value)
}
