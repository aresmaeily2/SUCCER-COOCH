package com.footballiq.kids.ui.academy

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AcademyUiState(
    val loading: Boolean = true,
    val skills: List<Skill> = emptyList(),
    val scores: Map<String, com.footballiq.kids.domain.model.SkillProgress?> = emptyMap(),
)

class AcademyViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(AcademyUiState())
    val state: StateFlow<AcademyUiState> = _state

    fun load() {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val progress = container.trainingRepository.allProgress()
            val byId = progress.associateBy { it.skillId }
            _state.value = AcademyUiState(
                loading = false,
                skills = content.skills,
                scores = content.skills.associate { it.id to byId[it.id] },
            )
        }
    }
}

/** The academy: skill ladder levels 0..7 with learning status (PRD 4.3). */
@Composable
fun AcademyScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenSkill: (String) -> Unit,
) {
    val viewModel = remember { AcademyViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("آکادمی آموزشی", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "مسیر هشت‌سطحی مهارت؛ ارتقا فقط با شواهد یادگیری، نه با گذر زمان.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSoft,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        if (state.loading) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            state.skills.forEach { skill ->
                val progressRecord = state.scores[skill.id]
                val score = progressRecord?.takeIf { it.assessed }?.score ?: SkillScore.NOT_YET
                Card(
                    onClick = { onOpenSkill(skill.id) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            score.value >= SkillScore.RELIABLE.value -> MaterialTheme.colorScheme.primary
                            score.value >= SkillScore.INDEPENDENT_UNSTABLE.value -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                score.value >= SkillScore.RELIABLE.value -> Icon(Icons.Filled.Check, null, tint = Color.White)
                                else -> Text("سطح ${faDigits(skill.level)}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                skill.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (score.value >= SkillScore.RELIABLE.value) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                skill.goal,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (score.value >= SkillScore.RELIABLE.value) Color.White.copy(alpha = 0.85f) else InkSoft,
                            )
                        }
                        Text(
                            progressRecord?.scoreLabelFa ?: "هنوز ارزیابی نشده",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (score.value >= SkillScore.RELIABLE.value) Color.White else InkSoft,
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
