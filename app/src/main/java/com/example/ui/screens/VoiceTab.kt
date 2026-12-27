package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.StudioErrorCard
import com.example.ui.theme.LocalVelaColors
import com.example.viewmodel.VoiceUiState
import com.example.viewmodel.formatDuration

@Composable
fun VoiceTab(
    useAiMode: Boolean,
    voiceState: VoiceUiState,
    amplitude: Float,
    elapsedMs: Long,
    onStartTurn: () -> Unit,
    onStopTurn: () -> Unit,
    onToggleMute: () -> Unit,
    onInterrupt: () -> Unit,
    onSaveTranscript: () -> Unit,
    onEndSession: () -> Unit,
    onEnableAi: () -> Unit
) {
    val context = LocalContext.current
    val vela = LocalVelaColors.current
    var micDenied by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micDenied = !granted
        if (granted) onStartTurn()
    }

    LaunchedEffect(voiceState.captions.size) {
        if (voiceState.captions.isNotEmpty()) {
            listState.animateScrollToItem(voiceState.captions.lastIndex)
        }
    }

    val handleMicTap = {
        when {
            voiceState.isRecordingTurn -> onStopTurn()
            voiceState.isSpeakingReply -> onInterrupt()
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    micDenied = false
                    onStartTurn()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    val orbAccent = when {
        !useAiMode -> vela.offline
        voiceState.isRecordingTurn -> vela.coral
        voiceState.isSpeakingReply -> vela.violet
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!useAiMode) {
            OfflineModeBanner(
                text = stringResource(R.string.offline_banner_voice),
                onTurnAiOn = onEnableAi,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        // Luminous Audio-Reactive Orb Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp),
            contentAlignment = Alignment.Center
        ) {
            LuminousVoiceOrb(
                accent = orbAccent,
                secondary = if (useAiMode) vela.violet else MaterialTheme.colorScheme.primary,
                amplitude = if (voiceState.isRecordingTurn) amplitude else if (voiceState.isSpeakingReply) 0.52f else 0.08f,
                active = voiceState.isRecordingTurn || voiceState.isProcessing || voiceState.isSpeakingReply,
                modifier = Modifier.size(220.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (voiceState.isRecordingTurn) formatDuration(elapsedMs)
                    else if (useAiMode) "VELA LIVE" else "VOICE MEMO",
                    style = MaterialTheme.typography.labelMedium,
                    color = orbAccent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        voiceState.isProcessing -> "Thinking…"
                        voiceState.isSpeakingReply -> "Speaking"
                        voiceState.isRecordingTurn -> "Listening"
                        else -> "Ready"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Text(
            text = voiceState.statusLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (micDenied) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, vela.coral.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MicOff,
                        contentDescription = null,
                        tint = vela.coral,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.mic_permission_required),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        colors = ButtonDefaults.buttonColors(containerColor = vela.coral)
                    ) {
                        Text(stringResource(R.string.grant_permission))
                    }
                }
            }
        }

        if (voiceState.errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            StudioErrorCard(message = voiceState.errorMessage)
        }

        Spacer(Modifier.height(12.dp))

        // Live captions log
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (voiceState.captions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, vela.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (useAiMode) {
                                "Tap the microphone below to speak naturally with Vela. Live captions appear here and can be saved as a transcript."
                            } else {
                                "Tap the microphone below to record a private audio memo directly to this device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(voiceState.captions, key = { it.id }) { line ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (line.isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, vela.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (line.isUser) "YOU" else "VELA",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (line.isUser) MaterialTheme.colorScheme.primary else vela.violet
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Bottom Studio Transport Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 14.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, vela.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("voice_mute_button")
                ) {
                    Icon(
                        imageVector = if (voiceState.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                        contentDescription = if (voiceState.isMuted) "Unmute replies" else "Mute replies",
                        tint = if (voiceState.isMuted) vela.coral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onSaveTranscript,
                    enabled = voiceState.captions.isNotEmpty(),
                    modifier = Modifier.testTag("voice_save_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkAdd,
                        contentDescription = "Save session transcript",
                        tint = if (voiceState.captions.isNotEmpty()) MaterialTheme.colorScheme.primary
                        else vela.textTertiary
                    )
                }

                // Primary Mic / Stop Orb Button
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(orbAccent, if (voiceState.isRecordingTurn) Color(0xFFFF5A79) else orbAccent.copy(alpha = 0.72f))
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable { handleMicTap() }
                        .testTag("voice_primary_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (voiceState.isRecordingTurn || voiceState.isSpeakingReply) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (voiceState.isRecordingTurn) "Stop and send" else "Start speaking",
                        tint = Color(0xFF061013),
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onEndSession,
                    enabled = voiceState.isSessionActive || voiceState.captions.isNotEmpty(),
                    modifier = Modifier.testTag("voice_end_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "End session",
                        tint = if (voiceState.isSessionActive || voiceState.captions.isNotEmpty()) MaterialTheme.colorScheme.error
                        else vela.textTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun LuminousVoiceOrb(
    accent: Color,
    secondary: Color,
    amplitude: Float,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.65f),
        label = "orb_amp"
    )
    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 2200 else 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.30f
        val pulseBoost = baseRadius * 0.45f * smoothAmp

        // Soft ambient studio aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = if (active) 0.34f else 0.16f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.50f
            ),
            radius = size.minDimension * 0.50f,
            center = center
        )

        // Concentric breathing rings
        for (i in 0..2) {
            val ringProgress = (phase + i * 0.33f) % 1f
            val r = baseRadius + (size.minDimension * 0.18f * ringProgress) + pulseBoost * 0.4f
            drawCircle(
                color = (if (i % 2 == 0) accent else secondary).copy(alpha = (1f - ringProgress) * (if (active) 0.48f else 0.22f)),
                radius = r,
                center = center,
                style = Stroke(width = if (active) 2.5f else 1.5f)
            )
        }

        // Core obsidian glass sphere with luminous rim
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A2233), Color(0xFF0A0D14)),
                center = Offset(center.x - baseRadius * 0.25f, center.y - baseRadius * 0.25f),
                radius = baseRadius * 1.4f
            ),
            radius = baseRadius + pulseBoost * 0.25f,
            center = center
        )
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(accent, secondary, accent.copy(alpha = 0.3f), accent),
                center = center
            ),
            radius = baseRadius + pulseBoost * 0.25f,
            center = center,
            style = Stroke(width = 4.5f)
        )
    }
}
