package com.footballiq.kids.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.footballiq.kids.core.theme.BallOrange
import com.footballiq.kids.core.theme.ErrorRed
import com.footballiq.kids.core.theme.InkDark
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.LineWhite
import com.footballiq.kids.core.theme.PitchGreenDark
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.model.AnimElement
import com.footballiq.kids.domain.model.MotionAnimation
import kotlin.math.max

// ---------------- digital coach ----------------

/** The digital coach avatar: a friendly face with a captain cap. */
@Composable
fun CoachAvatar(size: Int = 44) {
    Canvas(Modifier.size(size.dp)) {
        val r = this.size.minDimension / 2f
        // face
        drawCircle(Color(0xFFFFE0B2), radius = r)
        // cap
        drawArc(
            color = PitchGreen, startAngle = 180f, sweepAngle = 180f, useCenter = true,
            topLeft = Offset(r * 0.18f, r * 0.18f), size = Size(r * 1.64f, r * 1.64f),
        )
        drawRect(
            color = PitchGreenDark,
            topLeft = Offset(r * 0.05f, r * 0.75f), size = Size(r * 1.9f, r * 0.22f),
        )
        // eyes + smile
        drawCircle(InkDark, radius = r * 0.07f, center = Offset(r * 0.72f, r * 1.05f))
        drawCircle(InkDark, radius = r * 0.07f, center = Offset(r * 1.28f, r * 1.05f))
        drawArc(
            color = InkDark, startAngle = 20f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(r * 0.75f, r * 1.0f), size = Size(r * 0.5f, r * 0.5f),
            style = Stroke(width = r * 0.06f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun CoachBubble(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        CoachAvatar()
        Spacer(Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 1.dp,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

// ---------------- generic cards / chips ----------------

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
fun StatChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

/** Circular progress indicator with percentage in Persian digits. */
@Composable
fun ProgressRing(progress: Float, size: Int = 84, label: String? = null) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val fillColor = MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = fillColor,
                startAngle = -90f, sweepAngle = 360f * progress.coerceIn(0f, 1f), useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            label ?: faDigits((progress * 100).toInt()) + "٪",
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

// ---------------- interactive rows ----------------

@Composable
fun StepperRow(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onDecrement, enabled = value > 0) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(faDigits(value), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
        TextButton(onClick = onIncrement) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

/** PRD section 8 score scale 0..3 as selectable cards. Audit fix: score 0 = "cannot do it yet", not "unassessed". */
@Composable
fun ScoreScaleRow(selected: Int?, onSelect: (Int) -> Unit) {
    val labels = listOf("۰\nهنوز نمی‌تواند", "۱\nبا راهنمایی", "۲\nمستقل/ناپایدار", "۳\nقابل اتکا")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            val isSel = selected == index
            Surface(
                onClick = { onSelect(index) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSel) Color.White else InkDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
fun ChoiceChipsRow(
    options: List<Pair<String, String>>, // id -> label
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) ->
            FilterChip(
                selected = selectedId == id,
                onClick = { onSelect(id) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
fun ReasonDialog(
    title: String,
    reasons: List<String>,
    warnings: List<String> = emptyList(),
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("فهمیدم") } },
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (reasons.isEmpty()) Text("امروز برنامه بدون تغییر خاصی پیش می‌رود.")
                reasons.forEach { Row { Text("• ", color = MaterialTheme.colorScheme.primary); Text(it, style = MaterialTheme.typography.bodyMedium) } }
                warnings.forEach { Row { Text("⚠ ", color = androidx.compose.ui.graphics.Color(0xFFF9A825)); Text(it, style = MaterialTheme.typography.bodyMedium) } }
            }
        },
    )
}

// ---------------- motion diagram ----------------

private fun pathPoint(path: List<List<Float>>, t: Float, fallbackX: Float, fallbackY: Float): Offset {
    if (path.isEmpty()) return Offset(fallbackX, fallbackY)
    if (path.size == 1 || t <= 0f) return Offset(path[0][0], path[0][1])
    val segs = path.size - 1
    val tt = t.coerceIn(0f, 1f) * segs
    val i = max(0, minOf(segs - 1, tt.toInt()))
    val local = tt - i
    val a = path[i]; val b = path[i + 1]
    return Offset(
        a[0] + (b[0] - a[0]) * local,
        a[1] + (b[1] - a[1]) * local,
    )
}

@Composable
private fun animProgress(durationSec: Int, playing: Boolean, speed: Float = 1f): State<Float> {
    // Lint fix (UnrememberedMutableState): the frozen progress value must be
    // remembered, otherwise recomposition recreates it every frame.
    if (!playing) {
        return remember(playing) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }
    val transition = rememberInfiniteTransition(label = "motion")
    // P0-11: slow-motion support (speed 0.5f = half speed for technique study)
    val effectiveMs = (durationSec * 1000f / speed.coerceIn(0.25f, 2f)).toInt()
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = effectiveMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "motionProgress",
    )
}

/**
 * Renders a data-driven 2D motion diagram (from content/animations.json) on a
 * mini football pitch. Used as the educational animation of lessons, exercises
 * and games (PRD 4.4 / 13). Can be frozen via `playing = false` (settings).
 */
@Composable
fun MotionDiagram(
    animation: MotionAnimation?,
    playing: Boolean,
    modifier: Modifier = Modifier,
    /** P0-11: playback speed multiplier (0.5f = slow motion for technique study). */
    speed: Float = 1f,
) {
    val textMeasurer = rememberTextMeasurer()
    val isError = animation?.type == "ERROR"
    val progress: State<Float> = animProgress(animation?.durationSec ?: 6, playing, speed)

    Canvas(modifier = modifier.fillMaxWidth().height(210.dp)) {
        val w = size.width
        val h = size.height
        // pitch background
        drawRoundRect(
            color = PitchGreen,
            cornerRadius = CornerRadius(18.dp.toPx()),
        )
        // pitch lines
        val inset = 14.dp.toPx()
        drawRoundRect(
            color = LineWhite.copy(alpha = 0.55f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, h - inset * 2),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawLine(
            color = LineWhite.copy(alpha = 0.55f),
            start = Offset(w / 2f, inset),
            end = Offset(w / 2f, h - inset),
            strokeWidth = 2.dp.toPx(),
        )
        drawCircle(
            color = LineWhite.copy(alpha = 0.55f),
            radius = 26.dp.toPx(),
            center = Offset(w / 2f, h / 2f),
            style = Stroke(width = 2.dp.toPx()),
        )

        val t = if (isError) progress.value else progress.value
        val labelBg = if (isError) ErrorRed.copy(alpha = 0.92f) else PitchGreenDark.copy(alpha = 0.92f)

        val elements = animation?.elements ?: emptyList()
        // draw zones first, then goals, cones, ball, player, labels on top
        val order = mapOf("ZONE" to 0, "GOAL" to 1, "ARROW" to 2, "CONE" to 3, "BALL" to 4, "PLAYER" to 5, "LABEL" to 6)
        elements.sortedBy { order[it.kind] ?: 9 }.forEach { el ->
            val (cx, cy) = pathPoint(el.path, t, el.x, el.y)
            val px = cx * w
            val py = cy * h
            when (el.kind) {
                "ZONE" -> {
                    // Audit fix (P1): the model now carries the JSON w/h; AnimLayout
                    // keeps zones visible, proportional and inside the canvas.
                    val zone = AnimLayout.zoneRect(el, w, h)
                    drawRoundRect(
                        color = LineWhite.copy(alpha = 0.35f),
                        topLeft = Offset(zone.left, zone.top),
                        size = Size(zone.width, zone.height),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                        ),
                    )
                }
                "GOAL" -> {
                    val gw = 8.dp.toPx(); val gh = 64.dp.toPx()
                    val gx = when (el.side) { "LEFT" -> 4.dp.toPx(); "RIGHT" -> w - 4.dp.toPx() - gw; else -> w / 2 - gw / 2 }
                    val gy = when (el.side) { "TOP" -> 4.dp.toPx(); "BOTTOM" -> h - 4.dp.toPx() - gh; else -> h / 2 - gh / 2 }
                    drawRoundRect(
                        color = LineWhite,
                        topLeft = Offset(gx, gy), size = Size(gw, gh),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
                "CONE" -> {
                    val cr = 5.dp.toPx()
                    val p = Path().apply {
                        moveTo(px, py - cr)
                        lineTo(px - cr, py + cr)
                        lineTo(px + cr, py + cr)
                        close()
                    }
                    drawPath(p, BallOrange)
                }
                "BALL" -> {
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(px, py))
                    drawCircle(BallOrange, radius = 5.5f.dp.toPx(), center = Offset(px, py))
                }
                "PLAYER" -> {
                    drawCircle(Color.White, radius = 13.dp.toPx(), center = Offset(px, py))
                    drawCircle(PitchGreen, radius = 9.dp.toPx(), center = Offset(px, py))
                    drawCircle(Color.White, radius = 3.5f.dp.toPx(), center = Offset(px, py - 3.dp.toPx()))
                }
                "ARROW" -> {
                    val a = el.path.firstOrNull() ?: return@forEach
                    val b = el.path.getOrNull(1) ?: return@forEach
                    drawLine(
                        color = LineWhite, start = Offset(a[0] * w, a[1] * h),
                        end = Offset(b[0] * w, b[1] * h),
                        strokeWidth = 2.5f.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }
                "LABEL" -> {
                    val label = el.label ?: return@forEach
                    val layout = textMeasurer.measure(
                        label,
                        style = TextStyle(fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                    )
                    val lx = (el.x * w - layout.size.width / 2f).coerceIn(6f, w - layout.size.width - 6f)
                    val ly = (el.y * h - layout.size.height / 2f).coerceIn(6f, h - layout.size.height - 6f)
                    drawRoundRect(
                        color = labelBg,
                        topLeft = Offset(lx - 8f, ly - 6f),
                        size = Size(layout.size.width + 16f, layout.size.height + 12f),
                        cornerRadius = CornerRadius(10.dp.toPx()),
                    )
                    drawText(layout, topLeft = Offset(lx, ly))
                }
            }
        }
    }
}

