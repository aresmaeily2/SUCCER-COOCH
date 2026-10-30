package com.footballiq.kids.ui.assessment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.domain.engine.CoachMessages
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.ui.components.CoachBubble
import com.footballiq.kids.ui.components.ScoreScaleRow
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AssessmentUiState(
    val loading: Boolean = true,
    val assessment: Assessment? = null,
    val exercise: Exercise? = null,
)

class AssessmentViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(AssessmentUiState())
    val state: StateFlow<AssessmentUiState> = _state

    fun load(assessmentId: String) {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val assessment = content.assessmentById(assessmentId) ?: return@launch
            _state.value = AssessmentUiState(
                loading = false,
                assessment = assessment,
                exercise = assessment.exerciseId?.let { content.exerciseById(it) },
            )
        }
    }

    fun save(
        assessment: Assessment, score: Int, confidence: Confidence, note: String?,
        onSaved: (String) -> Unit,
    ) {
        viewModelScope.launch {
            container.trainingRepository.recordAssessment(
                assessmentId = assessment.id, skillId = assessment.skillId,
                score = score, source = DataSource.SELF, confidence = confidence, note = note,
            )
            // Real sound feedback (audit fix P1).
            container.soundManager.play(com.footballiq.kids.core.sound.SoundManager.Sfx.SUCCESS)
            onSaved(CoachMessages.assessmentFeedback(score))
        }
    }
}

/** Guided assessment with the PRD 0..3 scale and criteria cards (PRD 4.6). */
@Composable
fun AssessmentScreen(
    container: AppContainer,
    assessmentId: String,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel = remember { AssessmentViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(assessmentId) { viewModel.load(assessmentId) }

    var score by remember { mutableIntStateOf(-1) }
    var confidence by remember { mutableStateOf(Confidence.MEDIUM) }
    var note by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val assessment = state.assessment ?: return

    if (savedMessage != null) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(30.dp))
            Text("ارزیابی ثبت شد", style = MaterialTheme.typography.headlineMedium)
            CoachBubble(savedMessage!!)
            Button(
                onClick = onSaved,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text("بازگشت") }
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("ارزیابی", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(assessment.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        SectionCard(title = "راهنما") {
            Text(assessment.instructions, style = MaterialTheme.typography.bodyMedium)
            state.exercise?.let {
                Text("تمرین مربوطه: ${it.titleFa} — ${it.reps}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "چه چیزهایی ارزیابی می‌شود؟") {
            assessment.checks.forEach { Row { Text("✓ ", color = MaterialTheme.colorScheme.secondary); Text(it, style = MaterialTheme.typography.bodyMedium) } }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "امتیاز ۰ تا ۳ را انتخاب کن") {
            assessment.criteria.forEach { (key, text) ->
                val s = key.toIntOrNull() ?: 0
                Card(
                    onClick = { score = s },
                    colors = CardDefaults.cardColors(
                        containerColor = if (score == s) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Text(
                        "امتیاز ${fa(s)} — $text",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "اطمینان به داده") {
            Text("چقدر از این ارزیابی مطمئنی؟", style = MaterialTheme.typography.bodyMedium)
            com.footballiq.kids.ui.components.ChoiceChipsRow(
                options = Confidence.entries.map { it.id to it.labelFa },
                selectedId = confidence.id,
                onSelect = { confidence = Confidence.from(it) },
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("یادداشت (اختیاری)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (assessment.safety.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("ایمنی: ${assessment.safety.joinToString("؛ ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                viewModel.save(assessment, score, confidence, note.ifBlank { null }) { msg ->
                    savedMessage = msg
                }
            },
            enabled = score >= 0,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text(if (score >= 0) "ثبت ارزیابی" else "اول امتیاز را انتخاب کن") }
        Spacer(Modifier.height(24.dp))
    }
}

private fun fa(v: Int) = com.footballiq.kids.core.theme.faDigits(v)
