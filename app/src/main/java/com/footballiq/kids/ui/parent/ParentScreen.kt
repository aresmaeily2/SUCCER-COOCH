package com.footballiq.kids.ui.parent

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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.progress.ParentReport
import com.footballiq.kids.data.repo.ProgressRepository
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.ui.components.ScoreScaleRow
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StatChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ParentUiState(
    val loading: Boolean = true,
    val unlocked: Boolean = false,
    val report: ParentReport? = null,
    val skillTitles: Map<String, String> = emptyMap(),
    val skillProgress: List<SkillProgress> = emptyList(),
    val pendingAssessments: List<com.footballiq.kids.data.local.AssessmentEntity> = emptyList(),
    val message: String? = null,
)

class ParentViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ParentUiState())
    val state: StateFlow<ParentUiState> = _state

    fun load() {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            val appState = container.profileRepository.ensureAppState(content.contentVersion)
            val sessions = container.progressRepository.observeSessions().first()
            val progress = container.progressRepository.observeProgress().first()
            val assessments = container.progressRepository.observeAssessments().first()
            val report = container.progressRepository.buildReport(
                sessions = sessions,
                progress = progress,
                currentWeek = appState.currentWeek,
                skillTitles = content.skills.associate { it.id to it.title },
            )
            _state.value = ParentUiState(
                loading = false,
                unlocked = _state.value.unlocked,
                report = report,
                skillTitles = content.skills.associate { it.id to it.title },
                skillProgress = progress,
                pendingAssessments = assessments.take(10),
            )
        }
    }

    fun confirmAssessment(skillId: String) {
        viewModelScope.launch {
            container.trainingRepository.confirmParent(skillId)
            load()
        }
    }

    fun adjustScore(skillId: String, score: Int) {
        viewModelScope.launch {
            container.trainingRepository.applyParentAssessment(skillId, score)
            load()
        }
    }

    fun deleteAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            container.trainingRepository.deleteEverything()
            container.profileRepository.deleteEverything()
            container.settingsRepository.wipeAll()
            onDone()
        }
    }

    fun unlock() { _state.value = _state.value.copy(unlocked = true) }
}

/**
 * Parent area behind a simple math gate (child lock) - report, assessment
 * confirmation, and privacy controls (PRD 4.7 / 9 / 12).
 */
@Composable
fun ParentScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel = remember { ParentViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    var answer by remember { mutableStateOf("") }
    var a by remember { mutableIntStateOf((7..12).random()) }
    var b by remember { mutableIntStateOf((6..15).random()) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    if (!state.unlocked) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(30.dp))
            Text("بخش والد", style = MaterialTheme.typography.headlineMedium)
            Text(
                "برای اطمینان از اینکه بزرگسال هستید، لطفاً حاصل زیر را وارد کنید:",
                style = MaterialTheme.typography.bodyLarge, color = InkSoft,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Text("${faDigits(a)} × ${faDigits(b)} = ؟", style = MaterialTheme.typography.headlineLarge)
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it.filter { ch -> ch.isDigit() } },
                label = { Text("پاسخ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (answer.toIntOrNull() == a * b) viewModel.unlock() else { a = (7..12).random(); b = (6..15).random(); answer = "" }
                    },
                    shape = RoundedCornerShape(14.dp),
                ) { Text("ورود") }
                OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text("بازگشت") }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("بخش والد", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(10.dp))
        state.report?.let { report ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip("کل جلسات", faDigits(report.totalSessions))
                StatChip("کل دقیقه", faDigits(report.totalMinutes))
                StatChip("هفته‌های کامل", faDigits(report.streakWeeks))
            }
            Spacer(Modifier.height(12.dp))
            SectionCard(title = "خلاصه گزارش") {
                Text("مهارت‌های آموخته‌شده:", style = MaterialTheme.typography.titleSmall)
                if (report.learnedSkills.isEmpty()) Text("هنوز مهارتی به سطح «مستقل» نرسیده است.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                report.learnedSkills.forEach {
                    Text("✓ ${state.skillTitles[it.skillId] ?: it.skillId} — ${it.scoreLabelFa}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text("نیازمند تمرین بیشتر:", style = MaterialTheme.typography.titleSmall)
                if (report.skillsNeedingPractice.isEmpty()) Text("فعلاً هیچ.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                report.skillsNeedingPractice.forEach {
                    Text("• ${state.skillTitles[it.skillId] ?: it.skillId}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text("پیشنهاد هفته بعد:", style = MaterialTheme.typography.titleSmall)
                Text(report.nextWeekSuggestionFa, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "تأیید یا اصلاح ارزیابی‌ها") {
            Text(
                "ارزیابی‌های ثبت‌شده را ببینید؛ در صورت نیاز امتیاز را اصلاح کنید. نظر شما به موتور تطبیق اعتماد می‌دهد.",
                style = MaterialTheme.typography.bodySmall, color = InkSoft,
            )
            state.skillProgress.forEach { progress ->
                var editing by remember { mutableStateOf(false) }
                var newScore by remember { mutableStateOf<Int?>(null) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(state.skillTitles[progress.skillId] ?: progress.skillId, style = MaterialTheme.typography.titleSmall)
                                Text("امتیاز فعلی: ${progress.scoreLabelFa}" + if (progress.parentConfirmed) " • تأیید والد ✓" else "", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(onClick = { editing = !editing }) { Text(if (editing) "بستن" else "اصلاح") }
                        }
                        if (editing) {
                            Spacer(Modifier.height(6.dp))
                            ScoreScaleRow(selected = newScore, onSelect = { newScore = it })
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    newScore?.let { viewModel.adjustScore(progress.skillId, it) }
                                    editing = false
                                }) { Text("ثبت امتیاز جدید") }
                                OutlinedButton(onClick = { viewModel.confirmAssessment(progress.skillId) }) { Text("تأیید وضعیت فعلی") }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "حریم خصوصی") {
            Text(
                "همه داده‌ها فقط روی همین گوشی ذخیره می‌شوند؛ هیچ اطلاعاتی به سرور ارسال نمی‌شود. با حذف پروفایل، همه داده‌های محلی پاک می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            if (!confirmDelete) {
                OutlinedButton(onClick = { confirmDelete = true }, shape = RoundedCornerShape(12.dp)) {
                    Text("حذف کامل پروفایل و داده‌ها", color = MaterialTheme.colorScheme.error)
                }
            } else {
                Text("مطمئنید؟ این عمل بازگشت‌پذیر نیست.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.deleteAllData { onBack() } }) { Text("بله، حذف کن") }
                    OutlinedButton(onClick = { confirmDelete = false }) { Text("انصراف") }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
