package com.iustinmoraru.prtracker.data.session

/**
 * Stopwatch rules of a workout in progress (pure functions, unit-tested).
 *
 * The stopwatch runs on the wall clock, so it keeps counting while the phone is locked or the
 * app is closed. A workout left unfinished would otherwise count for days, so: if nothing has
 * happened in the workout (no set typed, no pause or resume, the screen not opened) for
 * [IDLE_LIMIT_MILLIS], it is considered interrupted and the time stops at the last activity.
 * When the user comes back, that idle gap is dropped and the stopwatch continues from there.
 */
object SessionClock {

    /** Two hours: longer than any rest between sets, short enough to stop a forgotten workout. */
    const val IDLE_LIMIT_MILLIS: Long = 2 * 60 * 60 * 1000L

    /** True when the stopwatch is running but nothing has happened for longer than the limit. */
    fun isIdle(lastActivityAtMillis: Long, pausedAtMillis: Long?, now: Long): Boolean =
        pausedAtMillis == null && now - lastActivityAtMillis > IDLE_LIMIT_MILLIS

    /** Workout time at [now]: frozen while paused, and at the last activity once idle. */
    fun elapsedMillis(
        startedAtMillis: Long,
        pausedTotalMillis: Long,
        pausedAtMillis: Long?,
        lastActivityAtMillis: Long,
        now: Long,
    ): Long {
        val end = pausedAtMillis
            ?: if (isIdle(lastActivityAtMillis, null, now)) lastActivityAtMillis else now
        return (end - startedAtMillis - pausedTotalMillis).coerceAtLeast(0)
    }

    /** Excluded time after an activity at [now]: an idle gap is added to it, so it is not counted. */
    fun pausedTotalAfterActivity(
        pausedTotalMillis: Long,
        pausedAtMillis: Long?,
        lastActivityAtMillis: Long,
        now: Long,
    ): Long = if (isIdle(lastActivityAtMillis, pausedAtMillis, now)) {
        pausedTotalMillis + (now - lastActivityAtMillis)
    } else {
        pausedTotalMillis
    }
}
