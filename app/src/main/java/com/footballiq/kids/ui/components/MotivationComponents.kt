package com.footballiq.kids.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.footballiq.kids.core.theme.DeepNavy
import com.footballiq.kids.core.theme.GoalYellow
import com.footballiq.kids.core.theme.InkDark
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.Motion
import com.footballiq.kids.core.theme.TrophyGold
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.motivation.CoachMessage
import com.footballiq.kids.domain.motivation.JourneyStage
import com.footballiq.kids.domain.motivation.TrackValue

/**
 * P0-11 shared motivation visuals. Everything is drawn procedurally (no image
 * assets) and every value comes from REAL progress data (mission red lines:
 * no decorative filler, no fake numbers).
 */

/** Coach + speech bubble with the mood-matched character. */
@Composable
fun CoachStrip(
    message: CoachMessage,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    characterSize: Dp = 64.dp,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        CoachCharacter(mood = message.mood, size = characterSize, animate = animate)
        Spacer(Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 1.dp,
        ) {
            Text(
                message.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/** Journey badge: stage name + mastery ring towards the next stage. */
@Composable
fun JourneyBadge(
    stage: JourneyStage,
    stageProgress: Float,
    masteredCount: Int,
    totalStages: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(stage) { started = true }
    val ringProgress by animateFloatAsState(
        targetValue = if (started) stageProgress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(if (animate) Motion.Celebrate else 0),
        label = "journey-ring",
    )
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            ProgressRing(
                progress = ringProgress,
                size = 56,
                label = faDigits(masteredCount) + "/" + faDigits(totalStages),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("مسیر رشد بازیکن", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Text(stage.titleFa, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(stage.subtitleFa, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** One independent progress track ring with its friendly label. */
@Composable
fun TrackRing(track: TrackValue, modifier: Modifier = Modifier, animate: Boolean = true) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(track.kind) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) track.value / 100f else 0f,
        animationSpec = tween(if (animate) Motion.Normal else 0),
        label = "track-ring",
    )
    val color = when (track.kind.name) {
        "EFFORT" -> MaterialTheme.colorScheme.primary
        "SKILL" -> GoalYellow
        else -> MaterialTheme.colorScheme.secondary
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(72.dp)) {
                val stroke = 9.dp.toPx()
                drawArc(
                    color = Color(0xFFE3EFE3),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = color,
                    startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text(faDigits(track.value), style = MaterialTheme.typography.titleMedium, color = InkDark)
        }
        Text(track.kind.labelFa, style = MaterialTheme.typography.labelLarge)
        Text(
            track.kind.descriptionFa,
            style = MaterialTheme.typography.labelSmall,
            color = InkSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** A curriculum zone card: identity color, mastery dots, lock state from REAL mastery. */
@Composable
fun ZoneCard(
    title: String,
    subtitle: String,
    level: Int,
    identityColor: Color,
    containerColor: Color,
    masteryDots: Int, // 0..3 from the real assessment score
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(Motion.CornerCard),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(identityColor, identityColor.copy(alpha = 0.65f)),
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (unlocked) "⚽" else "🔒",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = InkDark)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { i ->
                    val filled = unlocked && i < masteryDots
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(
                                color = if (filled) identityColor else Color(0xFFDCE7DC),
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

/** Achievement medal with a one-shot shine entrance (unlocked only). */
@Composable
fun AchievementMedal(
    titleFa: String,
    descriptionFa: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) { if (unlocked) started = true }
    val scale by animateFloatAsState(
        targetValue = if (!unlocked || started || !animate) 1f else 0.6f,
        animationSpec = tween(if (animate) Motion.Celebrate else 0),
        label = "medal-scale",
    )
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp).scale(scale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        if (unlocked) listOf(GoalYellow, TrophyGold) else listOf(Color(0xFFE3E9E3), Color(0xFFD3DCD3)),
                    ),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (unlocked) "🏆" else "🔒", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(titleFa, style = MaterialTheme.typography.titleSmall, color = if (unlocked) InkDark else InkSoft)
            Text(
                if (unlocked) descriptionFa else "با ادامه تمرین باز می‌شود",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
        }
    }
}

/**
 * Success burst (motion storyboard S6): an expanding golden ring + tick,
 * one-shot, reduced-motion aware (static tick only).
 */
@Composable
fun SuccessBurst(visible: Boolean, animate: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(visible) { started = true }
    val t by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(if (animate) Motion.Celebrate else 0),
        label = "burst",
    )
    Canvas(modifier.size(72.dp)) {
        if (animate) {
            drawCircle(
                color = GoalYellow.copy(alpha = (1f - t) * 0.6f),
                radius = size.minDimension / 2f * (0.4f + 0.6f * t),
                style = Stroke(4.dp.toPx() * (1f - t) + 1f),
            )
        }
        // check mark
        val w = size.width
        strokeLine(
            Offset(w * 0.28f, w * 0.52f), Offset(w * 0.44f, w * 0.68f), DeepNavy, w * 0.06f,
        )
        strokeLine(
            Offset(w * 0.44f, w * 0.68f), Offset(w * 0.74f, w * 0.34f), DeepNavy, w * 0.06f,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.strokeLine(from: Offset, to: Offset, color: Color, width: Float) {
    drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
}
