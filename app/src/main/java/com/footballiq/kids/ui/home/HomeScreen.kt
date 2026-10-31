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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.DeepNavy
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.MintGlow
import com.footballiq.kids.core.theme.Motion
import com.footballiq.kids.core.theme.PitchGreen
import com.footballiq.kids.core.theme.PitchGreenDark
import com.footballiq.kids.core.theme.SkyBlueDeep
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.core.theme.zoneColor
import com.footballiq.kids.core.theme.zoneContainerColor
import com.footballiq.kids.data.repo.AppSettings
import com.footballiq.kids.domain.engine.TodayPlan
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.motivation.ProgressTracks
import com.footballiq.kids.ui.components.CoachCharacter
import androidx.compose.ui.text.style.TextAlign
import com.footballiq.kids.ui.components.JourneyBadge
import com.footballiq.kids.ui.components.ProgressRing
import com.footballiq.kids.ui.components.ReasonDialog
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StatChip
import com.footballiq.kids.ui.components.TrackRing
import com.footballiq.kids.ui.components.ZoneCard
import com.footballiq.kids.domain.progress.Achievement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * P0-11: the redesigned home screen - "Premium Football Academy Adventure".
 * Answers in seconds: where am I on the journey (real mastery), what is the
 * next suggested training, why, and what has been earned. Every number comes
 * from real stored progress; nothing decorative is unrelated to learning
 * (mission red lines).
 */
data class HomeUiState(
    val loading: Boolean = true,
    val coachMessage: String = "",
    val coachMood: com.footballiq.kids.domain.motivation.CoachMood =
        com.footballiq.kids.domain.motivation.CoachMood.WELCOME,
    val plan: TodayPlan? = null,
    val activeSessionId: Long? = null,
    val currentWeek: Int = 1,
    val weekTheme: String = "",
    val sessionsInWeek: Int = 0,
    val totalSessions: Int = 0,
    val totalMinutes: Int = 0,
    val currentSkillTitle: String = "",
    val currentSkillScoreFa: String = "",
    val skillStates: List<Triple<Int, String, SkillProgress?>> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
    val contentVersion: String = "",
    // P0-11 motivation data
    val journeyTitle: String = "",
    val journeySubtitle: String = "",
    val journeyStageOrder: Int = 0,
    val journeyProgress: Float = 0f,
    val masteredStages: Int = 0,
    val tracks: ProgressTracks? = null,
    val unlockedCount: Int = 0,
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

                // P0-11 motivation snapshot (journey + independent tracks + greeting)
                val levelOf = content.skills.associate { it.id to it.level }
                val motivation = container.motivationRepository.homeSnapshot(
                    skillLevelOf = { levelOf[it] },
                    skillTitleOf = { id -> content.skillById(id)?.title ?: id },
                )
                val settings = container.settingsRepository.settings.first()

                _state.value = HomeUiState(
                    loading = false,
                    coachMessage = motivation.greeting.text,
                    coachMood = motivation.greeting.mood,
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
                    journeyTitle = motivation.journey.currentStage.titleFa,
                    journeySubtitle = motivation.journey.currentStage.subtitleFa,
                    journeyStageOrder = motivation.journey.currentStage.order,
                    journeyProgress = motivation.journey.stageProgress,
                    masteredStages = motivation.journey.masteredStages.size,
                    tracks = motivation.tracks,
                    unlockedCount = motivation.achievements.size,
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
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = AppSettings(),
    )

    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // ---- Premium academy header (P0-11): journey + coach ----
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(PitchGreenDark, PitchGreen, SkyBlueDeep.copy(alpha = 0.35f))),
                    shape = RoundedCornerShape(bottomStart = Motion.CornerHero, bottomEnd = Motion.CornerHero),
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
                Spacer(Modifier.height(12.dp))
                if (!state.loading) {
                    JourneyBadge(
                        stage = com.footballiq.kids.domain.motivation.JourneyStage.entries
                            .firstOrNull { it.order == state.journeyStageOrder }
                            ?: com.footballiq.kids.domain.motivation.JourneyStage.ROOKIE,
                        stageProgress = state.journeyProgress,
                        masteredCount = state.masteredStages,
                        totalStages = 8,
                        animate = settings.animationsOn,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        CoachCharacter(
                            mood = state.coachMood,
                            animate = settings.animationsOn,
                            size = 72.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .background(MintGlow.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .weight(1f),
                        ) {
                            Text(
                                state.coachMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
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
                // Resume banner (unchanged behaviour)
                if (state.activeSessionId != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("یک جلسه نیمه‌کاره داری!", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Button(onClick = onStartSession) { Text("ادامه") }
                        }
                    }
                }

                // ---- Today's learning goal (P0-11: goal-setting made visible) ----
                SectionCard(title = "امروز چی یاد می‌گیرم؟") {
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
                        // session structure: the five mission stages
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("گرم‌کردن", "یادگیری", "تمرین", "چالش").forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(Motion.CornerChip),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        chip,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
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
                                shape = RoundedCornerShape(Motion.CornerChip),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("شروع جلسه")
                            }
                            OutlinedButton(
                                onClick = { showReasons = true },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(Motion.CornerChip),
                            ) { Text("چرا این تمرین؟") }
                        }
                        if (plan.lesson != null) {
                            TextButton(onClick = { onOpenLesson(plan.lesson.id) }) {
                                Text("آموزش این مهارت را ببین")
                            }
                        }
                    }
                }

                // ---- Three INDEPENDENT progress tracks (P0-11 core) ----
                SectionCard(title = "پیشرفت من") {
                    state.tracks?.let { tracks ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            tracks.all.forEach { track ->
                                TrackRing(track, animate = settings.animationsOn)
                            }
                        }
                    }
                    TextButton(onClick = onOpenProgress) { Text("نقشه مهارت‌ها و جزئیات ←") }
                }

                // ---- Academy zones (P0-11: the football world, mapped to real skills) ----
                SectionCard(title = "مناطق آکادمی") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.skillStates) { (level, title, progressRecord) ->
                            val score = progressRecord?.takeIf { it.assessed }?.score ?: SkillScore.NOT_YET
                            val mastered = progressRecord?.assessed == true && score.value >= 2
                            val zoneTitles = mapOf(
                                0 to "دروازه آکادمی", 1 to "باغ کنترل توپ", 2 to "ورزشگاه تسلط",
                                3 to "میدان پاس", 4 to "پیست دریبل", 5 to "استادیوم شوت",
                                6 to "اتاق هوش", 7 to "ورزشگاه تیمی",
                            )
                            ZoneCard(
                                title = zoneTitles[level] ?: title,
                                subtitle = title,
                                level = level,
                                identityColor = zoneColor(level),
                                containerColor = zoneContainerColor(level),
                                masteryDots = if (progressRecord?.assessed == true) score.value else 0,
                                unlocked = level <= state.journeyStageOrder,
                                onClick = onOpenAcademy,
                            )
                        }
                    }
                    TextButton(onClick = onOpenAcademy) { Text("مشاهده آکادمی کامل") }
                }

                // ---- Stats (unchanged) ----
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(progress = state.sessionsInWeek / 3f, label = "${faDigits(state.sessionsInWeek)}/۳")
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatChip("جلسه کامل‌شده", faDigits(state.totalSessions))
                        StatChip("دقیقه تمرین", faDigits(state.totalMinutes))
                    }
                }
                TextButton(onClick = onOpenProgress) { Text("گزارش پیشرفت") }

                // ---- Achievements ----
                SectionCard(title = "دستاوردهای تو") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${faDigits(state.unlockedCount)} نشان باز شده",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    state.achievements.filter { it.earned }.take(3).forEach {
                        Text("🏆 ${it.titleFa} — ${it.descriptionFa}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                    if (state.achievements.none { it.earned }) {
                        Text(
                            "اولین جلسه تمرین را کامل کن تا اولین نشان باز شود!",
                            style = MaterialTheme.typography.bodySmall, color = InkSoft,
                        )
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
