package com.tapoff.app

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

class PowerTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState()
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (!AccessibilityUtils.isAccessibilityServiceEnabled(this) ||
            !PowerAccessibilityService.isRunning
        ) {
            launchMainForSetup(fromFailedAction = false)
            return
        }

        when (PowerAccessibilityService.triggerPowerMenu(this)) {
            PowerAccessibilityService.PowerMenuResult.SUCCESS -> {
                updateTileState()
            }
            PowerAccessibilityService.PowerMenuResult.SERVICE_DISABLED -> {
                launchMainForSetup(fromFailedAction = false)
            }
            PowerAccessibilityService.PowerMenuResult.ACTION_FAILED -> {
                Toast.makeText(this, R.string.tile_action_failed_toast, Toast.LENGTH_LONG).show()
                launchMainForSetup(fromFailedAction = true)
            }
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val enabled = AccessibilityUtils.isAccessibilityServiceEnabled(this) &&
            PowerAccessibilityService.isRunning

        tile.label = getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_power_black)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(
            if (enabled) R.string.tile_subtitle_ready else R.string.tile_subtitle_setup
        )
        tile.updateTile()
    }

    private fun launchMainForSetup(fromFailedAction: Boolean) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (fromFailedAction) {
                putExtra(MainActivity.EXTRA_POWER_MENU_FAILED, true)
            } else {
                putExtra(MainActivity.EXTRA_TILE_SETUP_REQUIRED, true)
            }
        }

        val launchAction = Runnable {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    if (fromFailedAction) 1002 else 1001,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }

        if (isLocked) {
            unlockAndRun(launchAction)
        } else {
            launchAction.run()
        }
    }
}
