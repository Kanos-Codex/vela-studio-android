package com.example.viewmodel

import android.graphics.Bitmap

enum class StudioTab(val label: String) {
    CHAT("Chat"),
    VOICE("Voice"),
    CREATE("Create"),
    AUDIO("Audio")
}

enum class ChatMode(val label: String, val subtitle: String, val modelTag: String) {
    FAST("Fast", "Low-latency replies", "gemini-3.5-flash-lite"),
    STUDIO("Studio", "Deeper reasoning + failover", "gemini-4-hydrogen")
}

enum class CreateMode(val label: String) {
    IMAGE("Image"),
    VIDEO("Video")
}

enum class AudioMode(val label: String) {
    SPEAK("Speak"),
    TRANSCRIBE("Transcribe")
}

enum class VideoInputMode(val label: String) {
    TEXT("Text to Video"),
    ANIMATE_PHOTO("Animate Photo")
}

enum class VideoRatioOption(val label: String, val ratioText: String, val widthRatio: Float, val heightRatio: Float) {
    LANDSCAPE_16_9("16:9", "16:9", 16f, 9f),
    PORTRAIT_9_16("9:16", "9:16", 9f, 16f)
}

enum class CameraMotionPreset(val label: String, val description: String) {
    DOLLY_IN("Dolly In", "Slow cinematic push toward subject"),
    SLOW_PAN("Slow Pan", "Smooth lateral establishing sweep"),
    DRONE_REVEAL("Drone Lift", "Rising aerial reveal over scene"),
    HANDHELD("Handheld", "Organic documentary micro-motion"),
    ORBIT("Orbit", "Gentle 180-degree hero arc"),
    STATIC("Tripod", "Locked frame with atmospheric motion")
}

enum class AspectRatioOption(val label: String, val w: Float, val h: Float) {
    R_1_1("1:1", 1f, 1f),
    R_2_3("2:3", 2f, 3f),
    R_3_2("3:2", 3f, 2f),
    R_3_4("3:4", 3f, 4f),
    R_4_3("4:3", 4f, 3f),
    R_9_16("9:16", 9f, 16f),
    R_16_9("16:9", 16f, 9f),
    R_21_9("21:9", 21f, 9f)
}

enum class ImageSizeOption(val label: String, val pixelsHint: String) {
    SIZE_1K("1K", "1024px"),
    SIZE_2K("2K", "2048px"),
    SIZE_4K("4K", "4096px")
}

enum class ImageModelOption(val label: String, val modelName: String) {
    FAST("Nano 2.1", "gemini-nano-banana-2.1"),
    PRO("Pro Image", "gemini-3-pro-image")
}

enum class SpeakerMode(val label: String) {
    SINGLE("Single Voice"),
    DIALOGUE("Two-Speaker")
}

enum class VoiceStyleOption(val label: String, val promptHint: String) {
    STUDIO("Warm Host", "warm, confident, clear podcast host delivery"),
    CINEMATIC("Cinema", "deep, calm, cinematic documentary narrator"),
    BRIGHT("Upbeat", "bright, energetic, friendly creator tone"),
    CALM("Calm Guide", "gentle, unhurried, soothing meditative pace")
}

data class StoryboardShot(
    val number: Int,
    val timecode: String,
    val cameraMove: String,
    val visualDirection: String,
    val audioCue: String
)

data class StoryboardResult(
    val title: String,
    val aspectRatio: String,
    val motionSummary: String,
    val shots: List<StoryboardShot>,
    val keyframeBitmap: Bitmap? = null,
    val keyframePath: String? = null
)

data class TranscriptAnalysisResult(
    val title: String,
    val transcript: String,
    val summary: String,
    val bullets: List<String>
)

data class VoiceCaptionLine(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface GenStatus {
    data object Idle : GenStatus
    data class Loading(val label: String) : GenStatus
    data class Streaming(val partialText: String) : GenStatus
    data class Error(val message: String) : GenStatus
}
