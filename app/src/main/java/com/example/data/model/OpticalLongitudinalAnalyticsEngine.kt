package com.example.data.model

import java.util.Locale
import kotlin.math.abs

/**
 * Tek bir sınavda öğrencinin bütünsel özet noktası (zaman çizelgesi ve geçmiş listesi için).
 */
data class OpticalStudentExamPoint(
    val exam: OpticalExamDefinition,
    val evaluation: OpticalStudentEvaluation,
    val classAvgScore100: Double?,
    val classRank: Int?,
    val participantCount: Int?,
    val percentile: Double?,
    val deltaFromPrevExam: Double?,
    val deltaFromClassAvg: Double?
)

/**
 * Belirli bir dersin tek bir sınavdaki öğrenci vs sınıf performans noktası.
 */
data class OpticalSubjectExamPoint(
    val examId: String,
    val examTitle: String,
    val examDateYmd: String,
    val studentPercent: Double,
    val studentNet: Double,
    val questionCount: Int,
    val classAvgPercent: Double?
)

/**
 * Bir öğrencinin tek bir dersteki çoklu-sınav (uzunlamasına) gelişim özeti.
 */
data class OpticalStudentSubjectProgress(
    val canonicalKey: String,
    val displayName: String,
    val examCount: Int,
    val avgScorePercent: Double,
    val latestScorePercent: Double,
    val bestScorePercent: Double,
    val lowestScorePercent: Double,
    val avgClassScorePercent: Double?,
    val deltaFromClassPercent: Double?,
    val trendDeltaPercent: Double?,
    val totalQuestions: Int,
    val totalCorrect: Int,
    val totalWrong: Int,
    val totalBlank: Int,
    val totalNet: Double,
    val timeline: List<OpticalSubjectExamPoint>
)

/**
 * Bir öğrencinin tüm sınavlardaki bütünsel + ders bazlı genel başarı ve gelişim raporu.
 * Hem Veli "Genel Gelişim" ekranında hem de Öğretmen öğrenci detay penceresinde ortak kullanılır.
 */
data class OpticalStudentLongitudinalReport(
    val studentId: String,
    val studentName: String,
    val studentNumber: String,
    val totalAvailableExamCount: Int,
    val participatedExamCount: Int,
    val overallAvgScore100: Double,
    val overallAvgNet: Double,
    val overallAccuracyPercent: Double,
    val totalQuestionsSolved: Int,
    val totalCorrect: Int,
    val totalWrong: Int,
    val totalBlank: Int,
    val latestExamPoint: OpticalStudentExamPoint?,
    val bestExamPoint: OpticalStudentExamPoint?,
    val lastExamDelta: Double?,
    val recentVsEarlierDelta: Double?,
    val avgDeltaFromClass: Double?,
    val avgClassRank: Double?,
    val bestClassRank: Int?,
    val performanceLabel: String,
    val examTimelineChronological: List<OpticalStudentExamPoint>,
    val examHistoryNewestFirst: List<OpticalStudentExamPoint>,
    val subjectProgressList: List<OpticalStudentSubjectProgress>,
    val strongestSubject: OpticalStudentSubjectProgress?,
    val focusSubject: OpticalStudentSubjectProgress?,
    val mostImprovedSubject: OpticalStudentSubjectProgress?
)

/**
 * Tek bir sınavda sınıfın genel özet noktası (sınıf gelişim grafiği ve arşivi için).
 */
data class OpticalClassExamPoint(
    val exam: OpticalExamDefinition,
    val participantCount: Int,
    val avgScore100: Double,
    val highestScore100: Double,
    val lowestScore100: Double,
    val avgNet: Double,
    val deltaFromPrevExam: Double?,
    val scoreBuckets: Map<String, Int>,
    val subjectSummaries: List<OpticalSubjectClassSummary>
)

/**
 * Sınıfın tek bir dersteki sınav bazlı noktası.
 */
data class OpticalClassSubjectPoint(
    val examId: String,
    val examTitle: String,
    val examDateYmd: String,
    val avgSuccessPercent: Double,
    val avgNet: Double,
    val questionCount: Int
)

/**
 * Sınıfın tek bir dersteki çoklu-sınav başarı ve gelişim özeti.
 */
data class OpticalClassSubjectProgress(
    val canonicalKey: String,
    val displayName: String,
    val examCount: Int,
    val avgSuccessPercent: Double,
    val latestSuccessPercent: Double,
    val bestSuccessPercent: Double,
    val lowestSuccessPercent: Double,
    val trendDeltaPercent: Double?,
    val timeline: List<OpticalClassSubjectPoint>
)

/**
 * Öğretmen "Öğrenci Takibi" listesi için hafif, hızlı özet kartı modeli.
 */
data class OpticalStudentLongitudinalSummary(
    val studentId: String,
    val studentName: String,
    val studentNumber: String,
    val participatedCount: Int,
    val totalEvaluatedExams: Int,
    val avgScore100: Double,
    val latestScore100: Double?,
    val bestScore100: Double?,
    val trendDelta: Double?,
    val deltaFromClassAvg: Double?,
    val strongestSubjectName: String?,
    val focusSubjectName: String?,
    val sparklineScores: List<Double>
)

/**
 * Sınıfın tüm sınavlardaki bütünsel + ders bazlı + öğrenci bazlı genel gelişim raporu.
 */
data class OpticalClassLongitudinalReport(
    val totalExamCount: Int,
    val evaluatedExamCount: Int,
    val totalScannedSheets: Int,
    val overallClassAvgScore100: Double,
    val latestClassAvgScore100: Double?,
    val classTrendDelta: Double?,
    val recentVsEarlierDelta: Double?,
    val avgParticipationRatePercent: Double?,
    val highestExamPoint: OpticalClassExamPoint?,
    val lowestExamPoint: OpticalClassExamPoint?,
    val examTimelineChronological: List<OpticalClassExamPoint>,
    val examHistoryNewestFirst: List<OpticalClassExamPoint>,
    val subjectProgressList: List<OpticalClassSubjectProgress>,
    val studentSummaries: List<OpticalStudentLongitudinalSummary>
)

/**
 * Onlarca optik sınav boyunca hem bütünsel hem ders bazlı gelişim takibi yapan saf analiz motoru.
 * Android/UI bağımsızdır ve doğrudan birim test edilebilir.
 */
object OpticalLongitudinalAnalyticsEngine {

    private val TR_LOCALE = Locale("tr", "TR")

    /**
     * En güncel sınavı her zaman en başa koyan deterministik sıralayıcı:
     * 1) `examDateYmd` (YYYY-MM-DD) azalan
     * 2) Yayınlanma / oluşturulma zamanı azalan
     * 3) Güncellenme zamanı azalan
     */
    val examNewestFirstComparator: Comparator<OpticalExamDefinition> =
        compareByDescending<OpticalExamDefinition> { normalizedYmdKey(it.examDateYmd) }
            .thenByDescending { maxOf(it.publishedAt, it.updatedAt) }
            .thenByDescending { it.createdAt }

    val examChronologicalComparator: Comparator<OpticalExamDefinition> =
        examNewestFirstComparator.reversed()

    fun sortExamsNewestFirst(exams: List<OpticalExamDefinition>): List<OpticalExamDefinition> =
        exams.sortedWith(examNewestFirstComparator)

    fun sortExamsChronological(exams: List<OpticalExamDefinition>): List<OpticalExamDefinition> =
        exams.sortedWith(examChronologicalComparator)

    private fun normalizedYmdKey(ymd: String): String {
        val clean = ymd.trim()
        return if (clean.length == 10 && clean[4] == '-' && clean[7] == '-') clean else "0000-00-00"
    }

    /**
     * Farklı sınavlarda farklı ID veya büyük/küçük harfle yazılmış aynı dersleri tek anahtarda birleştirir.
     * Örn: "TÜRKÇE", "Türkçe", "turkce" -> ("turkce", "TÜRKÇE")
     */
    fun canonicalSubjectKey(rawName: String, fallbackId: String = ""): String {
        val cleaned = rawName.trim()
            .lowercase(TR_LOCALE)
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ş', 's')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

        if (cleaned.isBlank()) {
            return fallbackId.trim().lowercase(Locale.US).ifBlank { "diger" }
        }

        return when {
            cleaned.startsWith("turkce") || cleaned == "tr" -> "turkce"
            cleaned.startsWith("matematik") || cleaned == "mat" -> "matematik"
            cleaned.startsWith("fen") -> "fen"
            cleaned.startsWith("sosyal") -> "sosyal"
            cleaned.startsWith("hayat") -> "hayat"
            cleaned.startsWith("ingilizce") || cleaned == "ing" -> "ingilizce"
            cleaned.startsWith("din") -> "din"
            cleaned.startsWith("inkilap") || cleaned.startsWith("tc inkilap") -> "inkilap"
            else -> cleaned.replace(" ", "_")
        }
    }

    fun canonicalSubjectDisplayName(canonicalKey: String, rawFallback: String): String {
        return when (canonicalKey) {
            "turkce" -> "TÜRKÇE"
            "matematik" -> "MATEMATİK"
            "fen" -> "FEN BİLİMLERİ"
            "sosyal" -> "SOSYAL BİLGİLER"
            "hayat" -> "HAYAT BİLGİSİ"
            "ingilizce" -> "İNGİLİZCE"
            "din" -> "DİN KÜLTÜRÜ"
            "inkilap" -> "İNKILAP TARİHİ"
            else -> rawFallback.trim().uppercase(TR_LOCALE).ifBlank { "DERS" }
        }
    }

    fun shortExamLabel(title: String, maxLen: Int = 14): String {
        val clean = title.trim()
        if (clean.length <= maxLen) return clean
        return clean.take(maxLen - 1).trimEnd() + "…"
    }

    fun formatShortDateTr(ymd: String): String {
        val parts = ymd.trim().split("-")
        if (parts.size != 3) return ymd.take(8)
        val m = parts[1].toIntOrNull() ?: return ymd.take(8)
        val d = parts[2].toIntOrNull() ?: return ymd.take(8)
        val shortMonths = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
        val mStr = shortMonths.getOrElse(m - 1) { return ymd.take(8) }
        return "$d $mStr"
    }

    /**
     * Veli ekranı veya öğretmen öğrenci-detay penceresi için tek bir öğrencinin uzunlamasına gelişim raporu.
     *
     * @param exams Sınav listesi (herhangi bir sırada verilebilir; motor kronolojik ve en-yeni sıralarını üretir).
     * @param studentResultsByExamId Bu öğrencinin sınav ID'sine göre okunan sonuçları.
     * @param classReportsByExamId Opsiyonel: Öğretmen tarafında tüm sınıfın okunan sonuçlarından hesaplanan raporlar
     *   (yayınlanmamış sınavlarda bile sınıf ortalaması ve derece karşılaştırması yapılmasını sağlar!).
     */
    fun buildStudentLongitudinalReport(
        studentId: String,
        studentName: String,
        studentNumber: String,
        exams: List<OpticalExamDefinition>,
        studentResultsByExamId: Map<String, OpticalStudentScanResult>,
        classReportsByExamId: Map<String, OpticalClassEvaluationReport> = emptyMap()
    ): OpticalStudentLongitudinalReport {
        val chronologicalExams = sortExamsChronological(exams)
        val examPoints = mutableListOf<OpticalStudentExamPoint>()
        val subjectPointsMap = LinkedHashMap<String, MutableList<Pair<OpticalSubjectExamPoint, OpticalSubjectScore>>>()
        val subjectDisplayNames = LinkedHashMap<String, String>()

        var prevScore: Double? = null
        var totalQuestions = 0
        var totalCorrect = 0
        var totalWrong = 0
        var totalBlank = 0
        var totalNetSum = 0.0

        chronologicalExams.forEach { exam ->
            val res = studentResultsByExamId[exam.id] ?: return@forEach
            val classReport = classReportsByExamId[exam.id]
            val publishedStats = exam.publishedClassStats

            val evalRaw = classReport?.evaluations?.firstOrNull {
                (studentId.isNotBlank() && it.result.studentId == studentId) ||
                    it.result.id == res.id ||
                    (studentNumber.isNotBlank() && it.result.studentNumber.trim() == studentNumber.trim())
            } ?: OpticalExamAnalyticsEngine.evaluateStudent(exam, res)

            val standing = publishedStats?.standingFor(res.studentId.ifBlank { studentId }, res.studentNumber.ifBlank { studentNumber })
            val classRank = when {
                classReport != null && evalRaw.classRank > 0 -> evalRaw.classRank
                standing != null && standing.rank > 0 -> standing.rank
                else -> null
            }
            val participantCount = when {
                classReport != null && classReport.participantCount > 0 -> classReport.participantCount
                publishedStats != null && publishedStats.participantCount > 0 -> publishedStats.participantCount
                else -> null
            }
            val percentile = when {
                standing != null && standing.percentile > 0.0 -> standing.percentile
                classRank != null && participantCount != null && participantCount > 0 ->
                    OpticalExamAnalyticsEngine.round2(((classRank.toDouble() / participantCount.toDouble()) * 100.0).coerceIn(1.0, 100.0))
                else -> null
            }
            val classAvg = when {
                classReport != null && classReport.participantCount > 0 -> classReport.avgScore100
                publishedStats != null && publishedStats.participantCount > 0 -> publishedStats.avgScore100
                else -> null
            }

            val evalWithRank = evalRaw.copy(classRank = classRank ?: 0)
            val deltaPrev = prevScore?.let { OpticalExamAnalyticsEngine.round2(evalWithRank.score100 - it) }
            val deltaClass = classAvg?.let { OpticalExamAnalyticsEngine.round2(evalWithRank.score100 - it) }
            prevScore = evalWithRank.score100

            examPoints.add(
                OpticalStudentExamPoint(
                    exam = exam,
                    evaluation = evalWithRank,
                    classAvgScore100 = classAvg,
                    classRank = classRank,
                    participantCount = participantCount,
                    percentile = percentile,
                    deltaFromPrevExam = deltaPrev,
                    deltaFromClassAvg = deltaClass
                )
            )

            totalQuestions += evalWithRank.totalQuestions
            totalCorrect += evalWithRank.totalCorrect
            totalWrong += evalWithRank.totalWrong
            totalBlank += evalWithRank.totalBlank
            totalNetSum += evalWithRank.totalNet

            // Ders bazlı zaman çizelgesi (aynı sınavda iki kez aynı canonical ders varsa birleştir)
            evalWithRank.subjectScores.forEach { ss ->
                val cKey = canonicalSubjectKey(ss.subjectName, ss.subjectId)
                subjectDisplayNames.putIfAbsent(cKey, canonicalSubjectDisplayName(cKey, ss.subjectName))

                val classSubjPct = classReport?.subjectSummaries
                    ?.firstOrNull { it.subjectId == ss.subjectId || canonicalSubjectKey(it.subjectName, it.subjectId) == cKey }
                    ?.successPercent
                    ?: publishedStats?.subjectAverages
                        ?.firstOrNull { it.subjectId == ss.subjectId || canonicalSubjectKey(it.subjectName, it.subjectId) == cKey }
                        ?.successPercent

                val pt = OpticalSubjectExamPoint(
                    examId = exam.id,
                    examTitle = exam.title,
                    examDateYmd = exam.examDateYmd,
                    studentPercent = ss.scorePercent,
                    studentNet = ss.net,
                    questionCount = ss.questionCount,
                    classAvgPercent = classSubjPct
                )
                subjectPointsMap.getOrPut(cKey) { mutableListOf() }.add(pt to ss)
            }
        }

        val participatedCount = examPoints.size
        val avgScore = if (participatedCount > 0) {
            OpticalExamAnalyticsEngine.round2(examPoints.sumOf { it.evaluation.score100 } / participatedCount)
        } else 0.0
        val avgNet = if (participatedCount > 0) {
            OpticalExamAnalyticsEngine.round2(totalNetSum / participatedCount)
        } else 0.0
        val overallAccuracy = if (totalQuestions > 0) {
            OpticalExamAnalyticsEngine.round2((totalCorrect.toDouble() / totalQuestions.toDouble()) * 100.0)
        } else 0.0

        val latestPt = examPoints.lastOrNull()
        val bestPt = examPoints.maxByOrNull { it.evaluation.score100 }
        val lastDelta = latestPt?.deltaFromPrevExam
        val recentVsEarlier = computeRecentVsEarlierDelta(examPoints.map { it.evaluation.score100 })

        val classDeltas = examPoints.mapNotNull { it.deltaFromClassAvg }
        val avgDeltaClass = if (classDeltas.isNotEmpty()) {
            OpticalExamAnalyticsEngine.round2(classDeltas.average())
        } else null

        val ranks = examPoints.mapNotNull { it.classRank }
        val avgRank = if (ranks.isNotEmpty()) OpticalExamAnalyticsEngine.round2(ranks.average()) else null
        val bestRank = ranks.minOrNull()

        val subjectProgressList = subjectPointsMap.map { (cKey, pairs) ->
            val timeline = pairs.map { it.first }
            val scores = pairs.map { it.second }
            val pcts = timeline.map { it.studentPercent }
            val classPcts = timeline.mapNotNull { it.classAvgPercent }
            val avgPct = OpticalExamAnalyticsEngine.round2(pcts.average())
            val avgClassPct = if (classPcts.isNotEmpty()) OpticalExamAnalyticsEngine.round2(classPcts.average()) else null
            val deltaClassPct = avgClassPct?.let { OpticalExamAnalyticsEngine.round2(avgPct - it) }
            val subjTrend = computeSubjectTrendDelta(pcts)

            OpticalStudentSubjectProgress(
                canonicalKey = cKey,
                displayName = subjectDisplayNames[cKey] ?: cKey.uppercase(TR_LOCALE),
                examCount = timeline.size,
                avgScorePercent = avgPct,
                latestScorePercent = pcts.lastOrNull() ?: 0.0,
                bestScorePercent = pcts.maxOrNull() ?: 0.0,
                lowestScorePercent = pcts.minOrNull() ?: 0.0,
                avgClassScorePercent = avgClassPct,
                deltaFromClassPercent = deltaClassPct,
                trendDeltaPercent = subjTrend,
                totalQuestions = scores.sumOf { it.questionCount },
                totalCorrect = scores.sumOf { it.correct },
                totalWrong = scores.sumOf { it.wrong },
                totalBlank = scores.sumOf { it.blank },
                totalNet = OpticalExamAnalyticsEngine.round2(scores.sumOf { it.net }),
                timeline = timeline
            )
        }.sortedWith(
            compareByDescending<OpticalStudentSubjectProgress> { it.examCount }
                .thenByDescending { it.avgScorePercent }
        )

        val strongest = subjectProgressList.maxByOrNull { it.avgScorePercent }
        val focus = subjectProgressList
            .takeIf { it.size >= 2 }
            ?.minByOrNull { it.avgScorePercent }
            ?.takeIf { strongest == null || it.canonicalKey != strongest.canonicalKey }
        val mostImproved = subjectProgressList
            .filter { (it.trendDeltaPercent ?: 0.0) > 0.5 }
            .maxByOrNull { it.trendDeltaPercent ?: 0.0 }

        val perfLabel = classifyStudentLongitudinalLabel(
            participatedCount = participatedCount,
            avgScore100 = avgScore,
            recentDelta = recentVsEarlier ?: lastDelta
        )

        return OpticalStudentLongitudinalReport(
            studentId = studentId,
            studentName = studentName,
            studentNumber = studentNumber,
            totalAvailableExamCount = exams.size,
            participatedExamCount = participatedCount,
            overallAvgScore100 = avgScore,
            overallAvgNet = avgNet,
            overallAccuracyPercent = overallAccuracy,
            totalQuestionsSolved = totalQuestions,
            totalCorrect = totalCorrect,
            totalWrong = totalWrong,
            totalBlank = totalBlank,
            latestExamPoint = latestPt,
            bestExamPoint = bestPt,
            lastExamDelta = lastDelta,
            recentVsEarlierDelta = recentVsEarlier,
            avgDeltaFromClass = avgDeltaClass,
            avgClassRank = avgRank,
            bestClassRank = bestRank,
            performanceLabel = perfLabel,
            examTimelineChronological = examPoints,
            examHistoryNewestFirst = examPoints.reversed(),
            subjectProgressList = subjectProgressList,
            strongestSubject = strongest,
            focusSubject = focus,
            mostImprovedSubject = mostImproved
        )
    }

    /**
     * Öğretmen ekranı için sınıfın tüm sınavlardaki bütünsel + ders bazlı + öğrenci bazlı genel gelişim raporu.
     */
    fun buildClassLongitudinalReport(
        exams: List<OpticalExamDefinition>,
        resultsByExamId: Map<String, List<OpticalStudentScanResult>>,
        rosterStudents: List<Student>
    ): OpticalClassLongitudinalReport {
        val chronologicalExams = sortExamsChronological(exams)
        val classReportsByExamId = LinkedHashMap<String, OpticalClassEvaluationReport>()
        val classPoints = mutableListOf<OpticalClassExamPoint>()
        val subjectPointsMap = LinkedHashMap<String, MutableList<OpticalClassSubjectPoint>>()
        val subjectDisplayNames = LinkedHashMap<String, String>()

        var totalScannedSheets = 0
        var prevClassAvg: Double? = null

        chronologicalExams.forEach { exam ->
            val rawResults = resultsByExamId[exam.id].orEmpty()
            if (rawResults.isNotEmpty()) {
                val report = OpticalExamAnalyticsEngine.evaluateClass(exam, rawResults)
                classReportsByExamId[exam.id] = report
                totalScannedSheets += report.participantCount
                val deltaPrev = prevClassAvg?.let { OpticalExamAnalyticsEngine.round2(report.avgScore100 - it) }
                prevClassAvg = report.avgScore100

                classPoints.add(
                    OpticalClassExamPoint(
                        exam = exam,
                        participantCount = report.participantCount,
                        avgScore100 = report.avgScore100,
                        highestScore100 = report.highestScore100,
                        lowestScore100 = report.lowestScore100,
                        avgNet = report.avgNet,
                        deltaFromPrevExam = deltaPrev,
                        scoreBuckets = report.scoreBuckets,
                        subjectSummaries = report.subjectSummaries
                    )
                )

                report.subjectSummaries.forEach { ss ->
                    val cKey = canonicalSubjectKey(ss.subjectName, ss.subjectId)
                    subjectDisplayNames.putIfAbsent(cKey, canonicalSubjectDisplayName(cKey, ss.subjectName))
                    subjectPointsMap.getOrPut(cKey) { mutableListOf() }.add(
                        OpticalClassSubjectPoint(
                            examId = exam.id,
                            examTitle = exam.title,
                            examDateYmd = exam.examDateYmd,
                            avgSuccessPercent = ss.successPercent,
                            avgNet = ss.avgNet,
                            questionCount = ss.questionCount
                        )
                    )
                }
            } else {
                // Yerel tarama yoksa ama yayınlanmış istatistik gömülüyse sınıf trendinde yine göster (0 ek okuma)
                val stats = exam.publishedClassStats
                if (stats != null && stats.participantCount > 0) {
                    val deltaPrev = prevClassAvg?.let { OpticalExamAnalyticsEngine.round2(stats.avgScore100 - it) }
                    prevClassAvg = stats.avgScore100
                    val summaries = stats.subjectAverages.map { s ->
                        OpticalSubjectClassSummary(
                            subjectId = s.subjectId,
                            subjectName = s.subjectName,
                            questionCount = s.questionCount,
                            avgCorrect = s.avgCorrect,
                            avgWrong = s.avgWrong,
                            avgBlank = s.avgBlank,
                            avgNet = s.avgNet,
                            successPercent = s.successPercent
                        )
                    }
                    classPoints.add(
                        OpticalClassExamPoint(
                            exam = exam,
                            participantCount = stats.participantCount,
                            avgScore100 = stats.avgScore100,
                            highestScore100 = stats.highestScore100,
                            lowestScore100 = stats.lowestScore100,
                            avgNet = stats.avgNet,
                            deltaFromPrevExam = deltaPrev,
                            scoreBuckets = stats.scoreBuckets,
                            subjectSummaries = summaries
                        )
                    )
                    summaries.forEach { ss ->
                        val cKey = canonicalSubjectKey(ss.subjectName, ss.subjectId)
                        subjectDisplayNames.putIfAbsent(cKey, canonicalSubjectDisplayName(cKey, ss.subjectName))
                        subjectPointsMap.getOrPut(cKey) { mutableListOf() }.add(
                            OpticalClassSubjectPoint(
                                examId = exam.id,
                                examTitle = exam.title,
                                examDateYmd = exam.examDateYmd,
                                avgSuccessPercent = ss.successPercent,
                                avgNet = ss.avgNet,
                                questionCount = ss.questionCount
                            )
                        )
                    }
                }
            }
        }

        val evaluatedCount = classPoints.size
        val overallAvg = if (evaluatedCount > 0) {
            OpticalExamAnalyticsEngine.round2(classPoints.sumOf { it.avgScore100 } / evaluatedCount)
        } else 0.0
        val latestPoint = classPoints.lastOrNull()
        val recentVsEarlier = computeRecentVsEarlierDelta(classPoints.map { it.avgScore100 })
        val avgParticipation = if (evaluatedCount > 0 && rosterStudents.isNotEmpty()) {
            val avgP = classPoints.sumOf { it.participantCount }.toDouble() / evaluatedCount
            OpticalExamAnalyticsEngine.round2(((avgP / rosterStudents.size.toDouble()) * 100.0).coerceIn(0.0, 100.0))
        } else null

        val subjectProgressList = subjectPointsMap.map { (cKey, timeline) ->
            val pcts = timeline.map { it.avgSuccessPercent }
            OpticalClassSubjectProgress(
                canonicalKey = cKey,
                displayName = subjectDisplayNames[cKey] ?: cKey.uppercase(TR_LOCALE),
                examCount = timeline.size,
                avgSuccessPercent = OpticalExamAnalyticsEngine.round2(pcts.average()),
                latestSuccessPercent = pcts.lastOrNull() ?: 0.0,
                bestSuccessPercent = pcts.maxOrNull() ?: 0.0,
                lowestSuccessPercent = pcts.minOrNull() ?: 0.0,
                trendDeltaPercent = computeSubjectTrendDelta(pcts),
                timeline = timeline
            )
        }.sortedWith(
            compareByDescending<OpticalClassSubjectProgress> { it.examCount }
                .thenByDescending { it.avgSuccessPercent }
        )

        // Öğrenci bazlı özetler (sınıf listesindeki tüm öğrenciler + harici okunanlar)
        val rosterById = rosterStudents.associateBy { it.id }
        val rosterByNumber = rosterStudents
            .filter { it.studentNumber.isNotBlank() }
            .associateBy { it.studentNumber.trim() }

        val perStudentResults = LinkedHashMap<String, MutableMap<String, OpticalStudentScanResult>>()
        val studentIdentity = LinkedHashMap<String, Pair<String, String>>() // key -> (name, number)

        rosterStudents.forEach { st ->
            studentIdentity[st.id] = st.fullName to st.studentNumber
            perStudentResults[st.id] = LinkedHashMap()
        }

        chronologicalExams.forEach { exam ->
            resultsByExamId[exam.id].orEmpty().forEach { res ->
                val matchedRoster = res.studentId.takeIf { it.isNotBlank() }?.let { rosterById[it] }
                    ?: res.studentNumber.trim().takeIf { it.isNotBlank() }?.let { rosterByNumber[it] }
                val key = matchedRoster?.id
                    ?: res.studentId.takeIf { it.isNotBlank() }
                    ?: res.studentNumber.trim().takeIf { it.isNotBlank() }?.let { "num_$it" }
                    ?: "raw_${res.studentName.trim().lowercase(TR_LOCALE)}"
                val dispName = matchedRoster?.fullName ?: res.studentName.ifBlank { "Öğrenci" }
                val dispNum = matchedRoster?.studentNumber ?: res.studentNumber
                studentIdentity.putIfAbsent(key, dispName to dispNum)
                perStudentResults.getOrPut(key) { LinkedHashMap() }[exam.id] = res
            }
        }

        val studentSummaries = perStudentResults.map { (key, resByExam) ->
            val (name, number) = studentIdentity[key] ?: ("Öğrenci" to "")
            val fullReport = buildStudentLongitudinalReport(
                studentId = key,
                studentName = name,
                studentNumber = number,
                exams = chronologicalExams,
                studentResultsByExamId = resByExam,
                classReportsByExamId = classReportsByExamId
            )
            OpticalStudentLongitudinalSummary(
                studentId = key,
                studentName = name,
                studentNumber = number,
                participatedCount = fullReport.participatedExamCount,
                totalEvaluatedExams = evaluatedCount,
                avgScore100 = fullReport.overallAvgScore100,
                latestScore100 = fullReport.latestExamPoint?.evaluation?.score100,
                bestScore100 = fullReport.bestExamPoint?.evaluation?.score100,
                trendDelta = fullReport.recentVsEarlierDelta ?: fullReport.lastExamDelta,
                deltaFromClassAvg = fullReport.avgDeltaFromClass,
                strongestSubjectName = fullReport.strongestSubject?.displayName,
                focusSubjectName = fullReport.focusSubject?.displayName,
                sparklineScores = fullReport.examTimelineChronological.takeLast(8).map { it.evaluation.score100 }
            )
        }.sortedWith(
            compareByDescending<OpticalStudentLongitudinalSummary> { it.participatedCount > 0 }
                .thenByDescending { it.avgScore100 }
                .thenBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.studentName.lowercase(TR_LOCALE) }
        )

        return OpticalClassLongitudinalReport(
            totalExamCount = exams.size,
            evaluatedExamCount = evaluatedCount,
            totalScannedSheets = totalScannedSheets,
            overallClassAvgScore100 = overallAvg,
            latestClassAvgScore100 = latestPoint?.avgScore100,
            classTrendDelta = latestPoint?.deltaFromPrevExam,
            recentVsEarlierDelta = recentVsEarlier,
            avgParticipationRatePercent = avgParticipation,
            highestExamPoint = classPoints.maxByOrNull { it.avgScore100 },
            lowestExamPoint = classPoints.minByOrNull { it.avgScore100 },
            examTimelineChronological = classPoints,
            examHistoryNewestFirst = classPoints.reversed(),
            subjectProgressList = subjectProgressList,
            studentSummaries = studentSummaries
        )
    }

    /**
     * Bir öğrencinin öğretmen tarafındaki tüm sınavlardaki sonuç haritasını (ID veya okul no eşleşmesiyle) çıkarır.
     */
    fun extractResultsForStudent(
        studentId: String,
        studentNumber: String,
        resultsByExamId: Map<String, List<OpticalStudentScanResult>>
    ): Map<String, OpticalStudentScanResult> {
        val cleanId = studentId.trim()
        val cleanNum = studentNumber.trim()
        val out = LinkedHashMap<String, OpticalStudentScanResult>()
        resultsByExamId.forEach { (examId, list) ->
            val match = list.firstOrNull { r ->
                (cleanId.isNotBlank() && r.studentId == cleanId) ||
                    (cleanId.startsWith("num_") && cleanNum.isNotBlank() && r.studentNumber.trim() == cleanNum) ||
                    (cleanNum.isNotBlank() && r.studentNumber.trim() == cleanNum)
            }
            if (match != null) {
                out[examId] = match
            }
        }
        return out
    }

    /**
     * 4+ sınav varsa son 3 sınavın ortalamasını önceki sınavların ortalamasıyla karşılaştırır;
     * 2-3 sınav varsa son sınav ile ilk sınav arasındaki farkı verir.
     */
    private fun computeRecentVsEarlierDelta(scores: List<Double>): Double? {
        if (scores.size < 2) return null
        if (scores.size < 4) {
            return OpticalExamAnalyticsEngine.round2(scores.last() - scores.first())
        }
        val recentCount = minOf(3, scores.size / 2)
        val recentAvg = scores.takeLast(recentCount).average()
        val earlierAvg = scores.dropLast(recentCount).average()
        return OpticalExamAnalyticsEngine.round2(recentAvg - earlierAvg)
    }

    private fun computeSubjectTrendDelta(percents: List<Double>): Double? {
        if (percents.size < 2) return null
        if (percents.size < 4) {
            return OpticalExamAnalyticsEngine.round2(percents.last() - percents.first())
        }
        val recentAvg = percents.takeLast(2).average()
        val earlierAvg = percents.dropLast(2).average()
        return OpticalExamAnalyticsEngine.round2(recentAvg - earlierAvg)
    }

    private fun classifyStudentLongitudinalLabel(
        participatedCount: Int,
        avgScore100: Double,
        recentDelta: Double?
    ): String {
        if (participatedCount == 0) return "Henüz Sınav Yok"
        val trend = recentDelta ?: 0.0
        return when {
            avgScore100 >= 85.0 && trend >= -2.0 -> "Üstün ve İstikrarlı"
            avgScore100 >= 85.0 -> "Üstün Başarı"
            trend >= 5.0 -> "Güçlü Yükseliş"
            avgScore100 >= 70.0 && abs(trend) <= 4.0 -> "İyi ve Dengeli"
            avgScore100 >= 70.0 && trend < -4.0 -> "Dikkat • Hafif Düşüş"
            avgScore100 >= 55.0 && trend >= 2.0 -> "Gelişiyor"
            avgScore100 >= 55.0 -> "Gelişmekte"
            else -> "Bireysel Destek Önerilir"
        }
    }
}
