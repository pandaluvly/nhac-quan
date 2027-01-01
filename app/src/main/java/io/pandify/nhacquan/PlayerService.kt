package io.pandify.nhacquan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import java.io.File
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * Phát nhạc quán theo lịch chung [Schedule] (06:00 bắt đầu bài 1, quay vòng) — mọi máy cùng bộ file thì cùng bài, cùng giây.
 * File: `Android/data/io.pandify.nhacquan/files/nhac/`, xếp theo tên. Chạy tới khi tắt máy. Không đổi âm lượng hệ thống.
 * "Dừng" rồi "Phát" ⇒ nhảy về đúng chỗ đang phát theo lịch (như mở lại radio).
 */
class PlayerService : Service() {
    private var player: MediaPlayer? = null
    private var files: List<File> = emptyList()
    private var durations: List<Long> = emptyList()
    private var index = -1
    private var paused = false
    private val handler = Handler(Looper.getMainLooper())
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val durationCache by lazy { getSharedPreferences("durations", MODE_PRIVATE) }
    private var focus: AudioFocusRequest? = null

    /** Mỗi [CHECK_EVERY_MS] so vị trí thật với lịch; lệch quá [MAX_DRIFT_MS] (đồng hồ máy vừa chỉnh, phát bị khựng) ⇒ chỉnh lại. */
    private val driftCheck = object : Runnable {
        override fun run() {
            if (!paused) {
                // Thư mục nhạc đổi (chép thêm / thay đợt nhạc) ⇒ đọc lại lịch; đang phát bài khác bài mới ⇒ chuyển ngay.
                val before = files.map { it.name to it.length() }
                loadPlaylist()
                if (files.map { it.name to it.length() } != before) { release(); index = -1 }
                resync(onlyIfDrifted = true)
            }
            handler.postDelayed(this, CHECK_EVERY_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Nhạc quán", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        if (intent?.action == ACTION_TOGGLE && !paused && player != null) pause() else play()
        return START_STICKY
    }

    private fun play() {
        paused = false
        loadPlaylist()
        resync(onlyIfDrifted = false)
        handler.removeCallbacks(driftCheck)
        handler.postDelayed(driftCheck, CHECK_EVERY_MS)
    }

    private fun pause() {
        paused = true
        handler.removeCallbacks(driftCheck)
        player?.takeIf { it.isPlaying }?.pause()
        refresh()
    }

    /** Đọc danh sách file + độ dài (nhớ theo tên + cỡ file để khỏi đọc lại mỗi lần). */
    private fun loadPlaylist() {
        files = musicDir().listFiles { f -> f.isFile && !f.name.startsWith(".") && f.extension.lowercase() in EXT }?.sortedBy { it.name }.orEmpty()
        durations = files.map { f ->
            val key = "${f.name}|${f.length()}"
            durationCache.getLong(key, -1L).takeIf { it > 0 } ?: readDuration(f).also { if (it > 0) durationCache.edit().putLong(key, it).apply() }
        }
    }

    private fun readDuration(f: File): Long = runCatching {
        MediaMetadataRetriever().use { r ->
            r.setDataSource(f.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
    }.getOrElse { Log.w(TAG, "không đọc được độ dài ${f.name}", it); 0L }

    private fun now(): Schedule.Slot? = Schedule.slotAt(Schedule.sinceAnchor(LocalDateTime.now()), durations)

    /** Phát đúng bài + vị trí theo lịch. [onlyIfDrifted] = chỉ chỉnh khi đang lệch (không làm khựng nhạc khi đã khớp). */
    private fun resync(onlyIfDrifted: Boolean) {
        val slot = now()
        if (slot == null) { Log.w(TAG, "chưa có file nhạc trong ${musicDir()}"); release(); index = -1; refresh(); return }
        val p = player
        if (p != null && slot.index == index) {
            val pos = runCatching { p.currentPosition.toLong() }.getOrDefault(-1L)
            Log.i(TAG, "kiểm lịch: bài ${index + 1} đang ở ${pos} ms, lịch ${slot.offsetMs} ms, lệch ${pos - slot.offsetMs} ms")
            if (onlyIfDrifted && abs(pos - slot.offsetMs) <= MAX_DRIFT_MS && p.isPlaying) return
            p.seekTo(slot.offsetMs.toInt())
            if (!p.isPlaying) { requestFocus(); p.start() }
            refresh()
            return
        }
        openTrack(slot)
    }

    private fun openTrack(slot: Schedule.Slot) {
        release()
        index = slot.index
        val f = files[index]
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(attrs())
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(f.absolutePath)
            // Hết bài ⇒ hỏi lại lịch (tự sửa lệch tích luỹ trong bài dài).
            mp.setOnCompletionListener { if (!paused) resync(onlyIfDrifted = false) }
            mp.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "lỗi phát ${f.name}: $what/$extra ⇒ thử lại theo lịch")
                release(); index = -1
                handler.postDelayed({ if (!paused) resync(onlyIfDrifted = false) }, RETRY_MS)
                true
            }
            mp.prepare()
            // Mất thời gian mở file ⇒ lấy lại vị trí ngay trước khi phát.
            val fresh = now()?.takeIf { it.index == index } ?: slot
            if (fresh.offsetMs > 0) mp.seekTo(fresh.offsetMs.toInt())
            requestFocus()
            mp.start()
        } catch (e: Exception) {
            Log.w(TAG, "không mở được ${f.name}", e)
            release(); index = -1
            handler.postDelayed({ if (!paused) resync(onlyIfDrifted = false) }, RETRY_MS)
        }
        refresh()
    }

    private fun attrs() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    /** Xin quyền phát (app khác đang phát như Spotify sẽ tự dừng). Không tự dừng khi app khác giành lại — nhạc quán chạy cả ngày. */
    private fun requestFocus() {
        if (focus != null) return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs()).setOnAudioFocusChangeListener { }.build()
        audio.requestAudioFocus(req)
        focus = req
    }

    private fun musicDir(): File = File(getExternalFilesDir(null), "nhac").apply { mkdirs() }

    private fun title(): String =
        files.getOrNull(index)?.nameWithoutExtension?.replace(Regex("^\\d+[-_ ]*"), "") ?: "Chưa có file nhạc"

    private fun notification(): Notification {
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, PlayerService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val playing = !paused && player != null
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_note)
            .setContentTitle(if (playing) "Đang phát nhạc quán" else "Nhạc quán đã dừng")
            .setContentText(title())
            .setOngoing(true)
            .setShowWhen(false)
            .addAction(Notification.Action.Builder(null, if (playing) "Dừng" else "Phát", toggle).build())
            .build()
    }

    private fun goForeground() {
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, notification())
    }

    private fun refresh() = getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification())

    private fun release() {
        player?.let { runCatching { it.release() } }
        player = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        release()
        focus?.let { audio.abandonAudioFocusRequest(it) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "io.pandify.nhacquan.PLAY"
        const val ACTION_TOGGLE = "io.pandify.nhacquan.TOGGLE"
        private const val CHANNEL = "nhac"
        private const val NOTIF_ID = 1
        private const val TAG = "NhacQuan"
        private const val CHECK_EVERY_MS = 60_000L
        private const val MAX_DRIFT_MS = 1_500L
        private const val RETRY_MS = 5_000L
        private val EXT = setOf("m4a", "mp3", "aac", "ogg", "opus", "flac", "wav")

        fun start(context: Context, action: String) {
            context.startForegroundService(Intent(context, PlayerService::class.java).setAction(action))
        }
    }
}
