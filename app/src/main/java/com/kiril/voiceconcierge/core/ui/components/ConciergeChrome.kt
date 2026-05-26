package com.kiril.voiceconcierge.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiril.voiceconcierge.core.ui.theme.BrandBlue
import com.kiril.voiceconcierge.core.ui.theme.BrandBlueGlow
import com.kiril.voiceconcierge.core.ui.theme.BrandMint
import com.kiril.voiceconcierge.core.ui.theme.BrandNavy
import com.kiril.voiceconcierge.core.ui.theme.OutlineSoft
import com.kiril.voiceconcierge.core.ui.theme.SurfaceMuted
import com.kiril.voiceconcierge.core.ui.theme.SurfaceRaised
import com.kiril.voiceconcierge.core.ui.theme.SurfaceSoft
import com.kiril.voiceconcierge.core.ui.theme.TextMuted

@Composable
fun ConciergeBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandNavy)
    ) {
        GlowOrb(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 22.dp)
                .size(74.dp),
            color = Color.White.copy(alpha = 0.55f)
        )
        GlowOrb(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 160.dp)
                .size(96.dp),
            color = BrandBlue.copy(alpha = 0.6f)
        )
        GlowOrb(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 36.dp)
                .size(56.dp),
            color = Color.White.copy(alpha = 0.26f)
        )
        content()
    }
}

@Composable
private fun GlowOrb(
    modifier: Modifier,
    color: Color
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(color, Color.Transparent)
                )
            )
    )
}

@Composable
fun ConciergeMessageBubble(
    text: String,
    modifier: Modifier = Modifier,
    assistant: Boolean = false,
    subtle: Boolean = false
) {
    val background = when {
        assistant -> BrandBlue
        subtle -> SurfaceSoft.copy(alpha = 0.65f)
        else -> Color(0xFFD9D9D9)
    }
    val textColor = if (assistant) Color.White else Color(0xFF252525)

    Box(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .align(if (assistant) Alignment.CenterStart else Alignment.CenterEnd),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = background)
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ConciergeVoiceBars(
    modifier: Modifier = Modifier,
    active: Boolean,
    accent: Boolean = false
) {
    val heights = listOf(48.dp, 62.dp, 36.dp, 82.dp, 48.dp, 48.dp, 62.dp, 48.dp, 48.dp)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEachIndexed { index, height ->
            val color = when {
                active -> Color.White
                accent && index == 3 -> Color.White.copy(alpha = 0.88f)
                else -> Color.White.copy(alpha = 0.08f)
            }
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(height)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun ConciergeMicButton(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val glow = if (active) BrandBlueGlow.copy(alpha = 0.78f) else Color.Transparent
    Box(
        modifier = modifier
            .shadow(32.dp, CircleShape, ambientColor = glow, spotColor = glow)
            .clip(CircleShape)
            .background(BrandBlue)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(98.dp)
                .clip(CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@Composable
fun ConciergeCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = if (selected) SurfaceMuted else SurfaceSoft.copy(alpha = 0.88f)
    val tint = if (selected) Color.White else TextMuted

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint)
        }
    }
}

@Composable
fun ConciergeStatusPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceSoft.copy(alpha = 0.94f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun ConciergeBottomPanel(
    modifier: Modifier = Modifier,
    inputArea: @Composable (() -> Unit)? = null,
    active: Boolean,
    onMicClick: () -> Unit,
    micIcon: ImageVector,
    micContentDescription: String,
    dotActive: Boolean = true,
    waveformAccent: Boolean = false
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        inputArea?.invoke()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ConciergeVoiceBars(active = active, accent = waveformAccent)
                Spacer(Modifier.width(18.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (dotActive) BrandMint else OutlineSoft)
                )
            }
            ConciergeMicButton(
                active = active,
                onClick = onMicClick,
                icon = micIcon,
                contentDescription = micContentDescription
            )
        }
    }
}

@Composable
fun ConciergeDecisionCard(
    text: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    primaryText: String? = null,
    secondaryText: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised.copy(alpha = 0.96f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            helperText?.let {
                Text(
                    text = it,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            ConciergeVoiceBars(active = true, accent = true)
            if (primaryText != null && secondaryText != null && onPrimaryClick != null && onSecondaryClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    androidx.compose.material3.Button(
                        onClick = onPrimaryClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(primaryText)
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = onSecondaryClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(secondaryText)
                    }
                }
            }
        }
    }
}
