package io.pandify.nhacquan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Bật máy xong (hoặc vừa cập nhật app) ⇒ phát nhạc. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PlayerService.start(context, PlayerService.ACTION_PLAY)
    }
}
