package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kiril.voiceconcierge.core.ui.components.ConciergeBackdrop
import com.kiril.voiceconcierge.core.ui.components.ConciergeBottomPanel
import com.kiril.voiceconcierge.core.ui.components.ConciergeStatusPill
import com.kiril.voiceconcierge.core.ui.theme.SurfaceRaised
import com.kiril.voiceconcierge.core.ui.theme.TextMuted

@Composable
fun SettingsRoute(
    onMicClick: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenTelegramLinks: () -> Unit,
    onOpenTelegramGroups: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        onToggleOfflineMode = viewModel::toggleOfflineMode,
        onMicClick = onMicClick,
        onOpenCapabilities = onOpenCapabilities,
        onOpenTelegramLinks = onOpenTelegramLinks,
        onOpenTelegramGroups = onOpenTelegramGroups
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onToggleOfflineMode: () -> Unit,
    onMicClick: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenTelegramLinks: () -> Unit,
    onOpenTelegramGroups: () -> Unit
) {
    ConciergeBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                ConciergeStatusPill(text = "Настройки")

                SettingsCard(title = "Язык распознавания", value = state.speechLanguage)
                SettingsCard(title = "Голос ответа", value = state.voiceName)
                ActionSettingsCard(
                    title = "Что умеет приложение",
                    value = "Открыть список доступных голосовых команд и примеров.",
                    onClick = onOpenCapabilities
                )
                ActionSettingsCard(
                    title = "Telegram-связки",
                    value = "Привяжите контакт к Telegram username для команды «Открой чат с ...».",
                    onClick = onOpenTelegramLinks
                )
                ActionSettingsCard(
                    title = "Telegram-группы",
                    value = "Сохраните invite-ссылки групп для команд «Открой группу ...» и «Напиши в группу ...».",
                    onClick = onOpenTelegramGroups
                )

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
                            text = "Offline-режим",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Подготовка к работе с локальной моделью и автономным голосовым режимом.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                        Switch(
                            checked = state.offlineModeEnabled,
                            onCheckedChange = { onToggleOfflineMode() }
                        )
                    }
                }
            }

            ConciergeBottomPanel(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 26.dp),
                active = false,
                onMicClick = onMicClick,
                micIcon = Icons.Outlined.Mic,
                micContentDescription = "Открыть ассистента"
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    value: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(text = value, style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        }
    }
}


@Composable
private fun ActionSettingsCard(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.98f),
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(text = value, style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        }
    }
}
