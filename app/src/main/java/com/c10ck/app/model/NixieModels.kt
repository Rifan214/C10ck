package com.c10ck.app.model

import kotlin.math.ceil

enum class ClockMode(val label: String, val telemetryFormat: String) {
    CLOCK("CLOCK", "HH.MM.SS"),
    DATE("DATE", "YYYYMMDD"),
    STOPWATCH("STOPWATCH", "MM.SS.MS"),
    TIMER("TIMER", "MM.SS.MS")
}

enum class NixieDotStyle {
    NONE,
    RIGHT,
    CENTER_LOWER
}

data class NixieTubeState(
    val digit: Char? = null,
    val dotStyle: NixieDotStyle = NixieDotStyle.NONE,
    val dotAlpha: Float = 1f
)

data class LapEntry(
    val index: Int,
    val lapMillis: Long,
    val totalMillis: Long
)

object TubeFormatter {

    fun formatClock(
        hour: Int,
        minute: Int,
        second: Int,
        dotAlpha: Float = 1f
    ): List<NixieTubeState> {
        val h = hour.coerceIn(0, 99).toString().padStart(2, '0')
        val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
        val s = second.coerceIn(0, 59).toString().padStart(2, '0')
        return listOf(
            NixieTubeState(digit = h[0]),
            NixieTubeState(digit = h[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER, dotAlpha = dotAlpha),
            NixieTubeState(digit = m[0]),
            NixieTubeState(digit = m[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER, dotAlpha = dotAlpha),
            NixieTubeState(digit = s[0]),
            NixieTubeState(digit = s[1])
        )
    }

    fun formatDate(year: Int, month: Int, day: Int): List<NixieTubeState> {
        val y = year.coerceIn(0, 9999).toString().padStart(4, '0')
        val m = month.coerceIn(1, 99).toString().padStart(2, '0')
        val d = day.coerceIn(1, 99).toString().padStart(2, '0')
        return listOf(
            NixieTubeState(digit = y[0]),
            NixieTubeState(digit = y[1]),
            NixieTubeState(digit = y[2]),
            NixieTubeState(digit = y[3]),
            NixieTubeState(digit = m[0]),
            NixieTubeState(digit = m[1]),
            NixieTubeState(digit = d[0]),
            NixieTubeState(digit = d[1])
        )
    }

    fun formatStopwatch(elapsedMillis: Long): List<NixieTubeState> {
        val safeMillis = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safeMillis / 1000L
        val minutes = ((totalSeconds / 60L) % 100L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        val centis = ((safeMillis / 10L) % 100L).toInt()

        val m = minutes.toString().padStart(2, '0')
        val s = seconds.toString().padStart(2, '0')
        val c = centis.toString().padStart(2, '0')
        return listOf(
            NixieTubeState(digit = m[0]),
            NixieTubeState(digit = m[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER),
            NixieTubeState(digit = s[0]),
            NixieTubeState(digit = s[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER),
            NixieTubeState(digit = c[0]),
            NixieTubeState(digit = c[1])
        )
    }

    fun formatTimer(remainingMillis: Long, dotAlpha: Float = 1f): List<NixieTubeState> {
        val safeMillis = remainingMillis.coerceIn(0L, (99 * 60L + 59L) * 1000L + 990L)
        val totalSeconds = safeMillis / 1000L
        val minutes = (totalSeconds / 60L).coerceAtMost(99L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        val rawCentis = ((safeMillis / 10L) % 100L).toInt()
        val centis = if (safeMillis in 1L..9L) 1 else rawCentis

        val m = minutes.toString().padStart(2, '0')
        val s = seconds.toString().padStart(2, '0')
        val c = centis.toString().padStart(2, '0')
        return listOf(
            NixieTubeState(digit = m[0]),
            NixieTubeState(digit = m[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER, dotAlpha = dotAlpha),
            NixieTubeState(digit = s[0]),
            NixieTubeState(digit = s[1]),
            NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER, dotAlpha = dotAlpha),
            NixieTubeState(digit = c[0]),
            NixieTubeState(digit = c[1])
        )
    }

    fun formatCustomDigits(text: String): List<NixieTubeState> {
        val padded = text.take(8).padEnd(8, '0')
        return padded.map { ch ->
            when {
                ch in '0'..'9' -> NixieTubeState(digit = ch)
                ch == '.' -> NixieTubeState(digit = null, dotStyle = NixieDotStyle.CENTER_LOWER)
                else -> NixieTubeState(digit = null, dotStyle = NixieDotStyle.NONE)
            }
        }
    }

    fun formatMillisReadable(millis: Long): String {
        val safeMillis = millis.coerceAtLeast(0L)
        val totalSeconds = safeMillis / 1000L
        val minutes = (totalSeconds / 60L) % 100L
        val seconds = totalSeconds % 60L
        val centis = (safeMillis / 10L) % 100L
        return "%02d:%02d.%02d".format(minutes, seconds, centis)
    }

    fun formatTimerReadable(millis: Long): String {
        val safeMillis = millis.coerceIn(0L, (99 * 60L + 59L) * 1000L + 990L)
        val totalSeconds = safeMillis / 1000L
        val minutes = (totalSeconds / 60L).coerceAtMost(99L)
        val seconds = totalSeconds % 60L
        val rawCentis = (safeMillis / 10L) % 100L
        val centis = if (safeMillis in 1L..9L) 1L else rawCentis
        return "%02d:%02d.%02d".format(minutes, seconds, centis)
    }
}
