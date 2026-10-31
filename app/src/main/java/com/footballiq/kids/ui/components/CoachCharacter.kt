package com.footballiq.kids.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.footballiq.kids.core.theme.BallOrange
import com.footballiq.kids.core.theme.DeepNavy
import com.footballiq.kids.core.theme.GoalYellow
import com.footballiq.kids.core.theme.InkDark
import com.footballiq.kids.core.theme.LineWhite
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.PitchGreenDark
import com.footballiq.kids.core.theme.SkyBlue
import com.footballiq.kids.domain.motivation.CoachMood
import kotlin.math.sin

/**
 * P0-11: «نیما» — the virtual coach character, drawn 100% procedurally with
 * Compose Canvas (Character Design System: docs/p0-11/03).
 *
 * Why procedural instead of Rive/Lottie files: zero new libraries (mission
 * constraint), crisp at every density, fully animatable via parameters, and
 * Reduce-Motion support is the SAME code path (freeze the bob). No binary
 * assets, no memory spikes, no asset pipeline.
 *
 * Moods (docs/p0-11/03 §1): WELCOME (wave + smile), FOCUS (pointing), CHEER
 * (arms up + ball bounce), GUIDE (supportive, calm), REST (eyes closed),
 * THINK (hand on chin).
 *
 * Accessibility: contentDescription describes the mood; the infinite idle bob
 * and blinking are rendered ONLY when [animate] is true (the settings screen's
 * "animations" switch is passed down as [animate] by every caller).
 */
@Composable
fun CoachCharacter(
    mood: CoachMood,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    animate: Boolean = true,
) {
    // gentle idle bob: 1.2s sine loop (mission motion token) - frozen when !animate
    val bobT = rememberInfiniteTransition(label = "coach-bob")
    val bob by bobT.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "coach-bob-t",
    )
    // blink: every ~3.5s for 120ms
    val blinkT = rememberInfiniteTransition(label = "coach-blink")
    val blink by blinkT.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3500, easing = LinearEasing), RepeatMode.Restart),
        label = "coach-blink-t",
    )
    val cheering = mood == CoachMood.CHEER

    val description = when (mood) {
        CoachMood.WELCOME -> "کوچ نیما با خوش‌آمدگویی"
        CoachMood.FOCUS -> "کوچ نیما در حال توضیح تمرین"
        CoachMood.CHEER -> "کوچ نیما خوشحال از موفقیت تو"
        CoachMood.GUIDE -> "کوچ نیما راهنمایی می‌کند"
        CoachMood.REST -> "کوچ نیما پیشنهاد استراحت می‌دهد"
        CoachMood.THINK -> "کوچ نیما به تمرین بعدی فکر می‌کند"
    }

    androidx.compose.foundation.layout.Box(
        modifier = modifier.size(size).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val phase = if (animate) bob else 0f
            val bobOffset = (sin(phase * 2f * Math.PI).toFloat()) * this.size.height * 0.02f
            val blinkPhase = if (animate) blink else 0f
            val eyesClosed = mood == CoachMood.REST || (blinkPhase in 0.93f..1f)
            val cheerJump = if (cheering && animate) {
                (sin(phase * 4f * Math.PI).toFloat().coerceAtLeast(0f)) * this.size.height * 0.04f
            } else 0f

            translate(left = 0f, top = bobOffset - cheerJump) {
                drawCoach(mood, eyesClosed)
            }
            if (cheering && animate) {
                drawBallArc(phase)
            } else {
                drawBallAtRest()
            }
        }
    }
}

private fun DrawScope.drawCoach(mood: CoachMood, eyesClosed: Boolean) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    // ---- body: academy shirt ----
    val bodyTop = h * 0.52f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(SkyBlue, Color(0xFF0288D1))),
        topLeft = Offset(cx - w * 0.22f, bodyTop),
        size = Size(w * 0.44f, h * 0.40f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f, w * 0.10f),
    )
    // shirt stripes (academy identity)
    for (i in -1..1) {
        drawRect(
            color = LineWhite.copy(alpha = 0.85f),
            topLeft = Offset(cx + i * w * 0.075f - w * 0.012f, bodyTop),
            size = Size(w * 0.024f, h * 0.34f),
        )
    }
    // collar
    drawCircle(
        color = LineWhite,
        radius = w * 0.03f,
        center = Offset(cx, bodyTop + h * 0.02f),
    )

    // ---- arms (mood dependent) ----
    val shoulderY = bodyTop + h * 0.08f
    when (mood) {
        CoachMood.CHEER -> {
            // both arms up
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.34f, bodyTop - h * 0.14f), w)
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.34f, bodyTop - h * 0.14f), w)
        }
        CoachMood.FOCUS -> {
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.28f, bodyTop + h * 0.22f), w)
            // pointing arm toward the technique card
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.36f, shoulderY - h * 0.05f), w)
        }
        CoachMood.THINK -> {
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.28f, bodyTop + h * 0.22f), w)
            // hand on chin
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.10f, h * 0.42f), w)
        }
        CoachMood.WELCOME -> {
            // one arm waving, one resting
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.34f, shoulderY - h * 0.09f), w)
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.28f, bodyTop + h * 0.22f), w)
        }
        CoachMood.GUIDE -> {
            // supportive open palm
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.30f, shoulderY + h * 0.05f), w)
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.30f, shoulderY + h * 0.05f), w)
        }
        CoachMood.REST -> {
            drawArm(Offset(cx - w * 0.20f, shoulderY), Offset(cx - w * 0.24f, bodyTop + h * 0.26f), w)
            drawArm(Offset(cx + w * 0.20f, shoulderY), Offset(cx + w * 0.24f, bodyTop + h * 0.26f), w)
        }
    }

    // ---- head ----
    val headR = w * 0.17f
    val headCx = cx
    val headCy = h * 0.33f
    drawCircle(Color(0xFFFFE0B2), radius = headR, center = Offset(headCx, headCy))

    // captain cap (brand identity)
    drawArc(
        color = PitchGreen,
        startAngle = 180f, sweepAngle = 180f, useCenter = true,
        topLeft = Offset(headCx - headR * 1.05f, headCy - headR * 1.02f),
        size = Size(headR * 2.1f, headR * 2.05f),
    )
    drawRect(
        color = PitchGreenDark,
        topLeft = Offset(headCx - headR * 1.25f, headCy - headR * 0.16f),
        size = Size(headR * 2.5f, headR * 0.22f),
    )
    // whistle (coach identity)
    drawCircle(
        color = GoalYellow,
        radius = w * 0.022f,
        center = Offset(headCx + headR * 0.9f, headCy + headR * 1.25f),
    )

    // ---- face (mood dependent) ----
    val eyeY = headCy + headR * 0.18f
    val eyeDX = headR * 0.38f
    if (!eyesClosed) {
        drawCircle(DeepNavy, radius = headR * 0.11f, center = Offset(headCx - eyeDX, eyeY))
        drawCircle(DeepNavy, radius = headR * 0.11f, center = Offset(headCx + eyeDX, eyeY))
        // spark of joy when cheering
        if (mood == CoachMood.CHEER) {
            drawCircle(LineWhite, radius = headR * 0.04f, center = Offset(headCx - eyeDX + headR * 0.04f, eyeY - headR * 0.04f))
            drawCircle(LineWhite, radius = headR * 0.04f, center = Offset(headCx + eyeDX + headR * 0.04f, eyeY - headR * 0.04f))
        }
    } else {
        strokeLine(Offset(headCx - eyeDX - headR * 0.1f, eyeY), Offset(headCx - eyeDX + headR * 0.1f, eyeY), DeepNavy, headR * 0.08f)
        strokeLine(Offset(headCx + eyeDX - headR * 0.1f, eyeY), Offset(headCx + eyeDX + headR * 0.1f, eyeY), DeepNavy, headR * 0.08f)
    }

    // mouth
    val mouthY = headCy + headR * 0.55f
    when (mood) {
        CoachMood.GUIDE -> drawArc(
            InkDark, startAngle = 200f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(headCx - headR * 0.35f, mouthY - headR * 0.18f),
            size = Size(headR * 0.7f, headR * 0.42f),
            style = Stroke(headR * 0.09f, cap = StrokeCap.Round),
        )
        CoachMood.CHEER -> drawArc(
            InkDark, startAngle = 25f, sweepAngle = 130f, useCenter = true,
            topLeft = Offset(headCx - headR * 0.32f, mouthY - headR * 0.22f),
            size = Size(headR * 0.64f, headR * 0.5f),
        )
        else -> drawArc(
            InkDark, startAngle = 20f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(headCx - headR * 0.3f, mouthY - headR * 0.2f),
            size = Size(headR * 0.6f, headR * 0.45f),
            style = Stroke(headR * 0.09f, cap = StrokeCap.Round),
        )
    }

    // eyebrows: focused/surprised lift for FOCUS, empathetic tilt for GUIDE
    if (mood == CoachMood.FOCUS || mood == CoachMood.GUIDE) {
        val browY = eyeY - headR * 0.42f
        val tilt = if (mood == CoachMood.GUIDE) headR * 0.08f else 0f
        strokeLine(
            Offset(headCx - eyeDX - headR * 0.16f, browY + tilt),
            Offset(headCx - eyeDX + headR * 0.16f, browY - tilt),
            DeepNavy, headR * 0.07f,
        )
        strokeLine(
            Offset(headCx + eyeDX - headR * 0.16f, browY - tilt),
            Offset(headCx + eyeDX + headR * 0.16f, browY + tilt),
            DeepNavy, headR * 0.07f,
        )
    }
}

private fun DrawScope.drawArm(from: Offset, to: Offset, w: Float) {
    strokeLine(from, to, Color(0xFF0288D1), w * 0.045f)
    drawCircle(Color(0xFFFFE0B2), radius = w * 0.035f, center = to)
}

private fun DrawScope.strokeLine(from: Offset, to: Offset, color: Color, width: Float) {
    drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
}

/** Cheer: the ball hops beside the coach on a small arc. */
private fun DrawScope.drawBallArc(phase: Float) {
    val w = size.width
    val h = size.height
    val t = phase // 0..1 loop
    val bounce = (1.0 - kotlin.math.abs(sin(t * 2f * Math.PI))).toFloat()
    val ballR = w * 0.085f
    val bx = w * 0.86f
    val by = h * 0.86f - bounce * h * 0.16f
    drawBall(Offset(bx, by), ballR)
}

private fun DrawScope.drawBallAtRest() {
    val w = size.width
    val h = size.height
    drawBall(Offset(w * 0.86f, h * 0.86f), w * 0.085f)
}

private fun DrawScope.drawBall(center: Offset, radius: Float) {
    drawCircle(Color.White, radius = radius, center = center)
    drawCircle(InkDark.copy(alpha = 0.8f), radius = radius, center = center, style = Stroke(radius * 0.12f))
    drawCircle(BallOrange, radius = radius * 0.42f, center = center)
    // pentagon seams (simplified identity of a football)
    rotate(degrees = 45f, pivot = center) {
        drawCircle(InkDark, radius = radius * 0.18f, center = center)
    }
    strokeLine(
        Offset(center.x - radius, center.y),
        Offset(center.x - radius * 0.5f, center.y),
        InkDark, radius * 0.1f,
    )
    strokeLine(
        Offset(center.x + radius, center.y),
        Offset(center.x + radius * 0.5f, center.y),
        InkDark, radius * 0.1f,
    )
}
