package com.footballiq.kids.ui.lesson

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
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.Mistake
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.ui.components.MotionDiagram
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class LessonDetailUiState(
    val loading: Boolean = true,
    val lesson: Lesson? = null,
    val correctAnimation: MotionAnimation? = null,
    val errorAnimation: MotionAnimation? = null,
    val animationsOn: Boolean = true,
)

class LessonDetailViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(LessonDetailUiState())
    val state: StateFlow<LessonDetailUiState> = _state

    fun load(lessonId: String) {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val lesson = content.lessonById(lessonId) ?: return@launch
            val settings = container.settingsRepository.settings.first()
            _state.value = LessonDetailUiState(
                loading = false,
                lesson = lesson,
                correctAnimation = lesson.animationId?.let { content.animationById(it) },
                errorAnimation = lesson.errorAnimationId?.let { content.animationById(it) },
                animationsOn = settings.animationsOn,
            )
        }
    }
}

/** Lesson page: animation, steps, key points, mistakes & fixes (PRD 4.4). */
@Composable
fun LessonDetailScreen(
    container: AppContainer,
    lessonId: String,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val viewModel = remember { LessonDetailViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(lessonId) { viewModel.load(lessonId) }

    var playingCorrect by remember { mutableStateOf(true) }
    var showErrorVariant by remember { mutableStateOf(false) }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val lesson = state.lesson ?: return

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("درس: ${lesson.title}", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(lesson.summary, style = MaterialTheme.typography.bodyLarge, color = InkSoft)

        // Educational animation (correct execution vs common mistake)
        Spacer(Modifier.height(12.dp))
        SectionCard(title = if (showErrorVariant) "نمایش اشتباه رایج و اصلاح آن" else "انیمیشن اجرای صحیح") {
            val anim = if (showErrorVariant) state.errorAnimation else state.correctAnimation
            MotionDiagram(
                animation = anim,
                playing = state.animationsOn && (showErrorVariant || playingCorrect),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!showErrorVariant && state.correctAnimation != null) {
                    OutlinedButton(
                        onClick = { playingCorrect = !playingCorrect },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(if (playingCorrect) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (playingCorrect) "توقف" else "پخش")
                    }
                }
                if (state.errorAnimation != null) {
                    Button(
                        onClick = { showErrorVariant = !showErrorVariant },
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(if (showErrorVariant) "نمایش اجرای صحیح" else "اشتباه رایج را ببین") }
                }
            }
            if (!state.animationsOn) {
                Text("انیمیشن‌ها در تنظیمات خاموش شده‌اند؛ تصویر پایانی نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "هدف آموزشی") { Text(lesson.objective, style = MaterialTheme.typography.bodyMedium) }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "مراحل اجرا") {
            lesson.steps.forEachIndexed { i, step ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("${fa(i + 1)}. ", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                    Text(step, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "نکات کلیدی") {
            lesson.keyPoints.forEach { Row(Modifier.padding(vertical = 2.dp)) { Text("• ", color = MaterialTheme.colorScheme.secondary); Text(it, style = MaterialTheme.typography.bodyMedium) } }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "اشتباهات رایج و روش اصلاح") {
            lesson.commonMistakes.forEach { mistake: Mistake ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("✗ ${mistake.mistake}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text("✓ ${mistake.fix}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (lesson.safety.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "ایمنی و تجهیزات") {
                lesson.safety.forEach { Text("🛡 $it", style = MaterialTheme.typography.bodySmall, color = InkSoft) }
                Text("تجهیزات: ${lesson.equipment.joinToString("، ")}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }

        Spacer(Modifier.height(10.dp))
        SectionCard(title = "تمرین‌های این درس") {
            lesson.exerciseIds.forEach { id ->
                val ex = container.contentRepository.peek()?.exerciseById(id) ?: return@forEach
                OutlinedButton(
                    onClick = { onOpenExercise(ex.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("${ex.titleFa} — ${fa(ex.durationMin)} دقیقه") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun fa(v: Int) = com.footballiq.kids.core.theme.faDigits(v)
