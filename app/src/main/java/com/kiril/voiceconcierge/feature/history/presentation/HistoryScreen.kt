package com.kiril.voiceconcierge.feature.history.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kiril.voiceconcierge.core.ui.components.ConciergeBackdrop
import com.kiril.voiceconcierge.core.ui.components.ConciergeBottomPanel
import com.kiril.voiceconcierge.core.ui.components.ConciergeCircleIconButton
import com.kiril.voiceconcierge.core.ui.components.ConciergeDecisionCard
import com.kiril.voiceconcierge.core.ui.components.ConciergeMessageBubble

@Composable
fun HistoryRoute(
    onMicClick: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        state = state,
        onMicClick = onMicClick,
        onDeleteAll = viewModel::clearHistory
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onMicClick: () -> Unit,
    onDeleteAll: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    ConciergeBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            if (state.items.isNotEmpty()) {
                ConciergeCircleIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = "Удалить историю",
                    selected = true,
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 22.dp)
                )
            }

            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        text = "История пока пустая. Здесь будут появляться ваши команды.",
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    contentPadding = PaddingValues(top = 72.dp, bottom = 218.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.items, key = { it.id }) { item ->
                        ConciergeMessageBubble(
                            text = item.rawText,
                            subtle = true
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
                micContentDescription = "Открыть ассистента",
                waveformAccent = false
            )

            if (showDeleteDialog) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ConciergeDecisionCard(
                        text = "Удалить все сообщения?",
                        helperText = "Скажите ДА или НЕТ",
                        primaryText = "ДА",
                        secondaryText = "НЕТ",
                        onPrimaryClick = {
                            showDeleteDialog = false
                            onDeleteAll()
                        },
                        onSecondaryClick = { showDeleteDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 46.dp)
                    )
                }
            }
        }
    }
}
