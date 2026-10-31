package com.footballiq.kids.ui.session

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.sound.SoundManager
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.data.local.SessionEntity
import com.footballiq.kids.data.repo.ExerciseResultItem
import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.engine.SessionResume
import com.footballiq.kids.domain.engine.TodayPlan
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.motivation.CoachMessage
import com.footballiq.kids.domain.motivation.CoachMood
import com.footballiq.kids.domain.motivation.CoachEvent
import com.footballiq.kids.domain.motivation.FeedbackFacts
import com.footballiq.kids.domain.motivation.ProgressTracks
import com.footballiq.kids.ui.components.ChoiceChipsRow
import com.footballiq.kids.ui.components.CoachBubble
import com.footballiq.kids.ui.components.CoachStrip
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StepperRow
import com.footballiq.kids.ui.components.SuccessBurst
import com.footballiq.kids.ui.components.TrackRing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class SessionUiState(
    val loading: Boolean = true,
    val plan: TodayPlan? = null,
    val resumedFrom: SessionEntity? = null,
    val finished: Boolean = false,
    val finishedMessage: String = "",
    val finishedSuccess: Float = 0f,
    val promoted: Boolean = false,
    val error: String? = null,
    /** Audit fix (P0): shown when the child can train at HOME and on the FIELD. */
    val chooseContext: Boolean = false,
    val envOptions: List<Environment> = emptyList(),
    /**
     * P0-6 fix (F-3): the step a resumed session lands on - the first step
     * without a saved result. Zero for a fresh session.
     */
    val startIndex: Int = 0,
    /** Bumped when the user consciously restarts; the UI re-reads startIndex. */
    val restartKey: Int = 0,
    // P0-11: live coach feedback + session-end motivation summary
    val animationsOn: Boolean = true,
    val stepFeedback: CoachMessage? = null,
    val coachMood: CoachMood = CoachMood.CHEER,
    val unlockedTitles: List<String> = emptyList(),
    val tracks: ProgressTracks? = null,
)

/**
 * Session runner (PRD 4.5): warm-up -> exercises (with reps, timer, success &
 * difficulty feedback) -> game -> fatigue check -> automatic progress saving.
 * Every interaction is persisted immediately, so an abrupt kill never loses the session.
 */
class SessionViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state
    private val json = Json { ignoreUnknownKeys = true }

    private var results: MutableList<ExerciseResult> = mutableListOf()
    private var sessionId: Long = -1L
    private var durationMin: Int = 0

    fun load() {
        viewModelScope.launch {
            try {
                val content = container.contentRepository.load()
                val profile = container.profileRepository.getProfile()
                val active = container.trainingRepository.activeSession()
                if (active != null && profile != null) {
                    // Resume the interrupted session with its original plan (PRD 10).
                    val exerciseIds = json.decodeFromString<List<String>>(active.exerciseIdsJson)
                    val reasons = json.decodeFromString<List<String>>(active.reasonsJson)
                    val plan = TodayPlan(
                        week = active.week, weekTheme = "", sessionType = active.sessionType,
                        title = active.title, skillId = active.skillId,
                        lesson = active.lessonId?.let { content.lessonById(it) },
                        exercises = exerciseIds.mapNotNull { content.exerciseById(it) },
                        game = active.gameId?.let { content.gameById(it) },
                        warmup = content.exerciseById(PlanGenerator.WARMUP_ID),
                        cooldown = content.exerciseById(PlanGenerator.COOLDOWN_ID),
                        reasons = reasons, adjusted = false, warnings = emptyList(),
                    )
                    sessionId = active.id
                    results = json.decodeFromString<List<ExerciseResultItem>>(active.exerciseResultsJson)
                        .map {
                            ExerciseResult(
                                exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                                successRate = it.successRate,
                                difficulty = Difficulty.from(it.difficulty), helpNeeded = it.helpNeeded,
                            )
                        }.toMutableList()
                    // P0-6 fix (F-3): resume on the first step without a saved
                    // result instead of always restarting from the warm-up.
                    val startIndex = SessionResume.firstIncompleteStepIndex(
                        warmupId = PlanGenerator.WARMUP_ID,
                        exerciseIds = exerciseIds,
                        gameId = active.gameId,
                        cooldownId = PlanGenerator.COOLDOWN_ID,
                        savedExerciseIds = results.map { it.exerciseId }.toSet(),
                        gameApplied = active.gameApplied,
                    )
                    _state.value = SessionUiState(
                        loading = false, plan = plan, resumedFrom = active,
                        startIndex = startIndex,
                        animationsOn = container.settingsRepository.settings.first().animationsOn,
                    )
                } else if (profile != null) {
                    val options = profile.environments.sortedBy { it.ordinal }
                    if (options.size > 1) {
                        // Audit fix (P0): with both HOME and FIELD available the child
                        // picks today's real training context before the plan is built,
                        // so field-only exercises are never presented as home exercises.
                        _state.value = SessionUiState(loading = false, chooseContext = true, envOptions = options)
                    } else {
                        startSessionFor(profile, content, options.first())
                    }
                } else {
                    _state.value = SessionUiState(loading = false, error = "ابتدا پروفایل بسازید.")
                }
            } catch (e: Exception) {
                _state.value = SessionUiState(loading = false, error = "خطا: ${e.message}")
            }
        }
    }

    /** Called from the context chooser when the child has more than one environment. */
    fun startIn(context: Environment) {
        viewModelScope.launch {
            try {
                val content = container.contentRepository.load()
                val profile = container.profileRepository.getProfile() ?: return@launch
                startSessionFor(profile, content, context)
            } catch (e: Exception) {
                _state.value = SessionUiState(loading = false, error = "خطا: ${e.message}")
            }
        }
    }

    private suspend fun startSessionFor(
        profile: com.footballiq.kids.domain.model.PlayerProfile,
        content: com.footballiq.kids.domain.model.ContentPack,
        context: Environment,
    ) {
        val appState = container.profileRepository.ensureAppState(content.contentVersion)
        val learning = container.trainingRepository.learningState(appState.currentWeek)
        val plan = PlanGenerator().generate(profile, content, learning, context)
        sessionId = container.trainingRepository.startSession(
            week = plan.week, sessionType = plan.sessionType, skillId = plan.skillId,
            title = plan.title, context = context,
            reasons = plan.reasons,
            lessonId = plan.lesson?.id, gameId = plan.game?.id,
            exerciseIds = plan.exercises.map { it.id },
        )
        _state.value = SessionUiState(loading = false, plan = plan, animationsOn = container.settingsRepository.settings.first().animationsOn)
    }

    fun saveStep(exercise: Exercise, reps: Int, success: Float, difficulty: Difficulty, helpNeeded: Boolean) {
        viewModelScope.launch {
            // P0-11: honest improvement fact needs the PREVIOUS attempt of the same exercise.
            val previous = results.firstOrNull { it.exerciseId == exercise.id }
            results.removeAll { it.exerciseId == exercise.id }
            results.add(
                ExerciseResult(
                    exerciseId = exercise.id, skillId = exercise.skillId, repsDone = reps,
                    successRate = success, difficulty = difficulty, helpNeeded = helpNeeded,
                )
            )
            container.trainingRepository.saveProgress(sessionId, results)

            // Coach feedback driven by the REAL event (never generic praise).
            val event = if (success < 0.5f) CoachEvent.STEP_RETRY_AFTER_MISS else CoachEvent.STEP_SUCCESS
            val msg = container.motivationRepository.coachMessage(
                event,
                FeedbackFacts(
                    exerciseTitle = exercise.titleFa,
                    repCount = reps,
                    successRate = success,
                    improved = previous != null && success > previous.successRate,
                ),
            )
            _state.value = _state.value.copy(stepFeedback = msg)
            container.coachNarrator.speak(msg.text)
            if (success >= 0.7f) container.soundManager.play(SoundManager.Sfx.SUCCESS)
        }
    }

    fun saveGameResult(rate: Float) {
        viewModelScope.launch {
            container.trainingRepository.saveProgress(sessionId, results, gameApplied = true, gameSuccessRate = rate)
        }
    }

    fun complete(fatigue: FatigueReport) {
        viewModelScope.launch {
            try {
                val outcome = container.trainingRepository.completeSession(sessionId, fatigue, durationMin.coerceAtLeast(1))
                // P0-11: motivation engine - tracks, achievements, journey + coach finale
                val content = container.contentRepository.load()
                val levelOf = content.skills.associate { it.id to it.level }
                val titleOf = content.skills.associate { it.id to it.title }
                val motivation = container.motivationRepository.onSessionCompleted(
                    sessionId, outcome.promoted,
                    skillLevelOf = { levelOf[it] },
                    skillTitleOf = { id -> titleOf[id] ?: id },
                )
                // Celebration sounds hierarchy: promotion > badge > success
                val sfx = when {
                    outcome.promoted -> SoundManager.Sfx.LEVELUP
                    motivation.newlyUnlocked.isNotEmpty() -> SoundManager.Sfx.BADGE
                    outcome.successRate >= 0.7f -> SoundManager.Sfx.SUCCESS
                    else -> SoundManager.Sfx.CLICK
                }
                container.soundManager.play(sfx)
                container.coachNarrator.speak(motivation.finalMessage.text)
                _state.value = _state.value.copy(
                    finished = true,
                    finishedMessage = motivation.finalMessage.text,
                    finishedSuccess = outcome.successRate,
                    promoted = outcome.promoted,
                    coachMood = motivation.finalMessage.mood,
                    unlockedTitles = motivation.newlyUnlocked.map { it.titleFa },
                    tracks = motivation.tracks,
                )
            } catch (e: Exception) {
                container.soundManager.play(SoundManager.Sfx.ERROR)
                _state.value = _state.value.copy(error = "خطا در پایان جلسه: ${e.message}")
            }
        }
    }

    /** Short click feedback when the child advances a step. */
    fun playStepClick() {
        container.soundManager.play(SoundManager.Sfx.CLICK)
    }

    fun addDuration(min: Int) { durationMin += min }

    /**
     * P0-6 fix (F-3): conscious restart requested by the user. Clears the
     * saved step results; the child then replays the session from the warm-up.
     */
    fun restartFromBeginning() {
        viewModelScope.launch {
            try {
                container.trainingRepository.restartSession(sessionId)
                results = mutableListOf()
                _state.value = _state.value.copy(
                    startIndex = 0,
                    restartKey = _state.value.restartKey + 1,
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "خطا در شروع دوباره: ${e.message}")
            }
        }
    }
}

@Composable
fun SessionScreen(
    container: AppContainer,
    onFinished: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val viewModel = remember { SessionViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    // P0-6 fix (F-3): a resumed session lands on its first incomplete step,
    // not on the warm-up. The key re-reads startIndex after a conscious
    // restart; ordinary step navigation is unaffected.
    var stepIndex by remember(state.restartKey) { mutableIntStateOf(state.startIndex) }
    var showRestartDialog by remember { mutableStateOf(false) }

    when {
        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        state.error != null -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(state.error ?: "", style = MaterialTheme.typography.bodyLarge)
        }
        state.chooseContext -> ContextChooser(state.envOptions, onSelected = { viewModel.startIn(it) })
        state.finished -> FinishedStep(state, onFinished)
        state.plan != null -> {
            val plan = state.plan!!
            val steps = buildList {
                add(Kind.WARMUP to plan.warmup)
                plan.exercises.forEach { add(Kind.EXERCISE to it) }
                if (plan.game != null) add(Kind.GAME to null)
                add(Kind.COOLDOWN to plan.cooldown)
                add(Kind.FATIGUE to null)
            }
            val current = steps[stepIndex.coerceIn(0, steps.size - 1)]

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("جلسه ${plan.sessionType}: ${plan.title}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "هفته ${faDigits(plan.week)} • مرحله ${faDigits(stepIndex + 1)} از ${faDigits(steps.size)}",
                    style = MaterialTheme.typography.bodySmall, color = InkSoft,
                )
                if (state.resumedFrom != null) {
                    // P0-6 fix (F-3): say honestly that this is a resumed session,
                    // and make starting over an explicit, confirmed choice.
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "جلسه ناتمام قبلی از مرحله ${faDigits(stepIndex + 1)} ادامه پیدا می‌کند.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { showRestartDialog = true },
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("شروع دوباره") }
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (stepIndex + 1f) / steps.size },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                // P0-11: live coach feedback right where the child acts
                state.stepFeedback?.let { fb ->
                    CoachStrip(message = fb, characterSize = 48.dp, animate = state.animationsOn)
                    Spacer(Modifier.height(8.dp))
                }
                when (current.first) {
                    Kind.WARMUP -> ExerciseStep(
                        exercise = current.second!!, label = "گرم‌کردن",
                        onNext = { reps, success, diff, help ->
                            viewModel.saveStep(current.second!!, reps, success, diff, help)
                            viewModel.addDuration(3)
                            viewModel.playStepClick()
                            stepIndex++
                        },
                        onOpenExercise = onOpenExercise,
                        showRating = false,
                    )
                    Kind.EXERCISE -> ExerciseStep(
                        exercise = current.second!!, label = "تمرین اصلی",
                        onNext = { reps, success, diff, help ->
                            viewModel.saveStep(current.second!!, reps, success, diff, help)
                            viewModel.addDuration(current.second!!.durationMin)
                            stepIndex++
                        },
                        onOpenExercise = onOpenExercise,
                        showRating = true,
                    )
                    Kind.GAME -> GameStep(
                        game = plan.game!!, onNext = { rate ->
                            viewModel.saveGameResult(rate)
                            viewModel.addDuration(10)
                            stepIndex++
                        },
                    )
                    Kind.COOLDOWN -> ExerciseStep(
                        exercise = current.second!!, label = "سردکردن",
                        onNext = { reps, success, diff, help ->
                            viewModel.saveStep(current.second!!, reps, success, diff, help)
                            viewModel.addDuration(2)
                            stepIndex++
                        },
                        onOpenExercise = onOpenExercise,
                        showRating = false,
                    )
                    Kind.FATIGUE -> FatigueStep(
                        onComplete = { viewModel.complete(it) },
                    )
                }
                Spacer(Modifier.height(20.dp))
            }

            if (showRestartDialog) {
                AlertDialog(
                    onDismissRequest = { showRestartDialog = false },
                    title = { Text("شروع دوباره جلسه؟") },
                    text = { Text("نتیجه‌های ثبت‌شده این جلسه پاک می‌شود و از گرم‌کردن از ابتدا شروع می‌کنی. مطمئنی؟") },
                    confirmButton = {
                        TextButton(onClick = {
                            showRestartDialog = false
                            viewModel.restartFromBeginning()
                        }) { Text("بله، از ابتدا") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRestartDialog = false }) { Text("نه، ادامه می‌دهم") }
                    },
                )
            }
        }
    }
}

private enum class Kind { WARMUP, EXERCISE, GAME, COOLDOWN, FATIGUE }

@Composable
private fun ExerciseStep(
    exercise: Exercise,
    label: String,
    showRating: Boolean,
    onOpenExercise: (String) -> Unit,
    onNext: (reps: Int, success: Float, difficulty: Difficulty, help: Boolean) -> Unit,
) {
    var reps by remember { mutableIntStateOf(0) }
    var success by remember { mutableStateOf(0.7f) }
    var difficulty by remember { mutableStateOf(Difficulty.OK) }
    var help by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var timerOn by remember { mutableStateOf(false) }

    LaunchedEffect(timerOn) {
        while (timerOn) {
            kotlinx.coroutines.delay(1000)
            seconds++
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "$label: ${exercise.titleFa}") {
            Text("هدف: ${exercise.objective}", style = MaterialTheme.typography.bodyMedium)
            Text("تکرار پیشنهادی: ${exercise.reps}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Spacer(Modifier.height(6.dp))
            Text("مراحل:", style = MaterialTheme.typography.titleSmall)
            exercise.steps.forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text("${faDigits(i + 1)}. ", color = MaterialTheme.colorScheme.primary)
                    Text(s, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { timerOn = !timerOn }, shape = RoundedCornerShape(12.dp)) {
                    Text(if (timerOn) "توقف زمان‌سنج" else "شروع زمان‌سنج")
                }
                Text("⏱ ${faDigits(seconds / 60)}:${faDigits(seconds % 60).padStart(2, '۰')}", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { onOpenExercise(exercise.id) }, shape = RoundedCornerShape(12.dp)) {
                    Text("جزئیات و انیمیشن")
                }
            }
        }

        SectionCard(title = "ثبت اجرا") {
            StepperRow("تعداد تکرار انجام‌شده", reps, onDecrement = { if (reps > 0) reps-- }, onIncrement = { reps++ })
            Text("چند درصد تکرارها خوب اجرا شد؟ ${faDigits((success * 100).toInt())}٪", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = success,
                onValueChange = { success = it },
                valueRange = 0f..1f,
                steps = 9,
            )
            Text("حس تمرین چطور بود؟", style = MaterialTheme.typography.bodyMedium)
            ChoiceChipsRow(
                options = Difficulty.entries.map { it.id to it.labelFa },
                selectedId = difficulty.id,
                onSelect = { difficulty = Difficulty.from(it) },
            )
            ChoiceChipsRow(
                options = listOf("no" to "بدون کمک انجام دادم", "yes" to "کمک گرفتم"),
                selectedId = if (help) "yes" else "no",
                onSelect = { help = it == "yes" },
            )
        }

        Button(
            onClick = { onNext(reps, success, difficulty, help) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("ثبت و مرحله بعد") }
    }
}

@Composable
private fun GameStep(game: GameScenario, onNext: (Float) -> Unit) {
    var rate by remember { mutableStateOf(0.6f) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "بازی: ${game.title}") {
            Text("بازیکنان: ${game.players}", style = MaterialTheme.typography.bodyMedium)
            Text("آماده‌سازی: ${game.setup}", style = MaterialTheme.typography.bodyMedium)
            Text("قوانین:", style = MaterialTheme.typography.titleSmall)
            game.rules.forEachIndexed { i, r ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text("${faDigits(i + 1)}. ", color = MaterialTheme.colorScheme.primary)
                    Text(r, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("معیار موفقیت: ${game.successCriteria}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            if (game.safety.isNotEmpty()) {
                Text("ایمنی: ${game.safety.joinToString("؛ ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        // Audit fix (P0): every multiplayer game ships a real single-player adaptation.
        game.soloVariant?.let { solo ->
            SectionCard(title = "اگر امروز تنها هستی") {
                Text(solo, style = MaterialTheme.typography.bodyMedium)
            }
        }
        SectionCard(title = "نتیجه بازی") {
            Text("چند درصد موقعیت‌ها را خوب اجرا کردی؟ ${faDigits((rate * 100).toInt())}٪", style = MaterialTheme.typography.bodyMedium)
            Slider(value = rate, onValueChange = { rate = it }, valueRange = 0f..1f, steps = 9)
        }
        Button(
            onClick = { onNext(rate) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("پایان بازی و ادامه") }
    }
}

@Composable
private fun FatigueStep(onComplete: (FatigueReport) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoachBubble("حال و بدنت الان چطور است؟ صادقانه بگو؛ سلامتی‌ات مهم‌تر از هر تمرینی است.")
        SectionCard(title = "ارزیابی پایان جلسه") {
            FatigueReport.entries.forEach { fatigue ->
                Card(
                    onClick = { onComplete(fatigue) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (fatigue == FatigueReport.PAIN) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Text(
                        fatigue.labelFa,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
    }
}

/** Audit fix (P0): pick today's real training context when both HOME and FIELD are available. */
@Composable
private fun ContextChooser(options: List<Environment>, onSelected: (Environment) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(40.dp))
        CoachBubble("امروز کجا تمرین می‌کنی؟ برنامه بر اساس محیطی که انتخاب کنی تنظیم می‌شود.")
        Spacer(Modifier.height(8.dp))
        options.forEach { env ->
            Button(
                onClick = { onSelected(env) },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(
                    env.labelFa,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Text(
            "تمرین‌های مخصوص زمین، فقط وقتی زمین را انتخاب کنی نمایش داده می‌شوند؛ نسخه امن خانگی آن‌ها در حالت خانه جایگزین می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSoft,
        )
    }
}

@Composable
private fun FinishedStep(state: SessionUiState, onFinished: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        if (state.promoted) {
            Text("🎉 مرحله بعدی!", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        } else {
            Text("جلسه ثبت شد!", style = MaterialTheme.typography.headlineMedium)
        }
        // P0-11: the coach character reacts with the mood matched to the real outcome
        SuccessBurst(visible = true, animate = state.animationsOn)
        CoachStrip(message = CoachMessage(state.finishedMessage, state.coachMood), characterSize = 72.dp, animate = state.animationsOn)

        // the three INDEPENDENT tracks - even a hard session shows growth
        state.tracks?.let { tracks ->
            SectionCard(title = "پیشرفت امروز تو") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    tracks.all.forEach { TrackRing(it, animate = state.animationsOn) }
                }
            }
        }

        if (state.unlockedTitles.isNotEmpty()) {
            SectionCard(title = "نشان‌های جدید") {
                state.unlockedTitles.forEach { Text("🏆 $it", style = MaterialTheme.typography.bodyLarge) }
            }
        }

        SectionCard(title = "خلاصه جلسه") {
            Text("درصد اجرای موفق: ${faDigits((state.finishedSuccess * 100).toInt())}٪", style = MaterialTheme.typography.bodyLarge)
            Text("پیشرفت بعد از این جلسه به‌صورت خودکار ثبت شد.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Button(
            onClick = onFinished,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("بازگشت به خانه") }
    }
}
