package io.pandify.nhacquan

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Lịch phát "kiểu radio" chung cho mọi máy: mỗi ngày đúng [ANCHOR] (06:00 giờ máy) bắt đầu lại bài 1,
 * phát lần lượt, hết danh sách thì quay vòng. Hai máy cùng bộ file + cùng giờ (giờ tự động) ⇒ cùng bài, cùng giây.
 * Trước 06:00 thì tính tiếp vòng của hôm trước. Thuần — không phụ thuộc Android.
 */
object Schedule {
    val ANCHOR: LocalTime = LocalTime.of(6, 0)

    data class Slot(val index: Int, val offsetMs: Long)

    /** Số ms đã trôi qua kể từ mốc 06:00 gần nhất (≤ [now]). */
    fun sinceAnchor(now: LocalDateTime): Long {
        var anchor = now.toLocalDate().atTime(ANCHOR)
        if (now.isBefore(anchor)) anchor = anchor.minusDays(1)
        return Duration.between(anchor, now).toMillis()
    }

    /** Bài + vị trí phải phát sau [elapsedMs] ms kể từ mốc, với độ dài từng bài [durationsMs] (bài ≤ 0 ms bị bỏ qua). */
    fun slotAt(elapsedMs: Long, durationsMs: List<Long>): Slot? {
        val total = durationsMs.filter { it > 0 }.sum()
        if (total <= 0) return null
        var t = Math.floorMod(elapsedMs, total)
        durationsMs.forEachIndexed { i, d ->
            if (d <= 0) return@forEachIndexed
            if (t < d) return Slot(i, t)
            t -= d
        }
        return null // không tới được: t < total
    }
}
