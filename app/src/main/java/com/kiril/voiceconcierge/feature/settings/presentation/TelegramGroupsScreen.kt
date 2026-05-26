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
fun TelegramGroupsRoute(
    onBack: () -> Unit,
    viewModel: TelegramGroupsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TelegramGroupsScreen(
        state = state,
        onTitleChanged = viewModel::onTitleChanged,
        onLinkChanged = viewModel::onLinkChanged,
        onSave = viewModel::saveGroup,
        onRemove = viewModel::removeGroup,
        onBack = onBack,
        onConsumeMessage = viewModel::clearMessage
    )
}

@Composable
fun TelegramGroupsScreen(
    state: TelegramGroupsUiState,
    onTitleChanged: (String) -> Unit,
    onLinkChanged: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
    onConsumeMessage: () -> Unit
) {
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
                    ConciergeStatusPill(text = "\u0413\u0440\u0443\u043f\u043f\u044b Telegram")
                    TextButton(onClick = onBack) {
                        Text(text = "\u041d\u0430\u0437\u0430\u0434")
                    }
                }

                GroupCard(
                    title = "\u041a\u0430\u043a \u044d\u0442\u043e \u0440\u0430\u0431\u043e\u0442\u0430\u0435\u0442",
                    body = "\u0421\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u0435 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0433\u0440\u0443\u043f\u043f\u044b \u0438 invite-\u0441\u0441\u044b\u043b\u043a\u0443. \u041f\u043e\u0442\u043e\u043c \u0441\u043a\u0430\u0436\u0438\u0442\u0435: \u00ab\u041e\u0442\u043a\u0440\u043e\u0439 \u0433\u0440\u0443\u043f\u043f\u0443 \u043f\u0440\u0430\u043a\u0442\u0438\u043a\u0438\u00bb \u0438\u043b\u0438 \u00ab\u041d\u0430\u043f\u0438\u0448\u0438 \u0432 \u0433\u0440\u0443\u043f\u043f\u0443 \u043f\u0440\u0430\u043a\u0442\u0438\u043a\u0438: \u043f\u0440\u0438\u0432\u0435\u0442\u00bb."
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
                            value = state.titleInput,
                            onValueChange = {
                                onConsumeMessage()
                                onTitleChanged(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0433\u0440\u0443\u043f\u043f\u044b") },
                            placeholder = { Text("\u041d\u0430\u043f\u0440\u0438\u043c\u0435\u0440, \u0433\u0440\u0443\u043f\u043f\u0430 \u043f\u0440\u0430\u043a\u0442\u0438\u043a\u0438") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = state.linkInput,
                            onValueChange = {
                                onConsumeMessage()
                                onLinkChanged(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Telegram invite link") },
                            placeholder = { Text("https://t.me/+AbCdEf123") },
                            singleLine = true
                        )
                        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                            Text("\u0421\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0433\u0440\u0443\u043f\u043f\u0443")
                        }
                    }
                }

                state.infoMessage?.let { GroupMessageCard(text = it, color = Color(0xFF1F6F43)) }
                state.errorMessage?.let { GroupMessageCard(text = it, color = Color(0xFF70333A)) }

                GroupCard(
                    title = "\u0421\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u043d\u044b\u0435 \u0433\u0440\u0443\u043f\u043f\u044b",
                    body = if (state.groups.isEmpty()) {
                        "\u041f\u043e\u043a\u0430 \u043d\u0435\u0442 \u043d\u0438 \u043e\u0434\u043d\u043e\u0439 \u0433\u0440\u0443\u043f\u043f\u044b."
                    } else {
                        "\u042d\u0442\u0438 \u0433\u0440\u0443\u043f\u043f\u044b \u043c\u043e\u0436\u043d\u043e \u043e\u0442\u043a\u0440\u044b\u0432\u0430\u0442\u044c \u0438 \u043f\u0438\u0441\u0430\u0442\u044c \u0432 \u043d\u0438\u0445 \u0433\u043e\u043b\u043e\u0441\u043e\u043c."
                    }
                )

                state.groups.forEach { group ->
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(group.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(group.link, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                            TextButton(onClick = { onRemove(group.id) }) {
                                Text("\u0423\u0434\u0430\u043b\u0438\u0442\u044c")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(title: String, body: String) {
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
private fun GroupMessageCard(text: String, color: Color) {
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
