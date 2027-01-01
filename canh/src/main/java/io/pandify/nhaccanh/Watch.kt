package io.pandify.nhaccanh

import android.app.Activity
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import dadb.Dadb

/**
 * Canh app "Nhạc quán": cứ 15 phút (và sau khi bật máy) kiểm — nếu Nhạc quán bị tắt hẳn (vuốt "Dừng" trong
 * "Ứng dụng đang hoạt động", hệ thống giết) thì mở lại, nhạc tự về đúng chỗ theo lịch. Bấm "Dừng" trên thông báo của Nhạc quán
 * thì app vẫn sống ⇒ KHÔNG đụng (quán chủ động tắt nhạc). Mở lại qua adbd của chính máy (127.0.0.1:5555), nên chỉ chạy
 * được trên máy có adbd nghe cổng đó và không đòi khoá (đọc SECURITY.md trước khi cài). Lệnh là hằng số, không ghép chuỗi từ bên ngoài.
 */
object Watch {
    const val TARGET = "io.pandify.nhacquan"
    /** Chạy trong shell của máy: Nhạc quán còn sống ⇒ in "song"; chết ⇒ mở lại rồi in "mo-lai". */
    const val COMMAND = "pidof $TARGET >/dev/null && echo song || { am start -n $TARGET/.StartActivity >/dev/null; echo mo-lai; }"
    private const val JOB_ID = 1801
    private const val PERIOD_MS = 15 * 60_000L
    private const val TAG = "NhacCanh"

    fun schedule(context: Context) {
        val js = context.getSystemService(JobScheduler::class.java)
        if (js.getPendingJob(JOB_ID) != null) return
        js.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, WatchJob::class.java))
                .setPeriodic(PERIOD_MS)
                .setPersisted(true) // còn sau khi khởi động lại
                .build(),
        )
    }

    /** Một lượt kiểm; trả kết quả để ghi log ("song" / "mo-lai" / lỗi). */
    fun checkOnce(): String = try {
        Dadb.create("127.0.0.1", 5555, keyPair = null, connectTimeout = 2_000, socketTimeout = 10_000).use { adb ->
            adb.shell(COMMAND).allOutput.trim()
        }
    } catch (e: Exception) {
        "loi ${e.javaClass.simpleName}"
    }.also { Log.i(TAG, "kiểm Nhạc quán: $it") }
}

class WatchJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            Watch.checkOnce()
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}

/** Bật máy: lên lịch + kiểm một lần sau 90 giây (để Nhạc quán tự chạy trước; nó bị tắt hẳn hôm trước thì mình mở). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Watch.schedule(context)
        val pending = goAsync()
        Thread {
            Thread.sleep(90_000)
            Watch.checkOnce()
            pending.finish()
        }.start()
    }
}

class ArmActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Watch.schedule(this)
        finish()
    }
}
