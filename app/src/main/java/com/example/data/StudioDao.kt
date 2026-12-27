package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioDao {

    // Chat Threads
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET title = :title, mode = :mode, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun updateThreadMeta(threadId: Long, title: String, mode: String, updatedAt: Long)

    @Query("UPDATE chat_threads SET updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAt: Long)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Query("DELETE FROM chat_threads")
    suspend fun clearAllThreads()

    // Chat Messages
    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessagesOnce(threadId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)

    // Media Assets (Images & Video Storyboards)
    @Query("SELECT * FROM media_assets ORDER BY createdAt DESC")
    fun observeMediaAssets(): Flow<List<MediaAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaAsset(asset: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets WHERE id = :assetId")
    suspend fun deleteMediaAsset(assetId: Long)

    @Query("DELETE FROM media_assets")
    suspend fun clearAllMedia()

    // Audio Clips (TTS outputs)
    @Query("SELECT * FROM audio_clips ORDER BY createdAt DESC")
    fun observeAudioClips(): Flow<List<AudioClipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioClip(clip: AudioClipEntity): Long

    @Query("DELETE FROM audio_clips WHERE id = :clipId")
    suspend fun deleteAudioClip(clipId: Long)

    @Query("DELETE FROM audio_clips")
    suspend fun clearAllAudioClips()

    // Transcripts
    @Query("SELECT * FROM transcripts ORDER BY createdAt DESC")
    fun observeTranscripts(): Flow<List<TranscriptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranscript(transcript: TranscriptEntity): Long

    @Query("UPDATE transcripts SET title = :title, rawText = :rawText, summary = :summary, bulletNotes = :bulletNotes WHERE id = :id")
    suspend fun updateTranscript(id: Long, title: String, rawText: String, summary: String, bulletNotes: String)

    @Query("DELETE FROM transcripts WHERE id = :transcriptId")
    suspend fun deleteTranscript(transcriptId: Long)

    @Query("DELETE FROM transcripts")
    suspend fun clearAllTranscripts()
}
