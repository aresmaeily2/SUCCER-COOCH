package com.footballiq.kids.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.InkSoft
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.ui.components.CoachAvatar
import kotlinx.coroutines.launch

class OnboardingViewModel(private val container: AppContainer) : ViewModel() {
    fun save(profile: PlayerProfile, onDone: () -> Unit) {
        viewModelScope.launch {
            val content = container.contentRepository.load()
            container.profileRepository.save(
                profile = profile,
                contentVersion = content.contentVersion,
                skillIds = content.skills.map { it.id },
            )
            onDone()
        }
    }
}

/**
 * Welcome + profile wizard (PRD 4.1 / screen 1 of PRD 9). Minimum personal data:
 * age group + experience + goal + environment + equipment. No name, no birth date.
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    container: AppContainer,
) {
    val viewModel = remember { OnboardingViewModel(container) }
    var step by remember { mutableStateOf(0) }
    var ageYears by remember { mutableStateOf(11) }
    var experience by remember { mutableStateOf(Experience.ZERO) }
    var environments by remember { mutableStateOf(setOf(Environment.HOME)) }
    var equipment by remember { mutableStateOf(setOf(Equipment.BALL)) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { container.contentRepository.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        CoachAvatar(72)
        Text(
            if (step == 0) "Football IQ Kids" else "پروفایل تو (${fa(step + 1)} از ۴)",
            style = MaterialTheme.typography.headlineMedium,
        )
        when (step) {
            0 -> {
                Text(
                    "مربی آموزشی فوتبال تو!\nاز صفر تا بازی، قدم‌به‌قدم و با برنامه‌ای که با پیشرفت تو تنظیم می‌شود.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = InkSoft,
                )
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        "بدون نیاز به نام و تاریخ تولد؛ همه اطلاعات فقط روی همین گوشی می‌ماند.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Button(
                    onClick = { step = 1 },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("شروع کنیم!", style = MaterialTheme.typography.labelLarge) }
            }
            1 -> {
                Text("چند سالت است؟", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(10, 11, 12).forEach { age ->
                        FilterChip(
                            selected = ageYears == age,
                            onClick = { ageYears = age },
                            label = { Text(fa(age)) },
                        )
                    }
                }
                Text("تجربه فوتبال؟", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Experience.entries.forEach { exp ->
                        FilterChip(
                            selected = experience == exp,
                            onClick = { experience = exp },
                            label = { Text(exp.labelFa) },
                        )
                    }
                }
                NextButton(enabled = true) { step = 2 }
            }
            2 -> {
                Text("کجاها تمرین می‌کنی؟ (چند گزینه مجاز است)", style = MaterialTheme.typography.titleMedium)
                // Audit fix (P0): a child may train both at home and on a field.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Environment.entries.forEach { env ->
                        FilterChip(
                            selected = env in environments,
                            onClick = {
                                environments = if (env in environments && environments.size > 1) {
                                    environments - env
                                } else {
                                    environments + env
                                }
                            },
                            label = { Text(env.labelFa) },
                        )
                    }
                }
                Text(
                    "اگر هر دو را انتخاب کنی، قبل از هر جلسه می‌پرسیم امروز کجا تمرین می‌کنی.",
                    style = MaterialTheme.typography.bodySmall, color = InkSoft,
                )
                Text("هدف آموزشی", style = MaterialTheme.typography.titleMedium)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        "یادگیری اصول و مهارت‌های پایه از صفر",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                NextButton(enabled = true) { step = 3 }
            }
            3 -> {
                Text("چه تجهیزاتی داری؟", style = MaterialTheme.typography.titleMedium)
                Equipment.entries.forEach { eq ->
                    val selected = eq in equipment
                    Card(
                        onClick = {
                            equipment = if (selected) equipment - eq else equipment + eq
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            eq.labelFa + (if (selected) "  ✓" else ""),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                Button(
                    onClick = {
                        saving = true
                        viewModel.save(
                            PlayerProfile(
                                ageGroup = "10-12",
                                ageYears = ageYears,
                                experience = experience,
                                goal = "یادگیری اصول و مهارت‌های پایه",
                                environments = environments,
                                equipment = equipment,
                            ),
                        ) { onFinish() }
                    },
                    enabled = !saving && Equipment.BALL in equipment && environments.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text(if (saving) "در حال ذخیره..." else "ساخت پروفایل و شروع!") }
                if (Equipment.BALL !in equipment) {
                    Text("برای شروع، داشتن توپ فوتبال لازم است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NextButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
    ) { Text("بعدی") }
}

private fun fa(value: Int): String = com.footballiq.kids.core.theme.faDigits(value)
