package com.xx9.app.cast

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AndroidCastKeepAlive(private val context: Context) : CastKeepAlive {
    override fun start(deviceName: String) {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, CastKeepAliveService::class.java)
                    .putExtra(CastKeepAliveService.EXTRA_DEVICE, deviceName),
            )
        }
    }

    override fun stop() {
        runCatching { context.stopService(Intent(context, CastKeepAliveService::class.java)) }
    }
}
