package com.footballiq.kids.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.PitchGreenDark
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.progress.Achievement
import com.footballiq.kids.domain.engine.CoachMessages
import com.footballiq.kids.domain.engine.TodayPlan
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.ui.components.CoachBubble
import com.footballiq.kids.ui.components.ProgressRing
import com.footballiq.kids.ui.components.ReasonDialog
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StatChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val coachMessage: String = "",
    val plan: TodayPlan? = null,
    val activeSessionId: Long? = null,
    val currentWeek: Int = 1,
    val weekTheme: String = "",
    val sessionsInWeek: Int = 0,
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val currentSkillTitle: String = "",
    val currentSkillScoreFa: String = "",
    val skillStates: List<Triple<Int, String, com.footballiq.kids.domain.model.SkillProgress?>> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
    val contentVersion: String = "",
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    fun load() {
        viewModelScope.launch {
            try {
                val content = container.contentRepository.load()
                val profile = container.profileRepository.getProfile()
                val appState = container.profileRepository.ensureAppState(content.contentVersion)
                val learning = container.trainingRepository.learningState(appState.currentWeek)
                val plan = profile?.let {
                    com.footballiq.kids.domain.engine.PlanGenerator().generate(it, content, learning)
                }
                val active = container.trainingRepository.activeSession()
                val progress = container.trainingRepository.allProgress()
                val totalMinutes = container.trainingRepository.observeTotalMinutes().first()
                val skillStates = content.skills.map { skill ->
                    // Audit fix: pass the whole progress record so the UI can tell
                    // "never assessed" apart from "assessed with score 0".
                    Triple(skill.level, skill.title, learning.progressBySkill[skill.id])
                }
                val currentSkill = content.skillById(plan?.skillId ?: content.skills.first().id)
                val currentProgress = learning.progressBySkill[currentSkill?.id]
                val achievements = container.progressRepository.achievements(
                    totalSessions = learning.sessionsCompletedTotal,
                    totalMinutes = totalMinutes,
                    progress = progress,
                    weeksDone = appState.currentWeek - 1,
                )
                _state.value = HomeUiState(
                    loading = false,
                    coachMessage = CoachMessages.homeMessage(learning),
                    plan = plan,
                    activeSessionId = active?.id,
                    currentWeek = appState.currentWeek,
                    weekTheme = plan?.weekTheme ?: "",
                    sessionsInWeek = learning.sessionsCompletedInWeek,
                    totalSessions = learning.sessionsCompletedTotal,
                    totalMinutes = totalMinutes,
                    currentSkillTitle = currentSkill?.title ?: "",
                    currentSkillScoreFa = currentProgress?.scoreLabelFa ?: "هنوز ارزیابی نشده",
                    skillStates = skillStates,
                    achievements = achievements,
                    contentVersion = content.contentVersion,
                )
            } catch (e: Exception) {
                _state.value = HomeUiState(loading = false, coachMessage = "خطا در بارگذاری محتوا: ${e.message}")
            }
        }
    }
}

@Composable
fun HomeScreen(
    container: AppContainer,
    onStartSession: () -> Unit,
    onOpenAcademy: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel = remember { HomeViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showReasons by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Pitch-style header
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(PitchGreenDark, PitchGreen)),
                    shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                )
                .padding(20.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Football IQ Kids",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "تنظیمات", tint = Color.White)
                    }
                }
                Text(
                    "هفته ${faDigits(state.currentWeek)} • ${state.weekTheme}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(14.dp))
                CoachBubble(state.coachMessage)
            }
        }

        when {
            state.loading -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Resume banner
                if (state.activeSessionId != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("یک جلسه نیمه‌کاره داری!", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Button(onClick = onStartSession) { Text("ادامه") }
                        }
                    }
                }

                // Today's plan
                SectionCard(title = "تمرین پیشنهادی امروز") {
                    val plan = state.plan
                    if (plan == null) {
                        Text("برنامه‌ای یافت نشد.", color = InkSoft)
                    } else {
                        Text("جلسه ${plan.sessionType}: ${plan.title}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "مهارت: ${state.currentSkillTitle} — وضعیت: ${state.currentSkillScoreFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (plan.exercises.isNotEmpty()) {
                            plan.exercises.take(2).forEach { ex ->
                                Text(
                                    "• ${ex.titleFa} (${faDigits(ex.durationMin)} دقیقه)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        plan.game?.let { Text("• بازی: ${it.title}", style = MaterialTheme.typography.bodyMedium) }
                        if (plan.warnings.isNotEmpty()) {
                            Text(plan.warnings.first(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onStartSession,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("شروع جلسه")
                            }
                            OutlinedButton(
                                onClick = { showReasons = true },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) { Text("چرا این تمرین؟") }
                        }
                        if (plan.lesson != null) {
                            TextButton(onClick = { onOpenLesson(plan.lesson.id) }) {
                                Text("آموزش این مهارت را ببین")
                            }
                        }
                    }
                }

                // Learning path preview
                SectionCard(
                    title = "مسیر آموزشی",
                    modifier = Modifier,
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.skillStates) { (level, title, progressRecord) ->
                            val score = progressRecord?.takeIf { it.assessed }?.score ?: SkillScore.NOT_YET
                            val done = progressRecord?.assessed == true && score.value >= SkillScore.RELIABLE.value
                            Card(
                                onClick = onOpenAcademy,
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        done -> MaterialTheme.colorScheme.primary
                                        score.value >= SkillScore.INDEPENDENT_UNSTABLE.value -> MaterialTheme.colorScheme.primaryContainer
                                        score.value >= SkillScore.WITH_HELP.value -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text("سطح ${faDigits(level)}", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (done) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    TextButton(onClick = onOpenAcademy) { Text("مشاهده آکادمی کامل") }
                }

                // Stats
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(progress = state.sessionsInWeek / 3f, label = "${faDigits(state.sessionsInWeek)}/۳")
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatChip("جلسه کامل‌شده", faDigits(state.totalSessions))
                        StatChip("دقیقه تمرین", faDigits(state.totalMinutes))
                    }
                }
                TextButton(onClick = onOpenProgress) { Text("گزارش پیشرفت") }

                // Achievements
                SectionCard(title = "دستاوردها") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${faDigits(state.achievements.count { it.earned })} از ${faDigits(state.achievements.size)} دستاورد",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    state.achievements.filter { it.earned }.take(3).forEach {
                        Text("🏆 ${it.titleFa} — ${it.descriptionFa}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                    if (state.achievements.none { it.earned }) {
                        Text("اولین جلسه تمرین را کامل کن تا اولین دستاورد باز شود!", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                }

                Text(
                    "نسخه محتوا: ${state.contentVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSoft,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp),
                )
            }
        }
    }

    if (showReasons) {
        ReasonDialog(
            title = "چرا این تمرین؟",
            reasons = state.plan?.reasons ?: emptyList(),
            warnings = state.plan?.warnings ?: emptyList(),
            onDismiss = { showReasons = false },
        )
    }
}

