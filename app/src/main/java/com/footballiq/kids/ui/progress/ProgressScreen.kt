package com.footballiq.kids.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.BallOrange
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.progress.Achievement
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StatChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ProgressUiState(
    val loading: Boolean = true,
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val weeklyMinutes: Map<Int, Int> = emptyMap(),
    val progressBySkill: List<Pair<String, SkillProgress>> = emptyList(),
    val skillTitles: Map<String, String> = emptyMap(),
    val achievements: List<Achievement> = emptyList(),
    val currentWeek: Int = 1,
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
            val achievements = container.progressRepository.achievements(
                totalSessions = sessions.size,
                totalMinutes = totalMinutes,
                progress = progress,
                weeksDone = appState.currentWeek - 1,
            )
            _state.value = ProgressUiState(
                loading = false,
                totalSessions = sessions.size,
                totalMinutes = totalMinutes,
                weeklyMinutes = weekly,
                progressBySkill = progress.map { it.skillId to it },
                skillTitles = content.skills.associate { it.id to it.title },
                achievements = achievements,
                currentWeek = appState.currentWeek,
            )
        }
    }
}

/** Player/parent progress view with a simple weekly-minutes bar chart (PRD 4.7). */
@Composable
fun ProgressScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenParent: () -> Unit,
) {
    val viewModel = remember { ProgressViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("گزارش پیشرفت", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatChip("جلسه‌ها", faDigits(state.totalSessions))
            StatChip("دقیقه تمرین", faDigits(state.totalMinutes))
            StatChip("هفته فعلی", faDigits(state.currentWeek))
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "روند دقیقه تمرین در هفته‌ها") {
            WeeklyBarChart(state.weeklyMinutes)
            if (state.weeklyMinutes.isEmpty()) {
                Text("هنوز جلسه‌ای ثبت نشده؛ اولین جلسه را کامل کن!", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "مهارت‌ها") {
            state.progressBySkill.forEach { (skillId, progress) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(state.skillTitles[skillId] ?: skillId, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            progress.scoreLabelFa + " • تمرین: ${faDigits(progress.practiceCount)} جلسه" +
                                if (progress.gameEvidence) " • شواهد بازی ✓" else "",
                            style = MaterialTheme.typography.bodySmall, color = InkSoft,
                        )
                    }
                    // Audit fix: "not assessed" and "assessed with score 0" display differently.
                    StatChip("ارزیابی", if (progress.assessed) faDigits(progress.score.value) else "—")
                }
            }
            if (state.progressBySkill.isEmpty()) {
                Text("بعد از اولین جلسه، وضعیت مهارت‌ها اینجا نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "دستاوردها") {
            state.achievements.forEach { ach ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (ach.earned) "🏆" else "🔒", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(ach.titleFa, style = MaterialTheme.typography.titleSmall)
                        Text(ach.descriptionFa, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                }
            }
        }

        TextButton(onClick = onOpenParent) {
            Text("گزارش کامل والد و کنترل حریم خصوصی ←")
        }
        Spacer(Modifier.height(24.dp))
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
