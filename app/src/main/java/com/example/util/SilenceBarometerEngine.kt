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
        val calmThreshold: Int
    ) {
        STRICT("Hassas", 36),
        NORMAL("Normal", 48),
        RELAXED("Esnek", 60)
    }

    /**
     * 16-bit PCM RMS değerinden 0..100 arası okunaklı ses düzeyi ve yaklaşık dB üretir.
     * Saf Kotlin — JVM birim testleriyle doğrudan doğrulanabilir.
     */
    fun computeLevelAndDb(rms: Double): Pair<Int, Int> {
        val safeRms = rms.coerceAtLeast(1.0)
        // Normal konuşma ~ 1500-4500 RMS, sakin sınıf ~ 120-500 RMS, gürültülü sınıf ~ 7000+ RMS
        val db = (20.0 * log10(safeRms / 32768.0) + 96.0).coerceIn(20.0, 95.0)
        // 30 dB -> 0%, 82 dB -> 100%
        val pct = (((db - 30.0) / 52.0) * 100.0).roundToInt().coerceIn(0, 100)
        return pct to db.roundToInt()
    }

    fun classifyZone(levelPercent: Int, calmThreshold: Int): SilenceZone {
        val threshold = calmThreshold.coerceIn(20, 80)
        return when {
            levelPercent <= threshold -> SilenceZone.CALM
            levelPercent <= (threshold + 20).coerceAtMost(92) -> SilenceZone.WHISPER
            else -> SilenceZone.LOUD
        }
    }

    fun smoothLevel(previous: Float, current: Int, alpha: Float = 0.32f): Float {
        return (previous * (1f - alpha)) + (current.toFloat() * alpha)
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
            onError: (String) -> Unit
        ) {
            stop()
            job = scope.launch(Dispatchers.IO) {
                val buffer = ShortArray(1024)
                var smoothed = 18f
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
                                val (rawPct, db) = computeLevelAndDb(rms)
                                smoothed = smoothLevel(smoothed, rawPct)
                                onReading(smoothed.roundToInt().coerceIn(0, 100), db)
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

