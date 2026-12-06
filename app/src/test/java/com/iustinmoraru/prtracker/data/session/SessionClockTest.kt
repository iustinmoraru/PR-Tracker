package com.iustinmoraru.prtracker.data.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionClockTest {

    private val minute = 60_000L
    private val hour = 60 * minute
    private val start = 1_000_000_000L

    @Test
    fun `stopwatch runs normally while there is activity`() {
        val elapsed = SessionClock.elapsedMillis(start, 0L, null, lastActivityAtMillis = start + 40 * minute, now = start + 50 * minute)
        assertEquals(50 * minute, elapsed)
    }

    @Test
    fun `forgotten workout stops at the last activity`() {
        val last = start + 45 * minute
        val now = start + 25 * hour
        assertTrue(SessionClock.isIdle(last, null, now))
        assertEquals(45 * minute, SessionClock.elapsedMillis(start, 0L, null, last, now))
    }

    @Test
    fun `coming back after the idle time continues from the last activity`() {
        val last = start + 45 * minute
        val now = start + 25 * hour
        val pausedTotal = SessionClock.pausedTotalAfterActivity(0L, null, last, now)
        // Ten minutes later the stopwatch shows 45 + 10 minutes.
        val later = now + 10 * minute
        assertEquals(55 * minute, SessionClock.elapsedMillis(start, pausedTotal, null, now, later))
    }

    @Test
    fun `a short break is still counted`() {
        val last = start + 30 * minute
        val now = last + 90 * minute
        assertFalse(SessionClock.isIdle(last, null, now))
        assertEquals(0L, SessionClock.pausedTotalAfterActivity(0L, null, last, now))
    }

    @Test
    fun `a paused workout is never idle`() {
        assertFalse(SessionClock.isIdle(start, pausedAtMillis = start + minute, now = start + 30 * hour))
    }
}
