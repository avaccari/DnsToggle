package com.avaccari.dnstoggle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ToggleReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DNS_CHANGED = "com.avaccari.dnstoggle.DNS_CHANGED"
    }

    override fun onReceive(context: Context, intent: Intent) {
        DnsController.toggle(context)
        NotificationHelper.update(context)
        DnsTileService.requestTileUpdate(context)
        context.sendBroadcast(Intent(ACTION_DNS_CHANGED).setPackage(context.packageName))
    }
}
