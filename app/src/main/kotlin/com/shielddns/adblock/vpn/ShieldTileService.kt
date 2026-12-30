package com.shielddns.adblock.vpn

import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.shielddns.adblock.R
import com.shielddns.adblock.ShieldDnsApp
import com.shielddns.adblock.core.AppLanguage
import com.shielddns.adblock.core.VpnStatus

class ShieldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = ShieldDnsApp.from(this)
        if (!app.ensureInitialized()) return
        when (app.stateHolder.vpnStatus.value) {
            VpnStatus.ACTIVE, VpnStatus.STARTING -> ShieldVpnService.pause(this)
            VpnStatus.PAUSED -> ShieldVpnService.resume(this)
            VpnStatus.STOPPED, VpnStatus.ERROR -> {
                if (VpnService.prepare(this) == null) {
                    ShieldVpnService.start(this)
                }
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = ShieldDnsApp.from(this)
        if (!app.ensureInitialized()) return
        val status = app.stateHolder.vpnStatus.value
        tile.state = when (status) {
            VpnStatus.ACTIVE, VpnStatus.STARTING -> Tile.STATE_ACTIVE
            VpnStatus.PAUSED, VpnStatus.STOPPED, VpnStatus.ERROR -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val loc = AppLanguage.wrapContext(this)
            tile.subtitle = when (status) {
                VpnStatus.ACTIVE -> loc.getString(R.string.tile_active)
                VpnStatus.STARTING -> loc.getString(R.string.tile_starting)
                VpnStatus.PAUSED -> loc.getString(R.string.tile_paused)
                VpnStatus.ERROR -> loc.getString(R.string.tile_error)
                VpnStatus.STOPPED -> loc.getString(R.string.tile_off)
            }
        }
        tile.updateTile()
    }
}
