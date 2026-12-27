package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.StudioSettingsSheet
import com.example.ui.components.StudioTopBar
import com.example.ui.screens.AudioTab
import com.example.ui.screens.ChatTab
import com.example.ui.screens.CreateTab
import com.example.ui.screens.VoiceTab
import com.example.ui.theme.LocalVelaColors
import com.example.viewmodel.StudioTab
import com.example.viewmodel.VelaStudioViewModel

@Composable
fun VelaStudioApp(viewModel: VelaStudioViewModel) {
    val vela = LocalVelaColors.current
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val useAiMode by viewModel.useAiMode.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
    val storageMb by viewModel.storageMb.collectAsStateWithLifecycle()

    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val chatMode by viewModel.chatMode.collectAsStateWithLifecycle()
    val chatDraft by viewModel.chatDraft.collectAsStateWithLifecycle()
    val chatAttachment by viewModel.chatAttachmentPath.collectAsStateWithLifecycle()
    val chatStatus by viewModel.chatStatus.collectAsStateWithLifecycle()

    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val createState by viewModel.createState.collectAsStateWithLifecycle()
    val mediaAssets by viewModel.mediaAssets.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val audioClips by viewModel.audioClips.collectAsStateWithLifecycle()
    val transcripts by viewModel.transcripts.collectAsStateWithLifecycle()

    val amplitude by viewModel.recorderAmplitude.collectAsStateWithLifecycle()
    val elapsedMs by viewModel.recorderElapsedMs.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        val msg = toast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    val tabColor = when (selectedTab) {
        StudioTab.CHAT -> MaterialTheme.colorScheme.primary
        StudioTab.VOICE -> MaterialTheme.colorScheme.primary
        StudioTab.CREATE -> vela.violet
        StudioTab.AUDIO -> vela.coral
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(tabColor.copy(alpha = 0.11f), MaterialTheme.colorScheme.background),
                    radius = 900f
                )
            )
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            val accent = tabAccentColor(tab, vela.violet, vela.coral)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = accent,
                                    selectedTextColor = accent,
                                    indicatorColor = accent.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            val accent = tabAccentColor(tab, vela.violet, vela.coral)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = accent,
                                    selectedTextColor = accent,
                                    indicatorColor = accent.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .imePadding()
                    ) {
                        StudioTopBar(
                            useAiMode = useAiMode,
                            onToggleAiMode = viewModel::setUseAiMode,
                            onOpenSettings = { viewModel.toggleSettingsSheet(true) }
                        )

                        Crossfade(
                            targetState = selectedTab,
                            animationSpec = tween(220),
                            modifier = Modifier.weight(1f),
                            label = "studio_tab_fade"
                        ) { tab ->
                            when (tab) {
                                StudioTab.CHAT -> ChatTab(
                                    useAiMode = useAiMode,
                                    chatMode = chatMode,
                                    draft = chatDraft,
                                    attachmentPath = chatAttachment,
                                    messages = activeMessages,
                                    threads = threads,
                                    activeThreadId = activeThreadId,
                                    status = chatStatus,
                                    onSetChatMode = viewModel::setChatMode,
                                    onDraftChange = viewModel::updateChatDraft,
                                    onSend = viewModel::sendChatMessage,
                                    onAttachImage = viewModel::attachChatImage,
                                    onClearAttachment = viewModel::clearChatAttachment,
                                    onNewChat = viewModel::startNewChat,
                                    onOpenThread = viewModel::openThread,
                                    onDeleteThread = viewModel::deleteThread,
                                    onSendToSpeak = viewModel::sendTextToSpeak,
                                    onSendToImage = viewModel::sendTextToImagePrompt,
                                    onEnableAi = { viewModel.setUseAiMode(true) }
                                )

                                StudioTab.VOICE -> VoiceTab(
                                    useAiMode = useAiMode,
                                    voiceState = voiceState,
                                    amplitude = amplitude,
                                    elapsedMs = elapsedMs,
                                    onStartTurn = viewModel::startVoiceTurn,
                                    onStopTurn = viewModel::stopVoiceTurn,
                                    onToggleMute = viewModel::toggleVoiceMute,
                                    onInterrupt = viewModel::interruptVoicePlayback,
                                    onSaveTranscript = viewModel::saveVoiceSessionTranscript,
                                    onEndSession = viewModel::endVoiceSession,
                                    onEnableAi = { viewModel.setUseAiMode(true) }
                                )

                                StudioTab.CREATE -> CreateTab(
                                    useAiMode = useAiMode,
                                    state = createState,
                                    gallery = mediaAssets,
                                    onSetCreateMode = viewModel::setCreateMode,
                                    onToggleGallery = viewModel::toggleGallerySheet,
                                    onImagePromptChange = viewModel::updateImagePrompt,
                                    onAspectRatioChange = viewModel::setAspectRatio,
                                    onImageSizeChange = viewModel::setImageSize,
                                    onImageModelChange = viewModel::setImageModel,
                                    onPickRefImage = viewModel::pickReferenceImage,
                                    onClearRefImage = viewModel::clearReferenceImage,
                                    onGenerateImage = viewModel::generateOrSaveImage,
                                    onSetVideoInputMode = viewModel::setVideoInputMode,
                                    onVideoPromptChange = viewModel::updateVideoPrompt,
                                    onVideoRatioChange = viewModel::setVideoRatio,
                                    onMotionPresetChange = viewModel::setMotionPreset,
                                    onIncludeKeyframeChange = viewModel::setIncludeKeyframe,
                                    onPickVideoPhoto = viewModel::pickVideoSourcePhoto,
                                    onClearVideoPhoto = viewModel::clearVideoSourcePhoto,
                                    onBuildStoryboard = viewModel::buildVideoStoryboard,
                                    onAnimateFromPath = viewModel::animateImageInVideo,
                                    onShareImage = { path -> viewModel.shareFile(path, "image/png", "Share Image") },
                                    onDeleteAsset = viewModel::deleteMediaAsset,
                                    onEnableAi = { viewModel.setUseAiMode(true) }
                                )

                                StudioTab.AUDIO -> AudioTab(
                                    useAiMode = useAiMode,
                                    state = audioState,
                                    audioClips = audioClips,
                                    transcripts = transcripts,
                                    amplitude = amplitude,
                                    elapsedMs = elapsedMs,
                                    playback = playback,
                                    onSetAudioMode = viewModel::setAudioMode,
                                    onScriptChange = viewModel::updateScriptText,
                                    onVoiceStyleChange = viewModel::setVoiceStyle,
                                    onSpeakerModeChange = viewModel::setSpeakerMode,
                                    onPreferDeviceTtsChange = viewModel::setPreferDeviceTts,
                                    onGenerateSpeech = viewModel::generateSpeechClip,
                                    onTogglePlay = viewModel::togglePlayClip,
                                    onSeek = viewModel::seekAudio,
                                    onShareAudio = { path ->
                                        val mime = viewModel.fileStore.inferAudioMimeType(path)
                                        viewModel.shareFile(path, mime, "Share Audio")
                                    },
                                    onShareText = viewModel::shareText,
                                    onDeleteClip = viewModel::deleteAudioClip,
                                    onStartRecording = viewModel::startTranscriptRecording,
                                    onStopRecording = viewModel::stopAndTranscribeRecording,
                                    onImportAudio = viewModel::importAudioForTranscription,
                                    onUpdateTranscript = viewModel::updateTranscriptText,
                                    onDeleteTranscript = viewModel::deleteTranscript,
                                    onSendToChat = viewModel::sendTextToChat,
                                    onSendToSpeak = viewModel::sendTextToSpeak,
                                    onEnableAi = { viewModel.setUseAiMode(true) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        StudioSettingsSheet(
            useAiMode = useAiMode,
            storageMb = storageMb,
            mediaCount = mediaAssets.size,
            clipCount = audioClips.size,
            transcriptCount = transcripts.size,
            threadCount = threads.size,
            onToggleAiMode = viewModel::setUseAiMode,
            onClearAllData = viewModel::clearAllLocalData,
            onDismiss = { viewModel.toggleSettingsSheet(false) }
        )
    }
}

@Composable
private fun tabAccentColor(tab: StudioTab, violet: Color, coral: Color): Color = when (tab) {
    StudioTab.CHAT, StudioTab.VOICE -> MaterialTheme.colorScheme.primary
    StudioTab.CREATE -> violet
    StudioTab.AUDIO -> coral
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.CHAT -> if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
    StudioTab.VOICE -> if (selected) Icons.Filled.Mic else Icons.Outlined.MicNone
    StudioTab.CREATE -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    StudioTab.AUDIO -> if (selected) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq
}
