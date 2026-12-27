package com.example.data

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.flow.Flow

class StudioRepository(
    private val dao: StudioDao,
    val fileStore: LocalFileStore
) {
    val threads: Flow<List<ChatThreadEntity>> = dao.observeThreads()
    val mediaAssets: Flow<List<MediaAssetEntity>> = dao.observeMediaAssets()
    val audioClips: Flow<List<AudioClipEntity>> = dao.observeAudioClips()
    val transcripts: Flow<List<TranscriptEntity>> = dao.observeTranscripts()

    fun observeMessages(threadId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(threadId)

    suspend fun getMessagesOnce(threadId: Long): List<ChatMessageEntity> =
        dao.getMessagesOnce(threadId)

    suspend fun createThread(title: String, mode: String, isOfflineNote: Boolean): Long {
        val now = System.currentTimeMillis()
        return dao.insertThread(
            ChatThreadEntity(
                title = title.take(48),
                mode = mode,
                isOfflineNote = isOfflineNote,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateThreadMeta(threadId: Long, title: String, mode: String) {
        dao.updateThreadMeta(threadId, title.take(48), mode, System.currentTimeMillis())
    }

    suspend fun touchThread(threadId: Long) {
        dao.touchThread(threadId, System.currentTimeMillis())
    }

    suspend fun addMessage(
        threadId: Long,
        role: String,
        content: String,
        imagePath: String? = null,
        modelTag: String? = null
    ): Long {
        val id = dao.insertMessage(
            ChatMessageEntity(
                threadId = threadId,
                role = role,
                content = content,
                imagePath = imagePath,
                modelTag = modelTag
            )
        )
        dao.touchThread(threadId, System.currentTimeMillis())
        return id
    }

    suspend fun deleteThread(threadId: Long) {
        dao.deleteThread(threadId)
    }

    suspend fun saveMediaAsset(asset: MediaAssetEntity): Long = dao.insertMediaAsset(asset)

    suspend fun deleteMediaAsset(asset: MediaAssetEntity) {
        fileStore.deleteFileQuietly(asset.filePath)
        dao.deleteMediaAsset(asset.id)
    }

    suspend fun saveAudioClip(clip: AudioClipEntity): Long = dao.insertAudioClip(clip)

    suspend fun deleteAudioClip(clip: AudioClipEntity) {
        fileStore.deleteFileQuietly(clip.filePath)
        dao.deleteAudioClip(clip.id)
    }

    suspend fun saveTranscript(transcript: TranscriptEntity): Long = dao.insertTranscript(transcript)

    suspend fun updateTranscript(id: Long, title: String, rawText: String, summary: String, bulletNotes: String) {
        dao.updateTranscript(id, title, rawText, summary, bulletNotes)
    }

    suspend fun deleteTranscript(transcript: TranscriptEntity) {
        fileStore.deleteFileQuietly(transcript.audioPath)
        dao.deleteTranscript(transcript.id)
    }

    suspend fun clearAllLocalData() {
        dao.clearAllThreads()
        dao.clearAllMedia()
        dao.clearAllAudioClips()
        dao.clearAllTranscripts()
        fileStore.clearAllFiles()
    }

    suspend fun saveBitmap(bitmap: Bitmap, prefix: String = "vela_img"): String =
        fileStore.saveBitmapAsPng(bitmap, prefix)

    suspend fun copyImageUri(uri: Uri, prefix: String = "ref_img"): String =
        fileStore.copyUriToMedia(uri, prefix)

    suspend fun copyAudioUri(uri: Uri): Pair<String, String> =
        fileStore.copyUriToAudio(uri)
}
