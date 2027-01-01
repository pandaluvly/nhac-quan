package io.pandify.nhaccanh

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchTest {
    @Test fun `lenh co dinh chi mo lai khi Nhac quan khong con chay`() {
        assertEquals(
            "pidof io.pandify.nhacquan >/dev/null && echo song || { am start -n io.pandify.nhacquan/.StartActivity >/dev/null; echo mo-lai; }",
            Watch.COMMAND,
        )
    }
}
