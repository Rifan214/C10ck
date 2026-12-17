package com.c10ck.app.ui.nixie

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c10ck.app.model.NixieDotStyle
import com.c10ck.app.model.NixieTubeState
import com.c10ck.app.ui.theme.NixieColors

@Composable
fun NixieTubeRack2D(
    tubes: List<NixieTubeState>,
    modifier: Modifier = Modifier,
    tubeSpacing: Dp = 4.dp,
    compactChassis: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "nixie_flicker")
    val flicker by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 160, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flicker_alpha"
    )

    val safeTubes = if (tubes.size == 8) tubes else List(8) { index ->
        tubes.getOrNull(index) ?: NixieTubeState()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compactChassis) 14.dp else 18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF080706),
                        Color(0xFF100C0A),
                        Color(0xFF0A0807)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = NixieColors.OutlineSubtle.copy(alpha = 0.7f),
                shape = RoundedCornerShape(if (compactChassis) 14.dp else 18.dp)
            )
            .padding(
                horizontal = if (compactChassis) 6.dp else 10.dp,
                vertical = if (compactChassis) 8.dp else 12.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tubeSpacing),
            verticalAlignment = Alignment.Bottom
        ) {
            safeTubes.forEach { tubeState ->
                NixieTube(
                    state = tubeState,
                    flickerFactor = flicker,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.45f)
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compactChassis) 4.dp else 6.dp))

        // Brushed dark metal chassis mounting bar with rivets
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compactChassis) 10.dp else 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF28201B),
                            Color(0xFF15110E),
                            Color(0xFF0D0A09)
                        )
                    )
                )
                .border(
                    width = 0.7.dp,
                    color = Color(0xFF3E3027),
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChassisScrew()
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    safeTubes.forEach { state ->
                        val isLit = state.digit != null ||
                            (state.dotStyle != NixieDotStyle.NONE && state.dotAlpha > 0.15f)
                        Box(
                            modifier = Modifier
                                .size(width = 12.dp, height = 3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isLit) {
                                        NixieColors.NeonAmber.copy(alpha = 0.48f)
                                    } else {
                                        Color(0xFF1D1815)
                                    }
                                )
                        )
                    }
                }
                ChassisScrew()
            }
        }
    }
}

@Composable
private fun ChassisScrew() {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(Color(0xFF473A32))
            .border(0.6.dp, Color(0xFF1B1511), CircleShape)
    )
}

@Composable
fun NixieTube(
    state: NixieTubeState,
    flickerFactor: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val glassLeft = w * 0.08f
        val glassRight = w * 0.92f
        val glassTop = h * 0.06f
        val glassBottom = h * 0.85f
        val glassWidth = glassRight - glassLeft
        val glassHeight = glassBottom - glassTop

        // Top exhaust tip of IN-14 glass envelope
        val tipPath = Path().apply {
            moveTo(w * 0.43f, glassTop + h * 0.015f)
            quadraticTo(w * 0.50f, h * 0.004f, w * 0.57f, glassTop + h * 0.015f)
            close()
        }
        drawPath(tipPath, color = Color(0xFF28201B))

        // Main glass envelope path
        val glassPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(glassLeft, glassTop, glassRight, glassBottom),
                    topLeft = CornerRadius(glassWidth * 0.46f, glassWidth * 0.46f),
                    topRight = CornerRadius(glassWidth * 0.46f, glassWidth * 0.46f),
                    bottomLeft = CornerRadius(glassWidth * 0.14f, glassWidth * 0.14f),
                    bottomRight = CornerRadius(glassWidth * 0.14f, glassWidth * 0.14f)
                )
            )
        }

        val hasLitDigit = state.digit != null
        val hasLitDot = state.dotStyle != NixieDotStyle.NONE && state.dotAlpha > 0.02f
        val isTubeLit = hasLitDigit || hasLitDot

        // Dark interior glass backing
        drawPath(
            path = glassPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF130E0C),
                    Color(0xFF0A0807),
                    Color(0xFF120C0A)
                ),
                startY = glassTop,
                endY = glassBottom
            )
        )

        clipPath(glassPath) {
            // Warm internal bounce glow when active
            if (isTubeLit) {
                val glowStrength = (if (hasLitDigit) 0.34f else 0.20f * state.dotAlpha) * flickerFactor
                val glowCenter = if (!hasLitDigit && state.dotStyle == NixieDotStyle.CENTER_LOWER) {
                    Offset(w * 0.50f, glassTop + glassHeight * 0.78f)
                } else {
                    Offset(w * 0.50f, glassTop + glassHeight * 0.52f)
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NixieColors.NeonAmber.copy(alpha = glowStrength),
                            NixieColors.NeonRedOrange.copy(alpha = glowStrength * 0.35f),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glassHeight * 0.65f
                    ),
                    center = glowCenter,
                    radius = glassHeight * 0.65f
                )
            }

            // Digit bounding box inside tube
            val digitRect = Rect(
                left = glassLeft + glassWidth * 0.13f,
                top = glassTop + glassHeight * 0.15f,
                right = glassRight - glassWidth * 0.13f,
                bottom = glassTop + glassHeight * 0.86f
            )

            // Physical 10-cathode IN-14 stack (back to front):
            // each digit keeps the exact same wire shape and position whether unlit or lit.
            val cathodeStackOrder = listOf('3', '8', '9', '4', '0', '5', '7', '2', '6', '1')
            val activeLayerIndex = state.digit?.let { cathodeStackOrder.indexOf(it) } ?: -1

            // Internal decimal dot pin position (same location unlit & lit)
            val centerLowerDotCenter = Offset(
                x = w * 0.50f,
                y = digitRect.bottom - glassHeight * 0.02f
            )
            val rightDotCenter = Offset(
                x = glassRight - glassWidth * 0.14f,
                y = digitRect.bottom - glassHeight * 0.02f
            )

            // Dim unlit internal decimal dot pin
            drawCircle(
                color = Color(0xFF3E3028).copy(alpha = 0.24f),
                radius = (glassWidth * 0.052f).coerceAtLeast(1.3f),
                center = centerLowerDotCenter
            )
            if (state.dotStyle == NixieDotStyle.RIGHT) {
                drawCircle(
                    color = Color(0xFF3E3028).copy(alpha = 0.24f),
                    radius = (glassWidth * 0.052f).coerceAtLeast(1.3f),
                    center = rightDotCenter
                )
            }

            // Draw all 10 cathodes back-to-front at their fixed 2D position
            cathodeStackOrder.forEachIndexed { layerIndex, digitChar ->
                val cathodePath = NixieDigitPaths.buildDigitPath(digitChar, digitRect)
                if (digitChar == state.digit) {
                    drawNeonPath(
                        path = cathodePath,
                        baseWidth = glassWidth * 0.085f,
                        alpha = flickerFactor
                    )
                } else {
                    val unlitAlpha = if (activeLayerIndex >= 0 && layerIndex > activeLayerIndex) {
                        0.10f
                    } else {
                        0.14f
                    }
                    drawPath(
                        path = cathodePath,
                        color = Color(0xFF3E3028).copy(alpha = unlitAlpha),
                        style = Stroke(
                            width = (glassWidth * 0.032f).coerceAtLeast(0.9f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // Active internal decimal dot cathode
            if (hasLitDot) {
                val dotCenter = when (state.dotStyle) {
                    NixieDotStyle.RIGHT -> rightDotCenter
                    NixieDotStyle.CENTER_LOWER -> centerLowerDotCenter
                    NixieDotStyle.NONE -> Offset.Zero
                }
                if (state.dotStyle != NixieDotStyle.NONE) {
                    drawNeonDot(
                        center = dotCenter,
                        baseRadius = glassWidth * 0.068f,
                        alpha = state.dotAlpha.coerceIn(0f, 1f) * flickerFactor
                    )
                }
            }

            // Subtle hexagonal/diagonal anode mesh inside the tube
            drawAnodeMesh(
                left = glassLeft,
                top = glassTop,
                right = glassRight,
                bottom = glassBottom,
                step = (glassWidth * 0.17f).coerceAtLeast(4f)
            )

            // Vertical curved glass highlights
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.20f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.14f)
                    ),
                    startY = glassTop,
                    endY = glassBottom
                ),
                start = Offset(glassLeft + glassWidth * 0.13f, glassTop + glassHeight * 0.10f),
                end = Offset(glassLeft + glassWidth * 0.13f, glassBottom - glassHeight * 0.06f),
                strokeWidth = (glassWidth * 0.06f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(glassRight - glassWidth * 0.11f, glassTop + glassHeight * 0.14f),
                end = Offset(glassRight - glassWidth * 0.11f, glassBottom - glassHeight * 0.08f),
                strokeWidth = (glassWidth * 0.03f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
        }

        // Glass rim border
        drawPath(
            path = glassPath,
            color = if (isTubeLit) {
                Color(0xFF6B3E22).copy(alpha = 0.85f)
            } else {
                Color(0xFF3A2C24).copy(alpha = 0.7f)
            },
            style = Stroke(width = (w * 0.025f).coerceAtLeast(1f))
        )

        // Ceramic/metal socket base with pin ribs
        val baseTop = glassBottom - h * 0.01f
        val baseRect = Rect(
            left = glassLeft - w * 0.02f,
            top = baseTop,
            right = glassRight + w * 0.02f,
            bottom = h * 0.96f
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF34271F),
                    Color(0xFF1A1310),
                    Color(0xFF0E0B09)
                ),
                startY = baseRect.top,
                endY = baseRect.bottom
            ),
            topLeft = baseRect.topLeft,
            size = baseRect.size,
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )

        // Small metallic pin prongs at the bottom
        val pinCount = 4
        val pinSpan = baseRect.width * 0.64f
        val pinStart = baseRect.left + baseRect.width * 0.18f
        for (i in 0 until pinCount) {
            val px = pinStart + (pinSpan * i / (pinCount - 1))
            drawLine(
                color = Color(0xFF756050),
                start = Offset(px, baseRect.bottom - h * 0.01f),
                end = Offset(px, h * 0.995f),
                strokeWidth = (w * 0.03f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawNeonPath(
    path: Path,
    baseWidth: Float,
    alpha: Float
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    // Outer deep orange aura
    drawPath(
        path = path,
        color = NixieColors.NeonRedOrange.copy(alpha = 0.22f * safeAlpha),
        style = Stroke(width = baseWidth * 3.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Mid amber bloom
    drawPath(
        path = path,
        color = NixieColors.NeonAmber.copy(alpha = 0.48f * safeAlpha),
        style = Stroke(width = baseWidth * 1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Crisp glowing orange filament
    drawPath(
        path = path,
        color = NixieColors.NeonAmberLight.copy(alpha = 0.92f * safeAlpha),
        style = Stroke(width = baseWidth * 1.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Hot cream-white inner core
    drawPath(
        path = path,
        color = NixieColors.NeonCore.copy(alpha = 0.98f * safeAlpha),
        style = Stroke(width = (baseWidth * 0.46f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawNeonDot(
    center: Offset,
    baseRadius: Float,
    alpha: Float
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                NixieColors.NeonAmber.copy(alpha = 0.65f * safeAlpha),
                NixieColors.NeonRedOrange.copy(alpha = 0.28f * safeAlpha),
                Color.Transparent
            ),
            center = center,
            radius = baseRadius * 3.6f
        ),
        center = center,
        radius = baseRadius * 3.6f
    )
    drawCircle(
        color = NixieColors.NeonAmberLight.copy(alpha = 0.94f * safeAlpha),
        radius = baseRadius * 1.25f,
        center = center
    )
    drawCircle(
        color = NixieColors.NeonCore.copy(alpha = 0.98f * safeAlpha),
        radius = (baseRadius * 0.62f).coerceAtLeast(1.2f),
        center = center
    )
}

private fun DrawScope.drawAnodeMesh(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    step: Float
) {
    val meshColor = Color(0xFF211A16).copy(alpha = 0.36f)
    val gridStep = (step * 0.72f).coerceAtLeast(3.5f)
    var x = left + gridStep * 0.5f
    while (x < right) {
        drawLine(
            color = meshColor,
            start = Offset(x, top),
            end = Offset(x, bottom),
            strokeWidth = 0.85f
        )
        x += gridStep
    }
    var y = top + gridStep * 0.5f
    while (y < bottom) {
        drawLine(
            color = meshColor,
            start = Offset(left, y),
            end = Offset(right, y),
            strokeWidth = 0.85f
        )
        y += gridStep
    }
}
