package com.footballiq.kids.ui.settings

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.data.repo.AppSettings
import com.footballiq.kids.ui.components.SectionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SettingsUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val contentVersion: String = "",
    val profileInfo: String = "",
    /** Audit fix (P0): training environments are editable after the program started. */
    val environments: Set<com.footballiq.kids.domain.model.Environment> = emptySet(),
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state

    fun load() {
        viewModelScope.launch {
            val content = container.contentRepository.peek() ?: container.contentRepository.load()
            val settings = container.settingsRepository.settings.first()
            val profile = container.profileRepository.getProfile()
            _state.value = SettingsUiState(
                loading = false,
                settings = settings,
                contentVersion = content.contentVersion,
                profileInfo = profile?.let { p ->
                    "گروه سنی: ${p.ageGroup} • محیط: ${p.environmentsLabelFa} • تجربه: ${p.experience.labelFa}"
                } ?: "پروفایلی ثبت نشده است.",
                environments = profile?.environments ?: emptySet(),
            )
        }
    }

    /** Audit fix (P0): change the training environment after the program started. */
    fun toggleEnvironment(env: com.footballiq.kids.domain.model.Environment) {
        viewModelScope.launch {
            val current = container.profileRepository.getProfile()?.environments ?: return@launch
            val next = when (env) {
                in current -> if (current.size > 1) current - env else return@launch
                else -> current + env
            }
            container.profileRepository.updateEnvironments(next)
            load()
        }
    }

    fun setSound(on: Boolean) = viewModelScope.launch { container.settingsRepository.setSound(on); load() }
    fun setAnimations(on: Boolean) = viewModelScope.launch { container.settingsRepository.setAnimations(on); load() }
    /** P0-11: coach voice narration (on-device TTS with silent fallback). */
    fun setCoachVoice(on: Boolean) = viewModelScope.launch { container.settingsRepository.setCoachVoice(on); load() }
}

/** Settings (PRD 4.8): sound, animations, notifications, privacy info, delete profile. */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onProfileDeleted: () -> Unit,
) {
    val viewModel = remember { SettingsViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "پروفایل بازیکن") {
            Text(state.profileInfo, style = MaterialTheme.typography.bodyMedium)
            if (state.environments.isNotEmpty()) {
                Text("محیط‌های تمرین (قابل تغییر):", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.footballiq.kids.domain.model.Environment.entries.forEach { env ->
                        FilterChip(
                            selected = env in state.environments,
                            onClick = { viewModel.toggleEnvironment(env) },
                            label = { Text(env.labelFa) },
                        )
                    }
                }
                Text(
                    "اگر محیط را تغییر دهید، برنامه جلسه بعد بر اساس آن تنظیم می‌شود؛ تمرین‌های مخصوص زمین فقط در محیط زمین نمایش داده می‌شوند.",
                    style = MaterialTheme.typography.bodySmall, color = InkSoft,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // Audit fix (P1): every remaining toggle is real. The cosmetic "music"
        // and "reminder notification" toggles were removed until those features
        // are actually implemented (docs/audit-fixes-report.md).
        SectionCard(title = "صدا و انیمیشن") {
            ToggleRow("افکت‌های صوتی", state.settings.soundOn) { viewModel.setSound(it) }
            ToggleRow("انیمیشن‌های آموزشی", state.settings.animationsOn) { viewModel.setAnimations(it) }
            ToggleRow("صدای کوچ نیما (راهنمای گفتاری)", state.settings.coachVoiceOn) { viewModel.setCoachVoice(it) }
            Text(
                "افکت‌های صوتی کوتاه و محلی هستند. صدای نیما با موتور گفتار خودِ دستگاه پخش می‌شود (بدون اینترنت)؛ اگر دستگاه موتور فارسی نداشته باشد، خودکار بی‌صدا می‌شود و متن‌ها همان راهنمای کامل هستند.",
                style = MaterialTheme.typography.bodySmall, color = InkSoft,
            )
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "یادآور تمرین") {
            Text(
                "یادآور تمرین هنوز در این نسخه پیاده‌سازی نشده است؛ تا زمان پیاده‌سازی، این بخش بدون کلید نمایشی نمایش داده می‌شود تا چیزی وانمود نکند که انجام نمی‌دهد.",
                style = MaterialTheme.typography.bodySmall, color = InkSoft,
            )
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "حریم خصوصی") {
            Text(
                "• بدون نام واقعی و تاریخ تولد کامل\n" +
                    "• بدون حساب کاربری آنلاین\n" +
                    "• بدون چت یا ارتباط با غریبه‌ها\n" +
                    "• بدون تبلیغات\n" +
                    "• داده‌ها فقط روی همین گوشی",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "برای حذف کامل داده‌ها به «بخش والد ← حریم خصوصی» بروید.",
                style = MaterialTheme.typography.bodySmall, color = InkSoft,
            )
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "درباره") {
            Text("Football IQ Kids — نسخه ۱.۰.۱", style = MaterialTheme.typography.bodyMedium)
            Text("نسخه بسته محتوا: ${state.contentVersion}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Text(
                "مجوزهای دستگاه: این برنامه هیچ مجوز حساسی نمی‌خواهد (نه دوربین، نه موقعیت مکانی، نه اعلان)؛ همه افکت‌های صوتی هم محلی هستند.",
                style = MaterialTheme.typography.bodySmall, color = InkSoft,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
