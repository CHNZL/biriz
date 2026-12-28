package com.example.util

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Canlı kamera karesinin ışık, parlama, gölge ve keskinlik kalitesini özetler.
 * Öğretmene gerçek zamanlı ve anlaşılır yönlendirme sunar.
 */
data class OpticalFrameDiagnostics(
    val brightnessMean: Float = 180f,
    val glareFraction: Float = 0f,
    val shadowGradient: Float = 0f,
    val sharpnessScore: Float = 0.5f,
    val coachingHint: String? = null,
    val suggestTorch: Boolean = false,
    val hasGlareWarning: Boolean = false,
    val hasShadowWarning: Boolean = false,
    val isBlurry: Boolean = false
) {
    companion object {
        fun fromMetrics(
            brightnessMean: Float,
            glareFraction: Float,
            shadowGradient: Float,
            sharpnessScore: Float,
            torchAlreadyEnabled: Boolean = false,
            antiGlareExposureActive: Boolean = false
        ): OpticalFrameDiagnostics {
            val lowLight = brightnessMean < 88f
            val strongGlare = glareFraction >= 0.14f
            val unevenShadow = shadowGradient >= 0.24f
            val blurry = sharpnessScore < 0.12f

            val hint = when {
                lowLight && !torchAlreadyEnabled -> "🌑 Ortam karanlık — üstten flaşı açın"
                lowLight -> "🌑 Işık çok düşük — kağıdı ışığa yaklaştırın"
                strongGlare && !antiGlareExposureActive ->
                    "✨ Parlama var — telefonu hafif eğin veya Parlama Önle'yi açın"
                strongGlare -> "✨ Kurşun kalem yansıması — telefonu 10° eğin"
                unevenShadow -> "🌗 Gölge düşüyor — kağıt üzerine gölge gelmesin"
                blurry -> "📷 Odaklanıyor — telefonu kısa an sabit tutun"
                else -> null
            }
            return OpticalFrameDiagnostics(
                brightnessMean = brightnessMean,
                glareFraction = glareFraction,
                shadowGradient = shadowGradient,
                sharpnessScore = sharpnessScore,
                coachingHint = hint,
                suggestTorch = lowLight && !torchAlreadyEnabled,
                hasGlareWarning = strongGlare,
                hasShadowWarning = unevenShadow,
                isBlurry = blurry
            )
        }
    }
}

/**
 * Tek bir canlı kamera karesinden çıkarılan ham baloncuk koyuluk matrisi ve kimlik özeti.
 */
data class OpticalLiveFrameSnapshot(
    val timestampMs: Long,
    val identityKey: String,
    val booklet: String,
    val questionScoresBySubject: Map<String, List<FloatArray>>,
    val singleFrameConfidence: Float
)

/**
 * Çoklu kare (Multi-Frame) zamansal füzyon sonucu.
 */
data class OpticalFusedScores(
    val fusedScoresBySubject: Map<String, List<FloatArray>>,
    val frameCount: Int,
    val identityKey: String,
    val booklet: String
)

/**
 * Profesyonel Çoklu-Kare Zamansal Parlama Giderici & Çift-Tarama Koruyucu.
 *
 * Nasıl çalışır?
 * - Kurşun kalem grafiti ışık altında parladığında dolu bir baloncuk bazı karelerde yapay olarak
 *   daha AÇIK görünür, ama hiçbir zaman boş bir baloncuk kadar uzun süre parlamaz.
 * - Öğretmenin eli 1-2 derece doğal hareket ederken arka arkaya 2-4 hizalı karenin ham baloncuk
 *   koyuluk puanlarını birleştirir:
 *   * 2 karede: üst-ağırlıklı füzyon (0.65 * max + 0.35 * min)
 *   * 3 karede: 2. en yüksek koyuluk (hem tek karelik parlamayı hem tek karelik gürültüyü eler!)
 *   * 4 karede: 2. ve 3. en yükseklerin ağırlıklı ortalaması (en yüksek kararlılık)
 * - Aynı öğrencinin kağıdı masada dururken tekrar kaydedilmesini önler; kağıt 260ms kadrajdan
 *   çıkınca veya yeni öğrenci kağıdı gelince anında bir sonraki taramaya hazır olur.
 */
class OpticalMultiFrameFuser(
    private val maxWindowFrames: Int = 4,
    private val windowTimeoutMs: Long = 2200L,
    private val sheetRemovalConfirmMs: Long = 260L,
    private val duplicateHoldWindowMs: Long = 12_000L
) {
    private val frames = ArrayDeque<OpticalLiveFrameSnapshot>()
    private var currentWindowIdentity: String = ""
    private var lastFrameTimestampMs: Long = 0L

    private var lastSavedIdentityKey: String = ""
    private var lastSavedAtMs: Long = 0L
    private var sheetRemovedSinceLastSave: Boolean = true
    private var cornersLostSinceMs: Long = 0L

    val bufferedFrameCount: Int
        get() = frames.size

    fun resetWindow() {
        frames.clear()
        currentWindowIdentity = ""
        lastFrameTimestampMs = 0L
    }

    fun resetAll() {
        resetWindow()
        lastSavedIdentityKey = ""
        lastSavedAtMs = 0L
        sheetRemovedSinceLastSave = true
        cornersLostSinceMs = 0L
    }

    /**
     * Kamera kadrajında 4 köşe kaybolduğunda çağrılır.
     * Kağıt en az [sheetRemovalConfirmMs] boyunca kaldırılmışsa çift-tarama kilidini açar.
     */
    fun notifyCornersLost(nowMs: Long) {
        if (cornersLostSinceMs == 0L) {
            cornersLostSinceMs = nowMs
        }
        val elapsed = nowMs - cornersLostSinceMs
        if (elapsed >= sheetRemovalConfirmMs) {
            sheetRemovedSinceLastSave = true
            resetWindow()
        }
    }

    /**
     * Başarılı otomatik kayıttan hemen sonra çağrılır.
     */
    fun recordSavedSheet(identityKey: String, nowMs: Long) {
        lastSavedIdentityKey = identityKey.trim()
        lastSavedAtMs = nowMs
        sheetRemovedSinceLastSave = false
        cornersLostSinceMs = 0L
        resetWindow()
    }

    /**
     * Aynı kağıt masada dururken tekrar otomatik kaydedilmesini önler.
     * Farklı bir öğrencinin kağıdı geldiğinde veya kağıt kaldırılıp tekrar konduğunda `false` döner.
     */
    fun isDuplicateOfLastSaved(identityKey: String, nowMs: Long): Boolean {
        val cleanKey = identityKey.trim()
        if (cleanKey.isEmpty() || lastSavedIdentityKey.isEmpty()) return false
        if (sheetRemovedSinceLastSave) return false
        if (cleanKey != lastSavedIdentityKey) {
            // Farklı bir öğrencinin kağıdı doğrudan üstüne konuldu -> kilidi anında aç
            sheetRemovedSinceLastSave = true
            return false
        }
        return (nowMs - lastSavedAtMs) < duplicateHoldWindowMs
    }

    /**
     * Yeni bir hizalı canlı kareyi pencereye ekler ve birleştirilmiş (parlama giderilmiş)
     * baloncuk koyuluk matrisini döner.
     */
    fun addFrameAndFuse(snapshot: OpticalLiveFrameSnapshot): OpticalFusedScores {
        cornersLostSinceMs = 0L

        if (lastFrameTimestampMs > 0L && (snapshot.timestampMs - lastFrameTimestampMs) > windowTimeoutMs) {
            resetWindow()
        }

        val incomingId = snapshot.identityKey.trim()
        if (incomingId.isNotEmpty() && currentWindowIdentity.isNotEmpty() && incomingId != currentWindowIdentity) {
            // Yeni bir öğrenci kağıdına geçildi -> eski kareleri temizle
            resetWindow()
        }
        if (incomingId.isNotEmpty()) {
            currentWindowIdentity = incomingId
        }

        // Eğer kitapçık değiştiyse pencereyi temizle
        val prevBooklet = frames.lastOrNull()?.booklet
        if (prevBooklet != null && prevBooklet != snapshot.booklet) {
            resetWindow()
            currentWindowIdentity = incomingId
        }

        frames.addLast(snapshot)
        while (frames.size > maxWindowFrames) {
            frames.removeFirst()
        }
        lastFrameTimestampMs = snapshot.timestampMs

        val fused = fuseCurrentWindow()
        return OpticalFusedScores(
            fusedScoresBySubject = fused,
            frameCount = frames.size,
            identityKey = currentWindowIdentity.ifEmpty { incomingId },
            booklet = snapshot.booklet
        )
    }

    private fun fuseCurrentWindow(): Map<String, List<FloatArray>> {
        val latest = frames.lastOrNull() ?: return emptyMap()
        if (frames.size == 1) {
            return latest.questionScoresBySubject.mapValues { (_, qList) ->
                qList.map { it.copyOf() }
            }
        }

        val result = linkedMapOf<String, List<FloatArray>>()
        val scratch = FloatArray(frames.size)

        latest.questionScoresBySubject.forEach { (subjectId, latestQuestions) ->
            val fusedQuestions = ArrayList<FloatArray>(latestQuestions.size)
            for (qIdx in latestQuestions.indices) {
                val optionCount = latestQuestions[qIdx].size
                val fusedOptions = FloatArray(optionCount)
                for (optIdx in 0 until optionCount) {
                    var count = 0
                    for (frame in frames) {
                        val sList = frame.questionScoresBySubject[subjectId] ?: continue
                        if (qIdx in sList.indices && optIdx in sList[qIdx].indices) {
                            scratch[count++] = sList[qIdx][optIdx]
                        }
                    }
                    fusedOptions[optIdx] = fuseOptionSamples(scratch, count)
                }
                fusedQuestions.add(fusedOptions)
            }
            result[subjectId] = fusedQuestions
        }
        return result
    }

    companion object {
        /**
         * Bir baloncuğun ardışık karelerdeki koyuluk değerlerini parlama-dirençli şekilde birleştirir.
         * - n = 1 -> değerin kendisi
         * - n = 2 -> 0.65 * max + 0.35 * min (parlamalı tek kareyi telafi eder)
         * - n = 3 -> 2. en yüksek değer (tek karelik parlamayı da, tek karelik gürültüyü de %100 eler)
         * - n >= 4 -> 2. en yüksek * 0.65 + 3. en yüksek * 0.35
         */
        internal fun fuseOptionSamples(samples: FloatArray, count: Int): Float {
            if (count <= 0) return 0f
            if (count == 1) return samples[0]
            // Küçük dizi (<= 4 eleman) için yerinde azalan sıralama
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    if (samples[j] > samples[i]) {
                        val tmp = samples[i]
                        samples[i] = samples[j]
                        samples[j] = tmp
                    }
                }
            }
            return when (count) {
                2 -> samples[0] * 0.65f + samples[1] * 0.35f
                3 -> samples[1]
                else -> samples[1] * 0.65f + samples[2] * 0.35f
            }
        }
    }
}

/**
 * Eller-serbest seri okuma sırasında öğretmenin ekrana bakmadan onay alabilmesi için
 * hafif ve izinsiz sesli geri bildirim (ToneGenerator) yardımcısı.
 */
class OpticalScanAudioFeedback {
    private var toneGenerator: ToneGenerator? = null

    fun playSuccessChime() {
        runCatching {
            val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 78).also {
                toneGenerator = it
            }
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 115)
        }
    }

    fun release() {
        runCatching {
            toneGenerator?.release()
        }
        toneGenerator = null
    }
}
