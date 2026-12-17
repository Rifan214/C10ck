package com.c10ck.app.ui.nixie

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/**
 * Generates normalized [0..1, 0..1] wire-filament paths styled closely after
 * authentic IN-14 Nixie tube cathodes.
 */
object NixieDigitPaths {

    fun buildDigitPath(digit: Char, bounds: Rect): Path {
        val w = bounds.width
        val h = bounds.height
        val x0 = bounds.left
        val y0 = bounds.top

        fun px(nx: Float) = x0 + nx * w
        fun py(ny: Float) = y0 + ny * h

        val path = Path()
        when (digit) {
            '0' -> {
                path.addOval(
                    Rect(
                        left = px(0.12f),
                        top = py(0.04f),
                        right = px(0.88f),
                        bottom = py(0.96f)
                    )
                )
            }

            '1' -> {
                path.moveTo(px(0.28f), py(0.19f))
                path.lineTo(px(0.52f), py(0.04f))
                path.lineTo(px(0.52f), py(0.96f))
            }

            '2' -> {
                val topLoop = Rect(px(0.14f), py(0.04f), px(0.86f), py(0.52f))
                path.arcTo(
                    rect = topLoop,
                    startAngleDegrees = 185f,
                    sweepAngleDegrees = 200f,
                    forceMoveTo = true
                )
                path.lineTo(px(0.12f), py(0.96f))
                path.lineTo(px(0.88f), py(0.96f))
            }

            '3' -> {
                path.moveTo(px(0.16f), py(0.05f))
                path.lineTo(px(0.84f), py(0.05f))
                path.lineTo(px(0.46f), py(0.45f))
                val bottomLoop = Rect(px(0.12f), py(0.45f), px(0.88f), py(0.96f))
                path.arcTo(
                    rect = bottomLoop,
                    startAngleDegrees = 265f,
                    sweepAngleDegrees = 275f,
                    forceMoveTo = false
                )
            }

            '4' -> {
                path.moveTo(px(0.66f), py(0.96f))
                path.lineTo(px(0.66f), py(0.04f))
                path.lineTo(px(0.10f), py(0.72f))
                path.lineTo(px(0.90f), py(0.72f))
            }

            '5' -> {
                path.moveTo(px(0.85f), py(0.05f))
                path.lineTo(px(0.28f), py(0.05f))
                path.lineTo(px(0.19f), py(0.53f))
                val bottomBowl = Rect(px(0.12f), py(0.46f), px(0.88f), py(0.96f))
                path.arcTo(
                    rect = bottomBowl,
                    startAngleDegrees = 220f,
                    sweepAngleDegrees = 320f,
                    forceMoveTo = false
                )
            }

            '6' -> {
                path.addOval(
                    Rect(
                        left = px(0.12f),
                        top = py(0.48f),
                        right = px(0.88f),
                        bottom = py(0.96f)
                    )
                )
                path.moveTo(px(0.65f), py(0.04f))
                path.lineTo(px(0.15f), py(0.64f))
            }

            '7' -> {
                path.moveTo(px(0.12f), py(0.05f))
                path.lineTo(px(0.88f), py(0.05f))
                path.lineTo(px(0.34f), py(0.96f))
            }

            '8' -> {
                path.addOval(
                    Rect(
                        left = px(0.18f),
                        top = py(0.04f),
                        right = px(0.82f),
                        bottom = py(0.48f)
                    )
                )
                path.addOval(
                    Rect(
                        left = px(0.12f),
                        top = py(0.48f),
                        right = px(0.88f),
                        bottom = py(0.96f)
                    )
                )
            }

            '9' -> {
                path.addOval(
                    Rect(
                        left = px(0.12f),
                        top = py(0.04f),
                        right = px(0.88f),
                        bottom = py(0.52f)
                    )
                )
                path.moveTo(px(0.85f), py(0.36f))
                path.lineTo(px(0.35f), py(0.96f))
            }
        }
        return path
    }
}
