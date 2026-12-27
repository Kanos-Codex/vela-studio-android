package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class LocalFileStore(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "studio_media").apply { mkdirs() }

    private val audioDir: File
        get() = File(context.filesDir, "studio_audio").apply { mkdirs() }

    suspend fun saveBitmapAsPng(bitmap: Bitmap, prefix: String = "vela_img"): String =
        withContext(Dispatchers.IO) {
            val file = File(mediaDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }

    suspend fun copyUriToMedia(uri: Uri, prefix: String = "ref_img"): String =
        withContext(Dispatchers.IO) {
            val bitmap = decodeBitmap(uri, maxDimension = 1600)
                ?: error("Could not read selected image.")
            saveBitmapAsPng(bitmap, prefix)
        }

    suspend fun copyUriToAudio(uri: Uri): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri) ?: "audio/mp4"
            val ext = when {
                mimeType.contains("wav") -> "wav"
                mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
                mimeType.contains("ogg") -> "ogg"
                mimeType.contains("flac") -> "flac"
                mimeType.contains("webm") -> "webm"
                else -> "m4a"
            }
            val dest = File(audioDir, "import_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected audio file.")
            dest.absolutePath to mimeType
        }

    fun newAudioRecordingFile(ext: String = "m4a"): File {
        return File(audioDir, "rec_${UUID.randomUUID().toString().take(8)}.$ext")
    }

    fun newTtsOutputFile(ext: String = "wav"): File {
        return File(audioDir, "tts_${UUID.randomUUID().toString().take(8)}.$ext")
    }

    suspend fun saveAudioBytes(bytes: ByteArray, ext: String = "wav"): String =
        withContext(Dispatchers.IO) {
            val file = newTtsOutputFile(ext)
            FileOutputStream(file).use { out ->
                out.write(bytes)
            }
            file.absolutePath
        }

    suspend fun readBytesIfUnderLimit(path: String, maxBytes: Long = 19L * 1024L * 1024L): ByteArray =
        withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists()) error("Audio file not found.")
            if (file.length() > maxBytes) {
                error("Audio file exceeds the 19 MB inline processing limit. Please pick a shorter clip.")
            }
            file.readBytes()
        }

    suspend fun decodeBitmap(uri: Uri, maxDimension: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxDimension) {
                        val scale = maxDimension.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: return@withContext null

            // Compress/downscale if still huge
            val longest = maxOf(raw.width, raw.height)
            if (longest > maxDimension) {
                val scale = maxDimension.toFloat() / longest.toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }
        }

    suspend fun loadBitmapFromPath(path: String, maxDimension: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var sample = 1
            val longest = maxOf(opts.outWidth, opts.outHeight)
            while (longest / sample > maxDimension) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, decodeOpts)
        }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.exists() }?.delete() }
    }

    fun storageUsageMb(): Double {
        val totalBytes = (mediaDir.listFiles()?.sumOf { it.length() } ?: 0L) +
            (audioDir.listFiles()?.sumOf { it.length() } ?: 0L)
        return totalBytes.toDouble() / (1024.0 * 1024.0)
    }

    fun clearAllFiles() {
        mediaDir.listFiles()?.forEach { runCatching { it.delete() } }
        audioDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun shareFile(path: String, mimeType: String, title: String) {
        val file = File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareText(text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun inferAudioMimeType(path: String): String {
        val lower = path.lowercase()
        return when {
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".ogg") -> "audio/ogg"
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".webm") -> "audio/webm"
            else -> "audio/mp4"
        }
    }

    @Suppress("unused")
    fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int = 88): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return stream.toByteArray()
    }
}
