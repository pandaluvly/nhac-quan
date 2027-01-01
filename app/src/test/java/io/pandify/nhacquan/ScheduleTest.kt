package io.pandify.nhacquan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTest {
    private val min = 60_000L
    private val list = listOf(10 * min, 20 * min, 30 * min) // vòng 60 phút

    @Test fun `dung 6h la bai 1 tu dau`() {
        assertEquals(0L, Schedule.sinceAnchor(LocalDateTime.of(2026, 11, 18, 6, 0)))
        assertEquals(Schedule.Slot(0, 0), Schedule.slotAt(0, list))
    }

    @Test fun `tinh dung bai va vi tri, quay vong`() {
        assertEquals(Schedule.Slot(0, 9 * min), Schedule.slotAt(9 * min, list))
        assertEquals(Schedule.Slot(1, 0), Schedule.slotAt(10 * min, list))
        assertEquals(Schedule.Slot(2, 5 * min), Schedule.slotAt(35 * min, list))
        assertEquals(Schedule.Slot(0, 1 * min), Schedule.slotAt(61 * min, list))   // vòng 2
        assertEquals(Schedule.Slot(1, 2 * min), Schedule.slotAt(1452 * min, list)) // 24h12' ⇒ 12' vào vòng
    }

    @Test fun `truoc 6h tinh tiep vong hom truoc`() {
        // 05:59 ⇒ 23h59' kể từ 06:00 hôm trước.
        assertEquals(1439 * min, Schedule.sinceAnchor(LocalDateTime.of(2026, 11, 18, 5, 59)))
        assertEquals(7 * 60 * min + 30 * min, Schedule.sinceAnchor(LocalDateTime.of(2026, 11, 18, 13, 30)))
    }

    @Test fun `hai may cung gio thi cung bai cung giay`() {
        val t = LocalDateTime.of(2026, 11, 18, 14, 7, 31)
        assertEquals(Schedule.slotAt(Schedule.sinceAnchor(t), list), Schedule.slotAt(Schedule.sinceAnchor(t), list.toList()))
    }

    @Test fun `bai do dai 0 bi bo qua, khong co bai thi null`() {
        assertEquals(Schedule.Slot(2, 0), Schedule.slotAt(10 * min, listOf(10 * min, 0, 5 * min)))
        assertNull(Schedule.slotAt(5, emptyList()))
        assertNull(Schedule.slotAt(5, listOf(0L)))
    }
}
