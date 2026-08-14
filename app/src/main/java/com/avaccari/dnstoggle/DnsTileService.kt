package com.avaccari.dnstoggle

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

// All toggle logic is in DnsController so this tile and MainActivity share
// state without coupling. The service is protected by BIND_QUICK_SETTINGS_TILE
// (declared in the manifest) so only the system can bind to it.
class DnsTileService : TileService() {

    companion object {
        /** Ask the system to re-bind the tile so it reflects a state change made elsewhere. */
        fun requestTileUpdate(context: Context) {
            requestListeningState(context, ComponentName(context, DnsTileService::class.java))
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        DnsController.ensureSeeded(this)
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        when (val result = DnsController.toggle(this)) {
            is DnsController.ToggleResult.TurnedOn ->
                showToast("Private DNS set to ${result.host}")

            DnsController.ToggleResult.TurnedOff ->
                showToast("Private DNS set to Automatic")

            DnsController.ToggleResult.NoHostSelected ->
                showToast("No DNS address selected. Open the app and long-press the icon to add one.")

            DnsController.ToggleResult.PermissionMissing ->
                showToast(
                    "Permission missing. Run this once from a computer:\n" +
                        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
                )
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = DnsController.isCustomDnsActive(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(
            this,
            if (active) R.drawable.ic_dns_active else R.drawable.ic_dns_inactive
        )
        tile.label = getString(R.string.app_name)
        tile.updateTile()
        NotificationHelper.update(this)
    }

    private fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }
}
