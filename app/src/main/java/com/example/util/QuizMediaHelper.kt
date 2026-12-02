package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.data.model.QuizMediaAsset
import com.example.data.model.QuizMediaKind
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Günün Soruları görsel sıkıştırma, öğretmen ses kaydı ve ses oynatma yardımcısı.
 * Görselleri düşük boyutlu JPEG olarak sıkıştırır, sesleri kompakt AAC/M4A kaydeder
 * ve tekrar çözmeyi önlemek için yerel önbellek dizininde saklar.
 */
object QuizMediaHelper {
    private const val TAG = "QuizMediaHelper"
    private const val MAX_IMAGE_EDGE_PX = 760
    private const val JPEG_QUALITY = 72
    const val MAX_AUDIO_DURATION_MS = 35_000L

    private var activeRecorder: MediaRecorder? = null
    private var activeRecordFile: File? = null
    private var recordingStartMs: Long = 0L

    private var activePlayer: MediaPlayer? = null
    private var activePlayingMediaId: String? = null
    private var activeOnComplete: (() -> Unit)? = null

    private fun getCacheDir(context: Context): File {
        val dir = File(context.cacheDir, "biriz_quiz_media")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getCachedMediaFile(context: Context, mediaId: String, kind: QuizMediaKind): File {
        val ext = if (kind == QuizMediaKind.IMAGE) "jpg" else "m4a"
        return File(getCacheDir(context), "${mediaId}.$ext")
    }

    fun writeAssetToLocalCache(context: Context, asset: QuizMediaAsset): File? {
        return try {
            val file = getCachedMediaFile(context, asset.id, asset.kind)
            if (!file.exists() || file.length() == 0L) {
                val bytes = Base64.decode(asset.base64Data, Base64.NO_WRAP)
                file.writeBytes(bytes)
            }
            file
        } catch (e: Exception) {
            Log.e(TAG, "Medya önbelleğe yazılamadı: ${e.message}")
            null
        }
    }

    fun decodeBitmapFromAsset(context: Context, asset: QuizMediaAsset): Bitmap? {
        return try {
            val cached = writeAssetToLocalCache(context, asset)
            if (cached != null && cached.exists()) {
                BitmapFactory.decodeFile(cached.absolutePath)
            } else {
                val bytes = Base64.decode(asset.base64Data, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Görsel çözümlenemedi: ${e.message}")
            null
        }
    }

    /**
     * Photo Picker'dan seçilen Uri görselini sıkıştırılmış QuizMediaAsset'e dönüştürür.
     */
    fun createCompressedImageAssetFromUri(
        context: Context,
        classId: String,
        uri: Uri
    ): QuizMediaAsset? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (longest / (sampleSize * 2) >= MAX_IMAGE_EDGE_PX) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null
            createCompressedImageAssetFromBitmap(context, classId, decoded)
        } catch (e: Exception) {
            Log.e(TAG, "Galeriden görsel okunamadı: ${e.message}")
            null
        }
    }

    /**
     * Kameradan veya bellekten gelen Bitmap'i sıkıştırılmış QuizMediaAsset'e dönüştürür.
     */
    fun createCompressedImageAssetFromBitmap(
        context: Context,
        classId: String,
        source: Bitmap
    ): QuizMediaAsset? {
        return try {
            val scaled = scaleBitmapDown(source, MAX_IMAGE_EDGE_PX)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
            val bytes = baos.toByteArray()
            if (scaled !== source) scaled.recycle()

            val mediaId = "qimg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val asset = QuizMediaAsset(
                id = mediaId,
                classId = classId,
                kind = QuizMediaKind.IMAGE,
                mimeType = "image/jpeg",
                base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                createdAt = System.currentTimeMillis()
            )
            writeAssetToLocalCache(context, asset)
            asset
        } catch (e: Exception) {
            Log.e(TAG, "Görsel sıkıştırılamadı: ${e.message}")
            null
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    /**
     * Mikrofon ile kompakt AAC/M4A ses kaydını başlatır.
     */
    fun startAudioRecording(context: Context): Boolean {
        stopAudioPlayback()
        cancelAudioRecording()
        return try {
            val tempFile = File(getCacheDir(context), "rec_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24_000)
                setAudioSamplingRate(22_050)
                setMaxDuration(MAX_AUDIO_DURATION_MS.toInt())
                setOutputFile(tempFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeRecordFile = tempFile
            recordingStartMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Ses kaydı başlatılamadı: ${e.message}")
            cancelAudioRecording()
            false
        }
    }

    /**
     * Devam eden ses kaydını durdurup QuizMediaAsset olarak döndürür.
     */
    fun stopAudioRecording(context: Context, classId: String): QuizMediaAsset? {
        val recorder = activeRecorder ?: return null
        val file = activeRecordFile
        val elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(500L)
        activeRecorder = null
        activeRecordFile = null
        recordingStartMs = 0L

        return try {
            recorder.stop()
            recorder.reset()
            recorder.release()

            if (file == null || !file.exists() || file.length() < 256L) {
                file?.delete()
                return null
            }
            val bytes = file.readBytes()
            val mediaId = "qaud_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val asset = QuizMediaAsset(
                id = mediaId,
                classId = classId,
                kind = QuizMediaKind.AUDIO,
                mimeType = "audio/mp4",
                base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                durationMs = elapsedMs.coerceAtMost(MAX_AUDIO_DURATION_MS),
                createdAt = System.currentTimeMillis()
            )
            val cachedFile = getCachedMediaFile(context, mediaId, QuizMediaKind.AUDIO)
            file.copyTo(cachedFile, overwrite = true)
            file.delete()
            asset
        } catch (e: Exception) {
            Log.e(TAG, "Ses kaydı tamamlanamadı: ${e.message}")
            try { recorder.release() } catch (_: Exception) {}
            file?.delete()
            null
        }
    }

    fun cancelAudioRecording() {
        try {
            activeRecorder?.apply {
                try { stop() } catch (_: Exception) {}
                reset()
                release()
            }
        } catch (_: Exception) {}
        activeRecorder = null
        try { activeRecordFile?.delete() } catch (_: Exception) {}
        activeRecordFile = null
        recordingStartMs = 0L
    }

    fun getCurrentlyPlayingMediaId(): String? = activePlayingMediaId

    fun playAudioAsset(
        context: Context,
        asset: QuizMediaAsset,
        onComplete: () -> Unit
    ): Boolean {
        if (activePlayingMediaId == asset.id) {
            stopAudioPlayback()
            return false
        }
        stopAudioPlayback()
        val file = writeAssetToLocalCache(context, asset) ?: return false
        return try {
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopAudioPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopAudioPlayback()
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
            activePlayingMediaId = asset.id
            activeOnComplete = onComplete
            true
        } catch (e: Exception) {
            Log.e(TAG, "Ses oynatılamadı: ${e.message}")
            stopAudioPlayback()
            false
        }
    }

    fun stopAudioPlayback() {
        val cb = activeOnComplete
        activeOnComplete = null
        activePlayingMediaId = null
        try {
            activePlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (_: Exception) {}
        activePlayer = null
        cb?.invoke()
    }

    fun formatDurationSeconds(durationMs: Long): String {
        val totalSec = ((durationMs + 500L) / 1000L).coerceAtLeast(1L)
        val min = totalSec / 60
        val sec = totalSec % 60
        return if (min > 0) String.format(Locale.ROOT, "%d:%02d", min, sec) else "${sec} sn"
    }
}
