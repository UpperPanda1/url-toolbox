package io.github.upperpanda1.urltoolbox.entry

import android.app.PendingIntent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat

/**
 * The tile "Scan a code" in Android's Quick Settings. It is a button, not a switch, so it shouldn't look turned on.
 * Declared as an active tile: Android starts the app for a tap, not each time somebody pulls the panel down.
 */
class ScanTileService : TileService() {
    override fun onTileAdded() = lookLikeAButton()

    override fun onStartListening() = lookLikeAButton()

    /** A new tile looks turned on until it is told otherwise. */
    private fun lookLikeAButton() {
        qsTile?.run {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    /** On a locked phone Android asks for the unlocking first. */
    override fun onClick() {
        val open = openIntent(this, ACTION_SCAN)
        TileServiceCompat.startActivityAndCollapse(
            this,
            PendingIntentActivityWrapper(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT, false),
        )
    }
}
