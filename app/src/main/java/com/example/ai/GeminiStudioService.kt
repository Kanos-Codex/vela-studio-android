package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.viewmodel.AspectRatioOption
import com.example.viewmodel.CameraMotionPreset
import com.example.viewmodel.ChatMode
import com.example.viewmodel.ImageModelOption
import com.example.viewmodel.ImageSizeOption
import com.example.viewmodel.SpeakerMode
import com.example.viewmodel.StoryboardResult
import com.example.viewmodel.StoryboardShot
import com.example.viewmodel.TranscriptAnalysisResult
import com.example.viewmodel.VideoRatioOption
import com.example.viewmodel.VoiceStyleOption
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiStudioService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val STUDIO_SYSTEM_INSTRUCTION =
    "You are Vela, a crisp creative director and studio partner for filmmakers, designers, podcasters, and writers. " +
        "Give practical, vivid, concise answers formatted cleanly for mobile reading without filler."

class GeminiStudioService {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String = STUDIO_SYSTEM_INSTRUCTION
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    // Lazy models prevent eager initialization crashes before App Check is wired.
    private val fastChatModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val studioChatModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val transcriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short 3-6 word descriptive title for the recording"),
            "transcript" to Schema.string(description = "Accurate verbatim transcription with clean punctuation and paragraph breaks"),
            "summary" to Schema.string(description = "1-2 sentence studio summary of what was said"),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise key points, quotes, or action items"
            )
        )
    )

    private fun createTranscriptModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = transcriptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTranscriptModel by lazy {
        createTranscriptModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTranscriptModel by lazy {
        createTranscriptModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short cinematic scene title"),
            "motionSummary" to Schema.string(description = "One sentence summarizing camera pacing and visual transition"),
            "shots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "number" to Schema.integer(),
                        "timecode" to Schema.string(description = "e.g. 0:00-0:03"),
                        "cameraMove" to Schema.string(description = "Specific camera movement"),
                        "visualDirection" to Schema.string(description = "Concrete framing, lighting, and subject motion"),
                        "audioCue" to Schema.string(description = "Suggested ambient sound or music beat")
                    )
                ),
                description = "4 sequential shots forming a short video sequence"
            )
        )
    )

    private fun createStoryboardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryStoryboardModel by lazy {
        createStoryboardModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackStoryboardModel by lazy {
        createStoryboardModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        mode: ChatMode,
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap?,
        onDelta: (String) -> Unit
    ): Pair<String, String> {
        val messageContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userPrompt)
        }

        if (mode == ChatMode.FAST) {
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fastChatModel.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
                acc.toString()
            }
            return text to ChatMode.FAST.modelTag
        }

        var usedTag = ChatMode.STUDIO.modelTag
        val text = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = studioChatModel.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
                acc.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Studio chat timed out; failing over to Flash-Lite", e)
            usedTag = ChatMode.FAST.modelTag
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fastChatModel.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
                acc.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Studio chat hit transient error; failing over to Flash-Lite", e)
            usedTag = ChatMode.FAST.modelTag
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fastChatModel.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onDelta(acc.toString())
                    }
                }
                acc.toString()
            }
        }
        return text to usedTag
    }

    suspend fun generateImage(
        prompt: String,
        referenceImage: Bitmap?,
        aspectRatio: AspectRatioOption,
        imageSize: ImageSizeOption,
        modelOption: ImageModelOption
    ): Bitmap {
        val ratio = when (aspectRatio) {
            AspectRatioOption.R_1_1 -> AspectRatio.SQUARE_1x1
            AspectRatioOption.R_2_3 -> AspectRatio.PORTRAIT_2x3
            AspectRatioOption.R_3_2 -> AspectRatio.LANDSCAPE_3x2
            AspectRatioOption.R_3_4 -> AspectRatio.PORTRAIT_3x4
            AspectRatioOption.R_4_3 -> AspectRatio.LANDSCAPE_4x3
            AspectRatioOption.R_9_16 -> AspectRatio.PORTRAIT_9x16
            AspectRatioOption.R_16_9 -> AspectRatio.LANDSCAPE_16x9
            AspectRatioOption.R_21_9 -> AspectRatio.LANDSCAPE_21x9
        }
        val size = when (imageSize) {
            ImageSizeOption.SIZE_1K -> ImageSize.SIZE_1K
            ImageSizeOption.SIZE_2K -> ImageSize.SIZE_2K
            ImageSizeOption.SIZE_4K -> ImageSize.SIZE_4K
        }

        val model = Firebase.ai.generativeModel(
            modelName = modelOption.modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(size)
                    .build()
            }
        )

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceImage != null) {
                model.generateContent(
                    content {
                        image(referenceImage)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }

            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
                ?: error("Model did not return an image. Try adjusting your prompt or checking Firebase Blaze billing.")
        }
    }

    suspend fun generateVideoStoryboard(
        prompt: String,
        referenceImage: Bitmap?,
        videoRatio: VideoRatioOption,
        motionPreset: CameraMotionPreset,
        includeKeyframe: Boolean
    ): StoryboardResult {
        val directionPrompt = buildString {
            append("Design a tight 4-shot short-form video storyboard in ${videoRatio.ratioText} aspect ratio ")
            append("using ${motionPreset.label} camera pacing (${motionPreset.description}). ")
            append("Concept: $prompt")
            if (referenceImage != null) {
                append(" Animate naturally from the provided reference photo.")
            }
        }

        val jsonText = runWithFallback(primaryStoryboardModel, fallbackStoryboardModel) { model ->
            val buf = StringBuilder()
            val req = content {
                if (referenceImage != null) image(referenceImage)
                text(directionPrompt)
            }
            model.generateContentStream(req).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonText.isBlank()) error("Storyboard generator returned an empty response.")
        val json = JSONObject(jsonText)
        val shotsArr = json.getJSONArray("shots")
        val shots = (0 until shotsArr.length()).map { i ->
            val obj = shotsArr.getJSONObject(i)
            StoryboardShot(
                number = obj.optInt("number", i + 1),
                timecode = obj.optString("timecode", "0:0${i * 3}-0:0${(i + 1) * 3}"),
                cameraMove = obj.optString("cameraMove", motionPreset.label),
                visualDirection = obj.optString("visualDirection", ""),
                audioCue = obj.optString("audioCue", "Ambient bed")
            )
        }

        val keyframe = if (includeKeyframe) {
            runCatching {
                val imgRatio = if (videoRatio == VideoRatioOption.LANDSCAPE_16_9) {
                    AspectRatioOption.R_16_9
                } else {
                    AspectRatioOption.R_9_16
                }
                val keyPrompt = "Cinematic opening film still frame, ${videoRatio.ratioText}, ${motionPreset.description}: $prompt"
                generateImage(
                    prompt = keyPrompt,
                    referenceImage = referenceImage,
                    aspectRatio = imgRatio,
                    imageSize = ImageSizeOption.SIZE_1K,
                    modelOption = ImageModelOption.FAST
                )
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.w(TAG, "Keyframe image skipped due to error: ${e.message}")
            }.getOrNull()
        } else {
            null
        }

        return StoryboardResult(
            title = json.optString("title", "Video Sequence"),
            aspectRatio = videoRatio.ratioText,
            motionSummary = json.optString("motionSummary", motionPreset.description),
            shots = shots,
            keyframeBitmap = keyframe
        )
    }

    suspend fun synthesizeSpeech(
        script: String,
        style: VoiceStyleOption,
        speakerMode: SpeakerMode
    ): ByteArray {
        val directive = if (speakerMode == SpeakerMode.DIALOGUE) {
            "Perform this natural two-speaker studio dialogue with distinct voices and ${style.promptHint}:\n\n$script"
        } else {
            "Read the following script aloud with ${style.promptHint}:\n\n$script"
        }

        return withTimeout(45_000L) {
            val response = ttsModel.generateContent(directive)
            val audioPart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull { it.mimeType.startsWith("audio/") }
                ?: error("Gemini TTS returned no audio data. Check your prompt or try Device Speech.")
            PcmWavEncoder.ensureWavBytes(audioPart.inlineData)
        }
    }

    suspend fun transcribeAudio(
        audioBytes: ByteArray,
        mimeType: String,
        includeSummaryPrompt: Boolean = true
    ): TranscriptAnalysisResult {
        val instruction = if (includeSummaryPrompt) {
            "Transcribe this audio accurately with punctuation and paragraph breaks, create a short title, a concise 1-2 sentence summary, and 3-5 key bullet notes."
        } else {
            "Transcribe this audio accurately with punctuation, create a short title, a brief summary, and 1-3 key points."
        }

        val request = content {
            inlineData(audioBytes, mimeType)
            text(instruction)
        }

        val jsonText = runWithFallback(primaryTranscriptModel, fallbackTranscriptModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(request).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonText.isBlank()) error("Transcription returned empty output.")
        val json = JSONObject(jsonText)
        val bulletsArr = json.optJSONArray("bullets")
        val bullets = if (bulletsArr != null) {
            (0 until bulletsArr.length()).map { bulletsArr.getString(it) }
        } else {
            emptyList()
        }

        return TranscriptAnalysisResult(
            title = json.optString("title", "Audio Transcript"),
            transcript = json.optString("transcript", ""),
            summary = json.optString("summary", ""),
            bullets = bullets
        )
    }

    /**
     * Runs a voice conversation turn: transcribes & responds concisely to the user's audio recording,
     * then optionally synthesizes a spoken reply using Gemini TTS.
     */
    suspend fun voiceConversationTurn(
        audioBytes: ByteArray,
        mimeType: String,
        historyText: String
    ): Pair<String, String> {
        val prompt = buildString {
            append("You are in a live spoken conversation. First output what the user just said on a single line prefixed with 'USER: ', ")
            append("then on the next line prefixed with 'VELA: ' give a warm, natural spoken reply in 1 to 3 short sentences with no markdown or emojis.")
            if (historyText.isNotBlank()) {
                append("\nRecent context:\n$historyText")
            }
        }
        val req = content {
            inlineData(audioBytes, mimeType)
            text(prompt)
        }

        val full = runWithFallback(studioChatModel, fastChatModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(req).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val lines = full.lines().map { it.trim() }.filter { it.isNotBlank() }
        val userSaid = lines.firstOrNull { it.startsWith("USER:", ignoreCase = true) }
            ?.substringAfter(":")?.trim().orEmpty()
        val velaReply = lines.firstOrNull { it.startsWith("VELA:", ignoreCase = true) }
            ?.substringAfter(":")?.trim()
            ?: full.replace(Regex("^USER:.*$", RegexOption.MULTILINE), "").trim()

        return (userSaid.ifBlank { "(voice message)" }) to velaReply.ifBlank { "I heard you. How would you like to shape that next?" }
    }
}
