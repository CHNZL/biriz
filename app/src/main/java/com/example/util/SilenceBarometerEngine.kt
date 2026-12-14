package com.example.util

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Tamamen cihaz içi ortam ses düzeyi ölçüm motoru (Sınıf Sessizlik Barometresi).
 * Ses kaydı yapmaz, depolamaz veya dışarıya aktarmaz; yalnızca anlık genlikten (RMS)
 * 0–100 arası yumuşatılmış ses seviyesi ve yaklaşık desibel hesaplar.
 */
object SilenceBarometerEngine {

    enum class SilenceZone(
        val id: String,
        val label: String,
        val emoji: String,
        val boardMessage: String
    ) {
        CALM(
            id = "CALM",
            label = "Harika Sessizlik",
            emoji = "🌟",
            boardMessage = "Sınıf harika odaklandı! Yıldızlar birikiyor…"
        ),
        WHISPER(
            id = "WHISPER",
            label = "Fısıltı Seviyesi",
            emoji = "🌤️",
            boardMessage = "Biraz fısıltı var, fısıltı tonuna inelim."
        ),
        LOUD(
            id = "LOUD",
            label = "Biraz Sesli",
            emoji = "🔔",
            boardMessage = "Ses yükseldi! Sakinleşip tekrar odaklanalım."
        )
    }

    enum class SensitivityPreset(
        val label: String,
        val calmThreshold: Int,
        val description: String
    ) {
        STRICT("Hassas", 36, "Sınav ve tam sessizlik (≤ 49 dB)"),
        NORMAL("Normal", 48, "Bireysel çalışma (≤ 55 dB)"),
        LECTURE("Ders Anlatımı", 64, "Öğretmen anlatımına uyumlu (≤ 63 dB)"),
        RELAXED("Esnek", 76, "Grup etkinliği (≤ 70 dB)")
    }

    const val MIN_OFFSET_DB = -25
    const val MAX_OFFSET_DB = 15
    const val MIN_CALM_THRESHOLD = 25
    const val MAX_CALM_THRESHOLD = 86
    const val TEACHER_VOICE_TARGET_DB = 54.0

    data class TeacherVoiceCalibrationResult(
        val offsetDb: Int,
        val recommendedThresholdPercent: Int,
        val measuredRawDb: Int,
        val calibratedVoiceDb: Int
    )

    /**
     * 16-bit PCM RMS değerinden kalibre edilmemiş ham dB üretir.
     * Geniş aralık (10..115 dB) korunur ki negatif dB kalibrasyonlarında dinamik aralık kaybolmasın.
     */
    fun computeRawDb(rms: Double): Double {
        val safeRms = rms.coerceAtLeast(1.0)
        // Normal konuşma ~ 1500-4500 RMS, sakin sınıf ~ 120-500 RMS, yüksek ses ~ 7000+ RMS
        return (20.0 * log10(safeRms / 32768.0) + 96.0).coerceIn(10.0, 115.0)
    }

    /**
     * Ham dB üzerine öğretmenin mikrofon/ortam kalibrasyon ofsetini uygular ve
     * 0..100 arası okunaklı barometre yüzdesi ile son dB değerini üretir.
     */
    fun applyDbCalibration(rawDb: Double, calibrationOffsetDb: Int = 0): Pair<Int, Int> {
        val offset = calibrationOffsetDb.coerceIn(MIN_OFFSET_DB, MAX_OFFSET_DB)
        val db = (rawDb + offset).coerceIn(20.0, 95.0)
        // 30 dB -> 0%, 82 dB -> 100%
        val pct = (((db - 30.0) / 52.0) * 100.0).roundToInt().coerceIn(0, 100)
        return pct to db.roundToInt()
    }

    /**
     * 16-bit PCM RMS değerinden 0..100 arası okunaklı ses düzeyi ve yaklaşık dB üretir.
     * Saf Kotlin — JVM birim testleriyle doğrudan doğrulanabilir.
     */
    fun computeLevelAndDb(rms: Double, calibrationOffsetDb: Int = 0): Pair<Int, Int> {
        return applyDbCalibration(computeRawDb(rms), calibrationOffsetDb)
    }

    fun thresholdPercentToDb(thresholdPercent: Int): Int {
        val clamped = thresholdPercent.coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
        return (30.0 + (clamped / 100.0) * 52.0).roundToInt()
    }

    fun whisperCeilingPercent(calmThreshold: Int): Int {
        val threshold = calmThreshold.coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
        return (threshold + 16).coerceAtMost(96)
    }

    fun classifyZone(levelPercent: Int, calmThreshold: Int): SilenceZone {
        val threshold = calmThreshold.coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
        return when {
            levelPercent <= threshold -> SilenceZone.CALM
            levelPercent <= whisperCeilingPercent(threshold) -> SilenceZone.WHISPER
            else -> SilenceZone.LOUD
        }
    }

    fun smoothLevel(previous: Float, current: Int, alpha: Float = 0.26f): Float {
        return (previous * (1f - alpha)) + (current.toFloat() * alpha)
    }

    /**
     * Akustik asimetrik yumuşatma (SPL Fast/Slow dengesi):
     * Ani tekil tıkırtılarda ibrenin sıçramasını ve düşüşlerde titreşimi azaltır.
     */
    fun smoothDb(previousDb: Float, currentDb: Double): Float {
        val alpha = if (currentDb >= previousDb) 0.28f else 0.20f
        return (previousDb * (1f - alpha)) + (currentDb.toFloat() * alpha)
    }

    /**
     * Öğretmen kendi ders anlatım sesiyle 3 saniye konuştuğunda toplanan ham dB örneklerinden
     * 70. yüzdelik değeri bularak mikrofon ofsetini ve önerilen sakinlik eşiğini hesaplar.
     */
    fun calibrateFromTeacherVoiceSamples(
        rawDbSamples: List<Double>,
        currentThresholdPercent: Int
    ): TeacherVoiceCalibrationResult {
        val valid = rawDbSamples.filter { it.isFinite() && it >= 15.0 }.sorted()
        if (valid.isEmpty()) {
            val fallbackThreshold = maxOf(currentThresholdPercent, SensitivityPreset.LECTURE.calmThreshold)
                .coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
            return TeacherVoiceCalibrationResult(
                offsetDb = 0,
                recommendedThresholdPercent = fallbackThreshold,
                measuredRawDb = 54,
                calibratedVoiceDb = 54
            )
        }
        val p70Idx = ((valid.size - 1) * 70) / 100
        val p70RawDb = valid[p70Idx]
        val offsetDb = (TEACHER_VOICE_TARGET_DB - p70RawDb).roundToInt()
            .coerceIn(MIN_OFFSET_DB, MAX_OFFSET_DB)
        val (voicePct, voiceDb) = applyDbCalibration(p70RawDb, offsetDb)
        val recommendedThreshold = maxOf(
            SensitivityPreset.LECTURE.calmThreshold,
            voicePct + 14
        ).coerceIn(55, MAX_CALM_THRESHOLD)

        return TeacherVoiceCalibrationResult(
            offsetDb = offsetDb,
            recommendedThresholdPercent = recommendedThreshold,
            measuredRawDb = p70RawDb.roundToInt(),
            calibratedVoiceDb = voiceDb
        )
    }

    /**
     * İki okuma tik'i arasında geçen süreyi (ms) kullanarak kesintisiz sakin saniye akümülatörü günceller.
     * Ekran kilidi veya kısa CPU gecikmelerinde bile gerçek geçen süre kadar ilerleme sağlar.
     * Döner: Pair(eklenecekTamSaniye, kalanMilisaniye)
     */
    fun accumulateCalmMillis(
        isCalmZone: Boolean,
        deltaMs: Long,
        carryMs: Long
    ): Pair<Int, Long> {
        if (!isCalmZone || deltaMs <= 0L) return 0 to 0L
        val safeDelta = deltaMs.coerceAtMost(5_000L)
        val total = carryMs.coerceAtLeast(0L) + safeDelta
        val wholeSeconds = (total / 1000L).toInt()
        val remainingCarry = total % 1000L
        return wholeSeconds to remainingCarry
    }

    class LiveSession(private val scope: CoroutineScope) {
        private var job: Job? = null
        private var audioRecord: AudioRecord? = null

        @SuppressLint("MissingPermission")
        private fun openRecorderWithFallback(): AudioRecord? {
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val candidateRates = intArrayOf(8000, 16000, 44100)

            for (rate in candidateRates) {
                val minBuf = AudioRecord.getMinBufferSize(rate, channelConfig, audioFormat)
                if (minBuf <= 0) continue
                val bufferSize = maxOf(minBuf * 2, 2048)
                val recorder = try {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        rate,
                        channelConfig,
                        audioFormat,
                        bufferSize
                    )
                } catch (se: SecurityException) {
                    throw se
                } catch (_: Exception) {
                    null
                }
                if (recorder != null) {
                    if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                        return recorder
                    }
                    runCatching { recorder.release() }
                }
            }
            return null
        }

        @SuppressLint("MissingPermission")
        fun start(
            onReading: (levelPercent: Int, decibels: Int) -> Unit,
            onError: (String) -> Unit,
            onRawSample: ((rawDb: Double, smoothedRawDb: Double) -> Unit)? = null
        ) {
            stop()
            job = scope.launch(Dispatchers.IO) {
                val buffer = ShortArray(1024)
                var smoothedRawDb = 40f
                var retryCount = 0

                while (isActive) {
                    val recorder = try {
                        openRecorderWithFallback()
                    } catch (_: SecurityException) {
                        onError("Mikrofon izni gerekli.")
                        return@launch
                    } catch (e: Exception) {
                        if (retryCount < 2) {
                            retryCount++
                            kotlinx.coroutines.delay(450L)
                            continue
                        }
                        onError("Mikrofon açılamadı: ${e.message ?: "Bilinmeyen hata"}")
                        return@launch
                    }

                    if (recorder == null) {
                        if (retryCount < 2) {
                            retryCount++
                            kotlinx.coroutines.delay(450L)
                            continue
                        }
                        onError("Mikrofon başlatılamadı veya başka bir uygulama tarafından kullanılıyor.")
                        return@launch
                    }

                    audioRecord = recorder
                    var shouldRestart = false
                    var consecutiveBadReads = 0

                    try {
                        recorder.startRecording()
                        while (isActive) {
                            val read = recorder.read(buffer, 0, buffer.size)
                            if (read > 0) {
                                retryCount = 0
                                consecutiveBadReads = 0
                                var sumSq = 0.0
                                for (i in 0 until read) {
                                    val s = buffer[i].toDouble()
                                    sumSq += s * s
                                }
                                val rms = sqrt(sumSq / read.toDouble())
                                val rawDb = computeRawDb(rms)
                                smoothedRawDb = smoothDb(smoothedRawDb, rawDb)
                                val (pct, db) = applyDbCalibration(smoothedRawDb.toDouble(), 0)
                                onReading(pct, db)
                                onRawSample?.invoke(rawDb, smoothedRawDb.toDouble())
                            } else {
                                consecutiveBadReads++
                                // Ekran kilidi geçişinde ses yönlendirmesi kısa süre kesilirse yeniden aç
                                if (read == AudioRecord.ERROR_DEAD_OBJECT || consecutiveBadReads >= 8) {
                                    shouldRestart = true
                                    break
                                }
                                kotlinx.coroutines.delay(80L)
                            }
                        }
                    } catch (_: SecurityException) {
                        onError("Mikrofon izni kaldırıldı.")
                        return@launch
                    } catch (_: Exception) {
                        if (isActive && retryCount < 3) {
                            shouldRestart = true
                        }
                    } finally {
                        runCatching { recorder.stop() }
                        runCatching { recorder.release() }
                        if (audioRecord === recorder) audioRecord = null
                    }

                    if (!isActive || !shouldRestart) {
                        break
                    }
                    retryCount++
                    if (retryCount > 4) {
                        onError("Mikrofon bağlantısı kesildi. Lütfen tekrar başlatın.")
                        return@launch
                    }
                    kotlinx.coroutines.delay(350L)
                }
            }
        }

        fun stop() {
            job?.cancel()
            job = null
            val rec = audioRecord
            audioRecord = null
            if (rec != null) {
                runCatching { rec.stop() }
                runCatching { rec.release() }
            }
        }
    }
}

