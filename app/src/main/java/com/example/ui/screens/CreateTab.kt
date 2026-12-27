package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MediaAssetEntity
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.SegmentedStudioSwitch
import com.example.ui.components.ShimmerStudioBox
import com.example.ui.components.StudioErrorCard
import com.example.ui.theme.LocalVelaColors
import com.example.viewmodel.AspectRatioOption
import com.example.viewmodel.CameraMotionPreset
import com.example.viewmodel.CreateMode
import com.example.viewmodel.CreateUiState
import com.example.viewmodel.GenStatus
import com.example.viewmodel.ImageModelOption
import com.example.viewmodel.ImageSizeOption
import com.example.viewmodel.VideoInputMode
import com.example.viewmodel.VideoRatioOption
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTab(
    useAiMode: Boolean,
    state: CreateUiState,
    gallery: List<MediaAssetEntity>,
    onSetCreateMode: (CreateMode) -> Unit,
    onToggleGallery: (Boolean) -> Unit,
    onImagePromptChange: (String) -> Unit,
    onAspectRatioChange: (AspectRatioOption) -> Unit,
    onImageSizeChange: (ImageSizeOption) -> Unit,
    onImageModelChange: (ImageModelOption) -> Unit,
    onPickRefImage: (android.net.Uri) -> Unit,
    onClearRefImage: () -> Unit,
    onGenerateImage: () -> Unit,
    onSetVideoInputMode: (VideoInputMode) -> Unit,
    onVideoPromptChange: (String) -> Unit,
    onVideoRatioChange: (VideoRatioOption) -> Unit,
    onMotionPresetChange: (CameraMotionPreset) -> Unit,
    onIncludeKeyframeChange: (Boolean) -> Unit,
    onPickVideoPhoto: (android.net.Uri) -> Unit,
    onClearVideoPhoto: () -> Unit,
    onBuildStoryboard: () -> Unit,
    onAnimateFromPath: (String, String) -> Unit,
    onShareImage: (String) -> Unit,
    onDeleteAsset: (MediaAssetEntity) -> Unit,
    onEnableAi: () -> Unit
) {
    val vela = LocalVelaColors.current
    var fullscreenPath by remember { mutableStateOf<String?>(null) }

    val imageRefPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickRefImage(uri) }

    val videoPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickVideoPhoto(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode switcher + Gallery button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SegmentedStudioSwitch(
                options = CreateMode.entries,
                selected = state.mode,
                label = { it.label },
                accent = vela.violet,
                onSelect = onSetCreateMode,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = { onToggleGallery(true) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, vela.border),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_gallery_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Collections,
                        contentDescription = stringResource(R.string.cd_gallery),
                        tint = vela.violet,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${gallery.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (!useAiMode) {
            OfflineModeBanner(
                text = stringResource(R.string.offline_banner_create),
                onTurnAiOn = onEnableAi
            )
        }

        if (state.mode == CreateMode.IMAGE) {
            // --- IMAGE STUDIO ---
            // Preview canvas matched to selected aspect ratio
            val previewRatio = (state.aspectRatio.w / state.aspectRatio.h).coerceIn(0.65f, 2.2f)
            when (val status = state.imageStatus) {
                is GenStatus.Loading -> {
                    ShimmerStudioBox(
                        accent = vela.violet,
                        label = status.label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(previewRatio)
                    )
                }
                else -> {
                    val bitmap = state.latestGeneratedBitmap ?: state.refImageBitmap
                    val path = state.latestGeneratedPath ?: state.refImagePath
                    if (bitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, vela.violet.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(previewRatio)
                                        .clickable { if (path != null) fullscreenPath = path }
                                ) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Generated studio image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "${state.aspectRatio.label} · ${state.imageSize.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                if (state.latestGeneratedPath != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { onAnimateFromPath(state.latestGeneratedPath, state.imagePrompt) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Movie, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Animate")
                                        }
                                        IconButton(onClick = { onShareImage(state.latestGeneratedPath) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = stringResource(R.string.cd_share),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, vela.border, RoundedCornerShape(20.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_gallery),
                                contentDescription = "Create studio placeholder art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x99090B10))
                                    .padding(16.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Column {
                                    Text(
                                        text = if (useAiMode) "Image Lab" else "Local Frame Composer",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (useAiMode) "Choose any ratio, 1K–4K size, or attach a photo to remix."
                                        else "Pick a photo below to frame it in any aspect ratio offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.imageStatus is GenStatus.Error) {
                StudioErrorCard(message = state.imageStatus.message)
            }

            // Prompt & reference photo
            OutlinedTextField(
                value = state.imagePrompt,
                onValueChange = onImagePromptChange,
                label = { Text(if (useAiMode) "Describe your visual" else "Frame title or notes") },
                placeholder = {
                    Text(
                        if (useAiMode) "Moody neon rain reflection on an obsidian camera lens, rim lighting…"
                        else "Title for this framed photo…"
                    )
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = vela.violet,
                    unfocusedBorderColor = vela.border,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_prompt_input")
            )

            // Reference photo row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        imageRefPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, vela.border),
                    modifier = Modifier.testTag("image_pick_ref_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.refImagePath == null) "Add Photo" else "Change Photo")
                }
                if (state.refImagePath != null) {
                    Text(
                        text = if (useAiMode) "Edit mode active" else "Photo loaded",
                        style = MaterialTheme.typography.labelMedium,
                        color = vela.violet,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearRefImage) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove reference photo")
                    }
                }
            }

            // Aspect Ratio selector (all 8 requested ratios)
            Text("ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AspectRatioOption.entries.forEach { ratio ->
                    val selected = ratio == state.aspectRatio
                    Surface(
                        onClick = { onAspectRatioChange(ratio) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) vela.violetContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (selected) vela.violet else vela.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ratio_${ratio.label.replace(":", "x")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val boxW = if (ratio.w >= ratio.h) 16.dp else (16f * (ratio.w / ratio.h)).dp.coerceAtLeast(8.dp)
                            val boxH = if (ratio.h >= ratio.w) 16.dp else (16f * (ratio.h / ratio.w)).dp.coerceAtLeast(7.dp)
                            Box(
                                modifier = Modifier
                                    .size(width = boxW, height = boxH)
                                    .border(1.5.dp, if (selected) vela.violet else MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = ratio.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) vela.violet else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Resolution (1K, 2K, 4K) + Model picker
            Text("RESOLUTION & MODEL", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageSizeOption.entries.forEach { size ->
                    val selected = size == state.imageSize
                    Surface(
                        onClick = { onImageSizeChange(size) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) vela.violetContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (selected) vela.violet else vela.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("size_${size.label.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = size.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) vela.violet else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = size.pixelsHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = vela.textTertiary
                            )
                        }
                    }
                }
            }

            if (useAiMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageModelOption.entries.forEach { m ->
                        FilterChip(
                            selected = state.imageModel == m,
                            onClick = { onImageModelChange(m) },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vela.violetContainer,
                                selectedLabelColor = vela.violet
                            )
                        )
                    }
                }
            }

            Button(
                onClick = onGenerateImage,
                enabled = state.imageStatus !is GenStatus.Loading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (useAiMode) vela.violet else vela.offline,
                    contentColor = Color(0xFF0A0C12)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_image_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (useAiMode) {
                        if (state.refImagePath != null) "Remix Image (${state.imageSize.label})"
                        else "Generate ${state.imageSize.label} Image"
                    } else {
                        "Save Framed Photo Locally"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        } else {
            // --- VIDEO STUDIO ---
            SegmentedStudioSwitch(
                options = VideoInputMode.entries,
                selected = state.videoInputMode,
                label = { it.label },
                accent = MaterialTheme.colorScheme.primary,
                onSelect = onSetVideoInputMode
            )

            // Transparent SDK status card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, vela.border)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (useAiMode) {
                            "Direct MP4 rendering via gemini-omni-1.2-flash requires an Interactions API backend not bundled in Firebase AI Logic Android SDK. Vela creates full 16:9 / 9:16 shot-list storyboards and opening keyframes right now—never fake clips."
                        } else {
                            "Plan 16:9 or 9:16 shot lists and attach reference frames completely offline."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.videoInputMode == VideoInputMode.ANIMATE_PHOTO) {
                if (state.videoRefBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(state.videoRatio.widthRatio / state.videoRatio.heightRatio)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    ) {
                        Image(
                            bitmap = state.videoRefBitmap.asImageBitmap(),
                            contentDescription = "Source photo to animate",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = onClearVideoPhoto,
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Close, "Remove source photo", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            videoPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("video_pick_photo_button")
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Photo to Animate")
                    }
                }
            }

            OutlinedTextField(
                value = state.videoPrompt,
                onValueChange = onVideoPromptChange,
                label = { Text("Scene & motion direction") },
                placeholder = { Text("Camera glides through neon alley rain as steam rises around the streetlamp…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = vela.border,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_prompt_input")
            )

            // 16:9 & 9:16 video aspect ratios
            Text("VIDEO ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                VideoRatioOption.entries.forEach { vr ->
                    val selected = state.videoRatio == vr
                    Surface(
                        onClick = { onVideoRatioChange(vr) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else vela.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("video_ratio_${vr.ratioText.replace(":", "x")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(
                                        width = if (vr == VideoRatioOption.LANDSCAPE_16_9) 24.dp else 13.dp,
                                        height = if (vr == VideoRatioOption.LANDSCAPE_16_9) 13.dp else 22.dp
                                    )
                                    .border(
                                        1.5.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        RoundedCornerShape(3.dp)
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (vr == VideoRatioOption.LANDSCAPE_16_9) "16:9 Landscape" else "9:16 Portrait",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Camera Motion Presets
            Text("CAMERA MOTION", style = MaterialTheme.typography.labelSmall, color = vela.textTertiary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraMotionPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.motionPreset == preset,
                        onClick = { onMotionPresetChange(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            if (useAiMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Generate opening keyframe", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Synthesizes a ${state.videoRatio.ratioText} film still alongside the 4-shot plan",
                            style = MaterialTheme.typography.bodySmall,
                            color = vela.textTertiary
                        )
                    }
                    Switch(checked = state.includeKeyframe, onCheckedChange = onIncludeKeyframeChange)
                }
            }

            if (state.videoStatus is GenStatus.Loading) {
                ShimmerStudioBox(
                    accent = MaterialTheme.colorScheme.primary,
                    label = state.videoStatus.label,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            }
            if (state.videoStatus is GenStatus.Error) {
                StudioErrorCard(message = state.videoStatus.message)
            }

            Button(
                onClick = onBuildStoryboard,
                enabled = state.videoStatus !is GenStatus.Loading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("build_storyboard_button")
            ) {
                Icon(Icons.Outlined.Movie, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (useAiMode) "Create ${state.videoRatio.ratioText} Storyboard" else "Save Local Shot List")
            }

            // Storyboard result card
            val sb = state.latestStoryboard
            if (sb != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = sb.title,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = sb.aspectRatio,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (sb.keyframeBitmap != null) {
                            Image(
                                bitmap = sb.keyframeBitmap.asImageBitmap(),
                                contentDescription = "Storyboard keyframe still",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (sb.aspectRatio == "16:9") 16f / 9f else 9f / 16f)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Text(
                            text = sb.motionSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        sb.shots.forEach { shot ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "SHOT ${shot.number}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = shot.timecode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vela.textTertiary
                                        )
                                        Text(
                                            text = "· ${shot.cameraMove}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vela.violet
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(shot.visualDirection, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "Audio: ${shot.audioCue}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = vela.coral
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Local Gallery Sheet
    if (state.showGallerySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onToggleGallery(false) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Text("Local Studio Gallery", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${gallery.size} saved on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                if (gallery.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Your generated images and storyboards will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(148.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(gallery, key = { it.id }) { asset ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, vela.borderSubtle),
                                modifier = Modifier.clickable {
                                    if (asset.filePath != null) fullscreenPath = asset.filePath
                                }
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        if (asset.filePath != null) {
                                            AsyncImage(
                                                model = File(asset.filePath),
                                                contentDescription = asset.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Movie,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.align(Alignment.Center)
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = asset.aspectRatio,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = asset.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${asset.resolution} · ${if (asset.kind == "VIDEO_STORYBOARD") "Video" else "Image"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = vela.textTertiary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteAsset(asset) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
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
    }

    // Fullscreen image viewer
    if (fullscreenPath != null) {
        val path = fullscreenPath!!
        Dialog(
            onDismissRequest = { fullscreenPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
            ) {
                AsyncImage(
                    model = File(path),
                    contentDescription = "Full screen preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    IconButton(onClick = { onShareImage(path) }) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.cd_share), tint = Color.White)
                    }
                    IconButton(onClick = { fullscreenPath = null }) {
                        Icon(Icons.Outlined.Close, "Close preview", tint = Color.White)
                    }
                }
            }
        }
    }
}
