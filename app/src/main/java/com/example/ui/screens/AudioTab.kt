package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.PlaybackState
import com.example.data.AudioClipEntity
import com.example.data.TranscriptEntity
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.SegmentedStudioSwitch
import com.example.ui.components.StudioErrorCard
import com.example.ui.theme.LocalVelaColors
import com.example.viewmodel.AudioMode
import com.example.viewmodel.AudioUiState
import com.example.viewmodel.GenStatus
import com.example.viewmodel.SpeakerMode
import com.example.viewmodel.VoiceStyleOption
import com.example.viewmodel.formatDuration

@Composable
fun AudioTab(
    useAiMode: Boolean,
    state: AudioUiState,
    audioClips: List<AudioClipEntity>,
    transcripts: List<TranscriptEntity>,
    amplitude: Float,
    elapsedMs: Long,
    playback: PlaybackState,
    onSetAudioMode: (AudioMode) -> Unit,
    onScriptChange: (String) -> Unit,
    onVoiceStyleChange: (VoiceStyleOption) -> Unit,
    onSpeakerModeChange: (SpeakerMode) -> Unit,
    onPreferDeviceTtsChange: (Boolean) -> Unit,
    onGenerateSpeech: () -> Unit,
    onTogglePlay: (String, String) -> Unit,
    onSeek: (Long) -> Unit,
    onShareAudio: (String) -> Unit,
    onShareText: (String, String) -> Unit,
    onDeleteClip: (AudioClipEntity) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: (android.net.Uri) -> Unit,
    onUpdateTranscript: (TranscriptEntity, String) -> Unit,
    onDeleteTranscript: (TranscriptEntity) -> Unit,
    onSendToChat: (String) -> Unit,
    onSendToSpeak: (String) -> Unit,
    onEnableAi: () -> Unit
) {
    val context = LocalContext.current
    val vela = LocalVelaColors.current
    var micDenied by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micDenied = !granted
        if (granted) onStartRecording()
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportAudio(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Sound booth hero header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, vela.border, RoundedCornerShape(20.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_audio_booth),
                contentDescription = "Audio studio booth art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xD9090B10), Color(0x66090B10))
                        )
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column {
                    Text(
                        text = if (state.mode == AudioMode.SPEAK) "SPEECH SYNTHESIS" else "TRANSCRIPTION BOOTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = vela.coral
                    )
                    Text(
                        text = if (state.mode == AudioMode.SPEAK) "Voice any script." else "Capture every word.",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }
            }
        }

        SegmentedStudioSwitch(
            options = AudioMode.entries,
            selected = state.mode,
            label = { it.label },
            accent = vela.coral,
            onSelect = onSetAudioMode
        )

        if (!useAiMode) {
            OfflineModeBanner(
                text = stringResource(R.string.offline_banner_audio),
                onTurnAiOn = onEnableAi
            )
        }

        if (state.mode == AudioMode.SPEAK) {
            // --- SPEAK (TTS) ---
            SegmentedStudioSwitch(
                options = SpeakerMode.entries,
                selected = state.speakerMode,
                label = { it.label },
                accent = MaterialTheme.colorScheme.primary,
                onSelect = onSpeakerModeChange
            )

            OutlinedTextField(
                value = state.scriptText,
                onValueChange = onScriptChange,
                label = { Text(if (state.speakerMode == SpeakerMode.DIALOGUE) "Two-speaker script" else "Text to speak") },
                placeholder = {
                    Text(
                        if (state.speakerMode == SpeakerMode.DIALOGUE) {
                            "Maya: Welcome back to the late-night cut.\nDevon: Let's break down that opening shot."
                        } else {
                            "Paste your voiceover script, narration, or notes…"
                        }
                    )
                },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = vela.coral,
                    unfocusedBorderColor = vela.border,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tts_script_input")
            )

            Text("VOICE TONE", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceStyleOption.entries.forEach { style ->
                    FilterChip(
                        selected = state.voiceStyle == style,
                        onClick = { onVoiceStyleChange(style) },
                        label = { Text(style.label) }
                    )
                }
            }

            if (useAiMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use built-in device voice", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Switch on for instant offline synthesis without Gemini TTS",
                            style = MaterialTheme.typography.bodySmall,
                            color = vela.textTertiary
                        )
                    }
                    Switch(checked = state.preferDeviceTts, onCheckedChange = onPreferDeviceTtsChange)
                }
            }

            if (state.ttsStatus is GenStatus.Error) {
                StudioErrorCard(message = state.ttsStatus.message)
            }

            Button(
                onClick = onGenerateSpeech,
                enabled = state.ttsStatus !is GenStatus.Loading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (useAiMode && !state.preferDeviceTts) vela.coral else vela.offline,
                    contentColor = Color(0xFF0A0C12)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_tts_button")
            ) {
                if (state.ttsStatus is GenStatus.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0A0C12))
                    Spacer(Modifier.width(8.dp))
                    Text(state.ttsStatus.label)
                } else {
                    Icon(Icons.Outlined.GraphicEq, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (!useAiMode || state.preferDeviceTts) "Synthesize (Device Voice)"
                        else "Generate Studio Speech"
                    )
                }
            }

            // Saved audio clips
            if (audioClips.isNotEmpty()) {
                Text("SAVED VOICE CLIPS", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
                audioClips.forEach { clip ->
                    val clipKey = "clip_${clip.id}"
                    val isThisActive = playback.activeKey == clipKey
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isThisActive && playback.isPlaying) vela.coral.copy(alpha = 0.6f) else vela.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onTogglePlay(clipKey, clip.filePath) },
                                    modifier = Modifier.testTag("play_clip_${clip.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(vela.coral),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isThisActive && playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play_pause),
                                            tint = Color(0xFF090B10)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = clip.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${clip.voiceStyle} · ${if (clip.engineTag == "GEMINI_TTS") "Gemini TTS" else "Device TTS"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = vela.textTertiary
                                    )
                                }
                                IconButton(onClick = { onShareAudio(clip.filePath) }) {
                                    Icon(Icons.Outlined.Share, stringResource(R.string.cd_share), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteClip(clip) }) {
                                    Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.cd_delete), modifier = Modifier.size(18.dp))
                                }
                            }
                            if (isThisActive && playback.durationMs > 0L) {
                                Slider(
                                    value = playback.positionMs.toFloat().coerceIn(0f, playback.durationMs.toFloat()),
                                    onValueChange = { onSeek(it.toLong()) },
                                    valueRange = 0f..playback.durationMs.toFloat().coerceAtLeast(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = vela.coral,
                                        activeTrackColor = vela.coral
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(formatDuration(playback.positionMs), style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
                                    Text(formatDuration(playback.durationMs), style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // --- TRANSCRIBE ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (state.isRecordingNote) vela.coral else vela.border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiveWaveformBars(
                        amplitude = if (state.isRecordingNote) amplitude else 0.08f,
                        active = state.isRecordingNote,
                        accent = if (useAiMode) vela.coral else vela.offline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                    Text(
                        text = if (state.isRecordingNote) formatDuration(elapsedMs)
                        else if (useAiMode) "Record or import audio to transcribe"
                        else "Record a local audio note",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.isRecordingNote) vela.coral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (state.isRecordingNote) {
                                    onStopRecording()
                                } else {
                                    val ok = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        micDenied = false
                                        onStartRecording()
                                    } else {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRecordingNote) MaterialTheme.colorScheme.error else vela.coral,
                                contentColor = Color(0xFF0A0C12)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("transcribe_record_button")
                        ) {
                            Icon(
                                imageVector = if (state.isRecordingNote) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isRecordingNote) "Stop & Save" else "Record")
                        }
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, vela.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("import_audio_button")
                        ) {
                            Icon(Icons.Outlined.AudioFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                    if (micDenied) {
                        Text(
                            text = stringResource(R.string.mic_permission_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (state.transcribeStatus is GenStatus.Loading) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = vela.coral)
                        Text(state.transcribeStatus.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (state.transcribeStatus is GenStatus.Error) {
                StudioErrorCard(message = state.transcribeStatus.message)
            }

            // Saved transcripts & notes
            if (transcripts.isNotEmpty()) {
                Text("TRANSCRIPTS & NOTES", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
                transcripts.forEach { item ->
                    TranscriptCard(
                        item = item,
                        playback = playback,
                        onTogglePlay = onTogglePlay,
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(item.title, item.rawText))
                            Toast.makeText(context, "Transcript copied", Toast.LENGTH_SHORT).show()
                        },
                        onShare = { onShareText(item.rawText, item.title) },
                        onSendToChat = { onSendToChat(item.rawText) },
                        onSendToSpeak = { onSendToSpeak(item.rawText) },
                        onUpdateText = { updated -> onUpdateTranscript(item, updated) },
                        onDelete = { onDeleteTranscript(item) }
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, vela.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Subtitles, null, tint = vela.textTertiary)
                        Text(
                            "Record a voice note or import an audio file (MP3, WAV, M4A) to build your local transcript library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptCard(
    item: TranscriptEntity,
    playback: PlaybackState,
    onTogglePlay: (String, String) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSendToChat: () -> Unit,
    onSendToSpeak: () -> Unit,
    onUpdateText: (String) -> Unit,
    onDelete: () -> Unit
) {
    val vela = LocalVelaColors.current
    var editing by remember(item.id) { mutableStateOf(false) }
    var draft by remember(item.id, item.rawText) { mutableStateOf(item.rawText) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, vela.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = buildString {
                            append(item.sourceType.replace("_", " "))
                            if (item.durationMs > 0L) append(" · ${formatDuration(item.durationMs)}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = vela.coral
                    )
                }
                if (item.audioPath != null) {
                    val key = "tr_${item.id}"
                    IconButton(onClick = { onTogglePlay(key, item.audioPath) }) {
                        Icon(
                            imageVector = if (playback.activeKey == key && playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = vela.coral
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.cd_delete), modifier = Modifier.size(18.dp))
                }
            }

            if (item.summary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (editing) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        editing = false
                        draft = item.rawText
                    }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        onUpdateText(draft)
                        editing = false
                    }) { Text("Save") }
                }
            } else {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable { editing = true }
                )
            }

            if (item.bulletNotes.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    item.bulletNotes.lines().filter { it.isNotBlank() }.forEach { bullet ->
                        Text(
                            text = "• $bullet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, stringResource(R.string.cd_copy_text), modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Outlined.Share, stringResource(R.string.cd_share), modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onSendToSpeak) {
                    Icon(Icons.Outlined.GraphicEq, "Read aloud", tint = vela.coral, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Send to Chat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSendToChat() }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveWaveformBars(
    amplitude: Float,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val smooth by animateFloatAsState(amplitude.coerceIn(0.06f, 1f), label = "wave_amp")
    Canvas(modifier = modifier) {
        val bars = 28
        val gap = 6f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val midY = size.height / 2f
        for (i in 0 until bars) {
            val weight = kotlin.math.sin((i.toFloat() / bars) * Math.PI).toFloat().coerceAtLeast(0.22f)
            val variation = if (active) ((i * 37 % 10) / 10f * 0.5f + 0.5f) else 0.3f
            val h = (size.height * 0.9f * smooth * weight * variation).coerceAtLeast(6f)
            drawRoundRect(
                color = if (active) accent else accent.copy(alpha = 0.35f),
                topLeft = Offset(i * (barWidth + gap), midY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
