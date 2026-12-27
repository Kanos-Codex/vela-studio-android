package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalVelaColors

@Composable
fun StudioTopBar(
    useAiMode: Boolean,
    onToggleAiMode: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: @Composable (() -> Unit)? = null
) {
    val vela = LocalVelaColors.current
    val pillBg by animateColorAsState(
        targetValue = if (useAiMode) MaterialTheme.colorScheme.primaryContainer else vela.offlineContainer,
        animationSpec = tween(220),
        label = "ai_pill_bg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (useAiMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else vela.offline.copy(alpha = 0.55f),
        animationSpec = tween(220),
        label = "ai_pill_border"
    )
    val pillTint by animateColorAsState(
        targetValue = if (useAiMode) MaterialTheme.colorScheme.primary else vela.offline,
        animationSpec = tween(220),
        label = "ai_pill_tint"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand emblem
        Image(
            painter = painterResource(id = R.drawable.ic_vela_launcher_fg),
            contentDescription = stringResource(R.string.cd_vela_logo),
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, vela.border, RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Vela",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (useAiMode) "GEMINI STUDIO" else "LOCAL STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = pillTint
            )
        }

        // One-tap AI On / Offline Local Mode toggle pill (48dp touch target preserved)
        Surface(
            onClick = { onToggleAiMode(!useAiMode) },
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("ai_mode_toggle_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(pillTint)
                )
                Icon(
                    imageVector = if (useAiMode) Icons.Outlined.AutoAwesome else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = pillTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (useAiMode) stringResource(R.string.mode_ai_on) else stringResource(R.string.mode_ai_off),
                    style = MaterialTheme.typography.labelMedium,
                    color = pillTint
                )
            }
        }

        if (trailingAction != null) {
            trailingAction()
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_settings_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun OfflineModeBanner(
    text: String,
    onTurnAiOn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vela = LocalVelaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = vela.offlineContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, vela.offline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = vela.offline,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onTurnAiOn,
                colors = ButtonDefaults.textButtonColors(contentColor = vela.offline),
                modifier = Modifier.testTag("banner_enable_ai_button")
            ) {
                Text("Enable AI", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun StudioErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Retry", style = MaterialTheme.typography.labelLarge)
                }
            } else if (onDismiss != null) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("OK", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun <T> SegmentedStudioSwitch(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    accent: Color,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val vela = LocalVelaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, vela.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val bg by animateColorAsState(
                    if (isSelected) accent.copy(alpha = 0.18f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "seg_bg"
                )
                val borderColor by animateColorAsState(
                    if (isSelected) accent.copy(alpha = 0.5f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "seg_border"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onSelect(option) }
                        .testTag("segment_${label(option).lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ShimmerStudioBox(
    accent: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        accent.copy(alpha = 0.14f),
                        accent.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    start = Offset(w * shift - w * 0.4f, 0f),
                    end = Offset(w * shift + w * 0.4f, h)
                )
            )
            // Subtle prism accent line
            val path = Path().apply {
                moveTo(0f, h * 0.72f)
                quadraticTo(w * 0.5f, h * 0.58f, w, h * 0.78f)
            }
            drawPath(path, color = accent.copy(alpha = 0.18f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
