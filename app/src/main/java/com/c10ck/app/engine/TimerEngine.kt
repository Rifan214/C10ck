package com.c10ck.app.engine

import android.os.SystemClock

class TimerEngine(
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() }
) {
    companion object {
        const val DEFAULT_DURATION_MILLIS = 5 * 60 * 1000L
        const val MAX_DURATION_MILLIS = (99 * 60L + 59L) * 1000L
    }

    var configuredDurationMillis: Long = DEFAULT_DURATION_MILLIS
        private set

    var isRunning: Boolean = false
        private set

    var isFinished: Boolean = false
        private set

    private var remainingAtPauseMillis: Long = DEFAULT_DURATION_MILLIS
    private var endAtMillis: Long = 0L

    fun setDuration(hours: Int, minutes: Int, seconds: Int) {
        val clampedHours = hours.coerceIn(0, 99)
        val clampedMinutes = minutes.coerceIn(0, 59)
        val clampedSeconds = seconds.coerceIn(0, 59)
        val millis = ((clampedHours * 3600L) + (clampedMinutes * 60L) + clampedSeconds) * 1000L
        isRunning = false
        isFinished = false
        configuredDurationMillis = millis.coerceIn(0L, MAX_DURATION_MILLIS)
        remainingAtPauseMillis = configuredDurationMillis
    }

    fun adjustDuration(deltaSeconds: Long) {
        if (isRunning) return
        val base = if (remainingAtPauseMillis > 0L || isFinished) {
            configuredDurationMillis
        } else {
            remainingAtPauseMillis
        }
        val next = (base + deltaSeconds * 1000L).coerceIn(0L, MAX_DURATION_MILLIS)
        isFinished = false
        configuredDurationMillis = next
        remainingAtPauseMillis = next
    }

    fun start(): Boolean {
        if (isRunning) return true
        val currentRemaining = remainingMillis()
        if (currentRemaining <= 0L) {
            if (configuredDurationMillis <= 0L) return false
            remainingAtPauseMillis = configuredDurationMillis
        }
        isFinished = false
        endAtMillis = nowMillis() + remainingAtPauseMillis
        isRunning = true
        return true
    }

    fun pause() {
        if (!isRunning) return
        remainingAtPauseMillis = (endAtMillis - nowMillis()).coerceAtLeast(0L)
        isRunning = false
    }

    fun reset() {
        isRunning = false
        isFinished = false
        remainingAtPauseMillis = configuredDurationMillis
        endAtMillis = 0L
    }

    fun addMillis(deltaMillis: Long) {
        if (isRunning) {
            val currentRemaining = remainingMillis()
            val updated = (currentRemaining + deltaMillis).coerceIn(0L, MAX_DURATION_MILLIS)
            endAtMillis = nowMillis() + updated
        } else {
            val updated = (remainingAtPauseMillis + deltaMillis).coerceIn(0L, MAX_DURATION_MILLIS)
            remainingAtPauseMillis = updated
            if (updated > 0L) {
                isFinished = false
            }
        }
    }

    fun remainingMillis(): Long {
        if (!isRunning) return remainingAtPauseMillis
        val left = endAtMillis - nowMillis()
        return if (left <= 0L) 0L else left
    }

    fun checkFinished(): Boolean {
        if (!isRunning) return isFinished
        if (nowMillis() >= endAtMillis) {
            isRunning = false
            isFinished = true
            remainingAtPauseMillis = 0L
            return true
        }
        return false
    }

    fun dismissAlarm() {
        isFinished = false
        if (!isRunning && remainingAtPauseMillis == 0L) {
            remainingAtPauseMillis = configuredDurationMillis
        }
    }
}
