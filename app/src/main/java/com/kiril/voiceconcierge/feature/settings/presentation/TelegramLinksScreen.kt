package com.kiril.voiceconcierge.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kiril.voiceconcierge.core.ui.components.ConciergeBackdrop
import com.kiril.voiceconcierge.core.ui.components.ConciergeStatusPill
import com.kiril.voiceconcierge.core.ui.theme.SurfaceRaised
import com.kiril.voiceconcierge.core.ui.theme.TextMuted

@Composable
fun TelegramLinksRoute(
    onBack: () -> Unit,
    viewModel: TelegramLinksViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TelegramLinksScreen(
        state = state,
        onContactQueryChanged = viewModel::onContactQueryChanged,
        onUsernameChanged = viewModel::onUsernameChanged,
        onFindContacts = viewModel::findContacts,
        onSelectContact = viewModel::saveForContact,
        onRemoveLink = viewModel::removeLink,
        onBack = onBack,
        onConsumeMessage = viewModel::clearMessage
    )
}

@Composable
fun TelegramLinksScreen(
    state: TelegramLinksUiState,
    onContactQueryChanged: (String) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onFindContacts: () -> Unit,
    onSelectContact: (String) -> Unit,
    onRemoveLink: (String) -> Unit,
    onBack: () -> Unit,
    onConsumeMessage: () -> Unit
) {
    LaunchedEffect(state.infoMessage, state.errorMessage) {
        if (state.infoMessage != null || state.errorMessage != null) {
            // no-op marker so messages remain visible until next interaction
        }
    }

    ConciergeBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ConciergeStatusPill(text = "Telegram-связки")
                    TextButton(onClick = onBack) {
                        Text(text = "Назад")
                    }
                }

                TelegramCard(
                    title = "Как это работает",
                    body = "Один раз привяжите контакт к Telegram username. После этого команда «Открой чат с Сашей» будет открывать t.me/username напрямую."
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = state.contactQuery,
                            onValueChange = {
                                onConsumeMessage()
                                onContactQueryChanged(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Контакт") },
                            placeholder = { Text("Например, Саша") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = state.usernameInput,
                            onValueChange = {
                                onConsumeMessage()
                                onUsernameChanged(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Telegram username") },
                            placeholder = { Text("@sasha_petrov") },
                            singleLine = true
                        )
                        Button(
                            onClick = onFindContacts,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Найти контакт")
                        }
                    }
                }

                state.infoMessage?.let { message ->
                    TelegramMessageCard(text = message, color = Color(0xFF1F6F43))
                }

                state.errorMessage?.let { message ->
                    TelegramMessageCard(text = message, color = Color(0xFF70333A))
                }

                if (state.contactCandidates.isNotEmpty()) {
                    TelegramCard(
                        title = "Найденные контакты",
                        body = "Нажмите на нужный контакт, чтобы сохранить текущий username."
                    )
                    state.contactCandidates.forEach { contact ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelectContact(contact.id) },
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(contact.phoneNumber, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                        }
                    }
                }

                TelegramCard(
                    title = "Сохраненные связки",
                    body = if (state.links.isEmpty()) {
                        "Пока нет ни одной привязки."
                    } else {
                        "Эти контакты уже умеют открывать Telegram-чат по голосовой команде."
                    }
                )

                state.links.forEach { link ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(link.contactName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("@${link.username}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                            TextButton(onClick = { onRemoveLink(link.contactId) }) {
                                Text("Удалить")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
    }
}

@Composable
private fun TelegramMessageCard(text: String, color: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.92f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White
        )
    }
}
