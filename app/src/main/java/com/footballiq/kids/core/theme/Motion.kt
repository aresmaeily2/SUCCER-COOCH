package com.footballiq.kids.core.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * P0-11 design system: "Premium Football Academy Adventure" palette extension.
 * Existing pitch-green tokens stay untouched (regression safety) - these are
 * additive tokens for the premium experience layer.
 */
val SkyBlue = Color(0xFF4FC3F7)
val SkyBlueDeep = Color(0xFF0288D1)
val GoalYellow = Color(0xFFFFD54F)
val TrophyGold = Color(0xFFFFB300)
val DeepNavy = Color(0xFF102A43)
val MintGlow = Color(0xFFB2EBF2)
val SunsetCoral = Color(0xFFFF8A65)
val DribblePurple = Color(0xFF7E57C2)
val SmartTeal = Color(0xFF00897B)
val TeamNavy = Color(0xFF1B4A5A)

/** Identity color of each curriculum zone (mapped to the real 8 skills). */
fun zoneColor(level: Int): Color = when (level) {
    0 -> PitchGreen
    1 -> SmartTeal
    2 -> SkyBlueDeep
    3 -> GoalYellow
    4 -> DribblePurple
    5 -> BallOrange
    6 -> DeepNavy
    else -> TeamNavy
}

/** Light container tone for a zone (cards, chips). */
fun zoneContainerColor(level: Int): Color = when (level) {
    0 -> GrassSurface
    1 -> MintGlow
    2 -> Color(0xFFE1F5FE)
    3 -> Color(0xFFFFF8E1)
    4 -> Color(0xFFEDE7F6)
    5 -> Color(0xFFFFF3E0)
    6 -> Color(0xFFECEFF1)
    else -> Color(0xFFE0F7FA)
}

/**
 * P0-11 motion tokens (mission section C4): consistent duration/easing/spacing
 * for every animation. All infinite/idle animations MUST be gated behind the
 * user's "animations" setting (Reduce-Motion support) - see CoachCharacter.
 */
object Motion {
    const val Instant = 120
    const val Fast = 220
    const val Normal = 380
    const val Celebrate = 900

    val EasingStandard: Easing = FastOutSlowInEasing
    /** Gentle deceleration used for entrance of content blocks. */
    val EasingEntrance = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    val SpringBouncy = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
    val SpringSoft = spring<Float>(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow)

    /** Stagger step for list/card entrances. */
    const val StaggerStepMs = 60

    // spacing tokens
    val SpaceXs: Dp = 4.dp
    val SpaceS: Dp = 8.dp
    val SpaceM: Dp = 14.dp
    val SpaceL: Dp = 20.dp
    val SpaceXl: Dp = 28.dp

    // corner tokens
    val CornerChip = 14.dp
    val CornerCard = 20.dp
    val CornerHero = 26.dp
}
