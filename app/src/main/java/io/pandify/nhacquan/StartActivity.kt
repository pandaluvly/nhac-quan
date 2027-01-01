package io.pandify.nhacquan

import android.app.Activity
import android.os.Bundle

/** Bấm biểu tượng "Nhạc quán" ⇒ phát lại nhạc, không mở màn hình nào. */
class StartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlayerService.start(this, PlayerService.ACTION_PLAY)
        finish()
    }
}
