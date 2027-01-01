package com.example.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity

/**
 * Android Quick Settings tile showing the latest cached ATMOS temperature & condition
 * (zero background GPS, zero battery drain) and opening ATMOS in one tap.
 */
class AtmosQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AtmosWidgetUpdater.EXTRA_TARGET_TAB, AtmosWidgetUpdater.TARGET_TAB_TODAY)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                4102,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val summary = AtmosWidgetUpdater.readTileSummary(this)
        tile.label = "${summary.temp} · ${summary.city}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val parts = buildList {
                add(summary.condition)
                if (summary.rainSoon) add("Chuva próx.")
                if (summary.updatedLabel.isNotBlank()) {
                    add(if (summary.isStale) "${summary.updatedLabel} (antigo)" else summary.updatedLabel)
                }
            }
            tile.subtitle = parts.joinToString(" · ")
        }
        tile.state = if (summary.temp != "--°" && !summary.isStale) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
