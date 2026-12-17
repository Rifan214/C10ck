package com.c10ck.app.service

import com.c10ck.app.engine.TimerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TimerSnapshot(
    val remainingMillis: Long = TimerEngine.DEFAULT_DURATION_MILLIS,
    val configuredDurationMillis: Long = TimerEngine.DEFAULT_DURATION_MILLIS,
    val isRunning: Boolean = false,
    val isAlarmRinging: Boolean = false
)

object TimerRuntimeStore {
    val engine = TimerEngine()

    private val _snapshot = MutableStateFlow(capture())
    val snapshot: StateFlow<TimerSnapshot> = _snapshot.asStateFlow()

    @Synchronized
    fun publish(isAlarmRinging: Boolean = _snapshot.value.isAlarmRinging) {
        _snapshot.value = capture(isAlarmRinging)
    }

    private fun capture(isAlarmRinging: Boolean = false): TimerSnapshot {
        return TimerSnapshot(
            remainingMillis = engine.remainingMillis(),
            configuredDurationMillis = engine.configuredDurationMillis,
            isRunning = engine.isRunning,
            isAlarmRinging = isAlarmRinging
        )
    }
}
