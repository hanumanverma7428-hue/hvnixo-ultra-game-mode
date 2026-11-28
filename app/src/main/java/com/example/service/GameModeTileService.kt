package com.example.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.data.prefs.HvnixoPreferences
import com.example.i18n.LocaleContextHelper
import kotlinx.coroutines.runBlocking

class GameModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val isActive = GamingSessionStateHolder.state.value.isActive
        if (isActive) {
            GamingSessionService.stopSession(applicationContext)
        } else {
            GamingSessionService.startSession(applicationContext, null, null)
        }
        syncTileState(!isActive)
    }

    private fun syncTileState(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val active = forceActive ?: GamingSessionStateHolder.state.value.isActive
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val lang = runCatching {
                runBlocking { HvnixoPreferences(applicationContext).getSettingsOnce().language }
            }.getOrElse { LocaleContextHelper.resolvePreferredLanguage(this) }
            val locCtx = LocaleContextHelper.localizedContext(this, lang)
            tile.subtitle = locCtx.getString(
                if (active) R.string.tile_active_label else R.string.tile_tap_to_start
            )
        }
        tile.updateTile()
    }
}
