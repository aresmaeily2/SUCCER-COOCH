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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.data.repo.PinCheck
import com.footballiq.kids.domain.progress.ParentReport
import com.footballiq.kids.data.repo.ProgressRepository
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.ui.components.ScoreScaleRow
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.StatChip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Stages of the REAL parent authentication path (P0-8).
 *
 * Every entry starts locked at the math gate (child lock, PRD 9). Passing it
 * leads to the PIN credential layer: first-time SETUP when no PIN exists yet,
 * otherwise PIN ENTRY with the persisted failed-attempt lockout. Sensitive
 * operations run only in the UNLOCKED stage, and leaving the parent area
 * (back, navigation, process death) drops the state and re-locks everything.
 */
enum class ParentGate { LOADING, MATH, PIN_SETUP, PIN_ENTRY, UNLOCKED }

data class ParentUiState(
    val gate: ParentGate = ParentGate.LOADING,
    val report: ParentReport? = null,
    val skillTitles: Map<String, String> = emptyMap(),
    val skillProgress: List<SkillProgress> = emptyList(),
    val pendingAssessments: List<com.footballiq.kids.data.local.AssessmentEntity> = emptyList(),
    // math gate
    val mathA: Int = 0,
    val mathB: Int = 0,
    // pin setup
    val setupError: String? = null,
    // pin entry
    val pinError: String? = null,
    /** > 0 while the PIN entry is locked after failed attempts (seconds). */
    val lockRemainingSec: Int = 0,
    /** Second confirmation step of the irreversible data deletion (unlocked only). */
    val deleteArmed: Boolean = false,
    /** Defense-in-depth note when a sensitive op was rejected while locked. */
    val message: String? = null,
)

/**
 * Parent area view model (P0-8): the PIN is now enforced in the real
 * production path. Setup stores only a salted PBKDF2 record (via the existing
 * SettingsRepository - never plain text, never a default code). Verification
 * goes through checkParentPin which counts failures and returns LOCKED after
 * three wrong attempts for 30 seconds (persisted across kills AND device-clock
 * changes - the window only expires when both the wall clock and the monotonic
 * boot clock agree it has passed; P0-9).
 * The unlocked flag lives only in this view model instance: exiting the area
 * or killing the app always re-locks the parent section.
 */
class ParentViewModel(
    private val container: AppContainer,
    private val lockTickMs: Long = 1_000L,
) : ViewModel() {

    private val _state = MutableStateFlow(ParentUiState())
    val state: StateFlow<ParentUiState> = _state

    private var lockJob: Job? = null

    /** Every cold entry to the parent area starts locked at the math gate. */
    fun load() {
        lockJob?.cancel()
        _state.value = freshLockedState()
    }

    fun submitMathAnswer(answer: Int?) {
        if (_state.value.gate != ParentGate.MATH) return
        if (answer != null && answer == _state.value.mathA * _state.value.mathB) {
            viewModelScope.launch {
                val settings = container.settingsRepository.settings.first()
                if (settings.parentPinHash == null) {
                    // First visit: no credential exists yet - secure setup (no default PIN).
                    _state.value = _state.value.copy(gate = ParentGate.PIN_SETUP, setupError = null)
                } else {
                    _state.value = _state.value.copy(gate = ParentGate.PIN_ENTRY, pinError = null)
                    val remaining = container.settingsRepository.lockoutRemainingMs(settings)
                    if (remaining > 0) startLockCountdown(remaining) else _state.value = _state.value.copy(lockRemainingSec = 0)
                }
            }
        } else {
            // Wrong answer: fresh question, still locked.
            _state.value = _state.value.copy(
                mathA = (MATH_A_MIN..MATH_A_MAX).random(),
                mathB = (MATH_B_MIN..MATH_B_MAX).random(),
            )
        }
    }

    /** First-time PIN creation - the only way a PIN ever comes into existence. */
    fun setupPin(pin: String, confirm: String) {
        if (_state.value.gate != ParentGate.PIN_SETUP) return
        val digits = pin.filter { it.isDigit() }
        when {
            digits.length !in PIN_MIN_LENGTH..PIN_MAX_LENGTH ->
                _state.value = _state.value.copy(setupError = "PIN باید بین ${faDigits(PIN_MIN_LENGTH)} تا ${faDigits(PIN_MAX_LENGTH)} رقم باشد.")
            confirm != digits ->
                _state.value = _state.value.copy(setupError = "تأیید PIN با PIN اصلی مطابقت ندارد.")
            else -> viewModelScope.launch {
                // Stored as versioned salted PBKDF2-HMAC-SHA256 - never plain text.
                container.settingsRepository.setParentPin(digits)
                unlock()
            }
        }
    }

    /** Real-path verification with attempt counting and temporary lockout. */
    fun submitPin(pin: String) {
        if (_state.value.gate != ParentGate.PIN_ENTRY) return
        viewModelScope.launch {
            val repo = container.settingsRepository
            when (val check = repo.checkParentPin(pin, repo.settings.first())) {
                is PinCheck.Unlocked -> unlock()
                is PinCheck.Wrong ->
                    _state.value = _state.value.copy(pinError = "PIN اشتباه است. دوباره تلاش کنید.")
                is PinCheck.Locked -> {
                    _state.value = _state.value.copy(pinError = null)
                    startLockCountdown(check.remainingMs)
                }
            }
        }
    }

    /** Leaving the parent area must require the full gate again next time. */
    fun lock() {
        lockJob?.cancel()
        _state.value = freshLockedState()
    }

    fun confirmAssessment(skillId: String) = guardedSensitiveOp {
        container.trainingRepository.confirmParent(skillId)
        loadReport()
    }

    fun adjustScore(skillId: String, score: Int) = guardedSensitiveOp {
        container.trainingRepository.applyParentAssessment(skillId, score)
        loadReport()
    }

    fun deleteAllData(onDone: () -> Unit) = guardedSensitiveOp {
        container.trainingRepository.deleteEverything()
        container.profileRepository.deleteEverything()
        container.settingsRepository.wipeAll()
        onDone()
    }

    /** Arms the second (inline) confirmation of the irreversible deletion. */
    fun requestDelete() = guardedSensitiveOp {
        _state.value = _state.value.copy(deleteArmed = true)
    }

    fun cancelDelete() = guardedSensitiveOp {
        _state.value = _state.value.copy(deleteArmed = false)
    }

    /**
     * Defense in depth (P0-8): even if code called these directly, sensitive
     * operations are rejected outside the UNLOCKED stage.
     */
    private fun guardedSensitiveOp(block: suspend () -> Unit) {
        if (_state.value.gate != ParentGate.UNLOCKED) {
            _state.value = _state.value.copy(
                message = "این عملیات فقط پس از احراز هویت والد انجام می‌شود.",
            )
            return
        }
        viewModelScope.launch { block() }
    }

    private fun unlock() {
        lockJob?.cancel()
        _state.value = _state.value.copy(
            gate = ParentGate.UNLOCKED,
            setupError = null,
            pinError = null,
            lockRemainingSec = 0,
            message = null,
        )
        viewModelScope.launch { loadReport() }
    }

    private suspend fun loadReport() {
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
        _state.value = _state.value.copy(
            report = report,
            skillTitles = content.skills.associate { it.id to it.title },
            skillProgress = progress,
            pendingAssessments = assessments.take(10),
        )
    }

    private fun startLockCountdown(remainingMs: Long) {
        lockJob?.cancel()
        lockJob = viewModelScope.launch {
            var remaining = remainingMs.coerceAtLeast(0)
            while (remaining > 0) {
                _state.value = _state.value.copy(
                    lockRemainingSec = ((remaining + 999) / 1000).toInt(),
                    pinError = null,
                )
                delay(lockTickMs)
                remaining -= lockTickMs
            }
            _state.value = _state.value.copy(lockRemainingSec = 0)
        }
    }

    private fun freshLockedState() = ParentUiState(
        gate = ParentGate.MATH,
        mathA = (MATH_A_MIN..MATH_A_MAX).random(),
        mathB = (MATH_B_MIN..MATH_B_MAX).random(),
    )

    companion object {
        const val PIN_MIN_LENGTH = 4
        const val PIN_MAX_LENGTH = 6
        /** PRD 9: simple multiplication child-lock ranges. */
        const val MATH_A_MIN = 7
        const val MATH_A_MAX = 12
        const val MATH_B_MIN = 6
        const val MATH_B_MAX = 15
    }
}

/**
 * Parent area behind the REAL authentication path (P0-8): math child-lock
 * (PRD 9) → PIN setup/verification with lockout → dashboard. Sensitive
 * actions (assessment confirmation, data deletion) are reachable only in the
 * unlocked stage (PRD 4.7 / 9 / 12).
 */
@Composable
fun ParentScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel = remember { ParentViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    when (state.gate) {
        ParentGate.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        ParentGate.MATH -> MathGateContent(state, viewModel, onBack)
        ParentGate.PIN_SETUP -> PinSetupContent(viewModel, onBack)
        ParentGate.PIN_ENTRY -> PinEntryContent(state, viewModel, onBack)
        ParentGate.UNLOCKED -> ParentDashboardContent(state, viewModel, onBack)
    }
}

@Composable
private fun MathGateContent(state: ParentUiState, viewModel: ParentViewModel, onBack: () -> Unit) {
    var answer by remember { mutableStateOf("") }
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
        Text("${faDigits(state.mathA)} × ${faDigits(state.mathB)} = ؟", style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(
            value = answer,
            onValueChange = { answer = it.filter { ch -> ch.isDigit() } },
            label = { Text("پاسخ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.testTag("parent_math_answer"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    viewModel.submitMathAnswer(answer.toIntOrNull())
                    answer = ""
                },
                shape = RoundedCornerShape(14.dp),
            ) { Text("ورود") }
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text("بازگشت") }
        }
    }
}

@Composable
private fun PinSetupContent(viewModel: ParentViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(30.dp))
        Text("بخش والد", style = MaterialTheme.typography.headlineMedium)
        Text(
            "برای اولین ورود، یک PIN والد بسازید. از این پس، دیدن گزارش و انجام تغییرات هر بار با همین PIN باز می‌شود.",
            style = MaterialTheme.typography.bodyLarge, color = InkSoft,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(ParentViewModel.PIN_MAX_LENGTH) },
            label = { Text("PIN والد (۴ تا ۶ رقم)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.testTag("parent_pin_setup"),
        )
        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it.filter { ch -> ch.isDigit() }.take(ParentViewModel.PIN_MAX_LENGTH) },
            label = { Text("تأیید PIN") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.testTag("parent_pin_confirm"),
        )
        state.setupError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { viewModel.setupPin(pin, confirm) },
                shape = RoundedCornerShape(14.dp),
            ) { Text("ثبت PIN") }
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text("بازگشت") }
        }
        Text(
            "PIN فقط روی همین گوشی به‌صورت رمزنگاری‌شده ذخیره می‌شود و به کودک داده نشود. اگر PIN فراموش شود، برای بازیابی باید داده‌های برنامه از تنظیمات اندروید پاک شوند.",
            style = MaterialTheme.typography.bodySmall, color = InkSoft,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun PinEntryContent(state: ParentUiState, viewModel: ParentViewModel, onBack: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    val locked = state.lockRemainingSec > 0
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(30.dp))
        Text("بخش والد", style = MaterialTheme.typography.headlineMedium)
        Text(
            "برای ورود به بخش والد، PIN خود را وارد کنید:",
            style = MaterialTheme.typography.bodyLarge, color = InkSoft,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(ParentViewModel.PIN_MAX_LENGTH) },
            label = { Text("PIN والد") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            enabled = !locked,
            modifier = Modifier.testTag("parent_pin_entry"),
        )
        state.pinError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (locked) {
            Text(
                "به‌دلیل تلاش‌های ناموفق، ورود ${faDigits(state.lockRemainingSec)} ثانیه غیرفعال است.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { viewModel.submitPin(pin); pin = "" },
                enabled = !locked,
                shape = RoundedCornerShape(14.dp),
            ) { Text("ورود") }
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text("بازگشت") }
        }
    }
}

@Composable
private fun ParentDashboardContent(state: ParentUiState, viewModel: ParentViewModel, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                viewModel.lock() // P0-8: leaving the parent area re-locks it.
                onBack()
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("بخش والد", style = MaterialTheme.typography.headlineSmall)
        }
        // P0-9: the defense-in-depth rejection (sensitive op while locked) is
        // now visible to the user instead of being silently swallowed.
        state.message?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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
            if (!state.deleteArmed) {
                OutlinedButton(onClick = { viewModel.requestDelete() }, shape = RoundedCornerShape(12.dp)) {
                    Text("حذف کامل پروفایل و داده‌ها", color = MaterialTheme.colorScheme.error)
                }
            } else {
                Text("مطمئنید؟ این عمل بازگشت‌پذیر نیست.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.deleteAllData { onBack() } },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) { Text("بله، حذف کن") }
                    OutlinedButton(onClick = { viewModel.cancelDelete() }) { Text("انصراف") }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
