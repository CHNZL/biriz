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

    data class SensitivityLevel(
        val step: Int,
        val label: String,
        val calmThreshold: Int,
        val description: String
    )

    val SENSITIVITY_LEVELS: List<SensitivityLevel> = listOf(
        SensitivityLevel(1, "Çıt Çıkmasın", 22, "Sınav ve tam sessizlik"),
        SensitivityLevel(2, "Çok Hassas", 30, "Sessiz okuma saati"),
        SensitivityLevel(3, "Hassas", 38, "Bireysel çalışma"),
        SensitivityLevel(4, "Dengeli", 46, "Sakin sınıf düzeni"),
        SensitivityLevel(5, "Normal", 54, "Standart sınıf akışı"),
        SensitivityLevel(6, "Fısıltı", 62, "Hafif fısıltı ve soru-cevap"),
        SensitivityLevel(7, "Ders Anlatımı", 70, "Öğretmen sesine uyumlu"),
        SensitivityLevel(8, "Etkileşimli", 78, "Aktif ders ve tartışma"),
        SensitivityLevel(9, "Etkinlik", 85, "Grup çalışması ve yüksek tolerans"),
        SensitivityLevel(10, "En Geniş", 92, "Çok yüksek ses toleransı")
    )

    const val DEFAULT_STEP = 5
    const val DB_SCALE_MIN = 25.0
    const val DB_SCALE_MAX = 110.0
    const val DB_SCALE_SPAN = DB_SCALE_MAX - DB_SCALE_MIN // 85 dB geniş dinamik aralık

    const val MIN_OFFSET_DB = -45
    const val MAX_OFFSET_DB = 20
    const val MIN_CALM_THRESHOLD = 18
    const val MAX_CALM_THRESHOLD = 94
    const val TEACHER_VOICE_TARGET_DB = 60.0

    fun levelForStep(step: Int): SensitivityLevel {
        val idx = (step - 1).coerceIn(0, SENSITIVITY_LEVELS.lastIndex)
        return SENSITIVITY_LEVELS[idx]
    }

    fun findLevelForThreshold(thresholdPercent: Int): SensitivityLevel? {
        return SENSITIVITY_LEVELS.firstOrNull { it.calmThreshold == thresholdPercent }
    }

    fun nearestStepForThreshold(thresholdPercent: Int): Int {
        return SENSITIVITY_LEVELS.minByOrNull { kotlin.math.abs(it.calmThreshold - thresholdPercent) }?.step
            ?: DEFAULT_STEP
    }

    data class TeacherVoiceCalibrationResult(
        val offsetDb: Int,
        val recommendedThresholdPercent: Int,
        val recommendedStep: Int,
        val measuredRawDb: Int,
        val calibratedVoiceDb: Int
    )

    /**
     * 16-bit PCM RMS değerinden kalibre edilmemiş ham dB üretir.
     * Yüksek sesli telefon mikrofonlarında dahi kırpılmaması için geniş aralık (10..125 dB) korunur.
     */
    fun computeRawDb(rms: Double): Double {
        val safeRms = rms.coerceAtLeast(1.0)
        // Sakin sınıf ~ 120-500 RMS, normal konuşma ~ 1500-4500 RMS, yüksek anlatım ~ 7000-22000 RMS
        return (20.0 * log10(safeRms / 32768.0) + 96.0).coerceIn(10.0, 125.0)
    }

    /**
     * Ham dB üzerine öğretmenin mikrofon/ortam kalibrasyon ofsetini uygular ve
     * genişletilmiş 25–110 dB ölçeğinde 0..100 barometre yüzdesi ile son dB değerini üretir.
     */
    fun applyDbCalibration(rawDb: Double, calibrationOffsetDb: Int = 0): Pair<Int, Int> {
        val offset = calibrationOffsetDb.coerceIn(MIN_OFFSET_DB, MAX_OFFSET_DB)
        val db = (rawDb + offset).coerceIn(20.0, DB_SCALE_MAX)
        // 25 dB -> 0%, 110 dB -> 100% (85 dB geniş ölçek)
        val pct = (((db - DB_SCALE_MIN) / DB_SCALE_SPAN) * 100.0).roundToInt().coerceIn(0, 100)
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
        return (DB_SCALE_MIN + (clamped / 100.0) * DB_SCALE_SPAN).roundToInt()
    }

    fun whisperCeilingPercent(calmThreshold: Int): Int {
        val threshold = calmThreshold.coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
        return (threshold + 12).coerceAtMost(98)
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
     * 70. yüzdelik değeri bularak mikrofon ofsetini ve en uygun 10'lu kademeyi hesaplar.
     */
    fun calibrateFromTeacherVoiceSamples(
        rawDbSamples: List<Double>,
        currentThresholdPercent: Int
    ): TeacherVoiceCalibrationResult {
        val valid = rawDbSamples.filter { it.isFinite() && it >= 15.0 }.sorted()
        if (valid.isEmpty()) {
            val fallbackLevel = levelForStep(7)
            val threshold = maxOf(currentThresholdPercent, fallbackLevel.calmThreshold)
                .coerceIn(MIN_CALM_THRESHOLD, MAX_CALM_THRESHOLD)
            return TeacherVoiceCalibrationResult(
                offsetDb = 0,
                recommendedThresholdPercent = threshold,
                recommendedStep = nearestStepForThreshold(threshold),
                measuredRawDb = 60,
                calibratedVoiceDb = 60
            )
        }
        val p70Idx = ((valid.size - 1) * 70) / 100
        val p70RawDb = valid[p70Idx]
        val offsetDb = (TEACHER_VOICE_TARGET_DB - p70RawDb).roundToInt()
            .coerceIn(MIN_OFFSET_DB, MAX_OFFSET_DB)
        val (voicePct, voiceDb) = applyDbCalibration(p70RawDb, offsetDb)
        val minTargetThreshold = maxOf(levelForStep(7).calmThreshold, voicePct + 16)
            .coerceIn(54, MAX_CALM_THRESHOLD)
        val matchedLevel = SENSITIVITY_LEVELS.firstOrNull { it.calmThreshold >= minTargetThreshold }
            ?: SENSITIVITY_LEVELS.last()

        return TeacherVoiceCalibrationResult(
            offsetDb = offsetDb,
            recommendedThresholdPercent = matchedLevel.calmThreshold,
            recommendedStep = matchedLevel.step,
            measuredRawDb = p70RawDb.roundToInt(),
            calibratedVoiceDb = voiceDb
        )
    }

    /**
     * Akıllı Tahta ve telefon göstergesindeki 5 yıldız dilimine (1/5 .. 5/5) göre
     * hak edilen oransal yıldız miktarını hesaplar.
     */
    data class EarnedStarProgress(
        val litSegments: Int,
        val earnedStars: Int,
        val maxRewardStars: Int,
        val starsPerSegment: Int
    )

    fun computeEarnedStarProgress(
        calmSeconds: Int,
        targetSeconds: Int,
        maxRewardStars: Int
    ): EarnedStarProgress {
        val safeTarget = targetSeconds.coerceAtLeast(60)
        val safeCalm = calmSeconds.coerceAtLeast(0)
        val safeMax = maxRewardStars.coerceIn(5, 50)
        val litSegments = ((safeCalm.toLong() * 5L) / safeTarget.toLong()).toInt().coerceIn(0, 5)
        val earnedStars = ((safeMax * litSegments) / 5).coerceIn(0, safeMax)
        return EarnedStarProgress(
            litSegments = litSegments,
            earnedStars = earnedStars,
            maxRewardStars = safeMax,
            starsPerSegment = (safeMax / 5).coerceAtLeast(1)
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

