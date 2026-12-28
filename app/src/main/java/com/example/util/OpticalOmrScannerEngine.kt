package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.Student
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
 * Serbest Açı & Mesafe Yaklaşımı (ZipGrade / Pro OMR):
 * 1) Integral görüntü (Bradley-Roth) yerel adaptif eşikleme ile koyu masa, gölge veya parlama
 *    altında dahi tüm görüntüde 4 köşe hizalama karesini (fiducials) serbestçe bulur — kağıdı
 *    ekran köşelerine %100 oturtma zorunluluğu yoktur!
 * 2) Tam-kare geometrik dörtgen eşleştirici (herhangi bir konum, mesafe, eğim ve 0°/90°/180°/270°
 *    yönelim) + 3 köşeden 4. köşe kurtarma + tam çözünürlükte alt-piksel merkez inceltmesi.
 * 3) 8 serbestlik dereceli 3x3 projektif homografi matrisiyle perspektif, eğim ve açıyı düzeltir.
 * 4) Kırmızı-baskın kanal + yerel kağıt halkası normalizasyonu sayesinde hem renkli bordo hem de
 *    siyah-beyaz lazer çıktılardaki boş baloncukları bastırıp kurşun kalem işaretlemelerini yakalar.
 * 5) Form üzerindeki QR kodu (ZXing) okuyarak sınav + öğrenci kimliğini ve dikey yönelimi otomatik çözer.
 */
object OpticalOmrScannerEngine {

    data class Point2F(val x: Float, val y: Float)

    data class DetectedCorners(
        val topLeft: Point2F,
        val topRight: Point2F,
        val bottomLeft: Point2F,
        val bottomRight: Point2F,
        val confidence: Float, // 0..1
        val isAutoDetected: Boolean,
        val sourceWidth: Int = 0,
        val sourceHeight: Int = 0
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
        val decodedStudentName: String = "",
        val decodedBooklet: String = "A",
        val hasExplicitBookletMark: Boolean = false,
        val decodedGrade: String = "",
        val decodedSection: String = "",
        val matchedRegisteredStudentId: String = "",
        val matchedByFastSchoolNo: Boolean = false,
        val answersBySubject: Map<String, List<String>> = emptyMap(),
        val flaggedQuestions: Map<String, Set<Int>> = emptyMap(),
        val averageConfidence: Float = 0f,
        val annotatedPreview: Bitmap? = null,
        val diagnostics: OpticalFrameDiagnostics? = null
    )

    data class FusedClassificationResult(
        val answersBySubject: Map<String, List<String>>,
        val flaggedQuestions: Map<String, Set<Int>>,
        val averageConfidence: Float
    )

    class LiveFrameAnalysisOutcome internal constructor(
        val result: ScanAnalysisResult,
        val rawQuestionScoresBySubject: Map<String, List<FloatArray>>,
        val homography: ProjectiveHomography,
        val layout: OpticalSheetGeometry.OpticalSheetLayout,
        private val pixelSource: OmrPixelSource
    ) {
        /**
         * Sadece kazanan karede (oto-kayıt veya inceleme açıldığında) doğrulama önizlemesini ve
         * dikey kaynak görüntüyü üretir — ara tarama karelerinde sıfır Bitmap maliyeti!
         */
        fun renderWinningVisuals(
            exam: OpticalExamDefinition,
            booklet: String,
            answersBySubject: Map<String, List<String>>,
            flaggedQuestions: Map<String, Set<Int>>
        ): Pair<Bitmap, Bitmap> {
            val preview = renderAnnotatedPreview(
                src = pixelSource,
                homography = homography,
                layout = layout,
                exam = exam,
                booklet = booklet,
                answersBySubject = answersBySubject,
                flaggedQuestions = flaggedQuestions
            )
            val sourceBmp = pixelSource.renderUprightBitmap(maxDim = 1400)
            return preview to sourceBmp
        }
    }

    internal interface OmrPixelSource {
        val width: Int
        val height: Int
        fun grayAt(x: Int, y: Int): Int
        fun redDominantAt(x: Int, y: Int): Int
        fun argbAt(x: Int, y: Int): Int
        fun renderUprightBitmap(maxDim: Int = 1400): Bitmap
    }

    internal class ArgbPixelSource(
        private val pixels: IntArray,
        override val width: Int,
        override val height: Int
    ) : OmrPixelSource {
        override fun grayAt(x: Int, y: Int): Int {
            val sx = x.coerceIn(0, width - 1)
            val sy = y.coerceIn(0, height - 1)
            return grayLuma(pixels[sy * width + sx])
        }

        override fun redDominantAt(x: Int, y: Int): Int {
            val sx = x.coerceIn(0, width - 1)
            val sy = y.coerceIn(0, height - 1)
            return redDominantLuma(pixels[sy * width + sx])
        }

        override fun argbAt(x: Int, y: Int): Int {
            val sx = x.coerceIn(0, width - 1)
            val sy = y.coerceIn(0, height - 1)
            return pixels[sy * width + sx]
        }

        override fun renderUprightBitmap(maxDim: Int): Bitmap {
            return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        }
    }

    internal class YuvUprightPixelSource(
        private val yBytes: ByteArray,
        private val uBytes: ByteArray?,
        private val vBytes: ByteArray?,
        private val rawWidth: Int,
        private val rawHeight: Int,
        private val yRowStride: Int,
        private val uvRowStride: Int,
        private val uvPixelStride: Int,
        rotationDegrees: Int
    ) : OmrPixelSource {
        private val rot: Int = ((rotationDegrees % 360) + 360) % 360
        private val safeYStride: Int = max(rawWidth, yRowStride)
        private val safeUvStride: Int = max(1, uvRowStride)
        private val safeUvPixelStride: Int = max(1, uvPixelStride)

        override val width: Int = if (rot == 90 || rot == 270) rawHeight else rawWidth
        override val height: Int = if (rot == 90 || rot == 270) rawWidth else rawHeight

        private fun mapRawX(ux: Int, uy: Int): Int = when (rot) {
            90 -> uy
            180 -> rawWidth - 1 - ux
            270 -> rawWidth - 1 - uy
            else -> ux
        }.coerceIn(0, rawWidth - 1)

        private fun mapRawY(ux: Int, uy: Int): Int = when (rot) {
            90 -> rawHeight - 1 - ux
            180 -> rawHeight - 1 - uy
            270 -> ux
            else -> uy
        }.coerceIn(0, rawHeight - 1)

        override fun grayAt(x: Int, y: Int): Int {
            val ux = x.coerceIn(0, width - 1)
            val uy = y.coerceIn(0, height - 1)
            val rx = mapRawX(ux, uy)
            val ry = mapRawY(ux, uy)
            val idx = ry * safeYStride + rx
            return if (idx in yBytes.indices) (yBytes[idx].toInt() and 0xFF) else 255
        }

        override fun redDominantAt(x: Int, y: Int): Int {
            val ux = x.coerceIn(0, width - 1)
            val uy = y.coerceIn(0, height - 1)
            val rx = mapRawX(ux, uy)
            val ry = mapRawY(ux, uy)
            val yIdx = ry * safeYStride + rx
            val yVal = if (yIdx in yBytes.indices) (yBytes[yIdx].toInt() and 0xFF) else 255
            val vPlane = vBytes ?: return yVal
            val uvIdx = (ry shr 1) * safeUvStride + (rx shr 1) * safeUvPixelStride
            if (uvIdx !in vPlane.indices) return yVal
            val vVal = (vPlane[uvIdx].toInt() and 0xFF) - 128
            // 0.70*R + 0.20*G + 0.10*B ~= Y + 0.84*(V - 128)
            return (yVal + (vVal * 84) / 100).coerceIn(0, 255)
        }

        override fun argbAt(x: Int, y: Int): Int {
            val ux = x.coerceIn(0, width - 1)
            val uy = y.coerceIn(0, height - 1)
            val rx = mapRawX(ux, uy)
            val ry = mapRawY(ux, uy)
            val yIdx = ry * safeYStride + rx
            val yVal = if (yIdx in yBytes.indices) (yBytes[yIdx].toInt() and 0xFF) else 255
            val uPlane = uBytes
            val vPlane = vBytes
            if (uPlane == null || vPlane == null) {
                return Color.rgb(yVal, yVal, yVal)
            }
            val uvIdx = (ry shr 1) * safeUvStride + (rx shr 1) * safeUvPixelStride
            val uVal = if (uvIdx in uPlane.indices) (uPlane[uvIdx].toInt() and 0xFF) - 128 else 0
            val vVal = if (uvIdx in vPlane.indices) (vPlane[uvIdx].toInt() and 0xFF) - 128 else 0
            val r = (yVal + (1402 * vVal) / 1000).coerceIn(0, 255)
            val g = (yVal - (344 * uVal + 714 * vVal) / 1000).coerceIn(0, 255)
            val b = (yVal + (1772 * uVal) / 1000).coerceIn(0, 255)
            return Color.rgb(r, g, b)
        }

        override fun renderUprightBitmap(maxDim: Int): Bitmap {
            val longSide = max(width, height).coerceAtLeast(1)
            val scale = if (longSide > maxDim) maxDim.toFloat() / longSide else 1f
            val outW = max(1, (width * scale).roundToInt())
            val outH = max(1, (height * scale).roundToInt())
            val outPixels = IntArray(outW * outH)
            for (oy in 0 until outH) {
                val uy = ((oy.toFloat() / outH) * height).toInt().coerceIn(0, height - 1)
                val rowOff = oy * outW
                for (ox in 0 until outW) {
                    val ux = ((ox.toFloat() / outW) * width).toInt().coerceIn(0, width - 1)
                    outPixels[rowOff + ox] = argbAt(ux, uy)
                }
            }
            return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
        }
    }

    data class ResolvedStudentIdentity(
        val matchedStudent: Student?,
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val gradeSectionLabel: String,
        val isClearlyIdentified: Boolean,
        val matchedByFastPath: Boolean
    )

    const val MIN_AUTO_SAVE_CONFIDENCE_PERCENT = 95

    enum class AutoSaveBlockReason {
        NONE,
        LOW_CONFIDENCE,
        UNIDENTIFIED_STUDENT
    }

    data class ExpressAutoSaveDecision(
        val shouldAutoSave: Boolean,
        val confidencePercent: Int,
        val blockReason: AutoSaveBlockReason
    )

    fun confidencePercent(averageConfidence: Float): Int =
        (averageConfidence.coerceIn(0f, 1f) * 100f).roundToInt()

    fun meetsAutoSaveConfidenceThreshold(averageConfidence: Float): Boolean =
        confidencePercent(averageConfidence) >= MIN_AUTO_SAVE_CONFIDENCE_PERCENT

    fun evaluateExpressAutoSave(
        isAnswerKeyMode: Boolean,
        expressAutoSaveEnabled: Boolean,
        averageConfidence: Float,
        isStudentClearlyIdentified: Boolean
    ): ExpressAutoSaveDecision {
        val confPct = confidencePercent(averageConfidence)
        if (isAnswerKeyMode || !expressAutoSaveEnabled) {
            return ExpressAutoSaveDecision(
                shouldAutoSave = false,
                confidencePercent = confPct,
                blockReason = AutoSaveBlockReason.NONE
            )
        }
        if (!isStudentClearlyIdentified) {
            return ExpressAutoSaveDecision(
                shouldAutoSave = false,
                confidencePercent = confPct,
                blockReason = AutoSaveBlockReason.UNIDENTIFIED_STUDENT
            )
        }
        if (confPct < MIN_AUTO_SAVE_CONFIDENCE_PERCENT) {
            return ExpressAutoSaveDecision(
                shouldAutoSave = false,
                confidencePercent = confPct,
                blockReason = AutoSaveBlockReason.LOW_CONFIDENCE
            )
        }
        return ExpressAutoSaveDecision(
            shouldAutoSave = true,
            confidencePercent = confPct,
            blockReason = AutoSaveBlockReason.NONE
        )
    }

    fun normalizeSchoolNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return digits.trimStart('0').ifEmpty { "0" }
    }

    /**
     * Sınıf listesinde öğrenci ID veya normalize edilmiş Okul Numarası ile kayıtlı öğrenciyi bulur.
     */
    fun findRegisteredStudent(
        students: List<Student>,
        studentId: String = "",
        studentNumber: String = ""
    ): Student? {
        val cleanId = studentId.trim()
        if (cleanId.isNotBlank()) {
            students.firstOrNull { it.id == cleanId }?.let { return it }
        }
        val normNo = normalizeSchoolNumber(studentNumber)
        if (normNo.isNotBlank()) {
            students.firstOrNull { normalizeSchoolNumber(it.studentNumber) == normNo }?.let { return it }
        }
        return null
    }

    /**
     * Kaydedilmiş veya düzenlenmekte olan bir optik sonucu sınıf listesiyle eşleştirerek
     * okul numarası kayıtlı olan öğrencinin Ad Soyad, Okul No, Şube ve ID bilgilerini otomatik tamamlar.
     */
    fun enrichResultWithRoster(
        result: com.example.data.model.OpticalStudentScanResult,
        students: List<Student>,
        defaultGradeSection: String
    ): com.example.data.model.OpticalStudentScanResult {
        val matched = findRegisteredStudent(
            students = students,
            studentId = result.studentId,
            studentNumber = result.studentNumber
        ) ?: return result

        val canonicalId = if (result.examId.isNotBlank()) "${result.examId}_${matched.id}" else result.id
        val resolvedNumber = matched.studentNumber.trim().ifBlank { result.studentNumber.trim() }
        val resolvedSection = defaultGradeSection.trim().ifBlank { result.gradeSectionLabel.trim() }
        return result.copy(
            id = canonicalId,
            studentId = matched.id,
            studentName = matched.fullName.trim().ifBlank { result.studentName },
            studentNumber = resolvedNumber,
            gradeSectionLabel = resolvedSection
        )
    }

    /**
     * Okunan optik formdan öğrenci kimliğini tek merkezden çözer:
     * 1) QR öğrenci ID veya Okul No ile kayıtlı sınıf listesinde anında eşleşir (en hızlı yol).
     * 2) Kayıtlı değilse kağıttan okunan Adı Soyadı + Okul No + Sınıf/Şube bilgilerini birleştirir.
     * 3) Kime ait olduğu belli olmayan (hem listede eşleşmeyen hem adı/numarası eksik) kağıtlar için
     *    `isClearlyIdentified = false` döner — otomatik analize ASLA kaydedilmez!
     */
    fun resolveStudentIdentityFromScan(
        scan: ScanAnalysisResult,
        students: List<Student>,
        defaultGradeSection: String
    ): ResolvedStudentIdentity {
        val qrStudentId = scan.qrPayload?.studentId.orEmpty().trim()
        val normNo = normalizeSchoolNumber(scan.decodedSchoolNumber)
        val matched = findRegisteredStudent(
            students = students,
            studentId = qrStudentId,
            studentNumber = normNo
        )
        if (matched != null) {
            return ResolvedStudentIdentity(
                matchedStudent = matched,
                studentId = matched.id,
                studentName = matched.fullName,
                studentNumber = matched.studentNumber.ifBlank { normNo },
                gradeSectionLabel = defaultGradeSection,
                isClearlyIdentified = true,
                matchedByFastPath = true
            )
        }

        // Kayıtlı olmayan / başka şube öğrenci: kağıttan okunan Ad-Soyad, Okul No ve Sınıf/Şube kullanılır
        val cleanName = scan.decodedStudentName.trim()
        val decodedSec = when {
            scan.decodedGrade.isNotBlank() && scan.decodedSection.isNotBlank() ->
                "${scan.decodedGrade}/${scan.decodedSection}"
            scan.decodedGrade.isNotBlank() -> "${scan.decodedGrade}. Sınıf"
            else -> defaultGradeSection
        }
        // Harici öğrenci ancak Ad-Soyad + Okul No birlikte okunabildiyse tanımlı sayılır
        val hasClearGuestIdentity = cleanName.length >= 3 && normNo.isNotBlank()
        return ResolvedStudentIdentity(
            matchedStudent = null,
            studentId = "",
            studentName = cleanName,
            studentNumber = normNo,
            gradeSectionLabel = decodedSec,
            isClearlyIdentified = hasClearGuestIdentity,
            matchedByFastPath = false
        )
    }

    private data class FiducialCandidate(
        val x: Float,
        val y: Float,
        val size: Float,
        val score: Float,
        val isStrongBullseye: Boolean
    )

    /**
     * İki ardışık canlı kamera karesinde yakalanan 4 köşenin kararlı (titremesiz) olup olmadığını ölçer.
     */
    fun areCornersStable(
        prev: DetectedCorners,
        curr: DetectedCorners,
        frameWidth: Int,
        frameHeight: Int,
        maxDriftRatio: Float = 0.028f
    ): Boolean {
        val diag = hypot(frameWidth.toFloat(), frameHeight.toFloat()).coerceAtLeast(1f)
        val maxDrift = diag * maxDriftRatio
        val dTl = hypot(curr.topLeft.x - prev.topLeft.x, curr.topLeft.y - prev.topLeft.y)
        val dTr = hypot(curr.topRight.x - prev.topRight.x, curr.topRight.y - prev.topRight.y)
        val dBl = hypot(curr.bottomLeft.x - prev.bottomLeft.x, curr.bottomLeft.y - prev.bottomLeft.y)
        val dBr = hypot(curr.bottomRight.x - prev.bottomRight.x, curr.bottomRight.y - prev.bottomRight.y)
        return dTl <= maxDrift && dTr <= maxDrift && dBl <= maxDrift && dBr <= maxDrift
    }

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
             * kısmi pivotlu Gauss-Jordan eliminasyonu ile tam olarak çözer.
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
     * [manualCorners] verilmezse tüm görüntüde serbest açı/mesafe 4 köşe tespiti uygular.
     */
    fun analyzeBitmap(
        bitmap: Bitmap,
        exam: OpticalExamDefinition,
        manualCorners: DetectedCorners? = null,
        generatePreview: Boolean = true,
        registeredStudents: List<Student> = emptyList()
    ): ScanAnalysisResult {
        if (bitmap.width < 120 || bitmap.height < 120) {
            return ScanAnalysisResult(false, "Görüntü çözünürlüğü çok düşük. Lütfen daha net çekin.", null)
        }

        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val src = ArgbPixelSource(pixels, w, h)
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val expectedAspect = layout.frameW / layout.frameH

        val rawCorners = manualCorners ?: detectFourFiducialsFromPixels(
            pixels = pixels,
            width = w,
            height = h,
            expectedAspectRatio = expectedAspect
        )
        if (rawCorners == null) {
            return ScanAnalysisResult(
                success = false,
                message = "4 köşe karesi otomatik yakalanamadı. Köşeleri elle işaretleyip okuyabilirsiniz.",
                corners = null
            )
        }

        val outcome = analyzePixelSourceInternal(
            src = src,
            rawCorners = rawCorners,
            isManualCorners = manualCorners != null,
            exam = exam,
            layout = layout,
            registeredStudents = registeredStudents,
            generatePreview = generatePreview,
            torchAlreadyEnabled = false,
            antiGlareExposureActive = false
        )
        return outcome?.result ?: ScanAnalysisResult(
            success = false,
            message = "Perspektif hizalaması çözümlenemedi. Formu biraz daha düz tutun.",
            corners = rawCorners
        )
    }

    /**
     * Canlı CameraX `YUV_420_888` karesini diske yazmadan ve tam RGB dönüşümü yapmadan doğrudan
     * bellek içinde (~15-25ms) yüksek doğrulukla okur. Eller-serbest sürekli otomatik tarama ve
     * çoklu-kare parlama giderme füzyonunun temel motorudur.
     */
    fun analyzeLiveYuvFrame(
        yBytes: ByteArray,
        uBytes: ByteArray?,
        vBytes: ByteArray?,
        width: Int,
        height: Int,
        yRowStride: Int,
        uvRowStride: Int,
        uvPixelStride: Int,
        rotationDegrees: Int,
        detectedCorners: DetectedCorners,
        exam: OpticalExamDefinition,
        registeredStudents: List<Student> = emptyList(),
        torchAlreadyEnabled: Boolean = false,
        antiGlareExposureActive: Boolean = false
    ): LiveFrameAnalysisOutcome? {
        if (width < 120 || height < 120) return null
        val src = YuvUprightPixelSource(
            yBytes = yBytes,
            uBytes = uBytes,
            vBytes = vBytes,
            rawWidth = width,
            rawHeight = height,
            yRowStride = yRowStride,
            uvRowStride = uvRowStride,
            uvPixelStride = uvPixelStride,
            rotationDegrees = rotationDegrees
        )
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val approxPaperW = hypot(
            detectedCorners.topRight.x - detectedCorners.topLeft.x,
            detectedCorners.topRight.y - detectedCorners.topLeft.y
        )
        val refineRadius = (approxPaperW * 0.026f).roundToInt().coerceIn(6, 30)
        val refinedCorners = detectedCorners.copy(
            topLeft = refineCornerCentroidOnSource(src, detectedCorners.topLeft, refineRadius),
            topRight = refineCornerCentroidOnSource(src, detectedCorners.topRight, refineRadius),
            bottomLeft = refineCornerCentroidOnSource(src, detectedCorners.bottomLeft, refineRadius),
            bottomRight = refineCornerCentroidOnSource(src, detectedCorners.bottomRight, refineRadius),
            sourceWidth = src.width,
            sourceHeight = src.height
        )
        return analyzePixelSourceInternal(
            src = src,
            rawCorners = refinedCorners,
            isManualCorners = false,
            exam = exam,
            layout = layout,
            registeredStudents = registeredStudents,
            generatePreview = false,
            torchAlreadyEnabled = torchAlreadyEnabled,
            antiGlareExposureActive = antiGlareExposureActive
        )
    }

    /**
     * Çoklu kare füzyonundan (OpticalMultiFrameFuser) gelen birleştirilmiş ham koyuluk skorlarını
     * motorun standart eşikleriyle sınıflandırarak birleşik cevapları ve güven yüzdesini üretir.
     */
    fun classifyFusedBubbleScores(
        exam: OpticalExamDefinition,
        layout: OpticalSheetGeometry.OpticalSheetLayout,
        fusedScoresBySubject: Map<String, List<FloatArray>>
    ): FusedClassificationResult {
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
                val scoreArr = fusedScoresBySubject[row.subjectId]?.getOrNull(row.questionIndex)
                val metrics = if (scoreArr != null && scoreArr.size == row.bubbles.size) {
                    row.bubbles.mapIndexed { idx, b -> BubbleReadMetric(b.label, scoreArr[idx]) }
                } else {
                    row.bubbles.map { BubbleReadMetric(it.label, 0f) }
                }
                val (choice, confFlag) = classifyMetricsList(metrics)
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
        return FusedClassificationResult(
            answersBySubject = answersBySubject.mapValues { it.value.toList() },
            flaggedQuestions = flaggedBySubject.filterValues { it.isNotEmpty() }.mapValues { it.value.toSet() },
            averageConfidence = avgConf
        )
    }

    private fun analyzePixelSourceInternal(
        src: OmrPixelSource,
        rawCorners: DetectedCorners,
        isManualCorners: Boolean,
        exam: OpticalExamDefinition,
        layout: OpticalSheetGeometry.OpticalSheetLayout,
        registeredStudents: List<Student>,
        generatePreview: Boolean,
        torchAlreadyEnabled: Boolean,
        antiGlareExposureActive: Boolean
    ): LiveFrameAnalysisOutcome? {
        // Otomatik tespitte 0°/90°/180°/270° yönelimini (kağıt ters/yan tutulsa bile) otomatik doğrula
        val (corners, homography, qrDecoded) = if (isManualCorners) {
            val hManual = ProjectiveHomography.fromUnitSquareToQuad(
                rawCorners.topLeft,
                rawCorners.topRight,
                rawCorners.bottomLeft,
                rawCorners.bottomRight
            ) ?: return null
            val qr = tryDecodeFormQr(src, hManual, layout)
            Triple(rawCorners, hManual, qr)
        } else {
            resolveBestOrientation(src, rawCorners, layout) ?: return null
        }

        // Canlı ortam kalitesi (parlama / karanlık / gölge / bulanıklık) teşhisi
        val diagnostics = computeSheetDiagnostics(
            src = src,
            homography = homography,
            torchAlreadyEnabled = torchAlreadyEnabled,
            antiGlareExposureActive = antiGlareExposureActive
        )

        // 2. HIZLI TANIMLAMA: Önce QR ve Okul Numarası (4 sütun x 10 rakam) okunur
        val schoolDigits = StringBuilder()
        layout.okulNoBubblesByDigit.forEach { digitCol ->
            val (choice, _) = classifyBubbleGroup(src, homography, digitCol, enableMicroAlign = true)
            if (choice.length == 1 && choice[0].isDigit()) {
                schoolDigits.append(choice)
            }
        }
        val decodedNo = normalizeSchoolNumber(schoolDigits.toString())
        val finalNo = normalizeSchoolNumber(qrDecoded?.studentNumber.orEmpty()).ifBlank { decodedNo }

        // Okul no veya QR ile sınıf listesinde kayıtlı öğrenci varsa 580 baloncuklu isim ızgarasını ATLA!
        val fastMatchedStudent = registeredStudents.firstOrNull { st ->
            val qrId = qrDecoded?.studentId.orEmpty()
            (qrId.isNotBlank() && st.id == qrId) ||
                (finalNo.isNotBlank() && normalizeSchoolNumber(st.studentNumber) == finalNo)
        }

        // 3. Kayıtlı öğrenci BULUNAMADIYSA: Sınıf, Şube ve Adı Soyadı baloncuklarını tam oku
        val gradeChoice: String
        val sectionChoice: String
        val decodedName: String
        if (fastMatchedStudent != null) {
            gradeChoice = ""
            sectionChoice = ""
            decodedName = fastMatchedStudent.fullName
        } else {
            gradeChoice = if (layout.gradeBubbles.isNotEmpty()) {
                classifyBubbleGroup(src, homography, layout.gradeBubbles, enableMicroAlign = true).first
            } else ""
            sectionChoice = if (layout.sectionBubbles.isNotEmpty()) {
                classifyBubbleGroup(src, homography, layout.sectionBubbles, enableMicroAlign = true).first
            } else ""
            decodedName = if (layout.nameBubblesByCol.isNotEmpty()) {
                decodeNameBubbles(src, homography, layout.nameBubblesByCol)
            } else ""
        }

        // 4. Kitapçık Türü
        val hasExplicitBookletMark: Boolean
        val decodedBooklet = if (exam.bookletLetters.size == 1) {
            hasExplicitBookletMark = true
            exam.bookletLetters.first()
        } else {
            val (bChoice, _) = classifyBubbleGroup(src, homography, layout.bookletBubbles, enableMicroAlign = true)
            hasExplicitBookletMark = bChoice in exam.bookletLetters
            if (bChoice in exam.bookletLetters) bChoice else "A"
        }

        // 5. Tüm Derslerin Cevap Baloncukları (parlama-trim + 4-kadran gölge dengeleme + kırışıklık mikro-hizalama)
        val answersBySubject = linkedMapOf<String, MutableList<String>>()
        val flaggedBySubject = linkedMapOf<String, MutableSet<Int>>()
        val rawScoresBySubject = linkedMapOf<String, MutableList<FloatArray>>()
        exam.subjects.forEach { s ->
            answersBySubject[s.id] = MutableList(s.questionCount) { "" }
            flaggedBySubject[s.id] = linkedSetOf()
            rawScoresBySubject[s.id] = MutableList(s.questionCount) { FloatArray(exam.choiceLetters.size) }
        }

        var confidenceSum = 0f
        var questionCounter = 0

        layout.answerColumns.forEach { col ->
            col.rows.forEach { row ->
                val (metrics, classification) = measureAndClassifyBubbleGroup(
                    src = src,
                    homography = homography,
                    bubbles = row.bubbles,
                    enableMicroAlign = true
                )
                val (choice, confFlag) = classification
                val list = answersBySubject[row.subjectId]
                if (list != null && row.questionIndex in list.indices) {
                    list[row.questionIndex] = choice
                }
                val rawList = rawScoresBySubject[row.subjectId]
                if (rawList != null && row.questionIndex in rawList.indices) {
                    rawList[row.questionIndex] = FloatArray(metrics.size) { idx -> metrics[idx].score }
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
        val cleanRawScores = rawScoresBySubject.mapValues { it.value.toList() }

        val preview = if (generatePreview) {
            renderAnnotatedPreview(
                src = src,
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

        val confPct = confidencePercent(avgConf)
        val isHighAccuracy = confPct >= MIN_AUTO_SAVE_CONFIDENCE_PERCENT
        val flaggedTotal = cleanFlagged.values.sumOf { it.size }
        val msg = when {
            !isHighAccuracy && flaggedTotal > 0 ->
                "Okuma doğruluğu %$confPct (%$MIN_AUTO_SAVE_CONFIDENCE_PERCENT altında, $flaggedTotal şüpheli soru var) — kontrol edin."
            !isHighAccuracy ->
                "Okuma doğruluğu %$confPct (%$MIN_AUTO_SAVE_CONFIDENCE_PERCENT sınırının altında) — lütfen cevapları kontrol edin."
            fastMatchedStudent != null && flaggedTotal == 0 ->
                "${fastMatchedStudent.fullName} (No: $finalNo) hızlı tanımlandı."
            flaggedTotal == 0 ->
                "Optik form yüksek doğrulukla okundu."
            else ->
                "Optik form okundu ($flaggedTotal şüpheli/çift işaretli soru kontrol için vurgulandı)."
        }

        val result = ScanAnalysisResult(
            success = true,
            message = msg,
            corners = corners,
            qrPayload = qrDecoded,
            decodedSchoolNumber = finalNo,
            decodedStudentName = decodedName,
            decodedBooklet = decodedBooklet,
            hasExplicitBookletMark = hasExplicitBookletMark,
            decodedGrade = gradeChoice,
            decodedSection = sectionChoice,
            matchedRegisteredStudentId = fastMatchedStudent?.id.orEmpty(),
            matchedByFastSchoolNo = fastMatchedStudent != null,
            answersBySubject = cleanAnswers,
            flaggedQuestions = cleanFlagged,
            averageConfidence = avgConf,
            annotatedPreview = preview,
            diagnostics = diagnostics
        )

        return LiveFrameAnalysisOutcome(
            result = result,
            rawQuestionScoresBySubject = cleanRawScores,
            homography = homography,
            layout = layout,
            pixelSource = src
        )
    }

    /**
     * Form bölgesi üzerinde hızlı bir 12x12 örnekleme ile parlama, karanlık, yönlü gölge gradyanı
     * ve görüntü keskinliğini ölçer (< 0.4ms).
     */
    private fun computeSheetDiagnostics(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        torchAlreadyEnabled: Boolean,
        antiGlareExposureActive: Boolean
    ): OpticalFrameDiagnostics {
        val grid = 12
        var sumBright = 0f
        var count = 0
        var glareHits = 0
        val quadSums = FloatArray(4)
        val quadCounts = IntArray(4)
        var edgeSum = 0f
        var edgeCount = 0

        for (iy in 0 until grid) {
            val v = 0.08f + (iy.toFloat() / (grid - 1)) * 0.84f
            for (ix in 0 until grid) {
                val u = 0.08f + (ix.toFloat() / (grid - 1)) * 0.84f
                val pt = homography.map(u, v)
                val px = pt.x.roundToInt().coerceIn(2, src.width - 3)
                val py = pt.y.roundToInt().coerceIn(2, src.height - 3)
                val c = src.grayAt(px, py)
                sumBright += c
                count++

                val qIdx = (if (iy >= grid / 2) 2 else 0) + (if (ix >= grid / 2) 1 else 0)
                quadSums[qIdx] += c
                quadCounts[qIdx]++

                // Yerel keskinlik (yatay + dikey gradyan)
                val gx = abs(src.grayAt(px + 2, py) - src.grayAt(px - 2, py))
                val gy = abs(src.grayAt(px, py + 2) - src.grayAt(px, py - 2))
                val grad = max(gx, gy)
                if (grad >= 18) {
                    edgeSum += grad
                    edgeCount++
                }
                // Parlama tespiti: aşırı doygun (>=246) nokta ve etrafındaki yerel kontrast
                if (c >= 246) {
                    glareHits++
                }
            }
        }
        if (count == 0) return OpticalFrameDiagnostics()

        val meanBright = sumBright / count
        val quadMeans = FloatArray(4) { i ->
            if (quadCounts[i] > 0) quadSums[i] / quadCounts[i] else meanBright
        }
        val maxQuad = quadMeans.max()
        val minQuad = quadMeans.min()
        val shadowGradient = ((maxQuad - minQuad) / max(120f, maxQuad)).coerceIn(0f, 1f)

        // Tüm kağıt saf beyaz (sentetik/çok iyi pozlanmış) değilse aşırı doygun bölgeleri parlama say
        val rawHighRatio = glareHits.toFloat() / count
        val glareFraction = if (rawHighRatio > 0.65f && shadowGradient < 0.08f) {
            // Saf beyaz sentetik/stüdyo görüntüsü -> gerçek lokal parlama değil
            0f
        } else if (meanBright >= 215f && rawHighRatio >= 0.14f) {
            rawHighRatio
        } else if (rawHighRatio >= 0.14f && shadowGradient >= 0.12f) {
            rawHighRatio
        } else {
            0f
        }

        val sharpness = if (edgeCount > 0) {
            ((edgeSum / edgeCount) / 90f).coerceIn(0f, 1f)
        } else {
            0.25f
        }

        return OpticalFrameDiagnostics.fromMetrics(
            brightnessMean = meanBright,
            glareFraction = glareFraction,
            shadowGradient = shadowGradient,
            sharpnessScore = sharpness,
            torchAlreadyEnabled = torchAlreadyEnabled,
            antiGlareExposureActive = antiGlareExposureActive
        )
    }

    /**
     * Kayıtlı olmayan öğrenciler için 20 sütun x 29 Türkçe harf Adı Soyadı ızgarasını okur.
     * Harfler arasındaki boş sütunları tek boşluğa çevirir.
     */
    private fun decodeNameBubbles(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        nameCols: List<List<OpticalSheetGeometry.BubbleSpec>>
    ): String {
        val sb = StringBuilder()
        var pendingSpace = false
        nameCols.forEach { col ->
            val (letter, _) = classifyBubbleGroup(src, homography, col, enableMicroAlign = false)
            if (letter.length == 1 && letter != OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN) {
                if (pendingSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                }
                sb.append(letter)
                pendingSpace = false
            } else if (sb.isNotEmpty()) {
                pendingSpace = true
            }
        }
        return sb.toString().trim()
    }

    /**
     * Form kağıdı yan (90°/270°) veya ters (180°) çekilmiş olsa bile:
     * 1) En-boy oranını sınav şablonuyla eşleştirerek 2 olası yönelime (0° vs 180°) indirir.
     * 2) Sağ üstteki QR kodu çözerek veya QR/başlık yoğunluğunu ölçerek kesin dikey yönelimi seçer.
     */
    private fun resolveBestOrientation(
        src: OmrPixelSource,
        raw: DetectedCorners,
        layout: OpticalSheetGeometry.OpticalSheetLayout
    ): Triple<DetectedCorners, ProjectiveHomography, OpticalSheetGeometry.DecodedFormQr?>? {
        val targetAspect = layout.frameW / layout.frameH
        val rotations = listOf(
            // 0°
            raw,
            // 90° CW
            raw.copy(
                topLeft = raw.bottomLeft,
                topRight = raw.topLeft,
                bottomRight = raw.topRight,
                bottomLeft = raw.bottomRight
            ),
            // 180°
            raw.copy(
                topLeft = raw.bottomRight,
                topRight = raw.bottomLeft,
                bottomRight = raw.topLeft,
                bottomLeft = raw.topRight
            ),
            // 270° CW
            raw.copy(
                topLeft = raw.topRight,
                topRight = raw.bottomRight,
                bottomRight = raw.bottomLeft,
                bottomLeft = raw.topLeft
            )
        )

        // Form en-boy oranına uyan en iyi 2 yönelimi seç (0° ve 180° çifti)
        val sortedByAspect = rotations.sortedBy { c ->
            val avgW = (hypot(c.topRight.x - c.topLeft.x, c.topRight.y - c.topLeft.y) +
                hypot(c.bottomRight.x - c.bottomLeft.x, c.bottomRight.y - c.bottomLeft.y)) * 0.5f
            val avgH = (hypot(c.bottomLeft.x - c.topLeft.x, c.bottomLeft.y - c.topLeft.y) +
                hypot(c.bottomRight.x - c.topRight.x, c.bottomRight.y - c.topRight.y)) * 0.5f
            val aspect = avgW / avgH.coerceAtLeast(1f)
            abs(aspect - targetAspect) / targetAspect
        }.take(2)

        var bestFallback: Triple<DetectedCorners, ProjectiveHomography, Float>? = null
        for (cand in sortedByAspect) {
            val hom = ProjectiveHomography.fromUnitSquareToQuad(
                cand.topLeft,
                cand.topRight,
                cand.bottomLeft,
                cand.bottomRight
            ) ?: continue
            val qr = tryDecodeFormQr(src, hom, layout)
            if (qr != null) {
                return Triple(cand, hom, qr)
            }
            // QR okunamazsa sağ üstteki QR bölgesinin koyu piksel/kontrast yoğunluğunu ölç
            val qrRegionScore = measureQrRegionInkScore(src, hom, layout)
            if (bestFallback == null || qrRegionScore > bestFallback.third) {
                bestFallback = Triple(cand, hom, qrRegionScore)
            }
        }
        val chosen = bestFallback ?: return null
        return Triple(chosen.first, chosen.second, null)
    }

    private fun measureQrRegionInkScore(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        layout: OpticalSheetGeometry.OpticalSheetLayout
    ): Float {
        val qrRect = layout.qrRect
        val u1 = (qrRect.left - layout.frameLeft) / layout.frameW
        val v1 = (qrRect.top - layout.frameTop) / layout.frameH
        val u2 = (qrRect.right - layout.frameLeft) / layout.frameW
        val v2 = (qrRect.bottom - layout.frameTop) / layout.frameH
        var darkCount = 0
        var total = 0
        val steps = 16
        for (iy in 0 until steps) {
            val v = v1 + (iy.toFloat() / (steps - 1)) * (v2 - v1)
            for (ix in 0 until steps) {
                val u = u1 + (ix.toFloat() / (steps - 1)) * (u2 - u1)
                val pt = homography.map(u, v)
                val px = pt.x.roundToInt().coerceIn(0, src.width - 1)
                val py = pt.y.roundToInt().coerceIn(0, src.height - 1)
                val luma = src.grayAt(px, py)
                if (luma < 130) darkCount++
                total++
            }
        }
        return if (total > 0) darkCount.toFloat() / total else 0f
    }

    /**
     * Canlı kamera akışı (CameraX ImageAnalysis Y-plane) için yüksek hızlı serbest-açı 4-köşe tespiti.
     *
     * [rowStride] ve [rotationDegrees] parametreleri Samsung/Pixel cihazlardaki satır hizalama
     * kaymasını ve 90° sensör dönüşünü tam olarak düzeltir; dönen köşe koordinatları dikey
     * (ekranda görünen) koordinat sistemindedir (`sourceWidth` x `sourceHeight`).
     */
    fun detectFourFiducialsFromLuma(
        luma: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int = width,
        rotationDegrees: Int = 0,
        expectedAspectRatio: Float? = null
    ): DetectedCorners? {
        if (width < 120 || height < 120) return null
        val safeStride = max(width, rowStride)
        val neededBytes = (height - 1) * safeStride + width
        if (luma.size < neededBytes) return null

        val rot = ((rotationDegrees % 360) + 360) % 360
        val uprightW = if (rot == 90 || rot == 270) height else width
        val uprightH = if (rot == 90 || rot == 270) width else height

        val shortSide = min(uprightW, uprightH)
        val step = max(1, (shortSide / 440f).roundToInt().coerceAtLeast(1))
        val sw = uprightW / step
        val sh = uprightH / step
        if (sw < 80 || sh < 80) return null

        val gray = IntArray(sw * sh)
        for (uy in 0 until sh) {
            val origUy = uy * step
            val dstRow = uy * sw
            for (ux in 0 until sw) {
                val origUx = ux * step
                val srcX: Int
                val srcY: Int
                when (rot) {
                    90 -> {
                        srcX = origUy
                        srcY = height - 1 - origUx
                    }
                    180 -> {
                        srcX = width - 1 - origUx
                        srcY = height - 1 - origUy
                    }
                    270 -> {
                        srcX = width - 1 - origUy
                        srcY = origUx
                    }
                    else -> {
                        srcX = origUx
                        srcY = origUy
                    }
                }
                val idx = srcY * safeStride + srcX
                gray[dstRow + ux] = if (idx in luma.indices) (luma[idx].toInt() and 0xFF) else 255
            }
        }

        val small = detectFourFiducialsOnGray(gray, sw, sh, expectedAspectRatio) ?: return null
        val scale = step.toFloat()
        return DetectedCorners(
            topLeft = Point2F(small.topLeft.x * scale, small.topLeft.y * scale),
            topRight = Point2F(small.topRight.x * scale, small.topRight.y * scale),
            bottomLeft = Point2F(small.bottomLeft.x * scale, small.bottomLeft.y * scale),
            bottomRight = Point2F(small.bottomRight.x * scale, small.bottomRight.y * scale),
            confidence = small.confidence,
            isAutoDetected = true,
            sourceWidth = uprightW,
            sourceHeight = uprightH
        )
    }

    /**
     * Fotoğraf / yakalanan Bitmap piksellerinden serbest-açı 4-köşe tespiti + tam çözünürlükte
     * alt-piksel merkez inceltmesi.
     */
    fun detectFourFiducialsFromPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        expectedAspectRatio: Float? = null
    ): DetectedCorners? {
        if (width < 120 || height < 120 || pixels.size < width * height) return null
        val shortSide = min(width, height)
        val step = max(1, (shortSide / 560f).roundToInt().coerceAtLeast(1))
        val sw = width / step
        val sh = height / step
        if (sw < 80 || sh < 80) return null

        val gray = IntArray(sw * sh)
        for (y in 0 until sh) {
            val srcRow = y * step * width
            val dstRow = y * sw
            for (x in 0 until sw) {
                gray[dstRow + x] = grayLuma(pixels[srcRow + x * step])
            }
        }
        val small = detectFourFiducialsOnGray(gray, sw, sh, expectedAspectRatio) ?: return null
        val scale = step.toFloat()

        val rawTl = Point2F(small.topLeft.x * scale, small.topLeft.y * scale)
        val rawTr = Point2F(small.topRight.x * scale, small.topRight.y * scale)
        val rawBl = Point2F(small.bottomLeft.x * scale, small.bottomLeft.y * scale)
        val rawBr = Point2F(small.bottomRight.x * scale, small.bottomRight.y * scale)

        val approxPaperW = hypot(rawTr.x - rawTl.x, rawTr.y - rawTl.y)
        val refineRadius = (approxPaperW * 0.028f).roundToInt().coerceIn(8, 36)

        return DetectedCorners(
            topLeft = refineCornerCentroidOnPixels(pixels, width, height, rawTl, refineRadius),
            topRight = refineCornerCentroidOnPixels(pixels, width, height, rawTr, refineRadius),
            bottomLeft = refineCornerCentroidOnPixels(pixels, width, height, rawBl, refineRadius),
            bottomRight = refineCornerCentroidOnPixels(pixels, width, height, rawBr, refineRadius),
            confidence = small.confidence,
            isAutoDetected = true,
            sourceWidth = width,
            sourceHeight = height
        )
    }

    /**
     * Tam çözünürlüklü piksel dizisinde tespit edilen köşe karesinin koyu çerçeve ağırlık merkezini
     * alt-piksel hassasiyetiyle (< 0.3 px) inceltir.
     */
    private fun refineCornerCentroidOnSource(
        src: OmrPixelSource,
        approx: Point2F,
        radius: Int
    ): Point2F {
        val w = src.width
        val h = src.height
        val safeR = radius.coerceAtMost(((min(w, h) - 2) / 2).coerceAtLeast(1)).coerceAtLeast(1)
        val cx = approx.x.roundToInt().coerceIn(safeR, w - 1 - safeR)
        val cy = approx.y.roundToInt().coerceIn(safeR, h - 1 - safeR)
        var minL = 255
        var maxL = 0
        for (dy in -safeR..safeR step 2) {
            for (dx in -safeR..safeR step 2) {
                val l = src.grayAt(cx + dx, cy + dy)
                if (l < minL) minL = l
                if (l > maxL) maxL = l
            }
        }
        if (maxL - minL < 30) return approx
        val thresh = minL + ((maxL - minL) * 0.42f).toInt()
        var sumX = 0.0
        var sumY = 0.0
        var sumW = 0.0
        for (dy in -safeR..safeR) {
            val py = cy + dy
            for (dx in -safeR..safeR) {
                val px = cx + dx
                val l = src.grayAt(px, py)
                if (l <= thresh) {
                    val weight = (thresh - l + 1).toDouble()
                    sumX += px * weight
                    sumY += py * weight
                    sumW += weight
                }
            }
        }
        if (sumW < 8.0) return approx
        val refinedX = (sumX / sumW).toFloat()
        val refinedY = (sumY / sumW).toFloat()
        return if (hypot(refinedX - approx.x, refinedY - approx.y) <= safeR * 0.65f) {
            Point2F(refinedX, refinedY)
        } else {
            approx
        }
    }

    private fun refineCornerCentroidOnPixels(
        pixels: IntArray,
        w: Int,
        h: Int,
        approx: Point2F,
        radius: Int
    ): Point2F = refineCornerCentroidOnSource(ArgbPixelSource(pixels, w, h), approx, radius)

    /**
     * TÜM görüntüde yerel adaptif eşikleme (integral image) + bağlı bileşen analizi +
     * serbest açı/mesafe geometrik dörtgen eşleştirici ile 4 köşe işaretini bulur.
     */
    internal fun detectFourFiducialsOnGray(
        gray: IntArray,
        w: Int,
        h: Int,
        expectedAspectRatio: Float? = null
    ): DetectedCorners? {
        // 1. Integral Görüntü (O(w*h))
        val iw = w + 1
        val integral = LongArray(iw * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0L
            val srcOff = y * w
            val curRow = (y + 1) * iw
            val prevRow = y * iw
            for (x in 0 until w) {
                rowSum += gray[srcOff + x]
                integral[curRow + x + 1] = integral[prevRow + x + 1] + rowSum
            }
        }

        // 2. Yerel adaptif ikilileştirme (Bradley-Roth) — koyu masa, gölge ve parlama bağışık!
        val shortSide = min(w, h)
        val winR = max(7, shortSide / 24)
        val darkMask = BooleanArray(w * h)
        for (y in 0 until h) {
            val y1 = max(0, y - winR)
            val y2 = min(h - 1, y + winR)
            val r1 = y1 * iw
            val r2 = (y2 + 1) * iw
            val rowH = (y2 - y1 + 1)
            val dstRow = y * w
            for (x in 0 until w) {
                val x1 = max(0, x - winR)
                val x2 = min(w - 1, x + winR)
                val count = rowH * (x2 - x1 + 1)
                val sum = integral[r2 + x2 + 1] - integral[r1 + x2 + 1] - integral[r2 + x1] + integral[r1 + x1]
                val localMean = (sum / count).toInt()
                val v = gray[dstRow + x]
                // Hem oransal (%15 daha koyu) hem mutlak (>= 16 ton) koyuluk koşulu
                if (v < localMean - 16 && v * 100 < localMean * 86) {
                    darkMask[dstRow + x] = true
                }
            }
        }

        // 3. Tek geçişte tüm görüntüdeki fiducial adaylarını topla
        val minSize = max(5, (shortSide * 0.010f).toInt())
        val maxSize = max(24, (shortSide * 0.135f).toInt())
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        val rawCandidates = ArrayList<FiducialCandidate>(64)

        for (y in 2 until h - 2) {
            val rowOff = y * w
            for (x in 2 until w - 2) {
                val idx = rowOff + x
                if (visited[idx] || !darkMask[idx]) continue

                var qHead = 0
                var qTail = 0
                queue[qTail++] = idx
                visited[idx] = true

                var minX = x; var maxX = x
                var minY = y; var maxY = y
                var area = 0
                var tooBig = false

                while (qHead < qTail) {
                    val cur = queue[qHead++]
                    val cx = cur % w
                    val cy = cur / w
                    area++
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy
                    if (maxX - minX > maxSize || maxY - minY > maxSize) {
                        tooBig = true
                    }

                    if (cx > 0) {
                        val n = cur - 1
                        if (!visited[n] && darkMask[n]) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cx + 1 < w) {
                        val n = cur + 1
                        if (!visited[n] && darkMask[n]) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cy > 0) {
                        val n = cur - w
                        if (!visited[n] && darkMask[n]) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                    if (cy + 1 < h) {
                        val n = cur + w
                        if (!visited[n] && darkMask[n]) {
                            visited[n] = true; queue[qTail++] = n
                        }
                    }
                }

                if (tooBig) continue
                val bw = maxX - minX + 1
                val bh = maxY - minY + 1
                if (bw !in minSize..maxSize || bh !in minSize..maxSize) continue
                val aspect = bw.toFloat() / bh.toFloat()
                if (aspect !in 0.56f..1.78f) continue

                val fillRatio = area.toFloat() / (bw * bh).toFloat()
                if (fillRatio !in 0.22f..0.94f) continue

                val cxF = (minX + maxX) * 0.5f
                val cyF = (minY + maxY) * 0.5f
                val sizeF = (bw + bh) * 0.5f

                val eval = scoreFiducialSignature(gray, w, h, cxF, cyF, sizeF, aspect, fillRatio)
                if (eval != null) {
                    rawCandidates.add(eval)
                }
            }
        }

        if (rawCandidates.size < 3) return null

        // 4. İç içe (merkez nokta vs dış çerçeve) adayları birleştir ve en güçlü ~28 adayı seç
        val sorted = rawCandidates.sortedByDescending { it.score }
        val candidates = ArrayList<FiducialCandidate>(28)
        for (c in sorted) {
            val duplicate = candidates.any { existing ->
                hypot(existing.x - c.x, existing.y - c.y) < max(existing.size, c.size) * 0.85f
            }
            if (!duplicate) {
                candidates.add(c)
                if (candidates.size >= 28) break
            }
        }
        if (candidates.size < 3) return null

        // 5. Hedef en-boy oranları (dikey + yatay her iki yönelim serbest!)
        val targetAspects = if (expectedAspectRatio != null && expectedAspectRatio > 0.2f) {
            listOf(expectedAspectRatio, 1f / expectedAspectRatio).distinct()
        } else {
            val fullAspect = OpticalSheetGeometry.FRAME_W / OpticalSheetGeometry.FRAME_H
            val halfAspect = OpticalSheetGeometry.HALF_FRAME_W / OpticalSheetGeometry.HALF_FRAME_H
            listOf(fullAspect, 1f / fullAspect, halfAspect, 1f / halfAspect)
        }

        val minEdgeLen = shortSide * 0.17f
        val minArea = w.toFloat() * h.toFloat() * 0.038f

        var bestQuad: DetectedCorners? = null
        var bestQuadScore = -Float.MAX_VALUE

        val n = candidates.size
        for (i in 0 until n) {
            val p0 = candidates[i]
            for (j in 0 until n) {
                if (i == j) continue
                val p1 = candidates[j]
                // Boyut uyumu (perspektifte biri diğerinin en fazla ~2.1 katı olabilir)
                val sizeRatio01 = max(p0.size, p1.size) / min(p0.size, p1.size).coerceAtLeast(1f)
                if (sizeRatio01 > 2.2f) continue

                val vx = p1.x - p0.x
                val vy = p1.y - p0.y
                val topLen = hypot(vx, vy)
                if (topLen < minEdgeLen) continue

                // Dış kare boyutu kağıt genişliğinin ~%1.5 .. %7'si civarındadır (sahte minik/dev dörtgenleri ele)
                val avgMarker01 = (p0.size + p1.size) * 0.5f
                val markerToEdge = avgMarker01 / topLen
                if (markerToEdge !in 0.011f..0.115f) continue

                for (targetAspect in targetAspects) {
                    val expectedH = topLen / targetAspect
                    if (expectedH < minEdgeLen) continue
                    // +90° (ekran koordinatlarında aşağı doğru) dik vektör
                    val px = (-vy / topLen) * expectedH
                    val py = (vx / topLen) * expectedH

                    val predBlX = p0.x + px
                    val predBlY = p0.y + py
                    val predBrX = p1.x + px
                    val predBrY = p1.y + py

                    val searchTol = max(topLen, expectedH) * 0.40f

                    val bestBl = findNearestCandidate(candidates, predBlX, predBlY, searchTol, excludeA = i, excludeB = j)
                    val bestBr = findNearestCandidate(candidates, predBrX, predBrY, searchTol, excludeA = i, excludeB = j, excludeC = bestBl?.first ?: -1)

                    if (bestBl == null && bestBr == null) continue

                    val blCand: FiducialCandidate
                    val brCand: FiducialCandidate
                    var rescuePenalty = 0f

                    if (bestBl != null && bestBr != null) {
                        blCand = bestBl.second
                        brCand = bestBr.second
                    } else if (bestBl != null) {
                        // 3 köşe güçlü yakalandı -> 4. köşeyi (BR) paralelkenar tahminiyle kurtar
                        blCand = bestBl.second
                        val estBrX = p1.x + (blCand.x - p0.x)
                        val estBrY = p1.y + (blCand.y - p0.y)
                        val rescued = rescueSingleCorner(gray, w, h, estBrX, estBrY, avgMarker01) ?: continue
                        brCand = rescued
                        rescuePenalty = 0.45f
                    } else {
                        // 3 köşe güçlü yakalandı -> 4. köşeyi (BL) paralelkenar tahminiyle kurtar
                        brCand = bestBr!!.second
                        val estBlX = p0.x + (brCand.x - p1.x)
                        val estBlY = p0.y + (brCand.y - p1.y)
                        val rescued = rescueSingleCorner(gray, w, h, estBlX, estBlY, avgMarker01) ?: continue
                        blCand = rescued
                        rescuePenalty = 0.45f
                    }

                    val quadScore = evaluateQuadGeometry(
                        tl = p0,
                        tr = p1,
                        bl = blCand,
                        br = brCand,
                        targetAspect = targetAspect,
                        minEdgeLen = minEdgeLen,
                        minArea = minArea
                    ) - rescuePenalty

                    if (quadScore > bestQuadScore) {
                        bestQuadScore = quadScore
                        val avgCandScore = ((p0.score + p1.score + blCand.score + brCand.score) / 4f)
                        val normConf = ((avgCandScore / 2.3f) * 0.7f + (quadScore / 6.0f).coerceIn(0f, 1f) * 0.3f)
                            .coerceIn(0.32f, 1.0f)
                        bestQuad = DetectedCorners(
                            topLeft = Point2F(p0.x, p0.y),
                            topRight = Point2F(p1.x, p1.y),
                            bottomLeft = Point2F(blCand.x, blCand.y),
                            bottomRight = Point2F(brCand.x, brCand.y),
                            confidence = normConf,
                            isAutoDetected = true,
                            sourceWidth = w,
                            sourceHeight = h
                        )
                    }
                }
            }
        }

        val found = bestQuad ?: return null
        return canonicalizeQuadCornerOrder(found)
    }

    /**
     * Bir aday koyu karenin 4-katmanlı KARE fiducial imzasını ölçer (0°..360° tüm açılarda geçerli):
     *   0.00*size          -> siyah merkez nokta (DARK)
     *   0.19..0.26*size    -> beyaz iç halka (BRIGHT — 4 eksen boyunca)
     *   0.34..0.43*size    -> siyah dış çerçeve (DARK — 4 eksen boyunca)
     *   0.64..0.72*size    -> beyaz kağıt dış çevresi (BRIGHT — 8 noktadan en açık 6'sı)
     */
    private fun scoreFiducialSignature(
        gray: IntArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        size: Float,
        aspect: Float,
        fillRatio: Float
    ): FiducialCandidate? {
        val cxi = cx.roundToInt().coerceIn(2, w - 3)
        val cyi = cy.roundToInt().coerceIn(2, h - 3)

        val centerR = (size * 0.08f).toInt().coerceIn(0, 3)
        val centerVal = if (centerR == 0) {
            sampleSafe(gray, w, h, cxi, cyi).toFloat()
        } else {
            avgPatch(gray, w, h, cxi, cyi, centerR)
        }

        // Kare fiducial 0°..45° döndüğünde eksenel iç halka [0.19..0.26]*size, dış çerçeve [0.34..0.43]*size bandında kalır.
        val rInner1 = max(1.3f, size * 0.195f)
        val rInner2 = max(1.8f, size * 0.255f)
        val rOuter1 = max(2.2f, size * 0.345f)
        val rOuter2 = max(2.8f, size * 0.425f)

        val dirX = floatArrayOf(1f, -1f, 0f, 0f)
        val dirY = floatArrayOf(0f, 0f, 1f, -1f)

        var ringSum = 0f
        var borderSum = 0f
        var strongArms = 0

        for (d in 0 until 4) {
            val dx = dirX[d]
            val dy = dirY[d]
            val ringSample = max(
                sampleSafe(gray, w, h, (cx + dx * rInner1).roundToInt(), (cy + dy * rInner1).roundToInt()),
                sampleSafe(gray, w, h, (cx + dx * rInner2).roundToInt(), (cy + dy * rInner2).roundToInt())
            ).toFloat()
            val borderSample = min(
                sampleSafe(gray, w, h, (cx + dx * rOuter1).roundToInt(), (cy + dy * rOuter1).roundToInt()),
                sampleSafe(gray, w, h, (cx + dx * rOuter2).roundToInt(), (cy + dy * rOuter2).roundToInt())
            ).toFloat()
            ringSum += ringSample
            borderSum += borderSample
            if (ringSample - centerVal >= 10f && ringSample - borderSample >= 10f) {
                strongArms++
            }
        }

        val ringAvg = ringSum * 0.25f
        val borderAvg = borderSum * 0.25f
        // Dış beyaz kağıt halkası: hem eksenel (0.72*size) hem köşegen (0.62*size, Öklid 0.88*size > 0.707*size)
        // tüm açılarda karenin dışındadır; en koyu 2 nokta atılarak kenara yakın kesim/gölge bağışıklığı sağlanır.
        val haloAvg = sampleOuterSquareHalo(gray, w, h, cx, cy, size)

        // Kağıt dışı/kenar koyu nesnelerini ele: fiducial etrafında mutlaka açık beyaz kağıt halkası vardır!
        val haloContrast = haloAvg - borderAvg
        if (haloContrast < 16f) return null

        val innerContrast1 = ringAvg - centerVal
        val innerContrast2 = ringAvg - borderAvg
        val isStrongBullseye = strongArms >= 3 && innerContrast1 >= 10f && innerContrast2 >= 10f

        // Uzak/hafif bulanık çekimlerde 1.5px iç halka yumuşayabilir; yine de izole yüksek-kontrast kareyi yakala
        val isCleanIsolatedSquare = haloContrast >= 28f &&
            (haloAvg - centerVal) >= 24f &&
            fillRatio in 0.32f..0.88f &&
            aspect in 0.70f..1.42f

        if (!isStrongBullseye && !isCleanIsolatedSquare) return null

        val aspectBonus = (1f - abs(1f - aspect)).coerceIn(0f, 1f)
        val bullseyeBonus = if (isStrongBullseye) {
            0.95f + ((innerContrast1 + innerContrast2) / 220f).coerceIn(0f, 1.1f)
        } else {
            ((max(0f, innerContrast1) + max(0f, innerContrast2)) / 260f).coerceIn(0f, 0.35f)
        }
        val haloScore = (haloContrast / 150f).coerceIn(0f, 1.1f)
        val score = bullseyeBonus + haloScore + aspectBonus * 0.45f

        return FiducialCandidate(
            x = cx,
            y = cy,
            size = size,
            score = score,
            isStrongBullseye = isStrongBullseye
        )
    }

    /**
     * 3 köşe güçlü bulunduğunda 4. köşeyi beklenen paralelkenar konumu etrafında arar
     * (ör. 1 köşede hafif gölge veya ışık parlaması varsa kurtarır).
     */
    private fun rescueSingleCorner(
        gray: IntArray,
        w: Int,
        h: Int,
        estX: Float,
        estY: Float,
        expectedMarkerSize: Float
    ): FiducialCandidate? {
        val searchR = (expectedMarkerSize * 2.2f).roundToInt().coerceIn(10, 42)
        if (estX < -searchR || estX > w + searchR || estY < -searchR || estY > h + searchR) {
            return null
        }
        val x1 = max(3, estX.roundToInt() - searchR)
        val y1 = max(3, estY.roundToInt() - searchR)
        val x2 = min(w - 4, estX.roundToInt() + searchR)
        val y2 = min(h - 4, estY.roundToInt() + searchR)
        if (x1 >= x2 || y1 >= y2) return null

        var best: FiducialCandidate? = null
        val step = max(1, (expectedMarkerSize * 0.22f).roundToInt())
        var y = y1
        while (y <= y2) {
            var x = x1
            while (x <= x2) {
                val cand = scoreFiducialSignature(
                    gray = gray,
                    w = w,
                    h = h,
                    cx = x.toFloat(),
                    cy = y.toFloat(),
                    size = expectedMarkerSize,
                    aspect = 1f,
                    fillRatio = 0.55f
                )
                if (cand != null && (best == null || cand.score > best.score)) {
                    best = cand
                }
                x += step
            }
            y += step
        }
        return best
    }

    private fun findNearestCandidate(
        candidates: List<FiducialCandidate>,
        targetX: Float,
        targetY: Float,
        maxDist: Float,
        excludeA: Int,
        excludeB: Int,
        excludeC: Int = -1
    ): Pair<Int, FiducialCandidate>? {
        var bestIdx = -1
        var bestDist = maxDist
        for (k in candidates.indices) {
            if (k == excludeA || k == excludeB || k == excludeC) continue
            val c = candidates[k]
            val d = hypot(c.x - targetX, c.y - targetY)
            if (d < bestDist) {
                bestDist = d
                bestIdx = k
            }
        }
        return if (bestIdx >= 0) bestIdx to candidates[bestIdx] else null
    }

    private fun evaluateQuadGeometry(
        tl: FiducialCandidate,
        tr: FiducialCandidate,
        bl: FiducialCandidate,
        br: FiducialCandidate,
        targetAspect: Float,
        minEdgeLen: Float,
        minArea: Float
    ): Float {
        // 1. Dışbükeylik (tüm çapraz çarpımlar aynı işarette ve pozitif olmalı — saat yönünde TL->TR->BR->BL)
        val c1 = cross(tl, tr, br)
        val c2 = cross(tr, br, bl)
        val c3 = cross(br, bl, tl)
        val c4 = cross(bl, tl, tr)
        if (c1 <= 0f || c2 <= 0f || c3 <= 0f || c4 <= 0f) return -1e6f

        val area = 0.5f * (c1 + c3)
        if (area < minArea) return -1e6f

        // 2. Kenar uzunlukları & perspektif oranı (45°'ye kadar eğimi tolere eder!)
        val topW = hypot(tr.x - tl.x, tr.y - tl.y)
        val botW = hypot(br.x - bl.x, br.y - bl.y)
        val leftH = hypot(bl.x - tl.x, bl.y - tl.y)
        val rightH = hypot(br.x - tr.x, br.y - tr.y)
        if (minOf(topW, botW, leftH, rightH) < minEdgeLen) return -1e6f

        val wDiff = abs(topW - botW) / max(topW, botW)
        val hDiff = abs(leftH - rightH) / max(leftH, rightH)
        if (wDiff > 0.42f || hDiff > 0.42f) return -1e6f

        // 3. Köşegen tutarlılığı
        val diag1 = hypot(br.x - tl.x, br.y - tl.y)
        val diag2 = hypot(bl.x - tr.x, bl.y - tr.y)
        val diagRatio = min(diag1, diag2) / max(diag1, diag2).coerceAtLeast(1f)
        if (diagRatio < 0.58f) return -1e6f

        // 4. En-boy oranı uyumu (perspektif daralmasına %35 tolerans)
        val avgW = (topW + botW) * 0.5f
        val avgH = (leftH + rightH) * 0.5f
        val measuredAspect = avgW / avgH.coerceAtLeast(1f)
        val aspectErr = abs(measuredAspect - targetAspect) / targetAspect
        if (aspectErr > 0.35f) return -1e6f

        // 5. 4 köşe işaretinin boyut tutarlılığı
        val sizes = floatArrayOf(tl.size, tr.size, bl.size, br.size)
        val minS = sizes.min().coerceAtLeast(1f)
        val maxS = sizes.max()
        val sizeSpread = maxS / minS
        if (sizeSpread > 2.4f) return -1e6f

        // 6. En az 2 köşenin güçlü bullseye imzasına sahip olması (rastgele metin/baloncuk 4'lülerini eler)
        val bullseyeCount = listOf(tl, tr, bl, br).count { it.isStrongBullseye }
        if (bullseyeCount < 2) return -1e6f

        val meanCandScore = (tl.score + tr.score + bl.score + br.score) * 0.25f
        val aspectFit = (1f - aspectErr / 0.35f).coerceIn(0f, 1f)
        val perspFit = (1f - (wDiff + hDiff) * 0.8f).coerceIn(0f, 1f)
        val sizeFit = (1f - (sizeSpread - 1f) / 1.4f).coerceIn(0f, 1f)
        val bullseyeBonus = bullseyeCount * 0.35f

        return meanCandScore * 2.2f + aspectFit * 1.1f + perspFit * 0.8f + sizeFit * 0.6f + bullseyeBonus
    }

    /**
     * 4 köşeyi ekran koordinatlarına göre doğal (Sol Üst, Sağ Üst, Sol Alt, Sağ Alt) sırasına yerleştirir.
     */
    private fun canonicalizeQuadCornerOrder(c: DetectedCorners): DetectedCorners {
        val pts = listOf(c.topLeft, c.topRight, c.bottomLeft, c.bottomRight)
        val topTwo = pts.sortedBy { it.y }.take(2).sortedBy { it.x }
        val botTwo = pts.sortedByDescending { it.y }.take(2).sortedBy { it.x }
        return c.copy(
            topLeft = topTwo[0],
            topRight = topTwo[1],
            bottomLeft = botTwo[0],
            bottomRight = botTwo[1]
        )
    }

    private fun cross(a: FiducialCandidate, b: FiducialCandidate, c: FiducialCandidate): Float {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
    }

    /**
     * Kare fiducial etrafındaki beyaz kağıt çerçevesini 8 dış noktadan (4 eksen + 4 köşegen) ölçer.
     * En koyu 2 örnek atılır; böylece kağıt kenarına yakın kesim veya tek taraflı parmak gölgesi tolere edilir.
     */
    private fun sampleOuterSquareHalo(
        gray: IntArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        size: Float
    ): Float {
        val axial = max(4.2f, size * 0.72f)
        val diag = max(3.6f, size * 0.62f)
        val samples = intArrayOf(
            sampleSafe(gray, w, h, (cx - axial).roundToInt(), cy.roundToInt()),
            sampleSafe(gray, w, h, (cx + axial).roundToInt(), cy.roundToInt()),
            sampleSafe(gray, w, h, cx.roundToInt(), (cy - axial).roundToInt()),
            sampleSafe(gray, w, h, cx.roundToInt(), (cy + axial).roundToInt()),
            sampleSafe(gray, w, h, (cx - diag).roundToInt(), (cy - diag).roundToInt()),
            sampleSafe(gray, w, h, (cx + diag).roundToInt(), (cy - diag).roundToInt()),
            sampleSafe(gray, w, h, (cx - diag).roundToInt(), (cy + diag).roundToInt()),
            sampleSafe(gray, w, h, (cx + diag).roundToInt(), (cy + diag).roundToInt())
        )
        samples.sort()
        // En koyu 2 noktayı at, kalan 6 açık noktanın ortalamasını al
        var sum = 0
        for (i in 2 until 8) sum += samples[i]
        return sum / 6f
    }

    private data class GroupConfidence(
        val confidence: Float,
        val isFlagged: Boolean
    )

    /**
     * Bir satırdaki/sütundaki baloncuk grubunu (ör. A-B-C-D veya 0..9) analiz eder.
     * - Kırışık/katlanmış kağıt için yerel mikro-hizalama (±0.42r) uygular.
     * - 4-kadran dengeli beyaz kağıt referansı ile yandan gelen ışık ve gölge gradyanlarını iptal eder.
     * - Parlama kırpmalı çekirdek örnekleme ile 2B kurşun kalem grafit yansımalarını eler.
     */
    private fun classifyBubbleGroup(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        bubbles: List<OpticalSheetGeometry.BubbleSpec>,
        enableMicroAlign: Boolean = true
    ): Pair<String, GroupConfidence> {
        return measureAndClassifyBubbleGroup(src, homography, bubbles, enableMicroAlign).second
    }

    private fun measureAndClassifyBubbleGroup(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        bubbles: List<OpticalSheetGeometry.BubbleSpec>,
        enableMicroAlign: Boolean = true
    ): Pair<List<BubbleReadMetric>, Pair<String, GroupConfidence>> {
        if (bubbles.isEmpty()) return emptyList<BubbleReadMetric>() to ("" to GroupConfidence(1f, false))

        val shift = if (enableMicroAlign) {
            estimateGroupMicroShift(src, homography, bubbles)
        } else {
            Point2F(0f, 0f)
        }

        val metrics = bubbles.map { b ->
            val score = measureBubbleDarkness(src, homography, b, shift.x, shift.y)
            BubbleReadMetric(b.label, score)
        }
        return metrics to classifyMetricsList(metrics)
    }

    private fun classifyMetricsList(
        metrics: List<BubbleReadMetric>
    ): Pair<String, GroupConfidence> {
        if (metrics.isEmpty()) return "" to GroupConfidence(1f, false)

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
     * Kırışık, katlanmış veya kavisli kağıtlarda ortadaki satırların küresel 4-köşe homografisinden
     * 2-5mm sapmasını telafi eden yerel elastik mikro-hizalama.
     *
     * Maksimum arama yarıçapı `0.42 * r` ile sınırlandırılmıştır (komşu satır/şık aralığı >= 2.63 * r
     * olduğu için komşu soru veya şıkka asla taşmaz).
     */
    private fun estimateGroupMicroShift(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        bubbles: List<OpticalSheetGeometry.BubbleSpec>
    ): Point2F {
        if (bubbles.isEmpty()) return Point2F(0f, 0f)
        val count = bubbles.size
        val centersX = FloatArray(count)
        val centersY = FloatArray(count)
        val radii = FloatArray(count)
        var avgR = 0f
        for (i in 0 until count) {
            val b = bubbles[i]
            val c = homography.map(b.u, b.v)
            val ex = homography.map(b.u + b.radiusU, b.v)
            val ey = homography.map(b.u, b.v + b.radiusV)
            val r = (hypot(ex.x - c.x, ex.y - c.y) + hypot(ey.x - c.x, ey.y - c.y)) * 0.5f
            centersX[i] = c.x
            centersY[i] = c.y
            radii[i] = r.coerceAtLeast(2.5f)
            avgR += radii[i]
        }
        avgR /= count
        if (avgR < 4.0f) return Point2F(0f, 0f)

        val coarseStep = avgR * 0.34f
        val maxShift = avgR * 0.42f

        fun scoreOffset(ox: Float, oy: Float): Float {
            var totalSignal = 0f
            for (i in 0 until count) {
                val cx = centersX[i] + ox
                val cy = centersY[i] + oy
                val r = radii[i]
                val outerR = r * 1.40f
                val diagR = r * 0.7071f
                val diagOuter = outerR * 0.7071f

                val ringSum = src.grayAt((cx + r).roundToInt(), cy.roundToInt()) +
                    src.grayAt((cx - r).roundToInt(), cy.roundToInt()) +
                    src.grayAt(cx.roundToInt(), (cy + r).roundToInt()) +
                    src.grayAt(cx.roundToInt(), (cy - r).roundToInt()) +
                    src.grayAt((cx + diagR).roundToInt(), (cy + diagR).roundToInt()) +
                    src.grayAt((cx - diagR).roundToInt(), (cy + diagR).roundToInt()) +
                    src.grayAt((cx + diagR).roundToInt(), (cy - diagR).roundToInt()) +
                    src.grayAt((cx - diagR).roundToInt(), (cy - diagR).roundToInt())

                val outerSum = src.grayAt((cx + outerR).roundToInt(), cy.roundToInt()) +
                    src.grayAt((cx - outerR).roundToInt(), cy.roundToInt()) +
                    src.grayAt(cx.roundToInt(), (cy + outerR).roundToInt()) +
                    src.grayAt(cx.roundToInt(), (cy - outerR).roundToInt()) +
                    src.grayAt((cx + diagOuter).roundToInt(), (cy + diagOuter).roundToInt()) +
                    src.grayAt((cx - diagOuter).roundToInt(), (cy + diagOuter).roundToInt()) +
                    src.grayAt((cx + diagOuter).roundToInt(), (cy - diagOuter).roundToInt()) +
                    src.grayAt((cx - diagOuter).roundToInt(), (cy - diagOuter).roundToInt())

                val ringAvg = ringSum * 0.125f
                val outerAvg = outerSum * 0.125f
                val centerVal = src.grayAt(cx.roundToInt(), cy.roundToInt()).toFloat()

                val ringContrast = max(0f, outerAvg - ringAvg)
                val centerContrast = max(0f, outerAvg - centerVal) * 0.35f
                totalSignal += ringContrast + centerContrast
            }
            val meanSignal = totalSignal / count
            // Düz kağıtta gereksiz kaymayı önlemek için (0,0) konumuna hafif merkez önceliği ver
            val distNorm = hypot(ox, oy) / maxShift.coerceAtLeast(1f)
            return meanSignal - distNorm * 4.2f
        }

        var bestOx = 0f
        var bestOy = 0f
        var bestScore = scoreOffset(0f, 0f) + 3.5f

        val gridOffsets = floatArrayOf(-coarseStep, 0f, coarseStep)
        for (oy in gridOffsets) {
            for (ox in gridOffsets) {
                if (ox == 0f && oy == 0f) continue
                val dist = hypot(ox, oy)
                val clampedOx = if (dist > maxShift) ox * (maxShift / dist) else ox
                val clampedOy = if (dist > maxShift) oy * (maxShift / dist) else oy
                val s = scoreOffset(clampedOx, clampedOy)
                if (s > bestScore) {
                    bestScore = s
                    bestOx = clampedOx
                    bestOy = clampedOy
                }
            }
        }

        // Eğer belirgin kayma bulunduysa ±0.16r ince düzeltme uygula
        if (bestOx != 0f || bestOy != 0f) {
            val fineStep = avgR * 0.16f
            val fineDirs = arrayOf(
                fineStep to 0f,
                -fineStep to 0f,
                0f to fineStep,
                0f to -fineStep
            )
            val baseOx = bestOx
            val baseOy = bestOy
            for ((dx, dy) in fineDirs) {
                val candOx = baseOx + dx
                val candOy = baseOy + dy
                if (hypot(candOx, candOy) > maxShift) continue
                val s = scoreOffset(candOx, candOy)
                if (s > bestScore) {
                    bestScore = s
                    bestOx = candOx
                    bestOy = candOy
                }
            }
        }
        return Point2F(bestOx, bestOy)
    }

    /**
     * Tek bir baloncuğun iç doluluk skorunu (0.0 = boş, 1.0 = tam dolu) ölçer.
     *
     * Profesyonel iyileştirmeler:
     * 1) 4-Kadran Dengeli Kağıt Referansı: Baloncuğun 4 çevresel bölgesinden (TL/TR/BL/BR) ayrı ayrı
     *    kağıt parlaklığı ölçülüp ortalaması alınır -> yandan gelen ışık ve gölge gradyanları sıfırlanır.
     * 2) Parlama Kırpmalı Çekirdek Örnekleme: İç pikseller sıralanıp en parlak %28 yansıma pikselleri
     *    kırpılır -> 2B kurşun kalem grafitinin floresan altında parlaması dolu baloncuğu bozamaz.
     * 3) Kırmızı-baskın kanal (0.70R + 0.20G + 0.10B) bordo mürekkebi bastırır, siyah-beyaz çıktılarda
     *    da tam uyumludur.
     */
    internal fun measureBubbleDarkness(
        src: OmrPixelSource,
        homography: ProjectiveHomography,
        bubble: OpticalSheetGeometry.BubbleSpec,
        shiftX: Float = 0f,
        shiftY: Float = 0f
    ): Float {
        val center = homography.map(bubble.u, bubble.v)
        val edgeX = homography.map(bubble.u + bubble.radiusU, bubble.v)
        val edgeY = homography.map(bubble.u, bubble.v + bubble.radiusV)
        val rx = hypot(edgeX.x - center.x, edgeX.y - center.y).coerceAtLeast(2.5f)
        val ry = hypot(edgeY.x - center.x, edgeY.y - center.y).coerceAtLeast(2.5f)
        val r = (rx + ry) * 0.5f

        val cx = (center.x + shiftX).roundToInt()
        val cy = (center.y + shiftY).roundToInt()
        val w = src.width
        val h = src.height

        // 1. 4-Kadran Dengeli Kağıt Referansı (yönlü ışık / gölge gradyanı bağışıklığı)
        val outerMinR = r * 1.26f
        val outerMaxR = r * 1.72f
        val outerI = outerMaxR.roundToInt().coerceAtLeast(3)
        val ringStep = max(1, outerI / 4)

        val q0 = IntArray(20); var c0 = 0 // TL
        val q1 = IntArray(20); var c1 = 0 // TR
        val q2 = IntArray(20); var c2 = 0 // BL
        val q3 = IntArray(20); var c3 = 0 // BR

        for (dy in -outerI..outerI step ringStep) {
            val py = cy + dy
            if (py !in 0 until h) continue
            for (dx in -outerI..outerI step ringStep) {
                val px = cx + dx
                if (px !in 0 until w) continue
                val d = hypot(dx.toFloat(), dy.toFloat())
                if (d in outerMinR..outerMaxR) {
                    val v = src.redDominantAt(px, py)
                    when {
                        dx <= 0 && dy <= 0 -> if (c0 < q0.size) q0[c0++] = v
                        dx > 0 && dy <= 0 -> if (c1 < q1.size) q1[c1++] = v
                        dx <= 0 && dy > 0 -> if (c2 < q2.size) q2[c2++] = v
                        else -> if (c3 < q3.size) q3[c3++] = v
                    }
                }
            }
        }

        var quadRefSum = 0f
        var validQuads = 0
        fun addQuad(arr: IntArray, cnt: Int) {
            if (cnt >= 2) {
                arr.sort(0, cnt)
                val p70 = arr[((cnt - 1) * 70) / 100]
                quadRefSum += p70.toFloat()
                validQuads++
            } else if (cnt == 1) {
                quadRefSum += arr[0].toFloat()
                validQuads++
            }
        }
        addQuad(q0, c0)
        addQuad(q1, c1)
        addQuad(q2, c2)
        addQuad(q3, c3)

        val paperRef = if (validQuads > 0) {
            (quadRefSum / validQuads).coerceAtLeast(55f)
        } else {
            220f
        }

        // 2. Parlama Kırpmalı Çekirdek Örnekleme (kurşun kalem grafit yansıması bağışıklığı)
        val innerR = (r * 0.68f).coerceAtLeast(1.8f)
        val innerI = innerR.roundToInt().coerceAtLeast(1)
        val innerStep = max(1, innerI / 5)
        val innerSamples = IntArray(128)
        var totalCount = 0

        for (dy in -innerI..innerI step innerStep) {
            val py = cy + dy
            if (py !in 0 until h) continue
            for (dx in -innerI..innerI step innerStep) {
                val px = cx + dx
                if (px !in 0 until w) continue
                if (dx * dx + dy * dy <= innerR * innerR && totalCount < innerSamples.size) {
                    innerSamples[totalCount++] = src.redDominantAt(px, py)
                }
            }
        }
        if (totalCount == 0) return 0f

        innerSamples.sort(0, totalCount)
        // En parlak %28 yansıma/parlama piksellerini kırp (yeterli piksel varsa)
        val trimmedCount = if (totalCount >= 8) {
            ((totalCount * 72) / 100).coerceAtLeast(4)
        } else {
            totalCount
        }

        var trimmedSum = 0f
        var darkCount = 0
        val darkCut = paperRef * 0.74f
        for (i in 0 until trimmedCount) {
            val luma = innerSamples[i].toFloat()
            trimmedSum += luma
            if (luma < darkCut) darkCount++
        }

        val trimmedMean = trimmedSum / trimmedCount.toFloat()
        val darknessRatio = ((paperRef - trimmedMean) / paperRef).coerceIn(0f, 1f)
        val darkPixelFraction = darkCount.toFloat() / trimmedCount.toFloat()
        return (darknessRatio * 0.55f + darkPixelFraction * 0.45f).coerceIn(0f, 1f)
    }

    private fun grayLuma(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 30 + g * 59 + b * 11) / 100
    }

    private fun redDominantLuma(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 70 + g * 20 + b * 10) / 100
    }

    private fun tryDecodeFormQr(
        src: OmrPixelSource,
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
                    val px = pt.x.roundToInt().coerceIn(0, src.width - 1)
                    val py = pt.y.roundToInt().coerceIn(0, src.height - 1)
                    val g = src.grayAt(px, py)
                    qrPixels[y * outSize + x] = Color.rgb(g, g, g)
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
        src: OmrPixelSource,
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
                val sx = pt.x.roundToInt().coerceIn(0, src.width - 1)
                val sy = pt.y.roundToInt().coerceIn(0, src.height - 1)
                warpedPixels[rowOff + x] = src.argbAt(sx, sy)
            }
        }
        val outBmp = Bitmap.createBitmap(warpedPixels, outW, outH, Bitmap.Config.ARGB_8888)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(outBmp)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }

        val keysBySubject = exam.subjects.associate { it.id to exam.answerKeyFor(booklet, it.id) }
        layout.answerColumns.forEach { col ->
            col.rows.forEach { row ->
                val key = keysBySubject[row.subjectId].orEmpty()
                val givenList = answersBySubject[row.subjectId].orEmpty()
                val flaggedSet = flaggedQuestions[row.subjectId].orEmpty()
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
