package com.c10ck.app

import com.c10ck.app.engine.StopwatchEngine
import com.c10ck.app.engine.TimerEngine
import com.c10ck.app.model.NixieDotStyle
import com.c10ck.app.model.TubeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NixieClockLogicTest {

    @Test
    fun formatDate_yyyyMmDd_hasEightDigitsWithNoDots() {
        val tubes = TubeFormatter.formatDate(2026, 12, 9)
        assertEquals(8, tubes.size)

        val expectedDigits = listOf('2', '0', '2', '6', '1', '2', '0', '9')
        assertEquals(expectedDigits, tubes.map { it.digit })
        assertTrue(tubes.all { it.dotStyle == NixieDotStyle.NONE })
    }

    @Test
    fun formatClock_hhMmSs_usesInternalCenterLowerDotsOnTubes2And5() {
        val tubes = TubeFormatter.formatClock(16, 3, 51, dotAlpha = 0.75f)
        assertEquals(8, tubes.size)

        val expectedDigits = listOf('1', '6', null, '0', '3', null, '5', '1')
        assertEquals(expectedDigits, tubes.map { it.digit })

        val expectedDots = listOf(
            NixieDotStyle.NONE,
            NixieDotStyle.NONE,
            NixieDotStyle.CENTER_LOWER,
            NixieDotStyle.NONE,
            NixieDotStyle.NONE,
            NixieDotStyle.CENTER_LOWER,
            NixieDotStyle.NONE,
            NixieDotStyle.NONE
        )
        assertEquals(expectedDots, tubes.map { it.dotStyle })
        assertEquals(0.75f, tubes[2].dotAlpha, 0.001f)
        assertEquals(0.75f, tubes[5].dotAlpha, 0.001f)
    }

    @Test
    fun formatStopwatch_mmSsCc_formatsCorrectly() {
        val elapsed = (3 * 60_000L) + (45 * 1000L) + 670L
        val tubes = TubeFormatter.formatStopwatch(elapsed)
        assertEquals(listOf('0', '3', null, '4', '5', null, '6', '7'), tubes.map { it.digit })
        assertEquals(NixieDotStyle.CENTER_LOWER, tubes[2].dotStyle)
        assertEquals(NixieDotStyle.CENTER_LOWER, tubes[5].dotStyle)
    }

    @Test
    fun formatTimer_mmSsMs_matchesStopwatchFormat() {
        val remaining = (5 * 60_000L) + (30 * 1000L) + 450L
        val tubes = TubeFormatter.formatTimer(remaining)
        assertEquals(listOf('0', '5', null, '3', '0', null, '4', '5'), tubes.map { it.digit })
        assertEquals(NixieDotStyle.CENTER_LOWER, tubes[2].dotStyle)
        assertEquals(NixieDotStyle.CENTER_LOWER, tubes[5].dotStyle)

        val oneMsTubes = TubeFormatter.formatTimer(1L)
        assertEquals(listOf('0', '0', null, '0', '0', null, '0', '1'), oneMsTubes.map { it.digit })

        val zeroTubes = TubeFormatter.formatTimer(0L)
        assertEquals(listOf('0', '0', null, '0', '0', null, '0', '0'), zeroTubes.map { it.digit })
    }

    @Test
    fun stopwatchEngine_tracksElapsedPauseResumeLapAndReset() {
        var fakeTime = 1000L
        val engine = StopwatchEngine(nowMillis = { fakeTime })

        assertNull(engine.lap())
        engine.start()
        fakeTime += 2500L
        assertEquals(2500L, engine.elapsedMillis())

        val lap1 = engine.lap()!!
        assertEquals(1, lap1.index)
        assertEquals(2500L, lap1.lapMillis)
        assertEquals(2500L, lap1.totalMillis)

        engine.pause()
        fakeTime += 5000L
        assertEquals(2500L, engine.elapsedMillis())

        engine.start()
        fakeTime += 1200L
        assertEquals(3700L, engine.elapsedMillis())

        val lap2 = engine.lap()!!
        assertEquals(2, lap2.index)
        assertEquals(1200L, lap2.lapMillis)
        assertEquals(3700L, lap2.totalMillis)

        engine.reset()
        assertFalse(engine.isRunning)
        assertEquals(0L, engine.elapsedMillis())
        assertTrue(engine.laps.isEmpty())
    }

    @Test
    fun timerEngine_tracksCountdownPauseAddAndCompletion() {
        var fakeTime = 10_000L
        val engine = TimerEngine(nowMillis = { fakeTime })

        engine.setDuration(hours = 0, minutes = 1, seconds = 30)
        assertEquals(90_000L, engine.remainingMillis())

        assertTrue(engine.start())
        fakeTime += 30_000L
        assertEquals(60_000L, engine.remainingMillis())
        assertFalse(engine.checkFinished())

        engine.pause()
        fakeTime += 20_000L
        assertEquals(60_000L, engine.remainingMillis())

        engine.addMillis(15_000L)
        assertEquals(75_000L, engine.remainingMillis())

        assertTrue(engine.start())
        fakeTime += 75_000L
        assertTrue(engine.checkFinished())
        assertEquals(0L, engine.remainingMillis())
        assertFalse(engine.isRunning)
        assertTrue(engine.isFinished)

        engine.reset()
        assertFalse(engine.isFinished)
        assertEquals(90_000L, engine.remainingMillis())
    }
}
