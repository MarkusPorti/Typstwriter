package net.exinho.typstwriter.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrollThrottleTest {
    private var clock = 0L
    private val throttle = ScrollThrottle(40) { clock }

    @Test
    fun `first request after a pause is sent immediately`() {
        assertEquals(0L, throttle.request())
    }

    @Test
    fun `requests while a send is scheduled are merged into it`() {
        throttle.request()
        assertNull(throttle.request())
        assertNull(throttle.request())
    }

    @Test
    fun `continuous touchpad scrolling sends regularly instead of only at the end`() {
        // Scroll events every 5 ms for one second; simulate the alarm firing after the returned delay.
        var nextSendAt: Long? = null
        val sends = mutableListOf<Long>()
        while (clock < 1000) {
            throttle.request()?.let { nextSendAt = clock + it }
            val due = nextSendAt
            if (due != null && clock >= due) {
                throttle.sent()
                sends += clock
                nextSendAt = null
            }
            clock += 5
        }
        // About one send per 40 ms during the whole second, the first one right away.
        assertEquals(0L, sends.first())
        assertEquals(25, sends.size)
        sends.zipWithNext().forEach { (a, b) -> assertEquals(40L, b - a) }
    }

    @Test
    fun `a request after a quiet period is not delayed`() {
        throttle.request()
        throttle.sent()
        clock += 500
        assertEquals(0L, throttle.request())
    }
}
