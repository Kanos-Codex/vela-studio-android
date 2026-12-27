package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String = "FAST",
    val isOfflineNote: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String, // "USER", "MODEL", "NOTE"
    val content: String,
    val imagePath: String? = null,
    val modelTag: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_assets")
data class MediaAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "IMAGE", "VIDEO_STORYBOARD", "LOCAL_FRAME"
    val title: String,
    val prompt: String,
    val modelTag: String,
    val aspectRatio: String,
    val resolution: String,
    val filePath: String? = null,
    val sourcePath: String? = null,
    val storyboardJson: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_clips")
data class AudioClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val scriptText: String,
    val voiceStyle: String,
    val speakerMode: String, // "SINGLE" or "DIALOGUE"
    val engineTag: String, // "GEMINI_TTS" or "DEVICE_TTS"
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transcripts")
data class TranscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceType: String, // "RECORDING", "FILE_IMPORT", "VOICE_SESSION", "LOCAL_NOTE"
    val rawText: String,
    val summary: String = "",
    val bulletNotes: String = "",
    val audioPath: String? = null,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
