package com.footballiq.kids.ui.skill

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
import androidx.compose.material.icons.filled.Assignment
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
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SkillDetailUiState(
    val loading: Boolean = true,
    val skill: Skill? = null,
    val lessons: List<Lesson> = emptyList(),
    val assessment: Assessment? = null,
    val score: SkillScore = SkillScore.NOT_YET,
    /** Audit fix: distinguishes "never assessed" from "assessed with score 0". */
    val assessed: Boolean = false,
    val practiceCount: Int = 0,
) { 
    val scoreLabelFa: String get() = if (assessed) score.labelFa else "هنوز ارزیابی نشده"
}

class SkillDetailViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SkillDetailUiState())
    val state: StateFlow<SkillDetailUiState> = _state

    fun load(skillId: String) {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val skill = content.skillById(skillId) ?: return@launch
            val progress = container.trainingRepository.allProgress().firstOrNull { it.skillId == skillId }
            _state.value = SkillDetailUiState(
                loading = false,
                skill = skill,
                lessons = skill.lessonIds.mapNotNull { content.lessonById(it) },
                assessment = content.assessments.firstOrNull { it.skillId == skillId && it.type == "SKILL" },
                score = progress?.score ?: SkillScore.NOT_YET,
                assessed = progress?.assessed ?: false,
                practiceCount = progress?.practiceCount ?: 0,
            )
        }
    }
}

/** Skill detail page: status, lessons, assessment entry (PRD 4.3 / screen 4). */
@Composable
fun SkillDetailScreen(
    container: AppContainer,
    skillId: String,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenAssessment: (String) -> Unit,
) {
    val viewModel = remember { SkillDetailViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(skillId) { viewModel.load(skillId) }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val skill = state.skill ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Column {
                Text("مهارت ${skill.title}", style = MaterialTheme.typography.headlineSmall)
                Text("سطح ${faDigits(skill.level)} از ۷", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionCard(title = "وضعیت یادگیری") {
            Text(state.scoreLabelFa, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text("تعداد جلسات تمرین: ${faDigits(state.practiceCount)}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "هدف این مهارت") {
            Text(skill.goal, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "درس‌های این مهارت") {
            state.lessons.forEach { lesson ->
                Card(
                    onClick = { onOpenLesson(lesson.id) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                        Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 2)
                    }
                }
            }
        }
        state.assessment?.let { assessment ->
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onOpenAssessment(assessment.id) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Assignment, null)
                    Spacer(Modifier.width(6.dp))
                    Text("ارزیابی این مهارت")
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
