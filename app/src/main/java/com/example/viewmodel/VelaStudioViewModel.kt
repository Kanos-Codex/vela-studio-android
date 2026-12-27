package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiStudioService
import com.example.ai.LocalDeviceTts
import com.example.ai.PlaybackState
import com.example.ai.StudioAudioPlayer
import com.example.ai.StudioAudioRecorder
import com.example.data.AudioClipEntity
import com.example.data.ChatMessageEntity
import com.example.data.ChatThreadEntity
import com.example.data.MediaAssetEntity
import com.example.data.StudioPreferences
import com.example.data.StudioRepository
import com.example.data.TranscriptEntity
import com.example.data.VelaDatabase
import com.example.data.LocalFileStore
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "VelaStudioVM"

data class CreateUiState(
    val mode: CreateMode = CreateMode.IMAGE,
    val imagePrompt: String = "",
    val aspectRatio: AspectRatioOption = AspectRatioOption.R_16_9,
    val imageSize: ImageSizeOption = ImageSizeOption.SIZE_1K,
    val imageModel: ImageModelOption = ImageModelOption.FAST,
    val refImagePath: String? = null,
    val refImageBitmap: Bitmap? = null,
    val latestGeneratedPath: String? = null,
    val latestGeneratedBitmap: Bitmap? = null,
    val imageStatus: GenStatus = GenStatus.Idle,
    // Video Studio
    val videoInputMode: VideoInputMode = VideoInputMode.TEXT,
    val videoPrompt: String = "",
    val videoRatio: VideoRatioOption = VideoRatioOption.LANDSCAPE_16_9,
    val motionPreset: CameraMotionPreset = CameraMotionPreset.DOLLY_IN,
    val videoRefImagePath: String? = null,
    val videoRefBitmap: Bitmap? = null,
    val includeKeyframe: Boolean = true,
    val latestStoryboard: StoryboardResult? = null,
    val videoStatus: GenStatus = GenStatus.Idle,
    val showGallerySheet: Boolean = false
)

data class AudioUiState(
    val mode: AudioMode = AudioMode.SPEAK,
    val scriptText: String = "",
    val voiceStyle: VoiceStyleOption = VoiceStyleOption.STUDIO,
    val speakerMode: SpeakerMode = SpeakerMode.SINGLE,
    val preferDeviceTts: Boolean = false,
    val ttsStatus: GenStatus = GenStatus.Idle,
    val lastGeneratedClip: AudioClipEntity? = null,
    // Transcribe
    val isRecordingNote: Boolean = false,
    val importedAudioPath: String? = null,
    val importedAudioName: String? = null,
    val importedAudioMime: String? = null,
    val transcribeStatus: GenStatus = GenStatus.Idle,
    val latestTranscript: TranscriptEntity? = null
)

data class VoiceUiState(
    val isSessionActive: Boolean = false,
    val isRecordingTurn: Boolean = false,
    val isMuted: Boolean = false,
    val isProcessing: Boolean = false,
    val isSpeakingReply: Boolean = false,
    val statusLabel: String = "Tap mic to start speaking",
    val captions: List<VoiceCaptionLine> = emptyList(),
    val errorMessage: String? = null,
    val savedMemoPath: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class VelaStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VelaDatabase.getInstance(application)
    val fileStore = LocalFileStore(application)
    private val repository = StudioRepository(database.studioDao(), fileStore)
    private val preferences = StudioPreferences(application)
    private val aiService = GeminiStudioService()
    private val audioRecorder = StudioAudioRecorder(application)
    private val audioPlayer = StudioAudioPlayer()
    private val deviceTts = LocalDeviceTts(application)

    private var activeVoiceFile: File? = null
    private var activeTranscriptFile: File? = null
    private var nextCaptionId = 1L

    // Global Navigation & Mode
    private val _selectedTab = MutableStateFlow(StudioTab.CHAT)
    val selectedTab: StateFlow<StudioTab> = _selectedTab.asStateFlow()

    val useAiMode: StateFlow<Boolean> = preferences.useAiMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Persisted Room Streams
    val threads: StateFlow<List<ChatThreadEntity>> = repository.threads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaAssets: StateFlow<List<MediaAssetEntity>> = repository.mediaAssets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioClips: StateFlow<List<AudioClipEntity>> = repository.audioClips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transcripts: StateFlow<List<TranscriptEntity>> = repository.transcripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Audio Engine Live Signals
    val recorderAmplitude: StateFlow<Float> = audioRecorder.amplitude
    val recorderElapsedMs: StateFlow<Long> = audioRecorder.elapsedMs
    val playbackState: StateFlow<PlaybackState> = audioPlayer.state

    // Chat State
    private val _activeThreadId = MutableStateFlow<Long?>(null)
    val activeThreadId: StateFlow<Long?> = _activeThreadId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeThreadId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatMode = MutableStateFlow(ChatMode.FAST)
    val chatMode: StateFlow<ChatMode> = _chatMode.asStateFlow()

    private val _chatDraft = MutableStateFlow("")
    val chatDraft: StateFlow<String> = _chatDraft.asStateFlow()

    private val _chatAttachmentPath = MutableStateFlow<String?>(null)
    val chatAttachmentPath: StateFlow<String?> = _chatAttachmentPath.asStateFlow()

    private val _chatStatus = MutableStateFlow<GenStatus>(GenStatus.Idle)
    val chatStatus: StateFlow<GenStatus> = _chatStatus.asStateFlow()

    // Tab Sub-States
    private val _createState = MutableStateFlow(CreateUiState())
    val createState: StateFlow<CreateUiState> = _createState.asStateFlow()

    private val _audioState = MutableStateFlow(AudioUiState())
    val audioState: StateFlow<AudioUiState> = _audioState.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private val _storageMb = MutableStateFlow(0.0)
    val storageMb: StateFlow<Double> = _storageMb.asStateFlow()

    init {
        refreshStorageUsage()
    }

    // --- Navigation & Preferences ---

    fun selectTab(tab: StudioTab) {
        _selectedTab.value = tab
    }

    fun setUseAiMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setUseAiMode(enabled)
            _toastMessage.value = if (enabled) {
                "Gemini AI enabled"
            } else {
                "Local Studio Mode — running completely offline"
            }
        }
    }

    fun toggleSettingsSheet(show: Boolean) {
        if (show) refreshStorageUsage()
        _showSettingsSheet.value = show
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun refreshStorageUsage() {
        _storageMb.value = fileStore.storageUsageMb()
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            audioPlayer.stop()
            repository.clearAllLocalData()
            _activeThreadId.value = null
            _createState.update { it.copy(latestGeneratedBitmap = null, latestGeneratedPath = null, latestStoryboard = null) }
            _audioState.update { it.copy(lastGeneratedClip = null, latestTranscript = null) }
            _voiceState.update { VoiceUiState() }
            refreshStorageUsage()
            _toastMessage.value = "All local studio data cleared"
        }
    }

    // --- Cross-Studio Handoffs ---

    fun sendTextToSpeak(text: String) {
        _audioState.update { it.copy(mode = AudioMode.SPEAK, scriptText = text.take(1500)) }
        _selectedTab.value = StudioTab.AUDIO
    }

    fun sendTextToImagePrompt(text: String) {
        _createState.update { it.copy(mode = CreateMode.IMAGE, imagePrompt = text.take(500)) }
        _selectedTab.value = StudioTab.CREATE
    }

    fun sendTextToChat(text: String) {
        _chatDraft.value = text.take(1000)
        _selectedTab.value = StudioTab.CHAT
    }

    fun animateImageInVideo(path: String, prompt: String) {
        viewModelScope.launch {
            val bitmap = fileStore.loadBitmapFromPath(path, maxDimension = 1280)
            _createState.update {
                it.copy(
                    mode = CreateMode.VIDEO,
                    videoInputMode = VideoInputMode.ANIMATE_PHOTO,
                    videoRefImagePath = path,
                    videoRefBitmap = bitmap,
                    videoPrompt = prompt.ifBlank { "Gentle cinematic motion bringing this frame to life" },
                    showGallerySheet = false
                )
            }
            _selectedTab.value = StudioTab.CREATE
        }
    }

    // --- Chat & Offline Scratchpad ---

    fun setChatMode(mode: ChatMode) {
        _chatMode.value = mode
        viewModelScope.launch { preferences.setPreferredChatMode(mode.name) }
    }

    fun updateChatDraft(text: String) {
        _chatDraft.value = text
    }

    fun startNewChat() {
        _activeThreadId.value = null
        _chatStatus.value = GenStatus.Idle
        _chatAttachmentPath.value = null
    }

    fun openThread(threadId: Long) {
        _activeThreadId.value = threadId
        _chatStatus.value = GenStatus.Idle
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            if (_activeThreadId.value == threadId) _activeThreadId.value = null
            repository.deleteThread(threadId)
        }
    }

    fun attachChatImage(uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.copyImageUri(uri, "chat_img") }
                .onSuccess { path -> _chatAttachmentPath.value = path }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to attach photo" }
        }
    }

    fun clearChatAttachment() {
        _chatAttachmentPath.value = null
    }

    fun sendChatMessage(overridePrompt: String? = null) {
        val text = (overridePrompt ?: _chatDraft.value).trim()
        if (text.isEmpty() || _chatStatus.value is GenStatus.Loading || _chatStatus.value is GenStatus.Streaming) return

        val aiEnabled = useAiMode.value
        val mode = _chatMode.value
        val attachmentPath = _chatAttachmentPath.value
        _chatDraft.value = ""
        _chatAttachmentPath.value = null

        viewModelScope.launch {
            val threadId = _activeThreadId.value ?: repository.createThread(
                title = text.take(40),
                mode = if (aiEnabled) mode.name else "LOCAL",
                isOfflineNote = !aiEnabled
            ).also { _activeThreadId.value = it }

            repository.addMessage(
                threadId = threadId,
                role = if (aiEnabled) "USER" else "NOTE",
                content = text,
                imagePath = attachmentPath
            )

            if (!aiEnabled) {
                _toastMessage.value = "Saved locally (Offline Mode)"
                return@launch
            }

            _chatStatus.value = GenStatus.Loading("Thinking…")
            try {
                val past = repository.getMessagesOnce(threadId)
                    .dropLast(1)
                    .takeLast(12)
                    .map { msg ->
                        val role = if (msg.role == "MODEL") "model" else "user"
                        content(role) { text(msg.content) }
                    }
                val bitmap = attachmentPath?.let { fileStore.loadBitmapFromPath(it, 1024) }
                val (reply, usedModelTag) = aiService.streamChatReply(
                    mode = mode,
                    history = past,
                    userPrompt = text,
                    attachedImage = bitmap
                ) { partial ->
                    _chatStatus.value = GenStatus.Streaming(partial)
                }

                if (reply.isNotBlank()) {
                    repository.addMessage(
                        threadId = threadId,
                        role = "MODEL",
                        content = reply,
                        modelTag = usedModelTag
                    )
                    _chatStatus.value = GenStatus.Idle
                } else {
                    _chatStatus.value = GenStatus.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatStatus.value = GenStatus.Error("Response timed out. Try Fast mode or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatStatus.value = GenStatus.Error(e.localizedMessage ?: "Failed to generate reply.")
            }
        }
    }

    // --- Voice Conversation & Local Voice Memo ---

    fun toggleVoiceMute() {
        _voiceState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun startVoiceTurn() {
        if (_voiceState.value.isRecordingTurn || _voiceState.value.isProcessing) return
        audioPlayer.stop()
        val file = fileStore.newAudioRecordingFile("m4a")
        activeVoiceFile = file
        val started = audioRecorder.start(file, viewModelScope)
        if (started.isSuccess) {
            _voiceState.update {
                it.copy(
                    isSessionActive = true,
                    isRecordingTurn = true,
                    errorMessage = null,
                    statusLabel = if (useAiMode.value) "Listening… tap to send" else "Recording local voice memo…"
                )
            }
        } else {
            _voiceState.update {
                it.copy(errorMessage = started.exceptionOrNull()?.localizedMessage ?: "Could not start microphone.")
            }
        }
    }

    fun stopVoiceTurn() {
        if (!_voiceState.value.isRecordingTurn) return
        val kept = audioRecorder.stopAndKeep()
        if (kept == null) {
            _voiceState.update { it.copy(isRecordingTurn = false, statusLabel = "No audio captured") }
            return
        }
        val (file, durationMs) = kept
        activeVoiceFile = file

        if (!useAiMode.value) {
            viewModelScope.launch {
                val id = repository.saveTranscript(
                    TranscriptEntity(
                        title = "Voice Memo (${formatDuration(durationMs)})",
                        sourceType = "VOICE_SESSION",
                        rawText = "Local voice memo recorded offline. Play it below or turn AI On to transcribe.",
                        audioPath = file.absolutePath,
                        durationMs = durationMs
                    )
                )
                refreshStorageUsage()
                _voiceState.update {
                    it.copy(
                        isRecordingTurn = false,
                        savedMemoPath = file.absolutePath,
                        statusLabel = "Memo saved on device",
                        captions = it.captions + VoiceCaptionLine(
                            id = nextCaptionId++,
                            isUser = true,
                            text = "Saved local voice memo (${formatDuration(durationMs)})"
                        )
                    )
                }
                _toastMessage.value = "Voice memo saved (#$id)"
            }
            return
        }

        viewModelScope.launch {
            _voiceState.update {
                it.copy(
                    isRecordingTurn = false,
                    isProcessing = true,
                    statusLabel = "Listening & crafting reply…"
                )
            }
            try {
                val bytes = fileStore.readBytesIfUnderLimit(file.absolutePath)
                val historyContext = _voiceState.value.captions.takeLast(6)
                    .joinToString("\n") { (if (it.isUser) "User: " else "Vela: ") + it.text }
                val (userText, replyText) = aiService.voiceConversationTurn(
                    audioBytes = bytes,
                    mimeType = "audio/mp4",
                    historyText = historyContext
                )

                val newLines = listOf(
                    VoiceCaptionLine(nextCaptionId++, true, userText),
                    VoiceCaptionLine(nextCaptionId++, false, replyText)
                )
                _voiceState.update {
                    it.copy(
                        captions = it.captions + newLines,
                        isProcessing = false,
                        isSpeakingReply = true,
                        statusLabel = "Speaking reply…"
                    )
                }

                // Synthesize spoken reply via Gemini TTS; fall back to device TTS cleanly if needed for playback.
                val replyAudioPath = runCatching {
                    val wavBytes = aiService.synthesizeSpeech(replyText, VoiceStyleOption.STUDIO, SpeakerMode.SINGLE)
                    fileStore.saveAudioBytes(wavBytes, "wav")
                }.getOrElse {
                    Log.w(TAG, "Gemini TTS failed during voice reply, using device TTS", it)
                    val outFile = fileStore.newTtsOutputFile("wav")
                    runCatching { deviceTts.synthesizeToWavFile(replyText, outFile).absolutePath }.getOrNull()
                }

                if (replyAudioPath != null && !_voiceState.value.isMuted) {
                    audioPlayer.playFile("voice_reply", replyAudioPath, viewModelScope) {
                        _voiceState.update { it.copy(isSpeakingReply = false, statusLabel = "Tap mic to reply") }
                    }
                } else {
                    _voiceState.update { it.copy(isSpeakingReply = false, statusLabel = "Tap mic to reply") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice turn failed", e)
                _voiceState.update {
                    it.copy(
                        isProcessing = false,
                        isSpeakingReply = false,
                        statusLabel = "Tap mic to try again",
                        errorMessage = e.localizedMessage ?: "Voice conversation failed."
                    )
                }
            }
        }
    }

    fun interruptVoicePlayback() {
        audioPlayer.stop()
        _voiceState.update { it.copy(isSpeakingReply = false, statusLabel = "Tap mic to speak") }
    }

    fun saveVoiceSessionTranscript() {
        val lines = _voiceState.value.captions
        if (lines.isEmpty()) return
        val formatted = lines.joinToString("\n\n") { (if (it.isUser) "You: " else "Vela: ") + it.text }
        viewModelScope.launch {
            repository.saveTranscript(
                TranscriptEntity(
                    title = "Voice Session (${lines.size / 2} turns)",
                    sourceType = "VOICE_SESSION",
                    rawText = formatted,
                    summary = lines.firstOrNull { !it.isUser }?.text.orEmpty(),
                    audioPath = _voiceState.value.savedMemoPath
                )
            )
            _toastMessage.value = "Voice session saved to Audio tab"
        }
    }

    fun endVoiceSession() {
        audioRecorder.stopAndDiscard()
        audioPlayer.stop()
        _voiceState.update { VoiceUiState() }
    }

    // --- Create Studio (Image & Video) ---

    fun setCreateMode(mode: CreateMode) {
        _createState.update { it.copy(mode = mode) }
    }

    fun toggleGallerySheet(show: Boolean) {
        _createState.update { it.copy(showGallerySheet = show) }
    }

    fun updateImagePrompt(text: String) {
        _createState.update { it.copy(imagePrompt = text) }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        _createState.update { it.copy(aspectRatio = ratio) }
    }

    fun setImageSize(size: ImageSizeOption) {
        _createState.update { it.copy(imageSize = size) }
    }

    fun setImageModel(model: ImageModelOption) {
        _createState.update { it.copy(imageModel = model) }
    }

    fun pickReferenceImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val path = repository.copyImageUri(uri, "ref_img")
                val bitmap = fileStore.loadBitmapFromPath(path, 1280)
                path to bitmap
            }.onSuccess { (path, bitmap) ->
                _createState.update { it.copy(refImagePath = path, refImageBitmap = bitmap) }
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not load photo"
            }
        }
    }

    fun clearReferenceImage() {
        _createState.update { it.copy(refImagePath = null, refImageBitmap = null) }
    }

    fun generateOrSaveImage() {
        val state = _createState.value
        if (state.imageStatus is GenStatus.Loading) return

        if (!useAiMode.value) {
            val sourcePath = state.refImagePath
            if (sourcePath == null) {
                _createState.update {
                    it.copy(imageStatus = GenStatus.Error("Pick a local photo to save a framed card in Offline Mode."))
                }
                return
            }
            viewModelScope.launch {
                val bitmap = state.refImageBitmap ?: fileStore.loadBitmapFromPath(sourcePath, 1600)
                val savedPath = if (bitmap != null) repository.saveBitmap(bitmap, "local_frame") else sourcePath
                repository.saveMediaAsset(
                    MediaAssetEntity(
                        kind = "LOCAL_FRAME",
                        title = state.imagePrompt.ifBlank { "Framed Photo (${state.aspectRatio.label})" }.take(48),
                        prompt = state.imagePrompt.ifBlank { "Local studio frame" },
                        modelTag = "Offline Local",
                        aspectRatio = state.aspectRatio.label,
                        resolution = state.imageSize.label,
                        filePath = savedPath,
                        sourcePath = sourcePath
                    )
                )
                refreshStorageUsage()
                _createState.update {
                    it.copy(
                        latestGeneratedPath = savedPath,
                        latestGeneratedBitmap = bitmap,
                        imageStatus = GenStatus.Idle
                    )
                }
                _toastMessage.value = "Framed photo saved to Gallery"
            }
            return
        }

        val prompt = state.imagePrompt.trim()
        if (prompt.isEmpty()) {
            _createState.update { it.copy(imageStatus = GenStatus.Error("Describe the image you want to create.")) }
            return
        }

        viewModelScope.launch {
            _createState.update {
                it.copy(imageStatus = GenStatus.Loading("Rendering ${state.imageSize.label} (${state.aspectRatio.label})… 30–60s"))
            }
            try {
                val bitmap = aiService.generateImage(
                    prompt = prompt,
                    referenceImage = state.refImageBitmap,
                    aspectRatio = state.aspectRatio,
                    imageSize = state.imageSize,
                    modelOption = state.imageModel
                )
                val savedPath = repository.saveBitmap(bitmap, "vela_img")
                repository.saveMediaAsset(
                    MediaAssetEntity(
                        kind = "IMAGE",
                        title = prompt.take(44),
                        prompt = prompt,
                        modelTag = state.imageModel.modelName,
                        aspectRatio = state.aspectRatio.label,
                        resolution = state.imageSize.label,
                        filePath = savedPath,
                        sourcePath = state.refImagePath
                    )
                )
                refreshStorageUsage()
                _createState.update {
                    it.copy(
                        latestGeneratedPath = savedPath,
                        latestGeneratedBitmap = bitmap,
                        imageStatus = GenStatus.Idle
                    )
                }
                _toastMessage.value = "Saved to local Gallery"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image gen timed out", e)
                _createState.update {
                    it.copy(imageStatus = GenStatus.Error("Image generation timed out after 60 seconds. Try 1K or retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _createState.update {
                    it.copy(imageStatus = GenStatus.Error(e.localizedMessage ?: "Image generation failed."))
                }
            }
        }
    }

    // Video Studio
    fun setVideoInputMode(mode: VideoInputMode) {
        _createState.update { it.copy(videoInputMode = mode) }
    }

    fun updateVideoPrompt(text: String) {
        _createState.update { it.copy(videoPrompt = text) }
    }

    fun setVideoRatio(ratio: VideoRatioOption) {
        _createState.update { it.copy(videoRatio = ratio) }
    }

    fun setMotionPreset(preset: CameraMotionPreset) {
        _createState.update { it.copy(motionPreset = preset) }
    }

    fun setIncludeKeyframe(include: Boolean) {
        _createState.update { it.copy(includeKeyframe = include) }
    }

    fun pickVideoSourcePhoto(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val path = repository.copyImageUri(uri, "vid_src")
                val bitmap = fileStore.loadBitmapFromPath(path, 1280)
                path to bitmap
            }.onSuccess { (path, bitmap) ->
                _createState.update {
                    it.copy(
                        videoInputMode = VideoInputMode.ANIMATE_PHOTO,
                        videoRefImagePath = path,
                        videoRefBitmap = bitmap
                    )
                }
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not load photo"
            }
        }
    }

    fun clearVideoSourcePhoto() {
        _createState.update { it.copy(videoRefImagePath = null, videoRefBitmap = null) }
    }

    fun buildVideoStoryboard() {
        val state = _createState.value
        val prompt = state.videoPrompt.trim()
        if (prompt.isEmpty()) {
            _createState.update { it.copy(videoStatus = GenStatus.Error("Describe the scene or motion you want to plan.")) }
            return
        }

        if (!useAiMode.value) {
            // Build local manual shot-list template without any AI call.
            val shots = listOf(
                StoryboardShot(1, "0:00-0:03", state.motionPreset.label, "Opening frame: $prompt", "Subtle room tone / rise"),
                StoryboardShot(2, "0:03-0:06", "Gentle push-in", "Reveal key subject detail & texture", "Beat drop / ambience"),
                StoryboardShot(3, "0:06-0:09", "Lateral drift", "Hold motion across the ${state.videoRatio.ratioText} frame", "Rhythmic accent"),
                StoryboardShot(4, "0:09-0:12", "Settle & hold", "Resolve on clean end-card composition", "Fade out")
            )
            val result = StoryboardResult(
                title = prompt.take(40),
                aspectRatio = state.videoRatio.ratioText,
                motionSummary = "${state.motionPreset.label} — offline local plan",
                shots = shots,
                keyframeBitmap = state.videoRefBitmap,
                keyframePath = state.videoRefImagePath
            )
            viewModelScope.launch {
                saveStoryboardAsset(result, prompt, "Offline Shot List")
                _createState.update { it.copy(latestStoryboard = result, videoStatus = GenStatus.Idle) }
                _toastMessage.value = "Offline storyboard saved"
            }
            return
        }

        viewModelScope.launch {
            _createState.update { it.copy(videoStatus = GenStatus.Loading("Directing ${state.videoRatio.ratioText} storyboard…")) }
            try {
                val res = aiService.generateVideoStoryboard(
                    prompt = prompt,
                    referenceImage = state.videoRefBitmap,
                    videoRatio = state.videoRatio,
                    motionPreset = state.motionPreset,
                    includeKeyframe = state.includeKeyframe
                )
                val savedKeyframePath = res.keyframeBitmap?.let { repository.saveBitmap(it, "keyframe") }
                val finalRes = res.copy(keyframePath = savedKeyframePath ?: state.videoRefImagePath)
                saveStoryboardAsset(finalRes, prompt, "gemini-4-hydrogen")
                refreshStorageUsage()
                _createState.update { it.copy(latestStoryboard = finalRes, videoStatus = GenStatus.Idle) }
                _toastMessage.value = "Storyboard saved to Gallery"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video storyboard failed", e)
                _createState.update { it.copy(videoStatus = GenStatus.Error(e.localizedMessage ?: "Failed to create storyboard.")) }
            }
        }
    }

    private suspend fun saveStoryboardAsset(res: StoryboardResult, prompt: String, modelTag: String) {
        val shotsJson = JSONArray().apply {
            res.shots.forEach { s ->
                put(
                    JSONObject().apply {
                        put("number", s.number)
                        put("timecode", s.timecode)
                        put("cameraMove", s.cameraMove)
                        put("visualDirection", s.visualDirection)
                        put("audioCue", s.audioCue)
                    }
                )
            }
        }.toString()
        repository.saveMediaAsset(
            MediaAssetEntity(
                kind = "VIDEO_STORYBOARD",
                title = res.title,
                prompt = prompt,
                modelTag = modelTag,
                aspectRatio = res.aspectRatio,
                resolution = "Storyboard",
                filePath = res.keyframePath,
                sourcePath = _createState.value.videoRefImagePath,
                storyboardJson = shotsJson
            )
        )
    }

    fun deleteMediaAsset(asset: MediaAssetEntity) {
        viewModelScope.launch {
            repository.deleteMediaAsset(asset)
            refreshStorageUsage()
        }
    }

    // --- Audio Studio (Speak TTS & Transcribe) ---

    fun setAudioMode(mode: AudioMode) {
        _audioState.update { it.copy(mode = mode) }
    }

    fun updateScriptText(text: String) {
        _audioState.update { it.copy(scriptText = text) }
    }

    fun setVoiceStyle(style: VoiceStyleOption) {
        _audioState.update { it.copy(voiceStyle = style) }
    }

    fun setSpeakerMode(mode: SpeakerMode) {
        _audioState.update { it.copy(speakerMode = mode) }
    }

    fun setPreferDeviceTts(prefer: Boolean) {
        _audioState.update { it.copy(preferDeviceTts = prefer) }
    }

    fun generateSpeechClip() {
        val state = _audioState.value
        val script = state.scriptText.trim()
        if (script.isEmpty()) {
            _audioState.update { it.copy(ttsStatus = GenStatus.Error("Enter text to convert to speech.")) }
            return
        }
        val useOfflineEngine = !useAiMode.value || state.preferDeviceTts

        viewModelScope.launch {
            _audioState.update {
                it.copy(ttsStatus = GenStatus.Loading(if (useOfflineEngine) "Synthesizing on device…" else "Generating studio voice…"))
            }
            try {
                val (filePath, engineTag) = if (useOfflineEngine) {
                    val file = fileStore.newTtsOutputFile("wav")
                    val pitch = when (state.voiceStyle) {
                        VoiceStyleOption.CINEMATIC -> 0.88f
                        VoiceStyleOption.BRIGHT -> 1.12f
                        else -> 1.0f
                    }
                    val rate = when (state.voiceStyle) {
                        VoiceStyleOption.CALM -> 0.86f
                        VoiceStyleOption.BRIGHT -> 1.08f
                        else -> 1.0f
                    }
                    deviceTts.synthesizeToWavFile(script, file, pitch, rate).absolutePath to "DEVICE_TTS"
                } else {
                    val wavBytes = aiService.synthesizeSpeech(script, state.voiceStyle, state.speakerMode)
                    fileStore.saveAudioBytes(wavBytes, "wav") to "GEMINI_TTS"
                }

                val clip = AudioClipEntity(
                    title = script.take(40),
                    scriptText = script,
                    voiceStyle = state.voiceStyle.label,
                    speakerMode = state.speakerMode.name,
                    engineTag = engineTag,
                    filePath = filePath
                )
                val insertedId = repository.saveAudioClip(clip)
                val saved = clip.copy(id = insertedId)
                refreshStorageUsage()
                _audioState.update { it.copy(lastGeneratedClip = saved, ttsStatus = GenStatus.Idle) }
                audioPlayer.playFile("clip_$insertedId", filePath, viewModelScope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "TTS failed", e)
                _audioState.update {
                    it.copy(ttsStatus = GenStatus.Error(e.localizedMessage ?: "Speech generation failed."))
                }
            }
        }
    }

    fun togglePlayClip(key: String, filePath: String) {
        audioPlayer.togglePlay(key, filePath, viewModelScope)
    }

    fun seekAudio(positionMs: Long) {
        audioPlayer.seekTo(positionMs)
    }

    fun deleteAudioClip(clip: AudioClipEntity) {
        viewModelScope.launch {
            if (playbackState.value.activeKey == "clip_${clip.id}") audioPlayer.stop()
            repository.deleteAudioClip(clip)
            refreshStorageUsage()
        }
    }

    // Transcribe
    fun startTranscriptRecording() {
        if (_audioState.value.isRecordingNote) return
        audioPlayer.stop()
        val file = fileStore.newAudioRecordingFile("m4a")
        activeTranscriptFile = file
        val res = audioRecorder.start(file, viewModelScope)
        if (res.isSuccess) {
            _audioState.update { it.copy(isRecordingNote = true, transcribeStatus = GenStatus.Idle) }
        } else {
            _audioState.update {
                it.copy(transcribeStatus = GenStatus.Error(res.exceptionOrNull()?.localizedMessage ?: "Mic start failed."))
            }
        }
    }

    fun stopAndTranscribeRecording() {
        if (!_audioState.value.isRecordingNote) return
        val kept = audioRecorder.stopAndKeep()
        _audioState.update { it.copy(isRecordingNote = false) }
        if (kept == null) {
            _audioState.update { it.copy(transcribeStatus = GenStatus.Error("No audio was recorded.")) }
            return
        }
        val (file, durationMs) = kept
        transcribeFile(file.absolutePath, "audio/mp4", "Mic Recording", durationMs)
    }

    fun importAudioForTranscription(uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.copyAudioUri(uri) }
                .onSuccess { (path, mime) ->
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Audio"
                    _audioState.update {
                        it.copy(importedAudioPath = path, importedAudioName = name, importedAudioMime = mime)
                    }
                    transcribeFile(path, mime, name, 0L)
                }
                .onFailure {
                    _audioState.update { s ->
                        s.copy(transcribeStatus = GenStatus.Error(it.localizedMessage ?: "Could not import audio file."))
                    }
                }
        }
    }

    private fun transcribeFile(path: String, mimeType: String, label: String, durationMs: Long) {
        if (!useAiMode.value) {
            viewModelScope.launch {
                val item = TranscriptEntity(
                    title = "$label (Local)",
                    sourceType = if (durationMs > 0L) "RECORDING" else "FILE_IMPORT",
                    rawText = "Audio saved locally in Offline Studio Mode. Turn AI On to transcribe automatically, or edit this note manually.",
                    audioPath = path,
                    durationMs = durationMs
                )
                val id = repository.saveTranscript(item)
                refreshStorageUsage()
                _audioState.update { it.copy(latestTranscript = item.copy(id = id), transcribeStatus = GenStatus.Idle) }
                _toastMessage.value = "Recording saved offline"
            }
            return
        }

        viewModelScope.launch {
            _audioState.update { it.copy(transcribeStatus = GenStatus.Loading("Transcribing audio…")) }
            try {
                val bytes = fileStore.readBytesIfUnderLimit(path)
                val analysis = aiService.transcribeAudio(bytes, mimeType)
                val item = TranscriptEntity(
                    title = analysis.title,
                    sourceType = if (durationMs > 0L) "RECORDING" else "FILE_IMPORT",
                    rawText = analysis.transcript,
                    summary = analysis.summary,
                    bulletNotes = analysis.bullets.joinToString("\n"),
                    audioPath = path,
                    durationMs = durationMs
                )
                val id = repository.saveTranscript(item)
                refreshStorageUsage()
                _audioState.update { it.copy(latestTranscript = item.copy(id = id), transcribeStatus = GenStatus.Idle) }
                _toastMessage.value = "Transcript saved"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Transcription failed", e)
                _audioState.update {
                    it.copy(transcribeStatus = GenStatus.Error(e.localizedMessage ?: "Transcription failed."))
                }
            }
        }
    }

    fun updateTranscriptText(transcript: TranscriptEntity, newText: String) {
        viewModelScope.launch {
            repository.updateTranscript(transcript.id, transcript.title, newText, transcript.summary, transcript.bulletNotes)
            _audioState.update {
                if (it.latestTranscript?.id == transcript.id) it.copy(latestTranscript = transcript.copy(rawText = newText))
                else it
            }
        }
    }

    fun deleteTranscript(transcript: TranscriptEntity) {
        viewModelScope.launch {
            if (playbackState.value.activeKey == "tr_${transcript.id}") audioPlayer.stop()
            if (_audioState.value.latestTranscript?.id == transcript.id) {
                _audioState.update { it.copy(latestTranscript = null) }
            }
            repository.deleteTranscript(transcript)
            refreshStorageUsage()
        }
    }

    fun shareFile(path: String, mimeType: String, title: String) {
        fileStore.shareFile(path, mimeType, title)
    }

    fun shareText(text: String, title: String) {
        fileStore.shareText(text, title)
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
        audioPlayer.stop()
        deviceTts.release()
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
