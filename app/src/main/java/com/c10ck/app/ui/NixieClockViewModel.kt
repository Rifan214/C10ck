package com.c10ck.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.c10ck.app.core.HapticHelper
import com.c10ck.app.engine.StopwatchEngine
import com.c10ck.app.model.LapEntry
import com.c10ck.app.model.ClockMode
import com.c10ck.app.model.NixieDotStyle
import com.c10ck.app.model.NixieTubeState
import com.c10ck.app.model.TubeFormatter
import com.c10ck.app.service.TimerForegroundService
import com.c10ck.app.service.TimerRuntimeStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.random.Random

data class NixieClockUiState(
    val mode: ClockMode = ClockMode.CLOCK,
    val tubes: List<NixieTubeState> = TubeFormatter.formatClock(0, 0, 0),
    val use24Hour: Boolean = true,
    val pulseClockDots: Boolean = false,
    val keepScreenOn: Boolean = true,
    val isShifting: Boolean = false,
    // Clock & Date telemetry
    val localDateText: String = "",
    val fullDateReadable: String = "",
    val dayOfYear: Int = 1,
    val weekOfYear: Int = 1,
    val amPmLabel: String = "",
    // Stopwatch
    val stopwatchRunning: Boolean = false,
    val stopwatchElapsedMillis: Long = 0L,
    val stopwatchLaps: List<LapEntry> = emptyList(),
    // Timer
    val timerRunning: Boolean = false,
    val timerAlarmRinging: Boolean = false,
    val timerRemainingMillis: Long = 0L,
    val timerConfiguredMillis: Long = 0L
)

class NixieClockViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val ROLL_FRAME_MS = 48L
        private const val FRAMES_PER_TUBE_STEP = 2
    }

    private val haptics = HapticHelper(application)
    private val stopwatchEngine = StopwatchEngine()

    private val _uiState = MutableStateFlow(NixieClockUiState())
    val uiState: StateFlow<NixieClockUiState> = _uiState.asStateFlow()

    private var shiftJob: Job? = null
    private var alarmShiftJob: Job? = null
    private var shakeShiftJob: Job? = null
    private var isPhoneShaking = false
    private var overrideTubes: List<NixieTubeState>? = null
    private val tubeIsRolling = BooleanArray(8) { false }
    private val tubeSettledMode = Array<ClockMode?>(8) { ClockMode.CLOCK }

    private val dateDisplayFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.getDefault())
    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")

    init {
        startMainTicker()
        observeTimerRuntime()
    }

    private fun startMainTicker() {
        viewModelScope.launch {
            while (isActive) {
                refreshDisplayState()
                val activeMode = _uiState.value.mode
                val highRate = (activeMode == ClockMode.STOPWATCH && stopwatchEngine.isRunning) ||
                    (activeMode == ClockMode.TIMER && TimerRuntimeStore.engine.isRunning)
                delay(if (highRate) 33L else 150L)
            }
        }
    }

    private fun observeTimerRuntime() {
        viewModelScope.launch {
            var wasRinging = false
            TimerRuntimeStore.snapshot.collect { snap ->
                _uiState.update {
                    it.copy(
                        timerRunning = snap.isRunning,
                        timerAlarmRinging = snap.isAlarmRinging,
                        timerRemainingMillis = snap.remainingMillis,
                        timerConfiguredMillis = snap.configuredDurationMillis
                    )
                }
                if (snap.isAlarmRinging && !wasRinging && _uiState.value.mode == ClockMode.TIMER) {
                    startTimerAlarmShiftLoop()
                }
                wasRinging = snap.isAlarmRinging
            }
        }
    }

    private fun refreshDisplayState() {
        val nowTime = LocalTime.now()
        val nowDate = LocalDate.now()
        val timerSnap = TimerRuntimeStore.snapshot.value
        val current = _uiState.value

        val dotAlpha = if (current.pulseClockDots) {
            if (nowTime.nano < 550_000_000) 1f else 0.25f
        } else {
            1f
        }

        val timerDotAlpha = if (timerSnap.isRunning) {
            if ((System.currentTimeMillis() % 1000L) < 550L) 1f else 0.30f
        } else {
            1f
        }

        val liveTimerRemaining = TimerRuntimeStore.engine.remainingMillis()
        val computedTubes = overrideTubes ?: when (current.mode) {
            ClockMode.CLOCK -> {
                val displayHour = if (current.use24Hour) {
                    nowTime.hour
                } else {
                    val h12 = nowTime.hour % 12
                    if (h12 == 0) 12 else h12
                }
                TubeFormatter.formatClock(displayHour, nowTime.minute, nowTime.second, dotAlpha)
            }

            ClockMode.DATE -> {
                TubeFormatter.formatDate(nowDate.year, nowDate.monthValue, nowDate.dayOfMonth)
            }

            ClockMode.STOPWATCH -> {
                TubeFormatter.formatStopwatch(stopwatchEngine.elapsedMillis())
            }

            ClockMode.TIMER -> {
                TubeFormatter.formatTimer(liveTimerRemaining, timerDotAlpha)
            }
        }

        val weekOfYear = nowDate.get(WeekFields.ISO.weekOfWeekBasedYear())
        val amPm = if (current.use24Hour) {
            "24H"
        } else if (nowTime.hour < 12) {
            "AM"
        } else {
            "PM"
        }

        _uiState.update {
            it.copy(
                tubes = computedTubes,
                localDateText = nowDate.format(isoDateFormatter),
                fullDateReadable = nowDate.format(dateDisplayFormatter),
                dayOfYear = nowDate.dayOfYear,
                weekOfYear = weekOfYear,
                amPmLabel = amPm,
                stopwatchRunning = stopwatchEngine.isRunning,
                stopwatchElapsedMillis = stopwatchEngine.elapsedMillis(),
                stopwatchLaps = stopwatchEngine.laps,
                timerRunning = timerSnap.isRunning,
                timerAlarmRinging = timerSnap.isAlarmRinging,
                timerRemainingMillis = liveTimerRemaining,
                timerConfiguredMillis = timerSnap.configuredDurationMillis
            )
        }
    }

    fun selectMode(mode: ClockMode) {
        if (_uiState.value.mode == mode) return
        haptics.click()
        val previousTubes = _uiState.value.tubes

        shakeShiftJob?.cancel()
        shakeShiftJob = null

        if (mode == ClockMode.TIMER && TimerRuntimeStore.snapshot.value.isAlarmRinging) {
            _uiState.update {
                it.copy(
                    mode = mode,
                    isShifting = true
                )
            }
            startTimerAlarmShiftLoop(entryFromTubes = previousTubes)
            return
        }

        alarmShiftJob?.cancel()
        alarmShiftJob = null

        val resumeLockFrom = (0..7).firstOrNull {
            tubeIsRolling[it] || tubeSettledMode[it] != mode
        } ?: 8

        if (resumeLockFrom in 1..7) {
            for (idx in resumeLockFrom until 8) {
                tubeIsRolling[idx] = true
                tubeSettledMode[idx] = null
            }
            _uiState.update {
                it.copy(
                    mode = mode,
                    isShifting = true
                )
            }
            triggerShiftTransition(startLockIndex = resumeLockFrom)
        } else {
            tubeIsRolling.fill(true)
            tubeSettledMode.fill(null)
            val initialRoll = List(8) {
                NixieTubeState(digit = ('0'..'9').random(Random), dotStyle = NixieDotStyle.NONE)
            }
            overrideTubes = initialRoll
            _uiState.update {
                it.copy(
                    mode = mode,
                    isShifting = true,
                    tubes = initialRoll
                )
            }
            triggerShiftTransition(startLockIndex = 0)
        }
    }

    fun onShakeStateChanged(shaking: Boolean) {
        isPhoneShaking = shaking
        if (shaking) {
            val isTimerAlarm = _uiState.value.mode == ClockMode.TIMER &&
                TimerRuntimeStore.snapshot.value.isAlarmRinging
            if (!isTimerAlarm && shakeShiftJob?.isActive != true) {
                startShakeShiftLoop()
            }
        }
    }

    private fun startShakeShiftLoop() {
        shiftJob?.cancel()
        shakeShiftJob?.cancel()
        haptics.click()
        shakeShiftJob = viewModelScope.launch {
            do {
                tubeIsRolling.fill(true)
                tubeSettledMode.fill(null)
                var step = 0
                while (isActive && isPhoneShaking) {
                    if (_uiState.value.mode == ClockMode.TIMER &&
                        TimerRuntimeStore.snapshot.value.isAlarmRinging
                    ) {
                        return@launch
                    }
                    _uiState.update { it.copy(isShifting = true) }
                    overrideTubes = List(8) {
                        NixieTubeState(
                            digit = ('0'..'9').random(Random),
                            dotStyle = NixieDotStyle.NONE,
                            dotAlpha = 1f
                        )
                    }
                    if (step % 5 == 0) {
                        haptics.tick()
                    }
                    step++
                    refreshDisplayState()
                    delay(ROLL_FRAME_MS)
                }

                // Smooth left-to-right settle matching tab-switching transition
                for (lockIndex in 0 until 8) {
                    if (!isActive || isPhoneShaking || shiftJob?.isActive == true ||
                        (_uiState.value.mode == ClockMode.TIMER && TimerRuntimeStore.snapshot.value.isAlarmRinging)
                    ) {
                        break
                    }
                    tubeIsRolling[lockIndex] = false
                    tubeSettledMode[lockIndex] = _uiState.value.mode
                    repeat(FRAMES_PER_TUBE_STEP) { frame ->
                        if (!isActive || isPhoneShaking || shiftJob?.isActive == true ||
                            (_uiState.value.mode == ClockMode.TIMER && TimerRuntimeStore.snapshot.value.isAlarmRinging)
                        ) {
                            return@repeat
                        }
                        val liveTarget = computeLiveTubesForCurrentMode()
                        overrideTubes = List(8) { index ->
                            if (!tubeIsRolling[index]) {
                                liveTarget[index]
                            } else {
                                NixieTubeState(
                                    digit = ('0'..'9').random(Random),
                                    dotStyle = NixieDotStyle.NONE,
                                    dotAlpha = 1f
                                )
                            }
                        }
                        if (frame == 0 && lockIndex % 2 == 1) {
                            haptics.tick()
                        }
                        refreshDisplayState()
                        delay(ROLL_FRAME_MS)
                    }
                }
            } while (isActive && isPhoneShaking)

            if (shiftJob?.isActive != true &&
                !(_uiState.value.mode == ClockMode.TIMER && TimerRuntimeStore.snapshot.value.isAlarmRinging)
            ) {
                tubeIsRolling.fill(false)
                tubeSettledMode.fill(_uiState.value.mode)
                overrideTubes = null
                _uiState.update { it.copy(isShifting = false) }
                refreshDisplayState()
            }
        }
    }

    private fun triggerShiftTransition(startLockIndex: Int = 0) {
        shiftJob?.cancel()
        shiftJob = viewModelScope.launch {
            _uiState.update { it.copy(isShifting = true) }

            if (startLockIndex == 0) {
                tubeIsRolling.fill(true)
                tubeSettledMode.fill(null)

                // Initial full roll before locking tubes
                repeat(10) { step ->
                    overrideTubes = List(8) {
                        NixieTubeState(
                            digit = ('0'..'9').random(Random),
                            dotStyle = NixieDotStyle.NONE,
                            dotAlpha = 1f
                        )
                    }
                    if (step % 2 == 0) {
                        haptics.tick()
                    }
                    refreshDisplayState()
                    delay(ROLL_FRAME_MS)
                }
            }

            // Lock tubes sequentially left to right starting from startLockIndex
            for (lockIndex in startLockIndex until 8) {
                tubeIsRolling[lockIndex] = false
                tubeSettledMode[lockIndex] = _uiState.value.mode
                repeat(FRAMES_PER_TUBE_STEP) { frame ->
                    val resolvedTarget = computeLiveTubesForCurrentMode()
                    overrideTubes = List(8) { index ->
                        if (!tubeIsRolling[index]) {
                            resolvedTarget[index]
                        } else {
                            NixieTubeState(
                                digit = ('0'..'9').random(Random),
                                dotStyle = NixieDotStyle.NONE,
                                dotAlpha = 1f
                            )
                        }
                    }
                    if (frame == 0 && lockIndex % 2 == 1) {
                        haptics.tick()
                    }
                    refreshDisplayState()
                    delay(ROLL_FRAME_MS)
                }
            }

            tubeIsRolling.fill(false)
            tubeSettledMode.fill(_uiState.value.mode)
            overrideTubes = null
            _uiState.update { it.copy(isShifting = false) }
            refreshDisplayState()

            if (_uiState.value.mode == ClockMode.TIMER &&
                TimerRuntimeStore.snapshot.value.isAlarmRinging &&
                alarmShiftJob?.isActive != true
            ) {
                startTimerAlarmShiftLoop(entryFromTubes = _uiState.value.tubes)
            }
        }
    }

    private fun startTimerAlarmShiftLoop(entryFromTubes: List<NixieTubeState>? = null) {
        shiftJob?.cancel()
        shakeShiftJob?.cancel()
        shakeShiftJob = null
        alarmShiftJob?.cancel()
        alarmShiftJob = viewModelScope.launch {
            val baseTubes = entryFromTubes ?: TubeFormatter.formatTimer(0L, 1f)

            // Phase 1: Entry wave from the rightmost non-rolling tube down to tube 0
            val rightmostSettled = (7 downTo 0).firstOrNull { !tubeIsRolling[it] } ?: -1
            if (rightmostSettled >= 0) {
                for (wavePos in rightmostSettled downTo 0) {
                    if (!isActive || !TimerRuntimeStore.snapshot.value.isAlarmRinging || _uiState.value.mode != ClockMode.TIMER) {
                        break
                    }
                    tubeIsRolling[wavePos] = true
                    tubeSettledMode[wavePos] = null
                    repeat(FRAMES_PER_TUBE_STEP) {
                        if (!isActive || !TimerRuntimeStore.snapshot.value.isAlarmRinging || _uiState.value.mode != ClockMode.TIMER) {
                            return@repeat
                        }
                        _uiState.update { it.copy(isShifting = true) }
                        overrideTubes = List(8) { index ->
                            if (tubeIsRolling[index]) {
                                NixieTubeState(
                                    digit = ('0'..'9').random(Random),
                                    dotStyle = NixieDotStyle.NONE,
                                    dotAlpha = 1f
                                )
                            } else {
                                baseTubes[index]
                            }
                        }
                        refreshDisplayState()
                        delay(ROLL_FRAME_MS)
                    }
                }
            }

            // Phase 2: Continuous uninterrupted roll across all 8 tubes until Stop Alarm is clicked
            if (isActive && TimerRuntimeStore.snapshot.value.isAlarmRinging && _uiState.value.mode == ClockMode.TIMER) {
                tubeIsRolling.fill(true)
                tubeSettledMode.fill(null)
            }
            while (isActive && TimerRuntimeStore.snapshot.value.isAlarmRinging && _uiState.value.mode == ClockMode.TIMER) {
                if (shiftJob?.isActive == true) {
                    delay(80L)
                    continue
                }
                _uiState.update { it.copy(isShifting = true) }
                overrideTubes = List(8) {
                    NixieTubeState(
                        digit = ('0'..'9').random(Random),
                        dotStyle = NixieDotStyle.NONE,
                        dotAlpha = 1f
                    )
                }
                refreshDisplayState()
                delay(ROLL_FRAME_MS)
            }

            // Phase 3: Gradual left-to-right settle into initial configured duration when alarm is stopped
            if (isActive && !TimerRuntimeStore.snapshot.value.isAlarmRinging && _uiState.value.mode == ClockMode.TIMER && shiftJob?.isActive != true) {
                val targetTubes = TubeFormatter.formatTimer(
                    TimerRuntimeStore.engine.configuredDurationMillis,
                    1f
                )
                val startSettle = (0..7).firstOrNull {
                    tubeIsRolling[it] || _uiState.value.tubes.getOrNull(it) != targetTubes[it]
                } ?: 8
                for (idx in startSettle until 8) {
                    tubeIsRolling[idx] = true
                    tubeSettledMode[idx] = null
                }
                _uiState.update { it.copy(isShifting = true) }
                for (lockIndex in startSettle until 8) {
                    tubeIsRolling[lockIndex] = false
                    tubeSettledMode[lockIndex] = ClockMode.TIMER
                    repeat(FRAMES_PER_TUBE_STEP) { frame ->
                        if (!isActive || _uiState.value.mode != ClockMode.TIMER || shiftJob?.isActive == true) {
                            return@repeat
                        }
                        overrideTubes = List(8) { index ->
                            if (!tubeIsRolling[index]) {
                                targetTubes[index]
                            } else {
                                NixieTubeState(
                                    digit = ('0'..'9').random(Random),
                                    dotStyle = NixieDotStyle.NONE,
                                    dotAlpha = 1f
                                )
                            }
                        }
                        if (frame == 0 && lockIndex % 2 == 1) {
                            haptics.tick()
                        }
                        refreshDisplayState()
                        delay(ROLL_FRAME_MS)
                    }
                }
            }

            if (shiftJob?.isActive != true && _uiState.value.mode == ClockMode.TIMER) {
                tubeIsRolling.fill(false)
                tubeSettledMode.fill(ClockMode.TIMER)
                overrideTubes = null
                _uiState.update { it.copy(isShifting = false) }
                refreshDisplayState()
            }
        }
    }

    private fun computeLiveTubesForCurrentMode(): List<NixieTubeState> {
        val current = _uiState.value
        val nowTime = LocalTime.now()
        val nowDate = LocalDate.now()
        val dotAlpha = if (current.pulseClockDots) {
            if (nowTime.nano < 550_000_000) 1f else 0.25f
        } else {
            1f
        }
        return when (current.mode) {
            ClockMode.CLOCK -> {
                val displayHour = if (current.use24Hour) nowTime.hour else ((nowTime.hour % 12).let { if (it == 0) 12 else it })
                TubeFormatter.formatClock(displayHour, nowTime.minute, nowTime.second, dotAlpha)
            }
            ClockMode.DATE -> TubeFormatter.formatDate(nowDate.year, nowDate.monthValue, nowDate.dayOfMonth)
            ClockMode.STOPWATCH -> TubeFormatter.formatStopwatch(stopwatchEngine.elapsedMillis())
            ClockMode.TIMER -> TubeFormatter.formatTimer(TimerRuntimeStore.engine.remainingMillis(), 1f)
        }
    }

    fun toggle24Hour() {
        haptics.tick()
        _uiState.update { it.copy(use24Hour = !it.use24Hour) }
        if (_uiState.value.mode == ClockMode.CLOCK) {
            triggerHourFormatShift()
        } else {
            refreshDisplayState()
        }
    }

    private fun triggerHourFormatShift() {
        shiftJob?.cancel()
        tubeIsRolling[0] = true
        tubeIsRolling[1] = true
        tubeSettledMode[0] = null
        tubeSettledMode[1] = null
        val live = computeLiveTubesForCurrentMode()
        val initialPartial = live.mapIndexed { index, tube ->
            if (index < 2) {
                NixieTubeState(digit = ('0'..'9').random(Random), dotStyle = NixieDotStyle.NONE)
            } else {
                tube
            }
        }
        overrideTubes = initialPartial
        _uiState.update { it.copy(isShifting = true, tubes = initialPartial) }

        shiftJob = viewModelScope.launch {
            repeat(4) { step ->
                val liveNow = computeLiveTubesForCurrentModeWithCurrentDot()
                overrideTubes = liveNow.mapIndexed { index, tube ->
                    if (index < 2) {
                        NixieTubeState(digit = ('0'..'9').random(Random), dotStyle = NixieDotStyle.NONE)
                    } else {
                        tube
                    }
                }
                if (step % 2 == 0) {
                    haptics.tick()
                }
                refreshDisplayState()
                delay(ROLL_FRAME_MS)
            }

            tubeIsRolling[0] = false
            tubeSettledMode[0] = ClockMode.CLOCK
            repeat(3) { step ->
                val liveNow = computeLiveTubesForCurrentModeWithCurrentDot()
                overrideTubes = liveNow.mapIndexed { index, tube ->
                    if (index == 1) {
                        NixieTubeState(digit = ('0'..'9').random(Random), dotStyle = NixieDotStyle.NONE)
                    } else {
                        tube
                    }
                }
                if (step == 0) {
                    haptics.tick()
                }
                refreshDisplayState()
                delay(ROLL_FRAME_MS)
            }

            tubeIsRolling[1] = false
            tubeSettledMode[1] = ClockMode.CLOCK
            overrideTubes = null
            _uiState.update { it.copy(isShifting = false) }
            refreshDisplayState()
        }
    }

    private fun computeLiveTubesForCurrentModeWithCurrentDot(): List<NixieTubeState> {
        val current = _uiState.value
        val nowTime = LocalTime.now()
        val dotAlpha = if (current.pulseClockDots) {
            if (nowTime.nano < 550_000_000) 1f else 0.25f
        } else {
            1f
        }
        val displayHour = if (current.use24Hour) {
            nowTime.hour
        } else {
            val h12 = nowTime.hour % 12
            if (h12 == 0) 12 else h12
        }
        return TubeFormatter.formatClock(displayHour, nowTime.minute, nowTime.second, dotAlpha)
    }

    fun togglePulseClockDots() {
        haptics.tick()
        _uiState.update { it.copy(pulseClockDots = !it.pulseClockDots) }
        refreshDisplayState()
    }

    fun toggleKeepScreenOn() {
        haptics.tick()
        _uiState.update { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    // Stopwatch controls
    fun toggleStopwatch() {
        haptics.click()
        stopwatchEngine.toggle()
        refreshDisplayState()
    }

    fun lapStopwatch() {
        if (stopwatchEngine.lap() != null) {
            haptics.tick()
            refreshDisplayState()
        }
    }

    fun resetStopwatch() {
        haptics.click()
        stopwatchEngine.reset()
        refreshDisplayState()
    }

    // Timer controls
    fun setTimerPresetSeconds(totalSeconds: Long) {
        if (TimerRuntimeStore.engine.isRunning) return
        haptics.tick()
        val hours = (totalSeconds / 3600L).toInt()
        val minutes = ((totalSeconds % 3600L) / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        TimerRuntimeStore.engine.setDuration(hours, minutes, seconds)
        TimerRuntimeStore.publish(isAlarmRinging = false)
        refreshDisplayState()
    }

    fun adjustTimerSeconds(deltaSeconds: Long) {
        if (TimerRuntimeStore.engine.isRunning) return
        haptics.tick()
        TimerRuntimeStore.engine.adjustDuration(deltaSeconds)
        TimerRuntimeStore.publish(isAlarmRinging = false)
        refreshDisplayState()
    }

    fun toggleTimer(context: Context) {
        haptics.click()
        val snap = TimerRuntimeStore.snapshot.value
        when {
            snap.isAlarmRinging -> {
                TimerRuntimeStore.engine.dismissAlarm()
                TimerRuntimeStore.publish(isAlarmRinging = false)
                TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_STOP_ALARM)
            }
            snap.isRunning -> TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_PAUSE)
            else -> TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_START)
        }
    }

    fun resetTimer(context: Context) {
        haptics.click()
        if (TimerRuntimeStore.snapshot.value.isAlarmRinging) {
            TimerRuntimeStore.engine.reset()
            TimerRuntimeStore.publish(isAlarmRinging = false)
        }
        TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_RESET)
    }

    fun addOneMinuteToTimer(context: Context) {
        haptics.tick()
        TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_ADD_MINUTE)
    }

    fun stopTimerAlarm(context: Context) {
        haptics.click()
        TimerRuntimeStore.engine.dismissAlarm()
        TimerRuntimeStore.publish(isAlarmRinging = false)
        TimerForegroundService.dispatchAction(context, TimerForegroundService.ACTION_STOP_ALARM)
    }
}
