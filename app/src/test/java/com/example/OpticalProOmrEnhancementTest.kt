package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalSubjectConfig
import com.example.util.OpticalFrameDiagnostics
import com.example.util.OpticalLiveFrameSnapshot
import com.example.util.OpticalMultiFrameFuser
import com.example.util.OpticalOmrScannerEngine
import com.example.util.OpticalSheetGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpticalProOmrEnhancementTest {

    private fun buildSampleMiniExam(): OpticalExamDefinition {
        return OpticalExamDefinition(
            id = "exam_pro_omr",
            classId = "class_1",
            title = "Pro OMR Test Sınavı",
            gradeBadge = "4. SINIF",
            subjects = listOf(
                OpticalSubjectConfig("turkce", "TÜRKÇE", 5),
                OpticalSubjectConfig("mat", "MATEMATİK", 5)
            ),
            choiceCount = 4,
            bookletCount = 1,
            layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP,
            continuousNumbering = true
        )
    }

    /**
     * Gerçek optik form geometrisine göre 4 köşe hizalama karesi, basılı baloncuk halkaları ve
     * işaretli kurşun kalem baloncuklarını içeren sentetik test görüntüsü üretir.
     *
     * @param specularGlareOnMarks Dolu baloncukların %26-30'luk üst/sağ iç kısmına beyaz grafit yansıması ekler.
     * @param angledShadowGradient Kağıt üzerinde soldan sağa güçlü yönlü gölge gradyanı uygular.
     * @param wrinkleShiftYRatio Orta satırlardaki baloncukları kırışıklık simülasyonu olarak kaydırır.
     */
    private fun renderSyntheticOpticalSheet(
        exam: OpticalExamDefinition,
        answersBySubject: Map<String, List<String>>,
        specularGlareOnMarks: Boolean = false,
        angledShadowGradient: Boolean = false,
        wrinkleShiftYRatio: Float = 0f
    ): Pair<Bitmap, OpticalOmrScannerEngine.DetectedCorners> {
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val scale = 2.0f
        val margin = 80
        val frameW = (layout.frameW * scale).roundToInt()
        val frameH = (layout.frameH * scale).roundToInt()
        val imgW = frameW + margin * 2
        val imgH = frameH + margin * 2

        val pixels = IntArray(imgW * imgH) { Color.rgb(235, 235, 235) }

        fun fillRect(x1: Float, y1: Float, x2: Float, y2: Float, color: Int) {
            val ix1 = x1.roundToInt().coerceIn(0, imgW - 1)
            val ix2 = x2.roundToInt().coerceIn(0, imgW - 1)
            val iy1 = y1.roundToInt().coerceIn(0, imgH - 1)
            val iy2 = y2.roundToInt().coerceIn(0, imgH - 1)
            for (y in iy1..iy2) {
                val off = y * imgW
                for (x in ix1..ix2) pixels[off + x] = color
            }
        }

        fun fillDisk(cx: Float, cy: Float, r: Float, color: Int) {
            val r2 = r * r
            val x1 = (cx - r - 1).roundToInt().coerceIn(0, imgW - 1)
            val x2 = (cx + r + 1).roundToInt().coerceIn(0, imgW - 1)
            val y1 = (cy - r - 1).roundToInt().coerceIn(0, imgH - 1)
            val y2 = (cy + r + 1).roundToInt().coerceIn(0, imgH - 1)
            for (y in y1..y2) {
                val dy = y - cy
                val off = y * imgW
                for (x in x1..x2) {
                    val dx = x - cx
                    if (dx * dx + dy * dy <= r2) {
                        pixels[off + x] = color
                    }
                }
            }
        }

        fun drawRing(cx: Float, cy: Float, r: Float, halfThickness: Float, color: Int) {
            val rMin = (r - halfThickness).coerceAtLeast(0f)
            val rMax = r + halfThickness
            val x1 = (cx - rMax - 1).roundToInt().coerceIn(0, imgW - 1)
            val x2 = (cx + rMax + 1).roundToInt().coerceIn(0, imgW - 1)
            val y1 = (cy - rMax - 1).roundToInt().coerceIn(0, imgH - 1)
            val y2 = (cy + rMax + 1).roundToInt().coerceIn(0, imgH - 1)
            for (y in y1..y2) {
                val dy = y - cy
                val off = y * imgW
                for (x in x1..x2) {
                    val dx = x - cx
                    val d = hypot(dx, dy)
                    if (d in rMin..rMax) {
                        pixels[off + x] = color
                    }
                }
            }
        }

        // 1. 4 köşe hizalama karesi (bullseye fiducials)
        val cornerPts = listOf(
            margin.toFloat() to margin.toFloat(),
            (margin + frameW).toFloat() to margin.toFloat(),
            margin.toFloat() to (margin + frameH).toFloat(),
            (margin + frameW).toFloat() to (margin + frameH).toFloat()
        )
        val fidSize = 26f
        val blackColor = Color.rgb(20, 20, 20)
        val whiteColor = Color.rgb(240, 240, 240)
        cornerPts.forEach { (cx, cy) ->
            fillRect(cx - fidSize / 2, cy - fidSize / 2, cx + fidSize / 2, cy + fidSize / 2, blackColor)
            fillRect(cx - fidSize * 0.30f, cy - fidSize * 0.30f, cx + fidSize * 0.30f, cy + fidSize * 0.30f, whiteColor)
            fillRect(cx - fidSize * 0.13f, cy - fidSize * 0.13f, cx + fidSize * 0.13f, cy + fidSize * 0.13f, blackColor)
        }

        // 2. Basılı baloncuk halkaları + kurşun kalem işaretlemeleri
        val ringColor = Color.rgb(160, 65, 65)
        val pencilColor = Color.rgb(68, 68, 72)
        val glareColor = Color.rgb(248, 248, 248)

        layout.answerColumns.forEach { col ->
            col.rows.forEachIndexed { rowIdx, row ->
                val expectedChoice = answersBySubject[row.subjectId]?.getOrNull(row.questionIndex).orEmpty()
                val applyWrinkle = wrinkleShiftYRatio != 0f && rowIdx in 2..7
                row.bubbles.forEach { b ->
                    val baseR = b.radius * scale
                    val shiftY = if (applyWrinkle) baseR * wrinkleShiftYRatio else 0f
                    val bx = margin + b.u * frameW
                    val by = margin + b.v * frameH + shiftY
                    drawRing(bx, by, baseR, 1.1f, ringColor)
                    if (b.label == expectedChoice) {
                        fillDisk(bx, by, baseR * 0.86f, pencilColor)
                        if (specularGlareOnMarks) {
                            // Kurşun kalem grafiti üzerinde ~%25-28 parlak beyaz floresan yansıması
                            fillDisk(bx + baseR * 0.28f, by - baseR * 0.24f, baseR * 0.42f, glareColor)
                        }
                    }
                }
            }
        }

        // 3. Yönlü / açılı ışık gölgesi simülasyonu (soldan sağa karanlık gölge gradyanı)
        if (angledShadowGradient) {
            for (y in 0 until imgH) {
                val rowOff = y * imgW
                for (x in 0 until imgW) {
                    val t = x.toFloat() / (imgW - 1)
                    val lightFactor = 1.0f - t * 0.62f
                    val px = pixels[rowOff + x]
                    val r = (((px shr 16) and 0xFF) * lightFactor).roundToInt().coerceIn(0, 255)
                    val g = (((px shr 8) and 0xFF) * lightFactor).roundToInt().coerceIn(0, 255)
                    val b = ((px and 0xFF) * lightFactor).roundToInt().coerceIn(0, 255)
                    pixels[rowOff + x] = Color.rgb(r, g, b)
                }
            }
        }

        val bmp = Bitmap.createBitmap(imgW, imgH, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, imgW, 0, 0, imgW, imgH)

        val corners = OpticalOmrScannerEngine.DetectedCorners(
            topLeft = OpticalOmrScannerEngine.Point2F(cornerPts[0].first, cornerPts[0].second),
            topRight = OpticalOmrScannerEngine.Point2F(cornerPts[1].first, cornerPts[1].second),
            bottomLeft = OpticalOmrScannerEngine.Point2F(cornerPts[2].first, cornerPts[2].second),
            bottomRight = OpticalOmrScannerEngine.Point2F(cornerPts[3].first, cornerPts[3].second),
            confidence = 1f,
            isAutoDetected = false,
            sourceWidth = imgW,
            sourceHeight = imgH
        )
        return bmp to corners
    }

    @Test
    fun graphiteSpecularGlare_isRejectedByTrimmedCoreSampling() {
        val exam = buildSampleMiniExam()
        val expected = mapOf(
            "turkce" to listOf("A", "B", "C", "D", "A"),
            "mat" to listOf("D", "C", "B", "A", "")
        )
        val (bmp, corners) = renderSyntheticOpticalSheet(
            exam = exam,
            answersBySubject = expected,
            specularGlareOnMarks = true
        )

        val result = OpticalOmrScannerEngine.analyzeBitmap(
            bitmap = bmp,
            exam = exam,
            manualCorners = corners,
            generatePreview = false
        )

        assertTrue(result.success)
        assertEquals(expected["turkce"], result.answersBySubject["turkce"])
        assertEquals(expected["mat"], result.answersBySubject["mat"])
        assertTrue(
            "Expected >=95% confidence under graphite glare, got ${OpticalOmrScannerEngine.confidencePercent(result.averageConfidence)}%",
            OpticalOmrScannerEngine.confidencePercent(result.averageConfidence) >= 95
        )
    }

    @Test
    fun angledLightingShadowGradient_doesNotTriggerFalseMarksOrMissMarks() {
        val exam = buildSampleMiniExam()
        val expected = mapOf(
            "turkce" to listOf("B", "D", "A", "C", "B"),
            "mat" to listOf("A", "", "D", "C", "B")
        )
        val (bmp, corners) = renderSyntheticOpticalSheet(
            exam = exam,
            answersBySubject = expected,
            angledShadowGradient = true
        )

        val result = OpticalOmrScannerEngine.analyzeBitmap(
            bitmap = bmp,
            exam = exam,
            manualCorners = corners,
            generatePreview = false
        )

        assertTrue(result.success)
        assertEquals(expected["turkce"], result.answersBySubject["turkce"])
        assertEquals(expected["mat"], result.answersBySubject["mat"])
        assertTrue(OpticalOmrScannerEngine.confidencePercent(result.averageConfidence) >= 95)
        assertNotNull(result.diagnostics)
        assertTrue(result.diagnostics!!.hasShadowWarning)
    }

    @Test
    fun wrinkledPaperMidSheetShift_isRecoveredByLocalRowMicroAlignment() {
        val exam = buildSampleMiniExam()
        val expected = mapOf(
            "turkce" to listOf("C", "A", "D", "B", "C"),
            "mat" to listOf("B", "D", "A", "C", "D")
        )
        val (bmp, corners) = renderSyntheticOpticalSheet(
            exam = exam,
            answersBySubject = expected,
            wrinkleShiftYRatio = 0.36f
        )

        val result = OpticalOmrScannerEngine.analyzeBitmap(
            bitmap = bmp,
            exam = exam,
            manualCorners = corners,
            generatePreview = false
        )

        assertTrue(result.success)
        assertEquals(expected["turkce"], result.answersBySubject["turkce"])
        assertEquals(expected["mat"], result.answersBySubject["mat"])
        assertTrue(OpticalOmrScannerEngine.confidencePercent(result.averageConfidence) >= 95)
    }

    @Test
    fun liveYuvInMemoryAnalysis_with90DegreeRotationAndStride_readsAccurately() {
        val exam = buildSampleMiniExam()
        val expected = mapOf(
            "turkce" to listOf("A", "C", "B", "D", "A"),
            "mat" to listOf("C", "A", "D", "B", "C")
        )
        val (uprightBmp, uprightCorners) = renderSyntheticOpticalSheet(
            exam = exam,
            answersBySubject = expected
        )

        // Dikey görüntüyü 90° sensör ham YUV buffer'ına (satır stride boşluğu ile) çevir
        val uprightW = uprightBmp.width
        val uprightH = uprightBmp.height
        val rawW = uprightH
        val rawH = uprightW
        val yRowStride = rawW + 16
        val yBytes = ByteArray(rawH * yRowStride)

        val uprightPixels = IntArray(uprightW * uprightH)
        uprightBmp.getPixels(uprightPixels, 0, uprightW, 0, 0, uprightW, uprightH)
        for (uy in 0 until uprightH) {
            for (ux in 0 until uprightW) {
                val argb = uprightPixels[uy * uprightW + ux]
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF
                val luma = ((r * 30 + g * 59 + b * 11) / 100).coerceIn(0, 255)
                // rotationDegrees = 90 eşlemesinin tersi: rx = uy, ry = rawH - 1 - ux
                val rx = uy
                val ry = rawH - 1 - ux
                yBytes[ry * yRowStride + rx] = luma.toByte()
            }
        }

        val outcome = OpticalOmrScannerEngine.analyzeLiveYuvFrame(
            yBytes = yBytes,
            uBytes = null,
            vBytes = null,
            width = rawW,
            height = rawH,
            yRowStride = yRowStride,
            uvRowStride = 1,
            uvPixelStride = 1,
            rotationDegrees = 90,
            detectedCorners = uprightCorners,
            exam = exam
        )

        assertNotNull(outcome)
        assertTrue(outcome!!.result.success)
        assertEquals(expected["turkce"], outcome.result.answersBySubject["turkce"])
        assertEquals(expected["mat"], outcome.result.answersBySubject["mat"])
        assertTrue(OpticalOmrScannerEngine.confidencePercent(outcome.result.averageConfidence) >= 95)
    }

    @Test
    fun multiFrameTemporalFusion_eliminatesPerFrameGlareAndSingleFrameNoise() {
        val exam = buildSampleMiniExam()
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val fuser = OpticalMultiFrameFuser()

        // Gerçek cevaplar: turkce=[A,B,C,D,A], mat=[B,C,D,A,B]
        fun baseScores(): MutableMap<String, MutableList<FloatArray>> = linkedMapOf(
            "turkce" to mutableListOf(
                floatArrayOf(0.80f, 0.08f, 0.07f, 0.06f), // A
                floatArrayOf(0.07f, 0.82f, 0.08f, 0.06f), // B
                floatArrayOf(0.06f, 0.08f, 0.79f, 0.07f), // C
                floatArrayOf(0.07f, 0.06f, 0.08f, 0.84f), // D
                floatArrayOf(0.81f, 0.07f, 0.06f, 0.08f)  // A
            ),
            "mat" to mutableListOf(
                floatArrayOf(0.07f, 0.78f, 0.08f, 0.06f), // B
                floatArrayOf(0.06f, 0.07f, 0.81f, 0.08f), // C
                floatArrayOf(0.08f, 0.06f, 0.07f, 0.80f), // D
                floatArrayOf(0.83f, 0.07f, 0.06f, 0.07f), // A
                floatArrayOf(0.07f, 0.79f, 0.08f, 0.06f)  // B
            )
        )

        // Kare 1: Türkçe S1'de şiddetli parlama (0.80 -> 0.14'e düşmüş!)
        val f1 = baseScores().apply { this["turkce"]!![0][0] = 0.14f }
        // Kare 2: Türkçe S3'te parlama + S2 D şıkkında tek karelik gölge/gürültü sıçraması (0.06 -> 0.55!)
        val f2 = baseScores().apply {
            this["turkce"]!![2][2] = 0.12f
            this["turkce"]!![1][3] = 0.55f
        }
        // Kare 3: Mat S4'te parlama (0.83 -> 0.15!)
        val f3 = baseScores().apply { this["mat"]!![3][0] = 0.15f }

        fuser.addFrameAndFuse(OpticalLiveFrameSnapshot(1000L, "id_stu1", "A", f1, 0.86f))
        fuser.addFrameAndFuse(OpticalLiveFrameSnapshot(1200L, "id_stu1", "A", f2, 0.82f))
        val fused = fuser.addFrameAndFuse(OpticalLiveFrameSnapshot(1400L, "id_stu1", "A", f3, 0.88f))

        assertEquals(3, fused.frameCount)
        val classified = OpticalOmrScannerEngine.classifyFusedBubbleScores(exam, layout, fused.fusedScoresBySubject)

        assertEquals(listOf("A", "B", "C", "D", "A"), classified.answersBySubject["turkce"])
        assertEquals(listOf("B", "C", "D", "A", "B"), classified.answersBySubject["mat"])
        assertTrue(classified.flaggedQuestions.isEmpty())
        assertTrue(OpticalOmrScannerEngine.confidencePercent(classified.averageConfidence) >= 95)
    }

    @Test
    fun duplicateSheetGuard_blocksSamePaperUntilRemovedOrSwapped() {
        val fuser = OpticalMultiFrameFuser(sheetRemovalConfirmMs = 250L)

        fuser.recordSavedSheet("id_stu_10", nowMs = 5000L)
        // Aynı kağıt hala masadayken bloklanır
        assertTrue(fuser.isDuplicateOfLastSaved("id_stu_10", nowMs = 5600L))
        // Kısa bir titreme (100ms) kilidi açmaz
        fuser.notifyCornersLost(5700L)
        fuser.notifyCornersLost(5800L)
        assertTrue(fuser.isDuplicateOfLastSaved("id_stu_10", nowMs = 5850L))

        // Farklı öğrencinin kağıdı doğrudan üzerine konulursa anında açılır
        assertFalse(fuser.isDuplicateOfLastSaved("id_stu_11", nowMs = 5900L))

        // Yeni kayıt sonrası kağıt 300ms kaldırılırsa aynı kağıt bile yeniden taranabilir
        fuser.recordSavedSheet("id_stu_11", nowMs = 6000L)
        assertTrue(fuser.isDuplicateOfLastSaved("id_stu_11", nowMs = 6100L))
        fuser.notifyCornersLost(6200L)
        fuser.notifyCornersLost(6500L) // >= 250ms kaldırıldı
        assertFalse(fuser.isDuplicateOfLastSaved("id_stu_11", nowMs = 6600L))
    }

    @Test
    fun frameDiagnostics_emitsCorrectCoachingHintsForLowLightGlareAndShadow() {
        val dark = OpticalFrameDiagnostics.fromMetrics(
            brightnessMean = 72f,
            glareFraction = 0f,
            shadowGradient = 0.1f,
            sharpnessScore = 0.5f,
            torchAlreadyEnabled = false
        )
        assertTrue(dark.suggestTorch)
        assertNotNull(dark.coachingHint)

        val glare = OpticalFrameDiagnostics.fromMetrics(
            brightnessMean = 225f,
            glareFraction = 0.22f,
            shadowGradient = 0.1f,
            sharpnessScore = 0.5f,
            antiGlareExposureActive = false
        )
        assertTrue(glare.hasGlareWarning)
        assertTrue(glare.coachingHint!!.contains("Parlama"))
    }
}
