package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Yüksek Hassasiyetli Cihaz İçi Optik Okuma (OMR) Görüntü İşleme Motoru.
 *
 * Sıfır hata yaklaşımı:
 * 1) 4 köşedeki konsantrik hizalama işaretlerini (bullseye fiducials) otomatik tespit eder.
 * 2) 8 serbestlik dereceli 3x3 projektif homografi matrisiyle perspektif, eğim ve açıyı düzeltir.
 * 3) Kırmızı-baskın kanal + yerel kağıt halkası normalizasyonu sayesinde hem renkli bordo hem de
 *    siyah-beyaz lazer çıktılardaki boş baloncukları bastırıp kurşun kalem işaretlemelerini yakalar.
 * 4) Form üzerindeki QR kodu (ZXing) okuyarak sınav + öğrenci kimliğini otomatik eşleştirir.
 * 5) Çift işaretleme ve silik işaretlemeleri "şüpheli" olarak işaretleyip öğretmene görsel doğrulama sunar.
 */
object OpticalOmrScannerEngine {

    data class Point2F(val x: Float, val y: Float)

    data class DetectedCorners(
        val topLeft: Point2F,
        val topRight: Point2F,
        val bottomLeft: Point2F,
        val bottomRight: Point2F,
        val confidence: Float, // 0..1
        val isAutoDetected: Boolean
    )

    data class BubbleReadMetric(
        val label: String,
        val score: Float
    )

    data class ScanAnalysisResult(
        val success: Boolean,
        val message: String,
        val corners: DetectedCorners?,
        val qrPayload: OpticalSheetGeometry.DecodedFormQr? = null,
        val decodedSchoolNumber: String = "",
        val decodedBooklet: String = "A",
        val decodedGrade: String = "",
        val decodedSection: String = "",
        val answersBySubject: Map<String, List<String>> = emptyMap(),
        val flaggedQuestions: Map<String, Set<Int>> = emptyMap(),
        val averageConfidence: Float = 0f,
        val annotatedPreview: Bitmap? = null
    )

    /**
     * 3x3 Projektif Homografi: Form normalize koordinatlarından (u, v) ∈ [0,1]x[0,1]
     * doğrudan görüntü piksel koordinatlarına (x, y) eşler.
     */
    class ProjectiveHomography(private val h: DoubleArray) {
        fun map(u: Float, v: Float): Point2F {
            val ud = u.toDouble()
            val vd = v.toDouble()
            val w = h[6] * ud + h[7] * vd + h[8]
            if (abs(w) < 1e-9) return Point2F(0f, 0f)
            val x = (h[0] * ud + h[1] * vd + h[2]) / w
            val y = (h[3] * ud + h[4] * vd + h[5]) / w
            return Point2F(x.toFloat(), y.toFloat())
        }

        companion object {
            /**
             * Birim kare (0,0), (1,0), (0,1), (1,1) -> (tl, tr, bl, br) homografisini
             * kısmi pivotlu Gauss eliminasyonu ile tam olarak çözer.
             */
            fun fromUnitSquareToQuad(
                tl: Point2F,
                tr: Point2F,
                bl: Point2F,
                br: Point2F
            ): ProjectiveHomography? {
                val src = arrayOf(
                    doubleArrayOf(0.0, 0.0),
                    doubleArrayOf(1.0, 0.0),
                    doubleArrayOf(0.0, 1.0),
                    doubleArrayOf(1.0, 1.0)
                )
                val dst = arrayOf(
                    doubleArrayOf(tl.x.toDouble(), tl.y.toDouble()),
                    doubleArrayOf(tr.x.toDouble(), tr.y.toDouble()),
                    doubleArrayOf(bl.x.toDouble(), bl.y.toDouble()),
                    doubleArrayOf(br.x.toDouble(), br.y.toDouble())
                )
                val a = Array(8) { DoubleArray(9) }
                for (i in 0 until 4) {
                    val u = src[i][0]
                    val v = src[i][1]
                    val x = dst[i][0]
                    val y = dst[i][1]
                    val r1 = i * 2
                    a[r1][0] = u; a[r1][1] = v; a[r1][2] = 1.0
                    a[r1][3] = 0.0; a[r1][4] = 0.0; a[r1][5] = 0.0
                    a[r1][6] = -x * u; a[r1][7] = -x * v; a[r1][8] = x

                    val r2 = r1 + 1
                    a[r2][0] = 0.0; a[r2][1] = 0.0; a[r2][2] = 0.0
                    a[r2][3] = u; a[r2][4] = v; a[r2][5] = 1.0
                    a[r2][6] = -y * u; a[r2][7] = -y * v; a[r2][8] = y
                }

                // Kısmi pivotlu Gauss-Jordan eliminasyonu
                for (col in 0 until 8) {
                    var pivot = col
                    var maxVal = abs(a[col][col])
                    for (r in col + 1 until 8) {
                        val v = abs(a[r][col])
                        if (v > maxVal) {
                            maxVal = v
                            pivot = r
                        }
                    }
                    if (maxVal < 1e-10) return null
                    if (pivot != col) {
                        val tmp = a[col]
                        a[col] = a[pivot]
                        a[pivot] = tmp
                    }
                    val div = a[col][col]
                    for (c in col..8) a[col][c] /= div
                    for (r in 0 until 8) {
                        if (r != col) {
                            val factor = a[r][col]
                            if (abs(factor) > 1e-12) {
                                for (c in col..8) a[r][c] -= factor * a[col][c]
                            }
                        }
                    }
                }
                val h = DoubleArray(9)
                for (i in 0 until 8) h[i] = a[i][8]
                h[8] = 1.0
                return ProjectiveHomography(h)
            }
        }
    }

    /**
     * Bir Bitmap görüntüsünden tam optik form analizi yapar.
     * [manualCorners] verilmezse 4 köşe hizalama işaretini otomatik tespit eder.
     */
    fun analyzeBitmap(
        bitmap: Bitmap,
        exam: OpticalExamDefinition,
        manualCorners: DetectedCorners? = null,
        generatePreview: Boolean = true
    ): ScanAnalysisResult {
        if (bitmap.width < 120 || bitmap.height < 120) {
            return ScanAnalysisResult(false, "Görüntü çözünürlüğü çok düşük. Lütfen daha net çekin.", null)
        }

        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val corners = manualCorners ?: detectFourFiducialsFromPixels(pixels, w, h)
        if (corners == null) {
            return ScanAnalysisResult(
                success = false,
                message = "Formun 4 köşe işareti tam görülemedi. Kağıdı çerçeveye tam sığdırıp tekrar deneyin.",
                corners = null
            )
        }

        val homography = ProjectiveHomography.fromUnitSquareToQuad(
            corners.topLeft,
            corners.topRight,
            corners.bottomLeft,
            corners.bottomRight
        ) ?: return ScanAnalysisResult(false, "Perspektif hizalaması çözümlenemedi. Formu daha düz tutun.", corners)

        val layout = OpticalSheetGeometry.computeLayout(exam)

        // 1. QR Kod okumayı dene (sınav & öğrenci otomatik eşleştirme)
        val qrDecoded = tryDecodeFormQr(pixels, w, h, homography, layout)

        // 2. Okul Numarası (4 sütun x 10 rakam)
        val schoolDigits = StringBuilder()
        layout.okulNoBubblesByDigit.forEach { digitCol ->
            val (choice, _) = classifyBubbleGroup(pixels, w, h, homography, digitCol)
            if (choice.length == 1 && choice[0].isDigit()) {
                schoolDigits.append(choice)
            }
        }
        val decodedNo = schoolDigits.toString().trimStart('0').ifBlank {
            if (schoolDigits.isNotEmpty()) "0" else ""
        }

        // 3. Sınıf & Şube (Mini yarım formda yazılıdır, tam sayfada baloncuk okunur)
        val gradeChoice = if (layout.gradeBubbles.isNotEmpty()) {
            classifyBubbleGroup(pixels, w, h, homography, layout.gradeBubbles).first
        } else ""
        val sectionChoice = if (layout.sectionBubbles.isNotEmpty()) {
            classifyBubbleGroup(pixels, w, h, homography, layout.sectionBubbles).first
        } else ""

        // 4. Kitapçık Türü
        val decodedBooklet = if (exam.bookletLetters.size == 1) {
            exam.bookletLetters.first()
        } else {
            val (bChoice, _) = classifyBubbleGroup(pixels, w, h, homography, layout.bookletBubbles)
            if (bChoice in exam.bookletLetters) bChoice else "A"
        }

        // 5. Tüm Derslerin Cevap Baloncukları
        val answersBySubject = linkedMapOf<String, MutableList<String>>()
        val flaggedBySubject = linkedMapOf<String, MutableSet<Int>>()
        exam.subjects.forEach { s ->
            answersBySubject[s.id] = MutableList(s.questionCount) { "" }
            flaggedBySubject[s.id] = linkedSetOf()
        }

        var confidenceSum = 0f
        var questionCounter = 0

        layout.answerColumns.forEach { col ->
            col.rows.forEach { row ->
                val (choice, confFlag) = classifyBubbleGroup(pixels, w, h, homography, row.bubbles)
                val list = answersBySubject[row.subjectId]
                if (list != null && row.questionIndex in list.indices) {
                    list[row.questionIndex] = choice
                }
                if (confFlag.isFlagged) {
                    flaggedBySubject.getOrPut(row.subjectId) { linkedSetOf() }.add(row.questionIndex)
                }
                confidenceSum += confFlag.confidence
                questionCounter++
            }
        }

        val avgConf = if (questionCounter > 0) confidenceSum / questionCounter else 0f
        val cleanAnswers = answersBySubject.mapValues { it.value.toList() }
        val cleanFlagged = flaggedBySubject.filterValues { it.isNotEmpty() }.mapValues { it.value.toSet() }

        val preview = if (generatePreview) {
            renderAnnotatedPreview(
                pixels = pixels,
                srcW = w,
                srcH = h,
                homography = homography,
                layout = layout,
                exam = exam,
                booklet = decodedBooklet,
                answersBySubject = cleanAnswers,
                flaggedQuestions = cleanFlagged
            )
        } else {
            null
        }

        val finalNo = qrDecoded?.studentNumber?.ifBlank { null } ?: decodedNo
        val flaggedTotal = cleanFlagged.values.sumOf { it.size }
        val msg = if (flaggedTotal == 0) {
            "Optik form yüksek doğrulukla okundu."
        } else {
            "Optik form okundu ($flaggedTotal şüpheli/çift işaretli soru kontrol için vurgulandı)."
        }

        return ScanAnalysisResult(
            success = true,
            message = msg,
            corners = corners,
            qrPayload = qrDecoded,
            decodedSchoolNumber = finalNo,
            decodedBooklet = decodedBooklet,
            decodedGrade = gradeChoice,
            decodedSection = sectionChoice,
            answersBySubject = cleanAnswers,
            flaggedQuestions = cleanFlagged,
            averageConfidence = avgConf,
            annotatedPreview = preview
        )
    }

    /**
     * Canlı kamera akışı için hızlı 4-köşe hizalama kontrolü (tam kareyi decode etmeden).
     */
    fun detectFourFiducialsFromLuma(
        luma: ByteArray,
        width: Int,
        height: Int
    ): DetectedCorners? {
        if (width < 120 || height < 160 || luma.size < width * height) return null
        val step = max(1, min(width, height) / 360)
        val sw = width / step
        val sh = height / step
        val gray = IntArray(sw * sh)
        for (y in 0 until sh) {
            val srcRow = y * step * width
            val dstRow = y * sw
            for (x in 0 until sw) {
                gray[dstRow + x] = luma[srcRow + x * step].toInt() and 0xFF
            }
        }
        val small = detectFourFiducialsOnGray(gray, sw, sh) ?: return null
        val scale = step.toFloat()
        return DetectedCorners(
            topLeft = Point2F(small.topLeft.x * scale, small.topLeft.y * scale),
            topRight = Point2F(small.topRight.x * scale, small.topRight.y * scale),
            bottomLeft = Point2F(small.bottomLeft.x * scale, small.bottomLeft.y * scale),
            bottomRight = Point2F(small.bottomRight.x * scale, small.bottomRight.y * scale),
            confidence = small.confidence,
            isAutoDetected = true
        )
    }

    fun detectFourFiducialsFromPixels(
        pixels: IntArray,
        width: Int,
        height: Int
    ): DetectedCorners? {
        val step = max(1, min(width, height) / 420)
        val sw = width / step
        val sh = height / step
        val gray = IntArray(sw * sh)
        for (y in 0 until sh) {
            val srcRow = y * step * width
            val dstRow = y * sw
            for (x in 0 until sw) {
                val p = pixels[srcRow + x * step]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                gray[dstRow + x] = (r * 30 + g * 59 + b * 11) / 100
            }
        }
        val small = detectFourFiducialsOnGray(gray, sw, sh) ?: return null
        val scale = step.toFloat()
        return DetectedCorners(
            topLeft = Point2F(small.topLeft.x * scale, small.topLeft.y * scale),
            topRight = Point2F(small.topRight.x * scale, small.topRight.y * scale),
            bottomLeft = Point2F(small.bottomLeft.x * scale, small.bottomLeft.y * scale),
            bottomRight = Point2F(small.bottomRight.x * scale, small.bottomRight.y * scale),
            confidence = small.confidence,
            isAutoDetected = true
        )
    }

    /**
     * 4 köşe bölgesinde konsantrik kare fiducial (siyah çerçeve + beyaz halka + siyah merkez) arar.
     */
    private fun detectFourFiducialsOnGray(
        gray: IntArray,
        w: Int,
        h: Int
    ): DetectedCorners? {
        val qW = (w * 0.36f).toInt().coerceAtLeast(24)
        val qH = (h * 0.34f).toInt().coerceAtLeast(24)

        val tl = findBestFiducialInRegion(gray, w, h, 0, 0, qW, qH, preferX = 0f, preferY = 0f) ?: return null
        val tr = findBestFiducialInRegion(gray, w, h, w - qW, 0, w, qH, preferX = w.toFloat(), preferY = 0f) ?: return null
        val bl = findBestFiducialInRegion(gray, w, h, 0, h - qH, qW, h, preferX = 0f, preferY = h.toFloat()) ?: return null
        val br = findBestFiducialInRegion(gray, w, h, w - qW, h - qH, w, h, preferX = w.toFloat(), preferY = h.toFloat()) ?: return null

        // Geometrik geçerlilik denetimi (dörtgen genişlik/yükseklik/orantı)
        val topW = hypot(tr.first.x - tl.first.x, tr.first.y - tl.first.y)
        val botW = hypot(br.first.x - bl.first.x, br.first.y - bl.first.y)
        val leftH = hypot(bl.first.x - tl.first.x, bl.first.y - tl.first.y)
        val rightH = hypot(br.first.x - tr.first.x, br.first.y - tr.first.y)

        if (topW < w * 0.35f || botW < w * 0.35f || leftH < h * 0.40f || rightH < h * 0.40f) return null
        if (abs(topW - botW) / max(topW, botW) > 0.30f) return null
        if (abs(leftH - rightH) / max(leftH, rightH) > 0.30f) return null

        val avgConf = ((tl.second + tr.second + bl.second + br.second) / 4f).coerceIn(0f, 1f)
        return DetectedCorners(
            topLeft = tl.first,
            topRight = tr.first,
            bottomLeft = bl.first,
            bottomRight = br.first,
            confidence = avgConf,
            isAutoDetected = true
        )
    }

    private fun findBestFiducialInRegion(
        gray: IntArray,
        w: Int,
        h: Int,
        rx1: Int,
        ry1: Int,
        rx2: Int,
        ry2: Int,
        preferX: Float,
        preferY: Float
    ): Pair<Point2F, Float>? {
        val x1 = rx1.coerceIn(2, w - 3)
        val y1 = ry1.coerceIn(2, h - 3)
        val x2 = rx2.coerceIn(x1 + 4, w - 2)
        val y2 = ry2.coerceIn(y1 + 4, h - 2)

        // Bölgedeki beyaz kağıt ve koyu piksel istatistikleriyle yerel eşik hesapla
        var sum = 0L
        var cnt = 0
        var minL = 255
        var maxL = 0
        for (y in y1 until y2 step 2) {
            val row = y * w
            for (x in x1 until x2 step 2) {
                val v = gray[row + x]
                sum += v
                cnt++
                if (v < minL) minL = v
                if (v > maxL) maxL = v
            }
        }
        if (cnt == 0 || maxL - minL < 35) return null
        val meanL = (sum / cnt).toInt()
        val darkThresh = min(meanL - 28, (minL + maxL) / 2).coerceIn(25, 195)

        val rw = x2 - x1
        val rh = y2 - y1
        val visited = BooleanArray(rw * rh)
        val queue = IntArray(rw * rh)

        val minSize = max(5, (min(w, h) * 0.014f).toInt())
        val maxSize = max(18, (min(w, h) * 0.095f).toInt())

        var bestPoint: Point2F? = null
        var bestScore = -1f

        for (ly in 0 until rh) {
            val gy = y1 + ly
            val rowOff = gy * w
            for (lx in 0 until rw) {
                val lIdx = ly * rw + lx
                if (visited[lIdx]) continue
                if (gray[rowOff + x1 + lx] > darkThresh) continue

                // BFS ile bağlı koyu bileşeni (dış siyah kare çerçeveyi) topla
                var qHead = 0
                var qTail = 0
                queue[qTail++] = lIdx
                visited[lIdx] = true

                var minX = lx; var maxX = lx
                var minY = ly; var maxY = ly
                var area = 0

                while (qHead < qTail) {
                    val cur = queue[qHead++]
                    val cx = cur % rw
                    val cy = cur / rw
                    area++
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    // 4-komşuluk
                    if (cx > 0) {
                        val n = cur - 1
                        if (!visited[n] && gray[(y1 + cy) * w + (x1 + cx - 1)] <= darkThresh) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cx + 1 < rw) {
                        val n = cur + 1
                        if (!visited[n] && gray[(y1 + cy) * w + (x1 + cx + 1)] <= darkThresh) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cy > 0) {
                        val n = cur - rw
                        if (!visited[n] && gray[(y1 + cy - 1) * w + (x1 + cx)] <= darkThresh) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cy + 1 < rh) {
                        val n = cur + rw
                        if (!visited[n] && gray[(y1 + cy + 1) * w + (x1 + cx)] <= darkThresh) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                }

                val bw = maxX - minX + 1
                val bh = maxY - minY + 1
                if (bw !in minSize..maxSize || bh !in minSize..maxSize) continue
                val aspect = bw.toFloat() / bh.toFloat()
                if (aspect !in 0.68f..1.48f) continue

                val bboxArea = (bw * bh).toFloat()
                val fillRatio = area / bboxArea
                // Dış çerçeve dolu kare değil içi boş halka: ~0.32..0.85 arası
                if (fillRatio !in 0.25f..0.90f) continue

                val cxGlobal = x1 + (minX + maxX) * 0.5f
                val cyGlobal = y1 + (minY + maxY) * 0.5f

                // Konsantrik imza kontrolü: merkez koyu, orta halka açık, dış kenar koyu!
                val cxi = cxGlobal.roundToInt().coerceIn(1, w - 2)
                val cyi = cyGlobal.roundToInt().coerceIn(1, h - 2)
                val centerVal = avgPatch(gray, w, h, cxi, cyi, max(1, bw / 10))
                val ringDist = max(2, (min(bw, bh) * 0.30f).roundToInt())
                val ringAvg = (
                    sampleSafe(gray, w, h, cxi - ringDist, cyi) +
                        sampleSafe(gray, w, h, cxi + ringDist, cyi) +
                        sampleSafe(gray, w, h, cxi, cyi - ringDist) +
                        sampleSafe(gray, w, h, cxi, cyi + ringDist)
                    ) / 4f

                val outerDist = max(3, (min(bw, bh) * 0.45f).roundToInt())
                val outerAvg = (
                    sampleSafe(gray, w, h, cxi - outerDist, cyi) +
                        sampleSafe(gray, w, h, cxi + outerDist, cyi) +
                        sampleSafe(gray, w, h, cxi, cyi - outerDist) +
                        sampleSafe(gray, w, h, cxi, cyi + outerDist)
                    ) / 4f

                val concentricContrast = (ringAvg - centerVal) + (ringAvg - outerAvg)
                if (ringAvg <= centerVal + 12f || ringAvg <= outerAvg + 12f) continue

                val aspectBonus = 1f - abs(1f - aspect)
                val distToIdealCorner = hypot(cxGlobal - preferX, cyGlobal - preferY) / hypot(rw.toFloat(), rh.toFloat())
                val score = (concentricContrast / 255f) * 1.6f + aspectBonus * 0.5f - distToIdealCorner * 0.35f

                if (score > bestScore) {
                    bestScore = score
                    bestPoint = Point2F(cxGlobal, cyGlobal)
                }
            }
        }

        val pt = bestPoint ?: return null
        val normConf = (bestScore / 2.0f).coerceIn(0.25f, 1.0f)
        return pt to normConf
    }

    private data class GroupConfidence(
        val confidence: Float,
        val isFlagged: Boolean
    )

    /**
     * Bir satırdaki/sütundaki baloncuk grubunu (ör. A-B-C-D veya 0..9) analiz eder.
     * Kırmızı kanal baskın örnekleme + yerel beyaz kağıt halkası normalizasyonu uygular.
     */
    private fun classifyBubbleGroup(
        pixels: IntArray,
        w: Int,
        h: Int,
        homography: ProjectiveHomography,
        bubbles: List<OpticalSheetGeometry.BubbleSpec>
    ): Pair<String, GroupConfidence> {
        if (bubbles.isEmpty()) return "" to GroupConfidence(1f, false)

        val metrics = bubbles.map { b ->
            val score = measureBubbleDarkness(pixels, w, h, homography, b)
            BubbleReadMetric(b.label, score)
        }
        val sorted = metrics.sortedByDescending { it.score }
        val top1 = sorted[0]
        val top2 = sorted.getOrNull(1)
        val medianBase = sorted[sorted.size / 2].score

        val delta1 = top1.score - medianBase
        val delta2 = (top2?.score ?: 0f) - medianBase
        val gap12 = top1.score - (top2?.score ?: 0f)

        // 1. Tamamen boş satır
        if (delta1 < 0.13f && top1.score < 0.30f) {
            val conf = (1f - delta1 * 3f).coerceIn(0.6f, 1f)
            return "" to GroupConfidence(conf, isFlagged = false)
        }

        // 2. Çift işaretleme tespiti (2. en koyu şık da belirgin doluysa)
        if (top2 != null && delta2 >= 0.17f && top2.score >= 0.32f && gap12 < 0.16f) {
            return OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN to GroupConfidence(0.45f, isFlagged = true)
        }

        // 3. Net tek işaretleme
        if (delta1 >= 0.17f && gap12 >= 0.09f) {
            val conf = (0.75f + min(0.25f, delta1 * 0.5f)).coerceIn(0.75f, 1f)
            return top1.label to GroupConfidence(conf, isFlagged = false)
        }

        // 4. Sınır / silik işaretleme -> en olası değeri seç ama öğretmene kontrol için işaretle
        val guess = if (delta1 >= 0.11f) top1.label else ""
        return guess to GroupConfidence(0.55f, isFlagged = true)
    }

    /**
     * Tek bir baloncuğun iç doluluk skorunu (0.0 = boş, 1.0 = tam dolu) ölçer.
     * Kırmızı-baskın parlaklık (0.70R + 0.20G + 0.10B) bordo mürekkebi bastırır,
     * kurşun kalemi güçlü kontrastla ayırır; siyah-beyaz çıktılarda da tam uyumludur.
     */
    private fun measureBubbleDarkness(
        pixels: IntArray,
        w: Int,
        h: Int,
        homography: ProjectiveHomography,
        bubble: OpticalSheetGeometry.BubbleSpec
    ): Float {
        val center = homography.map(bubble.u, bubble.v)
        val edgeX = homography.map(bubble.u + bubble.radiusU, bubble.v)
        val edgeY = homography.map(bubble.u, bubble.v + bubble.radiusV)
        val rx = hypot(edgeX.x - center.x, edgeX.y - center.y).coerceAtLeast(2.5f)
        val ry = hypot(edgeY.x - center.x, edgeY.y - center.y).coerceAtLeast(2.5f)
        val r = (rx + ry) * 0.5f

        val cx = center.x.roundToInt()
        val cy = center.y.roundToInt()

        // Yerel kağıt parlaklığı (baloncuğun hemen dışındaki halkadan parlak piksellerin ortalaması)
        val outerMinR = r * 1.28f
        val outerMaxR = r * 1.68f
        val outerI = outerMaxR.roundToInt().coerceAtLeast(3)
        val ringSamples = IntArray(64)
        var ringCount = 0
        val ringStep = max(1, outerI / 4)
        for (dy in -outerI..outerI step ringStep) {
            val py = cy + dy
            if (py !in 0 until h) continue
            for (dx in -outerI..outerI step ringStep) {
                val px = cx + dx
                if (px !in 0 until w) continue
                val d = hypot(dx.toFloat(), dy.toFloat())
                if (d in outerMinR..outerMaxR && ringCount < ringSamples.size) {
                    ringSamples[ringCount++] = redDominantLuma(pixels[py * w + px])
                }
            }
        }
        val paperRef = if (ringCount > 4) {
            ringSamples.sort(0, ringCount)
            // En parlak %25'lik dilim (komşu çizgilerden etkilenmeyen saf kağıt zemini)
            ringSamples[(ringCount * 3) / 4].toFloat().coerceAtLeast(70f)
        } else {
            220f
        }

        // Baloncuk iç diski (kenar çizgisinden kaçınmak için r * 0.68 iç yarıçapı)
        val innerR = (r * 0.68f).coerceAtLeast(1.8f)
        val innerI = innerR.roundToInt().coerceAtLeast(1)
        val innerStep = max(1, innerI / 5)
        var innerSum = 0f
        var darkCount = 0
        var totalCount = 0
        val darkCut = paperRef * 0.72f

        for (dy in -innerI..innerI step innerStep) {
            val py = cy + dy
            if (py !in 0 until h) continue
            for (dx in -innerI..innerI step innerStep) {
                val px = cx + dx
                if (px !in 0 until w) continue
                if (dx * dx + dy * dy <= innerR * innerR) {
                    val luma = redDominantLuma(pixels[py * w + px]).toFloat()
                    innerSum += luma
                    if (luma < darkCut) darkCount++
                    totalCount++
                }
            }
        }
        if (totalCount == 0) return 0f

        val innerMean = innerSum / totalCount.toFloat()
        val darknessRatio = ((paperRef - innerMean) / paperRef).coerceIn(0f, 1f)
        val darkPixelFraction = darkCount.toFloat() / totalCount.toFloat()
        return (darknessRatio * 0.55f + darkPixelFraction * 0.45f).coerceIn(0f, 1f)
    }

    private fun redDominantLuma(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 70 + g * 20 + b * 10) / 100
    }

    private fun tryDecodeFormQr(
        pixels: IntArray,
        srcW: Int,
        srcH: Int,
        homography: ProjectiveHomography,
        layout: OpticalSheetGeometry.OpticalSheetLayout
    ): OpticalSheetGeometry.DecodedFormQr? {
        return try {
            val qrRect = layout.qrRect
            val outSize = 180
            val pad = 6f
            val u1 = ((qrRect.left - pad) - layout.frameLeft) / layout.frameW
            val v1 = ((qrRect.top - pad) - layout.frameTop) / layout.frameH
            val u2 = ((qrRect.right + pad) - layout.frameLeft) / layout.frameW
            val v2 = ((qrRect.bottom + pad) - layout.frameTop) / layout.frameH

            val qrPixels = IntArray(outSize * outSize)
            for (y in 0 until outSize) {
                val v = v1 + (y.toFloat() / (outSize - 1)) * (v2 - v1)
                for (x in 0 until outSize) {
                    val u = u1 + (x.toFloat() / (outSize - 1)) * (u2 - u1)
                    val pt = homography.map(u, v)
                    val px = pt.x.roundToInt().coerceIn(0, srcW - 1)
                    val py = pt.y.roundToInt().coerceIn(0, srcH - 1)
                    qrPixels[y * outSize + x] = pixels[py * srcW + px]
                }
            }
            val source = RGBLuminanceSource(outSize, outSize, qrPixels)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true
                    )
                )
            }
            val res = reader.decode(bitmap)
            OpticalSheetGeometry.decodeFormQrPayload(res.text)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Düzleştirilmiş ve her soru baloncuğunun okuma sonucunu (Yeşil/Kırmızı/Amber)
     * gösteren doğrulama önizleme Bitmap'i oluşturur.
     */
    private fun renderAnnotatedPreview(
        pixels: IntArray,
        srcW: Int,
        srcH: Int,
        homography: ProjectiveHomography,
        layout: OpticalSheetGeometry.OpticalSheetLayout,
        exam: OpticalExamDefinition,
        booklet: String,
        answersBySubject: Map<String, List<String>>,
        flaggedQuestions: Map<String, Set<Int>>
    ): Bitmap {
        val outW = if (layout.isHalfSheet) 760 else 620
        val outH = (outW * (layout.frameH / layout.frameW)).roundToInt()
        val warpedPixels = IntArray(outW * outH)
        for (y in 0 until outH) {
            val v = y.toFloat() / (outH - 1)
            val rowOff = y * outW
            for (x in 0 until outW) {
                val u = x.toFloat() / (outW - 1)
                val pt = homography.map(u, v)
                val sx = pt.x.roundToInt().coerceIn(0, srcW - 1)
                val sy = pt.y.roundToInt().coerceIn(0, srcH - 1)
                warpedPixels[rowOff + x] = pixels[sy * srcW + sx]
            }
        }
        val outBmp = Bitmap.createBitmap(warpedPixels, outW, outH, Bitmap.Config.ARGB_8888)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(outBmp)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }

        layout.answerColumns.forEach { col ->
            val key = exam.answerKeyFor(booklet, col.subjectId)
            val givenList = answersBySubject[col.subjectId].orEmpty()
            val flaggedSet = flaggedQuestions[col.subjectId].orEmpty()
            col.rows.forEach { row ->
                val given = givenList.getOrElse(row.questionIndex) { "" }
                val expected = key.getOrElse(row.questionIndex) { "" }
                val isFlagged = row.questionIndex in flaggedSet

                row.bubbles.forEach { b ->
                    val bx = b.u * outW
                    val by = b.v * outH
                    val br = b.radiusU * outW * 1.15f
                    when {
                        given == b.label -> {
                            ringPaint.color = when {
                                isFlagged -> Color.rgb(217, 119, 6)
                                expected.isEmpty() || given == expected -> Color.rgb(5, 150, 105)
                                else -> Color.rgb(220, 38, 38)
                            }
                            canvas.drawCircle(bx, by, br, ringPaint)
                        }
                        given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN -> {
                            ringPaint.color = Color.rgb(217, 119, 6)
                            canvas.drawCircle(bx, by, br * 0.9f, ringPaint)
                        }
                        expected == b.label && given != expected && expected.isNotEmpty() -> {
                            ringPaint.color = Color.argb(140, 37, 99, 235)
                            canvas.drawCircle(bx, by, br, ringPaint)
                        }
                    }
                }
            }
        }
        return outBmp
    }

    private fun sampleSafe(gray: IntArray, w: Int, h: Int, x: Int, y: Int): Int {
        val sx = x.coerceIn(0, w - 1)
        val sy = y.coerceIn(0, h - 1)
        return gray[sy * w + sx]
    }

    private fun avgPatch(gray: IntArray, w: Int, h: Int, cx: Int, cy: Int, r: Int): Float {
        var sum = 0
        var cnt = 0
        for (dy in -r..r) {
            val py = (cy + dy).coerceIn(0, h - 1)
            for (dx in -r..r) {
                val px = (cx + dx).coerceIn(0, w - 1)
                sum += gray[py * w + px]
                cnt++
            }
        }
        return if (cnt > 0) sum.toFloat() / cnt else 255f
    }
}
