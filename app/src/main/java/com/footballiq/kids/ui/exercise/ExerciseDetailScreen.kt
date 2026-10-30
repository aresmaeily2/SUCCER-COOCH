package com.footballiq.kids.ui.exercise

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.ui.components.MotionDiagram
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ExerciseDetailUiState(
    val loading: Boolean = true,
    val exercise: Exercise? = null,
    val animation: MotionAnimation? = null,
    val animationsOn: Boolean = true,
    val environment: Environment = Environment.HOME,
)

class ExerciseDetailViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ExerciseDetailUiState())
    val state: StateFlow<ExerciseDetailUiState> = _state

    fun load(exerciseId: String) {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val exercise = content.exerciseById(exerciseId) ?: return@launch
            val settings = container.settingsRepository.settings.first()
            val profile = container.profileRepository.getProfile()
            _state.value = ExerciseDetailUiState(
                loading = false,
                exercise = exercise,
                animation = exercise.animationId?.let { content.animationById(it) },
                animationsOn = settings.animationsOn,
                environment = profile?.defaultEnvironment ?: Environment.HOME,
            )
        }
    }
}

/** Full exercise page with every PRD section-6 field (screen 5 of PRD 9). */
@Composable
fun ExerciseDetailScreen(
    container: AppContainer,
    exerciseId: String,
    onBack: () -> Unit,
    onStartSession: () -> Unit,
) {
    val viewModel = remember { ExerciseDetailViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(exerciseId) { viewModel.load(exerciseId) }

    var playing by remember { mutableStateOf(true) }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val ex = state.exercise ?: return

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Column {
                Text(ex.titleFa, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "تقویت مهارت سطح ${fa(ex.level)} • ${fa(ex.durationMin)} دقیقه",
                    style = MaterialTheme.typography.bodySmall, color = InkSoft,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionCard(title = "هدف تمرین") { Text(ex.objective, style = MaterialTheme.typography.bodyMedium) }

        if (state.animation != null) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "انیمیشن حرکت") {
                MotionDiagram(state.animation, playing = state.animationsOn && playing)
                OutlinedButton(onClick = { playing = !playing }, shape = RoundedCornerShape(12.dp)) {
                    Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (playing) "توقف" else "پخش")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "چه چیزی لازم است؟") {
            Text("تجهیزات: ${ex.equipment.joinToString("، ").ifEmpty { "هیچ" }}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "محیط: " + ex.environments.joinToString(" / ") { envId ->
                    Environment.from(envId).labelFa
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (ex.prerequisites.isNotEmpty()) {
                Text("پیش‌نیاز: ${ex.prerequisites.joinToString("، ")}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        // Environment-specific variants (PRD 6) - show the one matching the current
        // default environment first; with both environments selected both are relevant.
        val variant = when (state.environment) {
            Environment.HOME -> ex.homeVariant
            Environment.FIELD -> ex.outdoorVariant
        }
        if (variant != null) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "نسخه مخصوص ${state.environment.labelFa}") {
                Text(variant, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "مراحل اجرا • ${ex.reps}") {
            ex.steps.forEachIndexed { i, step ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("${fa(i + 1)}. ", color = MaterialTheme.colorScheme.primary)
                    Text(step, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (ex.tips.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "نکات آموزشی") {
                ex.tips.forEach { Row { Text("💡 ", color = MaterialTheme.colorScheme.secondary); Text(it, style = MaterialTheme.typography.bodyMedium) } }
            }
        }

        if (ex.commonMistakes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "اشتباهات رایج و اصلاح") {
                ex.commonMistakes.forEach {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("✗ ${it.mistake}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                            Text("✓ ${it.fix}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "نسخه‌های دشواری") {
            ex.easier?.let { Text("آسان‌تر: $it", style = MaterialTheme.typography.bodyMedium) }
            ex.harder?.let { Text("دشوارتر: $it", style = MaterialTheme.typography.bodyMedium) }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "معیار موفقیت و ارزیابی") {
            Text("معیار موفقیت: ${ex.successCriteria}", style = MaterialTheme.typography.bodyMedium)
            Text("روش ارزیابی: ${ex.evaluationMethod}", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        }

        if (ex.safety.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "هشدارهای ایمنی") {
                ex.safety.forEach { Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onStartSession,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("این تمرین را در جلسه امروز انجام بده") }
        Spacer(Modifier.height(24.dp))
    }
}

private fun fa(v: Int) = com.footballiq.kids.core.theme.faDigits(v)
