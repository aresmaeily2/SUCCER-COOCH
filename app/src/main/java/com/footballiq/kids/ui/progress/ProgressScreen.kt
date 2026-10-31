package com.footballiq.kids.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.BallOrange
import com.footballiq.kids.core.theme.DeepNavy
import com.footballiq.kids.core.theme.GoalYellow
import com.footballiq.kids.core.theme.InkDark
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.Motion
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.TrophyGold
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.core.theme.zoneColor
import com.footballiq.kids.data.local.AchievementUnlockEntity
import com.footballiq.kids.data.repo.AppSettings
import com.footballiq.kids.domain.motivation.JourneyStage
import com.footballiq.kids.domain.motivation.ProgressTracks
import com.footballiq.kids.domain.motivation.TrackValue
import com.footballiq.kids.ui.components.AchievementMedal
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.TrackRing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * P0-11: the redesigned progress screen - a Skill Map the child can READ:
 * journey path (8 real curriculum stations), three independent tracks with
 * explainable reasons, achievements archive and the weekly trend.
 * No negative numbers, no comparison with other children (mission rules).
 */
data class ProgressUiState(
    val loading: Boolean = true,
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val weeklyMinutes: Map<Int, Int> = emptyMap(),
    val progressBySkill: List<Pair<String, com.footballiq.kids.domain.model.SkillProgress>> = emptyList(),
    val skillTitles: Map<String, String> = emptyMap(),
    val skillLevels: Map<String, Int> = emptyMap(),
    val achievements: List<AchievementUnlockEntity> = emptyList(),
    val currentWeek: Int = 1,
    val journey: JourneyStage = JourneyStage.ROOKIE,
    val journeyProgress: Float = 0f,
    val masteredCount: Int = 0,
    val tracks: ProgressTracks? = null,
)

class ProgressViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ProgressUiState())
    val state: StateFlow<ProgressUiState> = _state

    fun load() {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val appState = container.profileRepository.ensureAppState(content.contentVersion)
            val sessions = container.progressRepository.observeSessions().first()
            val progress = container.progressRepository.observeProgress().first()
            val totalMinutes = container.trainingRepository.observeTotalMinutes().first()
            val weekly = sessions.groupBy { it.week }
                .mapValues { (_, list) -> list.sumOf { it.durationMin } }

            val levelOf = content.skills.associate { it.id to it.level }
            val titleOf = content.skills.associate { it.id to it.title }
            val motivation = container.motivationRepository.homeSnapshot(
                skillLevelOf = { levelOf[it] },
                skillTitleOf = { id -> titleOf[id] ?: id },
            )

            _state.value = ProgressUiState(
                loading = false,
                totalSessions = sessions.size,
                totalMinutes = totalMinutes,
                weeklyMinutes = weekly,
                progressBySkill = progress.map { it.skillId to it },
                skillTitles = titleOf,
                skillLevels = levelOf,
                achievements = motivation.achievements,
                currentWeek = appState.currentWeek,
                journey = motivation.journey.currentStage,
                journeyProgress = motivation.journey.stageProgress,
                masteredCount = motivation.journey.masteredStages.size,
                tracks = motivation.tracks,
            )
        }
    }
}

@Composable
fun ProgressScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenParent: () -> Unit,
) {
    val viewModel = remember { ProgressViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    LaunchedEffect(Unit) { viewModel.load() }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("نقشه مهارت‌های من", style = MaterialTheme.typography.headlineSmall)
        }

        // ---- Journey path: 8 real curriculum stations (right = first) ----
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "مسیر رشد من — ایستگاه «${state.journey.titleFa}»") {
            JourneyPath(
                currentStage = state.journey,
                masteredCount = state.masteredCount,
                animate = settings.animationsOn,
            )
            Text(
                state.journey.subtitleFa,
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
        }

        // ---- Three independent tracks with real explanations ----
        Spacer(Modifier.height(12.dp))
        SectionCard(title = "پیشرفت من (سه مسیر مستقل)") {
            state.tracks?.let { tracks ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    tracks.all.forEach { TrackRing(it, animate = settings.animationsOn) }
                }
                var showExplain by remember { mutableStateOf(false) }
                TextButton(onClick = { showExplain = !showExplain }) {
                    Text(if (showExplain) "بستن توضیح" else "چرا این اعداد؟")
                }
                if (showExplain) {
                    tracks.all.forEach { track: TrackValue ->
                        Text("• ${track.kind.labelFa}:", style = MaterialTheme.typography.titleSmall, color = InkDark)
                        track.explainFa.forEach { reason ->
                            Text("   – $reason", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "وضعیت مهارت‌ها") {
            state.progressBySkill.forEach { (skillId, progress) ->
                val level = state.skillLevels[skillId] ?: 0
                val dots = if (progress.assessed) progress.score.value else 0
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(zoneColor(level), CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.skillTitles[skillId] ?: skillId, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            progress.scoreLabelFa + " • تمرین: ${faDigits(progress.practiceCount)} جلسه" +
                                if (progress.gameEvidence) " • شواهد بازی ✓" else "",
                            style = MaterialTheme.typography.bodySmall, color = InkSoft,
                        )
                    }
                    // mastery dots instead of negative-looking numbers
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) { i ->
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .background(
                                        if (progress.assessed && i < dots) zoneColor(level) else Color(0xFFDCE7DC),
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
            if (state.progressBySkill.isEmpty()) {
                Text("بعد از اولین جلسه، وضعیت مهارت‌ها اینجا نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "روند دقیقه تمرین در هفته‌ها") {
            WeeklyBarChart(state.weeklyMinutes)
            if (state.weeklyMinutes.isEmpty()) {
                Text("هنوز جلسه‌ای ثبت نشده؛ اولین جلسه را کامل کن!", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        // ---- Achievements archive (unlocked = permanent; locked shows the way) ----
        Spacer(Modifier.height(12.dp))
        SectionCard(title = "دستاوردهای تو") {
            if (state.achievements.isEmpty()) {
                Text(
                    "هنوز نشانی باز نشده؛ اولین جلسه کامل، اولین نشان را می‌آورد!",
                    style = MaterialTheme.typography.bodySmall, color = InkSoft,
                )
            }
            state.achievements.take(8).forEach { ach ->
                AchievementMedal(
                    titleFa = ach.titleFa,
                    descriptionFa = "باز شده در مسیر تمرینت",
                    unlocked = true,
                    animate = settings.animationsOn,
                )
            }
        }

        TextButton(onClick = onOpenParent) {
            Text("گزارش کامل والد و کنترل حریم خصوصی ←")
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The 8-station journey drawn as a winding path (RTL: station 1 on the right). */
@Composable
private fun JourneyPath(currentStage: JourneyStage, masteredCount: Int, animate: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val stations = JourneyStage.entries.sortedBy { it.order }
        val n = stations.size
        val margin = 26f
        val usable = size.width - margin * 2
        // positions: right-to-left with a gentle wave
        val points = stations.mapIndexed { i, _ ->
            val x = size.width - margin - usable * (i.toFloat() / (n - 1))
            val y = size.height * 0.55f + (if (i % 2 == 0) -size.height * 0.12f else size.height * 0.12f)
            Offset(x, y)
        }
        // dashed connector
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val cur = points[i]
                cubicTo(
                    (prev.x + cur.x) / 2f, prev.y,
                    (prev.x + cur.x) / 2f, cur.y,
                    cur.x, cur.y,
                )
            }
        }
        drawPath(
            path,
            color = Color(0xFFB9CDB9),
            style = Stroke(width = 5f, cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f))),
        )
        points.forEachIndexed { i, p ->
            val stage = stations[i]
            val mastered = stage.order < currentStage.order ||
                (stage.order == currentStage.order && masteredCount > stage.order)
            val isCurrent = stage == currentStage
            val color = when {
                mastered -> TrophyGold
                isCurrent -> PitchGreen
                else -> Color(0xFFD8E2D8)
            }
            drawCircle(color, radius = if (isCurrent) 17f else 13f, center = p)
            if (mastered) {
                drawCircle(GoalYellow, radius = 7f, center = p)
            }
            if (isCurrent && animate) {
                // current station ring (static two-ring look; pulse handled by parent animations)
                drawCircle(PitchGreen.copy(alpha = 0.35f), radius = 24f, center = p)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("ایستگاه ${faDigits(8)}: بازیکن تیمی", style = MaterialTheme.typography.labelSmall, color = InkSoft)
        Text("شروع", style = MaterialTheme.typography.labelSmall, color = InkSoft)
    }
}

@Composable
private fun WeeklyBarChart(weekly: Map<Int, Int>) {
    val maxMinutes = (weekly.values.maxOrNull() ?: 1).coerceAtLeast(1)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp),
    ) {
        val weeks = 1..12
        val barAreaWidth = size.width
        val barWidth = barAreaWidth / weeks.count() * 0.6f
        val gap = barAreaWidth / weeks.count()
        weeks.forEach { week ->
            val minutes = weekly[week] ?: 0
            val h = if (minutes == 0) 4f else (minutes.toFloat() / maxMinutes) * (size.height - 40)
            val x = barAreaWidth - gap * (week - 1) - gap / 2 - barWidth / 2 // RTL: week 1 at right
            drawRoundRect(
                color = if (minutes > 0) PitchGreen else Color(0xFFD5E5D5),
                topLeft = Offset(x, size.height - 30 - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(6f),
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("هفته ${faDigits(12)}", style = MaterialTheme.typography.labelSmall, color = InkSoft)
        Text("هفته ${faDigits(1)}", style = MaterialTheme.typography.labelSmall, color = InkSoft)
        Spacer(Modifier)
        Text("بیشترین: ${faDigits(maxMinutes)} دقیقه", style = MaterialTheme.typography.labelSmall, color = BallOrange)
    }
}
