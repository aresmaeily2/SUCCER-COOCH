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
                    "گروه سنی: ${p.ageGroup} • محیط: ${p.primaryEnvironment.labelFa} • تجربه: ${p.experience.labelFa}"
                } ?: "پروفایلی ثبت نشده است.",
            )
        }
    }

    fun setSound(on: Boolean) = viewModelScope.launch { container.settingsRepository.setSound(on); load() }
    fun setMusic(on: Boolean) = viewModelScope.launch { container.settingsRepository.setMusic(on); load() }
    fun setAnimations(on: Boolean) = viewModelScope.launch { container.settingsRepository.setAnimations(on); load() }
    fun setNotifications(on: Boolean) = viewModelScope.launch { container.settingsRepository.setNotifications(on); load() }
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
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "صدا و انیمیشن") {
            ToggleRow("افکت‌های صوتی", state.settings.soundOn) { viewModel.setSound(it) }
            ToggleRow("موسیقی", state.settings.musicOn) { viewModel.setMusic(it) }
            ToggleRow("انیمیشن‌های آموزشی", state.settings.animationsOn) { viewModel.setAnimations(it) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(title = "اعلان‌ها") {
            ToggleRow("یادآور تمرین", state.settings.notificationsOn) { viewModel.setNotifications(it) }
            Text(
                "اعلان‌ها فقط محلی هستند و شامل هیچ ارتباط اینترنتی نیستند.",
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
            Text("Football IQ Kids — نسخه ۱.۰.۰", style = MaterialTheme.typography.bodyMedium)
            Text("نسخه بسته محتوا: ${state.contentVersion}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Text(
                "مجوزهای دستگاه: این برنامه هیچ مجوز حساسی نمی‌خواهد؛ مدیریت اجازه‌ها از تنظیمات اندروید ممکن است.",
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
