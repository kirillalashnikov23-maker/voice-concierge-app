package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kiril.voiceconcierge.core.ui.components.ConciergeBackdrop
import com.kiril.voiceconcierge.core.ui.components.ConciergeStatusPill
import com.kiril.voiceconcierge.core.ui.theme.SurfaceRaised
import com.kiril.voiceconcierge.core.ui.theme.TextMuted

@Composable
fun CapabilitiesRoute(
    onBack: () -> Unit
) {
    CapabilitiesScreen(onBack = onBack)
}

@Composable
fun CapabilitiesScreen(
    onBack: () -> Unit
) {
    val sections = listOf(
        CapabilitySection(
            title = "Связь",
            description = "Команды для звонков и сообщений.",
            examples = listOf(
                "Позвони Александру",
                "Набери 89991234567",
                "Напиши Саше смс: буду позже",
                "Позвони ему"
            )
        ),
        CapabilitySection(
            title = "Приложения и навигация",
            description = "Запуск приложений и карт.",
            examples = listOf(
                "Открой Telegram",
                "Открой ВК",
                "Открой карты",
                "Построй маршрут до университета"
            )
        ),
        CapabilitySection(
            title = "Система",
            description = "Батарея, фонарик, громкость, сеть.",
            examples = listOf(
                "Сколько заряда",
                "Включи фонарик",
                "Сделай громче",
                "Какая сеть"
            )
        ),
        CapabilitySection(
            title = "Уведомления",
            description = "Чтение последних уведомлений и быстрые ответы.",
            examples = listOf(
                "Прочитай уведомления",
                "Что пришло",
                "Ответь: буду через 10 минут",
                "Ответь там: сейчас занят"
            )
        ),
        CapabilitySection(
            title = "Фоновый режим",
            description = "Режим Бро для вызова ассистента голосом.",
            examples = listOf(
                "Включить режим Бро",
                "Бро",
                "Бро открой телеграм",
                "Бро включи музыку"
            )
        )
    )

    ConciergeBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TextButton(onClick = onBack) {
                    Text(text = "Назад", color = Color.White)
                }

                ConciergeStatusPill(text = "Что умеет приложение")

                Text(
                    text = "Ниже собраны основные голосовые команды и примеры фраз для демонстрации.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(sections) { section ->
                        CapabilitySectionCard(section = section)
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilitySectionCard(
    section: CapabilitySection
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = section.description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            section.examples.forEach { example ->
                Text(
                    text = "• " + example,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
            }
        }
    }
}

private data class CapabilitySection(
    val title: String,
    val description: String,
    val examples: List<String>
)
