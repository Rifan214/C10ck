package com.c10ck.app.engine

import android.os.SystemClock
import com.c10ck.app.model.LapEntry

class StopwatchEngine(
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() }
) {
    var isRunning: Boolean = false
        private set

    private var accumulatedMillis: Long = 0L
    private var startedAtMillis: Long = 0L
    private var lastLapTotalMillis: Long = 0L

    private val _laps = mutableListOf<LapEntry>()
    val laps: List<LapEntry> get() = _laps.toList()

    fun start() {
        if (isRunning) return
        startedAtMillis = nowMillis()
        isRunning = true
    }

    fun pause() {
        if (!isRunning) return
        accumulatedMillis += (nowMillis() - startedAtMillis).coerceAtLeast(0L)
        isRunning = false
    }

    fun toggle() {
        if (isRunning) pause() else start()
    }

    fun reset() {
        isRunning = false
        accumulatedMillis = 0L
        startedAtMillis = 0L
        lastLapTotalMillis = 0L
        _laps.clear()
    }

    fun lap(): LapEntry? {
        val total = elapsedMillis()
        if (total == 0L && !isRunning) return null
        val split = (total - lastLapTotalMillis).coerceAtLeast(0L)
        lastLapTotalMillis = total
        val entry = LapEntry(
            index = _laps.size + 1,
            lapMillis = split,
            totalMillis = total
        )
        _laps.add(0, entry)
        return entry
    }

    fun elapsedMillis(): Long {
        return if (isRunning) {
            accumulatedMillis + (nowMillis() - startedAtMillis).coerceAtLeast(0L)
        } else {
            accumulatedMillis
        }
    }
}
