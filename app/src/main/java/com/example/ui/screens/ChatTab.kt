package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessageEntity
import com.example.data.ChatThreadEntity
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.StudioErrorCard
import com.example.ui.theme.LocalVelaColors
import com.example.viewmodel.ChatMode
import com.example.viewmodel.GenStatus
import java.io.File

private val quickStarterPrompts = listOf(
    "Script hook" to "Write 3 punchy 5-second video hooks for a creator unveiling a new camera rig.",
    "Shot list" to "Build a tight 5-shot moody coffee shop B-roll sequence with lighting notes.",
    "Social caption" to "Draft a sharp Instagram caption and 5 focused tags for a late-night studio reel.",
    "Polish copy" to "Tighten this intro so it sounds confident and human: Today we are looking at something really exciting."
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatTab(
    useAiMode: Boolean,
    chatMode: ChatMode,
    draft: String,
    attachmentPath: String?,
    messages: List<ChatMessageEntity>,
    threads: List<ChatThreadEntity>,
    activeThreadId: Long?,
    status: GenStatus,
    onSetChatMode: (ChatMode) -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: (String?) -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onNewChat: () -> Unit,
    onOpenThread: (Long) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onSendToSpeak: (String) -> Unit,
    onSendToImage: (String) -> Unit,
    onEnableAi: () -> Unit
) {
    val context = LocalContext.current
    val vela = LocalVelaColors.current
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onAttachImage(uri) }

    LaunchedEffect(messages.size, status) {
        if (messages.isNotEmpty() || status is GenStatus.Streaming) {
            val target = (messages.size + if (status is GenStatus.Streaming || status is GenStatus.Loading) 1 else 0).coerceAtLeast(1) - 1
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Sub-header controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (useAiMode) {
                ChatModeChip(
                    selected = chatMode == ChatMode.FAST,
                    label = "Fast",
                    icon = Icons.Outlined.Bolt,
                    onClick = { onSetChatMode(ChatMode.FAST) }
                )
                ChatModeChip(
                    selected = chatMode == ChatMode.STUDIO,
                    label = "Studio",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { onSetChatMode(ChatMode.STUDIO) }
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = vela.offlineContainer,
                    border = BorderStroke(1.dp, vela.offline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            tint = vela.offline,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Local Scratchpad",
                            style = MaterialTheme.typography.labelMedium,
                            color = vela.offline
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            TextButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("new_chat_button")
            ) {
                Text("New", style = MaterialTheme.typography.labelLarge)
            }

            IconButton(
                onClick = { showHistory = true },
                modifier = Modifier.testTag("chat_history_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = stringResource(R.string.cd_history),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!useAiMode) {
            OfflineModeBanner(
                text = stringResource(R.string.offline_banner_chat),
                onTurnAiOn = onEnableAi,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        // Conversation list or hero empty state
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && status is GenStatus.Idle) {
                item {
                    ChatHeroEmptyState(
                        useAiMode = useAiMode,
                        chatMode = chatMode,
                        onPickStarter = { prompt ->
                            if (useAiMode) onSend(prompt) else onDraftChange(prompt)
                        }
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        onCopy = {
                            copyToClipboard(context, msg.content)
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        },
                        onSpeak = { onSendToSpeak(msg.content) },
                        onVisualize = { onSendToImage(msg.content) }
                    )
                }
            }

            when (status) {
                is GenStatus.Loading -> item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is GenStatus.Streaming -> item {
                    StreamingBubble(text = status.partialText)
                }
                is GenStatus.Error -> item {
                    StudioErrorCard(
                        message = status.message,
                        onRetry = messages.lastOrNull { it.role == "USER" }?.content?.let { last ->
                            { onSend(last) }
                        }
                    )
                }
                GenStatus.Idle -> Unit
            }
        }

        // Attachment preview chip
        if (attachmentPath != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    AsyncImage(
                        model = File(attachmentPath),
                        contentDescription = "Attached image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClearAttachment,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Photo attached",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Composer bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp, top = 4.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, vela.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("chat_attach_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.cd_attach_image),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = {
                        Text(
                            text = if (useAiMode) "Ask Vela, brainstorm, or paste a script…" else "Write a local note or script draft…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = vela.textTertiary
                        )
                    },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_prompt_input")
                )

                val canSend = draft.isNotBlank() && status !is GenStatus.Loading && status !is GenStatus.Streaming
                IconButton(
                    onClick = { onSend(null) },
                    enabled = canSend,
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !canSend -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    useAiMode -> MaterialTheme.colorScheme.primary
                                    else -> vela.offline
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary else vela.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showHistory) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Saved Threads & Notes", style = MaterialTheme.typography.headlineSmall)
                if (threads.isEmpty()) {
                    Text(
                        "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    threads.forEach { thread ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (thread.id == activeThreadId) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, vela.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenThread(thread.id)
                                    showHistory = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (thread.isOfflineNote) "LOCAL NOTE" else thread.mode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (thread.isOfflineNote) vela.offline else MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteThread(thread.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatModeChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val vela = LocalVelaColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else vela.borderSubtle
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("chat_mode_${label.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChatHeroEmptyState(
    useAiMode: Boolean,
    chatMode: ChatMode,
    onPickStarter: (String) -> Unit
) {
    val vela = LocalVelaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Atmospheric hero banner using generated glass wave art
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, vela.border, RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "Vela Studio hero artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x20090B10),
                                Color(0xB8090B10),
                                Color(0xEA090B10)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp)
            ) {
                Text(
                    text = if (useAiMode) "${chatMode.label} Creative Partner" else "Private Creator Scratchpad",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (useAiMode) MaterialTheme.colorScheme.primary else vela.offline
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (useAiMode) "What are we making today?" else "Capture ideas offline.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = if (useAiMode) {
                        "Draft scripts, shot lists, captions, or attach a frame for feedback."
                    } else {
                        "Saved strictly on this device. Toggle AI On anytime for Gemini."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }

        Text(
            text = "QUICK STARTERS",
            style = MaterialTheme.typography.labelSmall,
            color = vela.textTertiary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            quickStarterPrompts.forEach { (title, prompt) ->
                Surface(
                    onClick = { onPickStarter(prompt) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, vela.border),
                    modifier = Modifier.width(172.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onVisualize: () -> Unit
) {
    val vela = LocalVelaColors.current
    val isUser = message.role == "USER"
    val isNote = message.role == "NOTE"

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> MaterialTheme.colorScheme.primaryContainer
                isNote -> vela.offlineContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    isNote -> vela.offline.copy(alpha = 0.4f)
                    else -> vela.borderSubtle
                }
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.imagePath != null) {
                    AsyncImage(
                        model = File(message.imagePath),
                        contentDescription = "Attached photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (isNote) {
                    Text(
                        text = "LOCAL NOTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = vela.offline
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!message.modelTag.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message.modelTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = vela.textTertiary
                    )
                }
            }
        }

        if (!isUser) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_text),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onSpeak) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = "Send to Speak",
                        tint = vela.coral,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onVisualize) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "Use as image prompt",
                        tint = vela.violet,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingBubble(text: String) {
    val vela = LocalVelaColors.current
    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.widthIn(max = 320.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "Streaming…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text("", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Vela Studio", text))
}
