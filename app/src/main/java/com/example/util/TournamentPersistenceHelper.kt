package com.example.util

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.StarRewardRecord
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentMatchType
import com.example.data.model.TournamentStarRewards
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentType
import com.example.data.model.WinnerSelectionMethod
import com.example.data.repository.StarRewardPersistenceHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Turnuva ve Maç Kalıcı Veri Yöneticisi (Persistence & Firestore Sync)
 * - SharedPreferences (Hızlı, sıfır gecikmeli yerel depolama)
 * - Firestore (Bulut yedekleme ve senkronizasyon)
 * - Otomatik Yıldız Ödülü Dağıtımı ve Turnuva Silindiğinde Güvenli Geri Alma (Rollback)
 */
object TournamentPersistenceHelper {
    private const val TAG = "TournamentPersistence"
    private const val PREFS_NAME = "biriz_tournaments_prefs"
    private const val KEY_TOURNAMENTS_PREFIX = "tournaments_"
    private const val KEY_MATCHES_PREFIX = "matches_"
    const val HOME_SYNC_TTL_MS = 15L * 60_000L
    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val lastOneShotSyncAtMs = ConcurrentHashMap<String, Long>()

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------
    // TURNUVALAR CRUD
    // -------------------------------------------------------------
    fun loadTournaments(context: Context, classId: String): List<Tournament> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("$KEY_TOURNAMENTS_PREFIX$classId", null) ?: return emptyList()

        return try {
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<Tournament>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val starObj = obj.optJSONObject("starRewards")
                val starRewards = TournamentStarRewards(
                    enabled = starObj?.optBoolean("enabled", true) ?: true,
                    firstPlaceStars = starObj?.optInt("firstPlaceStars", 10) ?: 10,
                    secondPlaceStars = starObj?.optInt("secondPlaceStars", 6) ?: 6,
                    thirdPlaceStars = starObj?.optInt("thirdPlaceStars", 4) ?: 4,
                    participationStars = starObj?.optInt("participationStars", 1) ?: 1,
                    winBonusStars = starObj?.optInt("winBonusStars", 0) ?: 0,
                    distributed = starObj?.optBoolean("distributed", false) ?: false,
                    distributedAt = if (starObj?.has("distributedAt") == true) starObj.optLong("distributedAt") else null
                )

                val participantsList = mutableListOf<String>()
                val partArray = obj.optJSONArray("participants")
                if (partArray != null) {
                    for (j in 0 until partArray.length()) {
                        participantsList.add(partArray.getString(j))
                    }
                }

                list.add(
                    Tournament(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        classRoomId = obj.optString("classRoomId", classId),
                        name = obj.optString("name", "Turnuva"),
                        description = obj.optString("description", ""),
                        type = try { TournamentType.valueOf(obj.optString("type", "ELEME")) } catch (_: Exception) { TournamentType.ELEME },
                        matchType = try { TournamentMatchType.valueOf(obj.optString("matchType", "TEK_MAC")) } catch (_: Exception) { TournamentMatchType.TEK_MAC },
                        fixtureType = obj.optString("fixtureType", "all"),
                        winnerSelectionMethod = try { WinnerSelectionMethod.valueOf(obj.optString("winnerSelectionMethod", "WINNER")) } catch (_: Exception) { WinnerSelectionMethod.WINNER },
                        currentRound = obj.optInt("currentRound", 1),
                        participants = participantsList,
                        status = try { TournamentStatus.valueOf(obj.optString("status", "DEVAM_EDIYOR")) } catch (_: Exception) { TournamentStatus.DEVAM_EDIYOR },
                        winnerName = obj.optString("winnerName", "").takeIf { it.isNotEmpty() },
                        winnerId = obj.optString("winnerId", "").takeIf { it.isNotEmpty() },
                        runnerUpName = obj.optString("runnerUpName", "").takeIf { it.isNotEmpty() },
                        runnerUpId = obj.optString("runnerUpId", "").takeIf { it.isNotEmpty() },
                        thirdPlaceName = obj.optString("thirdPlaceName", "").takeIf { it.isNotEmpty() },
                        thirdPlaceId = obj.optString("thirdPlaceId", "").takeIf { it.isNotEmpty() },
                        pointsWin = obj.optInt("pointsWin", 3),
                        pointsDraw = obj.optInt("pointsDraw", 1),
                        pointsLoss = obj.optInt("pointsLoss", 0),
                        groupCount = obj.optInt("groupCount", 2),
                        groupNaming = obj.optString("groupNaming", "letters"),
                        advancingPerGroup = obj.optInt("advancingPerGroup", 2),
                        currentStage = obj.optString("currentStage", "group"),
                        starRewards = starRewards,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            // Tamamlanmış turnuvalarda podyum derecelerinin doğruluğunu otomatik kontrol et ve onar
            val repairedTournaments = mutableListOf<Tournament>()
            for (idx in list.indices) {
                val t = list[idx]
                if (t.status == TournamentStatus.TAMAMLANDI) {
                    val mList = loadMatches(context, t.id)
                    if (mList.isNotEmpty()) {
                        val resolvedPairs = TournamentOutcomeHelper.resolveParticipantPairs(t.participants, mList)
                        val standings = TournamentEngine.calculateStandings(
                            participants = resolvedPairs,
                            matches = mList,
                            pointsWin = t.pointsWin,
                            pointsDraw = t.pointsDraw,
                            pointsLoss = t.pointsLoss
                        )
                        val podium = TournamentEngine.determinePodium(t, mList, standings)
                        if (podium.first != null && (t.winnerId != podium.first?.first || t.runnerUpId != podium.second?.first || t.thirdPlaceId != podium.third?.first)) {
                            val corrected = t.copy(
                                winnerId = podium.first?.first,
                                winnerName = podium.first?.second,
                                runnerUpId = podium.second?.first,
                                runnerUpName = podium.second?.second,
                                thirdPlaceId = podium.third?.first,
                                thirdPlaceName = podium.third?.second,
                                starRewards = t.starRewards.copy(distributed = true)
                            )
                            list[idx] = corrected
                            repairedTournaments.add(corrected)
                            if (corrected.starRewards.enabled) {
                                distributeTournamentStars(context, classId, corrected, forceUpdate = true)
                            }
                        }
                    }
                }
            }
            if (repairedTournaments.isNotEmpty()) {
                saveTournamentsDelta(context, classId, list, repairedTournaments)
            }

            list.filter { it.id.isNotBlank() && it.name.isNotBlank() }.sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading tournaments", e)
            emptyList()
        }
    }

    private fun saveTournamentsToLocalPrefsOnly(context: Context, classId: String, tournaments: List<Tournament>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray()
        tournaments.forEach { t ->
            array.put(serializeTournament(t))
        }
        prefs.edit().putString("$KEY_TOURNAMENTS_PREFIX$classId", array.toString()).apply()
    }

    private fun saveMatchesToLocalPrefsOnly(context: Context, tournamentId: String, matches: List<TournamentMatch>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray()
        matches.forEach { m ->
            array.put(serializeMatch(m))
        }
        prefs.edit().putString("$KEY_MATCHES_PREFIX$tournamentId", array.toString()).apply()
    }

    fun saveTournaments(context: Context, classId: String, tournaments: List<Tournament>) {
        saveTournamentsDelta(context, classId, tournaments, tournaments)
    }

    /**
     * Tüm turnuva listesini yerelde güncelleyip Firestore'a yalnızca değişen/eklenen turnuva
     * belgelerini yazar (her maç kaydında geçmiş tüm turnuvaları yeniden yazmayı önler).
     */
    fun saveTournamentsDelta(
        context: Context,
        classId: String,
        allTournaments: List<Tournament>,
        changedTournaments: List<Tournament>
    ) {
        saveTournamentsToLocalPrefsOnly(context, classId, allTournaments)
        try {
            SmartBoardHelper.notifyDataChanged(context, classId)
        } catch (_: Exception) {}

        if (changedTournaments.isNotEmpty()) {
            syncScope.launch {
                uploadTournamentsToFirestore(context, classId, changedTournaments)
            }
        }
    }

    // -------------------------------------------------------------
    // MAÇLAR CRUD
    // -------------------------------------------------------------
    fun loadMatches(context: Context, tournamentId: String): List<TournamentMatch> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("$KEY_MATCHES_PREFIX$tournamentId", null) ?: return emptyList()

        return try {
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<TournamentMatch>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    TournamentMatch(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        tournamentId = obj.optString("tournamentId", tournamentId),
                        round = obj.optInt("round", 1),
                        player1Id = obj.optString("player1Id", ""),
                        player2Id = obj.optString("player2Id", ""),
                        player1Name = obj.optString("player1Name", ""),
                        player2Name = obj.optString("player2Name", ""),
                        winnerId = obj.optString("winnerId", "").takeIf { it.isNotEmpty() },
                        score1 = if (obj.has("score1")) obj.optInt("score1") else null,
                        score2 = if (obj.has("score2")) obj.optInt("score2") else null,
                        status = obj.optString("status", "pending"),
                        matchCode = obj.optString("matchCode", ""),
                        isDoubleMatch = obj.optBoolean("isDoubleMatch", false),
                        pairCode = obj.optString("pairCode", "").takeIf { it.isNotEmpty() },
                        isTieBreaker = obj.optBoolean("isTieBreaker", false),
                        isThirdPlaceMatch = obj.optBoolean("isThirdPlaceMatch", false),
                        player1Source = obj.optString("player1Source", "").takeIf { it.isNotEmpty() },
                        player2Source = obj.optString("player2Source", "").takeIf { it.isNotEmpty() },
                        groupId = obj.optString("groupId", "").takeIf { it.isNotEmpty() },
                        groupName = obj.optString("groupName", "").takeIf { it.isNotEmpty() },
                        stage = obj.optString("stage", "knockout"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            list.sortedWith(compareBy({ it.round }, { it.matchCode }))
        } catch (e: Exception) {
            Log.e(TAG, "Error loading matches", e)
            emptyList()
        }
    }

    fun saveMatches(context: Context, tournamentId: String, matches: List<TournamentMatch>) {
        saveMatchesDelta(context, tournamentId, matches, matches)
    }

    /**
     * Tüm fikstürü yerelde güncelleyip Firestore'a yalnızca gerçekten değişen/eklenen maç
     * belgelerini yazar (tek skor girişinde 30-60 maçın tamamını yeniden yazmayı engeller).
     */
    fun saveMatchesDelta(
        context: Context,
        tournamentId: String,
        allMatches: List<TournamentMatch>,
        changedMatches: List<TournamentMatch>
    ) {
        saveMatchesToLocalPrefsOnly(context, tournamentId, allMatches)
        try {
            SmartBoardHelper.notifyDataChanged(context, "")
        } catch (_: Exception) {}

        if (changedMatches.isNotEmpty()) {
            syncScope.launch {
                uploadMatchesToFirestore(context, tournamentId, changedMatches)
            }
        }
    }

    // -------------------------------------------------------------
    // YENİ TURNUVA VE FİKSTÜR OLUŞTURMA
    // -------------------------------------------------------------
    fun createTournament(
        context: Context,
        classRoomId: String,
        tournament: Tournament,
        participantsPairs: List<Pair<String, String>> // Pair(id, name)
    ): Tournament {
        val currentTournaments = loadTournaments(context, classRoomId).toMutableList()
        currentTournaments.add(0, tournament)
        saveTournamentsDelta(context, classRoomId, currentTournaments, listOf(tournament))

        val isDouble = tournament.matchType == TournamentMatchType.CIFT_MAC

        // Fikstürü türet
        val generatedMatches = when (tournament.type) {
            TournamentType.ELEME -> {
                TournamentEngine.generateKnockoutFixture(
                    tournamentId = tournament.id,
                    participants = participantsPairs,
                    isDoubleMatch = isDouble,
                    allTree = tournament.fixtureType == "all"
                )
            }
            TournamentType.LIG -> {
                TournamentEngine.generateRoundRobinFixture(
                    tournamentId = tournament.id,
                    participants = participantsPairs,
                    isDoubleMatch = isDouble
                )
            }
            TournamentType.GRUP -> {
                TournamentEngine.generateGroupFixtures(
                    tournamentId = tournament.id,
                    participants = participantsPairs,
                    groupCount = tournament.groupCount,
                    groupNaming = tournament.groupNaming,
                    isDoubleMatch = isDouble
                )
            }
            TournamentType.GRUP_ELEME -> {
                TournamentEngine.generateGroupFixtures(
                    tournamentId = tournament.id,
                    participants = participantsPairs,
                    groupCount = tournament.groupCount,
                    groupNaming = tournament.groupNaming,
                    isDoubleMatch = isDouble
                )
            }
        }

        saveMatches(context, tournament.id, generatedMatches)
        return tournament
    }

    // -------------------------------------------------------------
    // MAÇ SONUCU KAYDI VE AĞAÇ İLERLEMESİ
    // -------------------------------------------------------------
    fun recordMatchResult(
        context: Context,
        classRoomId: String,
        tournamentId: String,
        matchId: String,
        score1: Int?,
        score2: Int?,
        winnerId: String?
    ): Pair<Tournament, List<TournamentMatch>> {
        val tournaments = loadTournaments(context, classRoomId).toMutableList()
        val tIdx = tournaments.indexOfFirst { it.id == tournamentId }
        val tournament = if (tIdx != -1) tournaments[tIdx] else return Pair(Tournament(classRoomId = classRoomId, name = ""), emptyList())

        val originalMatchesById = loadMatches(context, tournamentId).associateBy { it.id }
        val currentMatches = originalMatchesById.values.toMutableList()
        val mIdx = currentMatches.indexOfFirst { it.id == matchId }
        if (mIdx == -1) return Pair(tournament, currentMatches)

        val match = currentMatches[mIdx]
        val updatedMatch = match.copy(
            score1 = score1,
            score2 = score2,
            winnerId = winnerId,
            status = "completed"
        )
        currentMatches[mIdx] = updatedMatch

        var refreshedMatches = currentMatches.toList()
        val isKnockoutStage = tournament.type == TournamentType.ELEME || (tournament.type == TournamentType.GRUP_ELEME && match.stage == "knockout")

        if (isKnockoutStage) {
            val baseCode = TournamentEngine.getBaseMatchCode(match.matchCode)

            if (match.isDoubleMatch) {
                // Çift maçlı (Rövanşlı) karşılaşmada beraberlik bozma maçı kontrolü
                val tieBreaker = TournamentEngine.checkDoubleMatchTieBreaker(tournament, refreshedMatches, updatedMatch)
                if (tieBreaker != null) {
                    refreshedMatches = refreshedMatches + tieBreaker
                }
            }

            // Eleme ağacını kesin ve hatasız senkronize et:
            // Kaybeden değil daima kazanan tur atlar, 3.lük maçına ise yarı final mağlupları yerleşir.
            refreshedMatches = TournamentEngine.syncKnockoutTree(
                matches = refreshedMatches,
                selectionMethod = tournament.winnerSelectionMethod
            )
        }

        val changedMatches = refreshedMatches.filter { candidate ->
            val prev = originalMatchesById[candidate.id]
            prev == null || prev != candidate
        }
        saveMatchesDelta(context, tournamentId, refreshedMatches, changedMatches)

        // 3. Turnuva Tamamlandı mı?
        val allFinished = refreshedMatches.isNotEmpty() && refreshedMatches.all { it.status == "completed" }
        var updatedTournament = tournament.copy(updatedAt = System.currentTimeMillis())

        if (allFinished && tournament.status != TournamentStatus.TAMAMLANDI) {
            val resolvedPairs = TournamentOutcomeHelper.resolveParticipantPairs(tournament.participants, refreshedMatches)
            val standings = TournamentEngine.calculateStandings(
                participants = resolvedPairs,
                matches = refreshedMatches,
                pointsWin = tournament.pointsWin,
                pointsDraw = tournament.pointsDraw,
                pointsLoss = tournament.pointsLoss
            )
            val podium = TournamentEngine.determinePodium(tournament, refreshedMatches, standings)

            updatedTournament = updatedTournament.copy(
                status = TournamentStatus.TAMAMLANDI,
                winnerId = podium.first?.first,
                winnerName = podium.first?.second,
                runnerUpId = podium.second?.first,
                runnerUpName = podium.second?.second,
                thirdPlaceId = podium.third?.first,
                thirdPlaceName = podium.third?.second,
                starRewards = updatedTournament.starRewards.copy(
                    distributed = true,
                    distributedAt = System.currentTimeMillis()
                )
            )

            // Yıldızları Dağıt
            distributeTournamentStars(context, classRoomId, updatedTournament, forceUpdate = true)
        }

        tournaments[tIdx] = updatedTournament
        saveTournamentsDelta(context, classRoomId, tournaments, listOf(updatedTournament))

        return Pair(updatedTournament, refreshedMatches)
    }

    /**
     * Grup + Eleme formatında, grup maçları tamamlandıktan sonra
     * lider ve ikincilerden eleme (play-off) ağacı maçlarını türetir ve kaydeder.
     */
    fun generateAndSaveKnockoutFromGroups(
        context: Context,
        classRoomId: String,
        tournamentId: String
    ): List<TournamentMatch> {
        val tournaments = loadTournaments(context, classRoomId)
        val tournament = tournaments.find { it.id == tournamentId } ?: return emptyList()
        val currentMatches = loadMatches(context, tournamentId)

        // Zaten knockout maçları varsa tekrar üretme
        val existingKnockouts = currentMatches.filter { it.stage == "knockout" }
        if (existingKnockouts.isNotEmpty()) {
            return currentMatches
        }

        // Grup maçlarını grupla
        val groupMatchesMap = currentMatches.filter { it.stage != "knockout" }
            .groupBy { it.groupId ?: it.groupName ?: "G1" }
        val groupStandingsMap = mutableMapOf<String, List<TournamentStanding>>()

        groupMatchesMap.forEach { (gId, gMatches) ->
            val groupParticipants = gMatches.flatMap {
                listOf(Pair(it.player1Id, it.player1Name), Pair(it.player2Id, it.player2Name))
            }.filter { it.first.isNotBlank() && it.first != "BYE" }.distinctBy { it.first }

            val standings = TournamentEngine.calculateStandings(
                participants = groupParticipants,
                matches = gMatches,
                pointsWin = tournament.pointsWin,
                pointsDraw = tournament.pointsDraw,
                pointsLoss = tournament.pointsLoss
            )
            groupStandingsMap[gId] = standings
        }

        val isDouble = tournament.matchType == TournamentMatchType.CIFT_MAC
        val knockoutMatches = TournamentEngine.generateKnockoutFromGroups(
            tournament = tournament,
            groupStandingsMap = groupStandingsMap,
            isDoubleMatch = isDouble
        )

        val updatedMatches = currentMatches + knockoutMatches
        saveMatchesDelta(context, tournamentId, updatedMatches, knockoutMatches)
        return updatedMatches
    }

    // -------------------------------------------------------------
    // YILDIZ ÖDÜLLERİNİ DAĞITMA & SİLME GERİ ALMA (ROLLBACK)
    // -------------------------------------------------------------
    fun distributeTournamentStars(
        context: Context,
        classRoomId: String,
        tournament: Tournament,
        forceUpdate: Boolean = false
    ) {
        if (!tournament.starRewards.enabled) return
        if (tournament.starRewards.distributed && !forceUpdate) return

        if (forceUpdate) {
            // Önceki ödül kayıtlarını temizle (derece güncellenirken mükerrer yıldız olmaması için)
            val existing = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
            val prefix = "Turnuva Ödülü: [${tournament.name}]"
            val participationPrefix = "Turnuva Katılım Ödülü: [${tournament.name}]"
            val oldIds = existing
                .filter { it.note.startsWith(prefix) || it.note.startsWith(participationPrefix) }
                .map { it.id }
                .toSet()
            if (oldIds.isNotEmpty()) {
                StarRewardPersistenceHelper.deleteRecordsByIds(context, classRoomId, oldIds, trackManualDeletion = false)
            }
        }

        val rewards = tournament.starRewards
        val starRecords = mutableListOf<StarRewardRecord>()
        val now = System.currentTimeMillis()

        // 1. Şampiyon Yıldızı
        tournament.winnerId?.let { wId ->
            if (rewards.firstPlaceStars > 0) {
                starRecords.add(
                    StarRewardRecord(
                        id = UUID.randomUUID().toString(),
                        classId = classRoomId,
                        studentId = wId,
                        studentName = tournament.winnerName ?: "Şampiyon",
                        studentNumber = "",
                        categoryId = "beden_egitimi",
                        categoryName = "Turnuva Şampiyonu 🏆",
                        starCount = rewards.firstPlaceStars,
                        note = "Turnuva Ödülü: [${tournament.name}] Şampiyonluğu 🥇 (+${rewards.firstPlaceStars}⭐)",
                        timestamp = now
                    )
                )
            }
        }

        // 2. İkinci Yıldızı
        tournament.runnerUpId?.let { rId ->
            if (rewards.secondPlaceStars > 0) {
                starRecords.add(
                    StarRewardRecord(
                        id = UUID.randomUUID().toString(),
                        classId = classRoomId,
                        studentId = rId,
                        studentName = tournament.runnerUpName ?: "2. Oyuncu",
                        studentNumber = "",
                        categoryId = "beden_egitimi",
                        categoryName = "Turnuva İkincisi 🥈",
                        starCount = rewards.secondPlaceStars,
                        note = "Turnuva Ödülü: [${tournament.name}] İkinciliği 🥈 (+${rewards.secondPlaceStars}⭐)",
                        timestamp = now
                    )
                )
            }
        }

        // 3. Üçüncü Yıldızı
        tournament.thirdPlaceId?.let { thId ->
            if (rewards.thirdPlaceStars > 0) {
                starRecords.add(
                    StarRewardRecord(
                        id = UUID.randomUUID().toString(),
                        classId = classRoomId,
                        studentId = thId,
                        studentName = tournament.thirdPlaceName ?: "3. Oyuncu",
                        studentNumber = "",
                        categoryId = "beden_egitimi",
                        categoryName = "Turnuva Üçüncüsü 🥉",
                        starCount = rewards.thirdPlaceStars,
                        note = "Turnuva Ödülü: [${tournament.name}] Üçüncülüğü 🥉 (+${rewards.thirdPlaceStars}⭐)",
                        timestamp = now
                    )
                )
            }
        }

        // 4. Katılım Yıldızı (Tüm katılımcılara)
        if (rewards.participationStars > 0) {
            val podiumIds = setOfNotNull(tournament.winnerId, tournament.runnerUpId, tournament.thirdPlaceId)
            tournament.participants.forEach { partId ->
                if (!partId.startsWith("extra:") && !podiumIds.contains(partId)) {
                    starRecords.add(
                        StarRewardRecord(
                            id = UUID.randomUUID().toString(),
                            classId = classRoomId,
                            studentId = partId,
                            studentName = "Öğrenci",
                            studentNumber = "",
                            categoryId = "beden_egitimi",
                            categoryName = "Turnuva Katılımı 🎖️",
                            starCount = rewards.participationStars,
                            note = "Turnuva Katılım Ödülü: [${tournament.name}] (+${rewards.participationStars}⭐)",
                            timestamp = now
                        )
                    )
                }
            }
        }

        if (starRecords.isNotEmpty()) {
            StarRewardPersistenceHelper.addStarRecords(context, classRoomId, starRecords)
        }
    }

    /**
     * Turnuva Silme ve Güvenli Geri Alma (Rollback)
     * Turnuva silinirse o turnuvaya ait tüm maç alt koleksiyonu ve dağıtılan yıldızlar hatasız silinir.
     */
    fun deleteTournament(context: Context, classRoomId: String, tournamentId: String) {
        val tournaments = loadTournaments(context, classRoomId).toMutableList()
        val tournament = tournaments.find { it.id == tournamentId }

        tournaments.removeAll { it.id == tournamentId }
        saveTournamentsToLocalPrefsOnly(context, classRoomId, tournaments)

        // Maçları yerelden temizle
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("$KEY_MATCHES_PREFIX$tournamentId").apply()

        if (classRoomId.isNotBlank() && classRoomId != "default") {
            deleteTournamentDocsFromFirestore(context, classRoomId, setOf(tournamentId))
        }

        // Yıldızları Geri Al (Rollback)
        if (tournament != null) {
            val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
            val prefix = "Turnuva Ödülü: [${tournament.name}]"
            val participationPrefix = "Turnuva Katılım Ödülü: [${tournament.name}]"

            val idsToRemove = starRecords
                .filter { it.note.startsWith(prefix) || it.note.startsWith(participationPrefix) }
                .map { it.id }
                .toSet()

            if (idsToRemove.isNotEmpty()) {
                StarRewardPersistenceHelper.deleteRecordsByIds(context, classRoomId, idsToRemove)
                Log.d(TAG, "Turnuva silindi ve dağıtılan ${idsToRemove.size} yıldız kaydı geri çekildi.")
            }
        }
    }

    /**
     * Bozuk/hatalı turnuvaları, sahipsiz maç önbelleklerini ve silinmiş turnuvalara ait yetim yıldızları temizler.
     * ÖNEMLİ: `pruneOrphanTournamentStars` yalnızca sunucudan kısaltılmamış (< 25) tam turnuva
     * anlık görüntüsü alındığında true olmalıdır; aksi halde 25+ numaralı eski turnuvaların yıldızları silinmez.
     */
    fun cleanupStaleAndOrphanedTournamentData(
        context: Context,
        classId: String,
        pruneOrphanTournamentStars: Boolean = false
    ): Int {
        if (classId.isBlank() || classId == "default") return 0
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var cleanedCount = 0

        val rawJson = prefs.getString("$KEY_TOURNAMENTS_PREFIX$classId", null)
        val hasSyncedTournaments = rawJson != null
        val currentTournaments = loadTournaments(context, classId)
        val validTournaments = currentTournaments.filter { it.id.isNotBlank() && it.name.isNotBlank() && it.participants.isNotEmpty() }
        val removedIds = currentTournaments.filter { it !in validTournaments }.map { it.id }.toSet()

        if (removedIds.isNotEmpty()) {
            cleanedCount += removedIds.size
            saveTournamentsToLocalPrefsOnly(context, classId, validTournaments)
            deleteTournamentDocsFromFirestore(context, classId, removedIds)
        }

        // Tüm sınıflardaki aktif turnuva ID'lerini topla ve sahipsiz local matches_* kayıtlarını temizle
        val allActiveTournamentIds = mutableSetOf<String>()
        prefs.all.keys.filter { it.startsWith(KEY_TOURNAMENTS_PREFIX) }.forEach { key ->
            val cid = key.removePrefix(KEY_TOURNAMENTS_PREFIX)
            loadTournaments(context, cid).forEach { t ->
                if (t.id.isNotBlank()) allActiveTournamentIds.add(t.id)
            }
        }
        val orphanMatchKeys = prefs.all.keys.filter { key ->
            key.startsWith(KEY_MATCHES_PREFIX) && key.removePrefix(KEY_MATCHES_PREFIX) !in allActiveTournamentIds
        }
        if (orphanMatchKeys.isNotEmpty()) {
            val editor = prefs.edit()
            orphanMatchKeys.forEach { editor.remove(it) }
            editor.apply()
            cleanedCount += orphanMatchKeys.size
        }

        // Artık var olmayan turnuvalara ait sahipsiz turnuva yıldızlarını yalnızca tam sunucu listesi doğrulandığında temizle
        if (pruneOrphanTournamentStars && hasSyncedTournaments) {
            val validNames = validTournaments.map { it.name }.toSet()
            cleanedCount += StarRewardPersistenceHelper.cleanupStaleAndOrphanedStarRecords(
                context = context,
                classId = classId,
                validTournamentNames = validNames
            )
        }

        return cleanedCount
    }

    // -------------------------------------------------------------
    // FIRESTORE SYNC
    fun serializeTournament(t: Tournament): JSONObject {
        val starObj = JSONObject().apply {
            put("enabled", t.starRewards.enabled)
            put("firstPlaceStars", t.starRewards.firstPlaceStars)
            put("secondPlaceStars", t.starRewards.secondPlaceStars)
            put("thirdPlaceStars", t.starRewards.thirdPlaceStars)
            put("participationStars", t.starRewards.participationStars)
            put("winBonusStars", t.starRewards.winBonusStars)
            put("distributed", t.starRewards.distributed)
            t.starRewards.distributedAt?.let { put("distributedAt", it) }
        }

        val partArray = JSONArray()
        t.participants.forEach { partArray.put(it) }

        return JSONObject().apply {
            put("id", t.id)
            put("classRoomId", t.classRoomId)
            put("name", t.name)
            put("description", t.description)
            put("type", t.type.name)
            put("matchType", t.matchType.name)
            put("fixtureType", t.fixtureType)
            put("winnerSelectionMethod", t.winnerSelectionMethod.name)
            put("currentRound", t.currentRound)
            put("participants", partArray)
            put("status", t.status.name)
            t.winnerName?.let { put("winnerName", it) }
            t.winnerId?.let { put("winnerId", it) }
            t.runnerUpName?.let { put("runnerUpName", it) }
            t.runnerUpId?.let { put("runnerUpId", it) }
            t.thirdPlaceName?.let { put("thirdPlaceName", it) }
            t.thirdPlaceId?.let { put("thirdPlaceId", it) }
            put("pointsWin", t.pointsWin)
            put("pointsDraw", t.pointsDraw)
            put("pointsLoss", t.pointsLoss)
            put("groupCount", t.groupCount)
            put("groupNaming", t.groupNaming)
            put("advancingPerGroup", t.advancingPerGroup)
            put("currentStage", t.currentStage)
            put("starRewards", starObj)
            put("createdAt", t.createdAt)
            put("updatedAt", t.updatedAt)
        }
    }

    fun deserializeTournament(obj: JSONObject, defaultClassId: String): Tournament {
        val starObj = obj.optJSONObject("starRewards")
        val starRewards = TournamentStarRewards(
            enabled = starObj?.optBoolean("enabled", true) ?: true,
            firstPlaceStars = starObj?.optInt("firstPlaceStars", 10) ?: 10,
            secondPlaceStars = starObj?.optInt("secondPlaceStars", 6) ?: 6,
            thirdPlaceStars = starObj?.optInt("thirdPlaceStars", 4) ?: 4,
            participationStars = starObj?.optInt("participationStars", 1) ?: 1,
            winBonusStars = starObj?.optInt("winBonusStars", 0) ?: 0,
            distributed = starObj?.optBoolean("distributed", false) ?: false,
            distributedAt = if (starObj?.has("distributedAt") == true) starObj.optLong("distributedAt") else null
        )

        val participantsList = mutableListOf<String>()
        val partArray = obj.optJSONArray("participants")
        if (partArray != null) {
            for (j in 0 until partArray.length()) {
                participantsList.add(partArray.getString(j))
            }
        }

        return Tournament(
            id = obj.optString("id", UUID.randomUUID().toString()),
            classRoomId = obj.optString("classRoomId", defaultClassId),
            name = obj.optString("name", "Turnuva"),
            description = obj.optString("description", ""),
            type = try { TournamentType.valueOf(obj.optString("type", "ELEME")) } catch (_: Exception) { TournamentType.ELEME },
            matchType = try { TournamentMatchType.valueOf(obj.optString("matchType", "TEK_MAC")) } catch (_: Exception) { TournamentMatchType.TEK_MAC },
            fixtureType = obj.optString("fixtureType", "all"),
            winnerSelectionMethod = try { WinnerSelectionMethod.valueOf(obj.optString("winnerSelectionMethod", "WINNER")) } catch (_: Exception) { WinnerSelectionMethod.WINNER },
            currentRound = obj.optInt("currentRound", 1),
            participants = participantsList,
            status = try { TournamentStatus.valueOf(obj.optString("status", "DEVAM_EDIYOR")) } catch (_: Exception) { TournamentStatus.DEVAM_EDIYOR },
            winnerName = obj.optString("winnerName", "").takeIf { it.isNotEmpty() },
            winnerId = obj.optString("winnerId", "").takeIf { it.isNotEmpty() },
            runnerUpName = obj.optString("runnerUpName", "").takeIf { it.isNotEmpty() },
            runnerUpId = obj.optString("runnerUpId", "").takeIf { it.isNotEmpty() },
            thirdPlaceName = obj.optString("thirdPlaceName", "").takeIf { it.isNotEmpty() },
            thirdPlaceId = obj.optString("thirdPlaceId", "").takeIf { it.isNotEmpty() },
            pointsWin = obj.optInt("pointsWin", 3),
            pointsDraw = obj.optInt("pointsDraw", 1),
            pointsLoss = obj.optInt("pointsLoss", 0),
            groupCount = obj.optInt("groupCount", 2),
            groupNaming = obj.optString("groupNaming", "letters"),
            advancingPerGroup = obj.optInt("advancingPerGroup", 2),
            currentStage = obj.optString("currentStage", "group"),
            starRewards = starRewards,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun serializeMatch(m: TournamentMatch): JSONObject {
        return JSONObject().apply {
            put("id", m.id)
            put("tournamentId", m.tournamentId)
            put("round", m.round)
            put("player1Id", m.player1Id)
            put("player2Id", m.player2Id)
            put("player1Name", m.player1Name)
            put("player2Name", m.player2Name)
            m.winnerId?.let { put("winnerId", it) }
            m.score1?.let { put("score1", it) }
            m.score2?.let { put("score2", it) }
            put("status", m.status)
            put("matchCode", m.matchCode)
            put("isDoubleMatch", m.isDoubleMatch)
            m.pairCode?.let { put("pairCode", it) }
            put("isTieBreaker", m.isTieBreaker)
            put("isThirdPlaceMatch", m.isThirdPlaceMatch)
            m.player1Source?.let { put("player1Source", it) }
            m.player2Source?.let { put("player2Source", it) }
            m.groupId?.let { put("groupId", it) }
            m.groupName?.let { put("groupName", it) }
            put("stage", m.stage)
            put("createdAt", m.createdAt)
        }
    }

    fun deserializeMatch(obj: JSONObject, defaultTournamentId: String): TournamentMatch {
        return TournamentMatch(
            id = obj.optString("id", UUID.randomUUID().toString()),
            tournamentId = obj.optString("tournamentId", defaultTournamentId),
            round = obj.optInt("round", 1),
            player1Id = obj.optString("player1Id", ""),
            player2Id = obj.optString("player2Id", ""),
            player1Name = obj.optString("player1Name", ""),
            player2Name = obj.optString("player2Name", ""),
            winnerId = obj.optString("winnerId", "").takeIf { it.isNotEmpty() },
            score1 = if (obj.has("score1")) obj.optInt("score1") else null,
            score2 = if (obj.has("score2")) obj.optInt("score2") else null,
            status = obj.optString("status", "pending"),
            matchCode = obj.optString("matchCode", ""),
            isDoubleMatch = obj.optBoolean("isDoubleMatch", false),
            pairCode = obj.optString("pairCode", "").takeIf { it.isNotEmpty() },
            isTieBreaker = obj.optBoolean("isTieBreaker", false),
            isThirdPlaceMatch = obj.optBoolean("isThirdPlaceMatch", false),
            player1Source = obj.optString("player1Source", "").takeIf { it.isNotEmpty() },
            player2Source = obj.optString("player2Source", "").takeIf { it.isNotEmpty() },
            groupId = obj.optString("groupId", "").takeIf { it.isNotEmpty() },
            groupName = obj.optString("groupName", "").takeIf { it.isNotEmpty() },
            stage = obj.optString("stage", "knockout"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    private fun deleteTournamentDocsFromFirestore(context: Context, classId: String, tournamentIds: Set<String>) {
        if (classId.isBlank() || classId == "default" || tournamentIds.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val col = db.collection("classrooms").document(classId).collection("tournaments")
                tournamentIds.filter { it.isNotBlank() }.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { tid -> batch.delete(col.document(tid)) }
                    batch.commit()
                }
                ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.TOURNAMENTS)

                // Bağlı maç alt koleksiyonunu da temizle
                tournamentIds.filter { it.isNotBlank() }.forEach { tid ->
                    val matchesCol = db.collection("tournaments").document(tid).collection("matches")
                    matchesCol.get().addOnSuccessListener { snap ->
                        if (snap != null && !snap.isEmpty) {
                            snap.documents.chunked(400).forEach { mChunk ->
                                val mBatch = db.batch()
                                mChunk.forEach { doc -> mBatch.delete(doc.reference) }
                                mBatch.commit()
                            }
                        }
                        db.collection("tournaments").document(tid).delete()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed deleting tournaments from Firestore", e)
            }
        }
    }

    fun uploadTournamentsToFirestore(context: Context, classId: String, tournaments: List<Tournament>) {
        if (classId.isBlank() || classId == "default" || tournaments.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val col = db.collection("classrooms").document(classId).collection("tournaments")
                tournaments.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { t ->
                        val doc = col.document(t.id)
                        batch.set(
                            doc,
                            mapOf(
                                "id" to t.id,
                                "classRoomId" to classId,
                                "name" to t.name,
                                "type" to t.type.name,
                                "status" to t.status.name,
                                "winnerName" to (t.winnerName ?: ""),
                                "participantCount" to t.participants.size,
                                "json" to serializeTournament(t).toString(),
                                "updatedAt" to System.currentTimeMillis()
                            ),
                            SetOptions.merge()
                        )
                    }
                    batch.commit()
                }
                ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.TOURNAMENTS)
            } catch (e: Exception) {
                Log.e(TAG, "Failed uploading tournaments to Firestore", e)
            }
        }
    }

    fun uploadMatchesToFirestore(context: Context, tournamentId: String, matches: List<TournamentMatch>) {
        if (tournamentId.isBlank() || matches.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val col = db.collection("tournaments").document(tournamentId).collection("matches")
                matches.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { m ->
                        val doc = col.document(m.id)
                        batch.set(
                            doc,
                            mapOf(
                                "id" to m.id,
                                "tournamentId" to tournamentId,
                                "round" to m.round,
                                "player1Name" to m.player1Name,
                                "player2Name" to m.player2Name,
                                "status" to m.status,
                                "score1" to (m.score1 ?: -1),
                                "score2" to (m.score2 ?: -1),
                                "winnerId" to (m.winnerId ?: ""),
                                "json" to serializeMatch(m).toString(),
                                "updatedAt" to System.currentTimeMillis()
                            ),
                            SetOptions.merge()
                        )
                    }
                    batch.commit()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed uploading matches to Firestore", e)
            }
        }
    }

    /**
     * Öğretmen Ana Sayfa özet kartı için kalıcı koleksiyon dinleyicisi açmak yerine
     * 15 dk TTL önbellekli tek seferlik turnuva sorgusu çalıştırır.
     */
    fun syncTournamentsFromFirestoreIfStale(
        context: Context,
        classId: String,
        ttlMs: Long = HOME_SYNC_TTL_MS,
        force: Boolean = false,
        onLoaded: (List<Tournament>) -> Unit
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        if (FirestoreListenerHub.hasWarmCachedValue("tournaments:$classId")) {
            onLoaded(loadTournaments(appCtx, classId))
            return
        }
        val now = System.currentTimeMillis()
        val lastAt = lastOneShotSyncAtMs[classId] ?: 0L
        if (!force && lastAt > 0L && (now - lastAt) < ttlMs) return
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return
        val db = getFirestore(appCtx) ?: return

        db.collection("classrooms").document(classId).collection("tournaments")
            .orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(15L)
            .get()
            .addOnSuccessListener { snapshot ->
                lastOneShotSyncAtMs[classId] = System.currentTimeMillis()
                if (snapshot == null) return@addOnSuccessListener
                try {
                    val list = mutableListOf<Tournament>()
                    for (doc in snapshot.documents) {
                        val jsonStr = doc.getString("json")
                        if (!jsonStr.isNullOrBlank()) {
                            try {
                                val t = deserializeTournament(JSONObject(jsonStr), classId)
                                if (t.id.isNotBlank() && t.name.isNotBlank() && t.participants.isNotEmpty()) {
                                    list.add(t)
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    val sorted = list.distinctBy { it.id }.sortedByDescending { it.createdAt }
                    val merged = if (snapshot.documents.size >= 15) {
                        (sorted + loadTournaments(appCtx, classId))
                            .distinctBy { it.id }
                            .sortedByDescending { it.createdAt }
                    } else {
                        sorted
                    }
                    saveTournamentsToLocalPrefsOnly(appCtx, classId, merged)
                    onLoaded(merged)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed parsing one-shot tournaments", e)
                }
            }
            .addOnFailureListener { error ->
                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "tournaments_home:$classId")
                }
            }
    }

    fun observeFirestoreTournaments(
        context: Context,
        classId: String,
        onUpdate: (List<Tournament>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe(
            key = "tournaments:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId).collection("tournaments")
                        .orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                        .limit(25L)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "tournaments:$classId")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val list = mutableListOf<Tournament>()
                                val invalidDocIds = mutableSetOf<String>()
                                for (doc in snapshot.documents) {
                                    val jsonStr = doc.getString("json")
                                    if (!jsonStr.isNullOrBlank()) {
                                        try {
                                            val t = deserializeTournament(JSONObject(jsonStr), classId)
                                            if (t.id.isBlank() || t.name.isBlank() || t.participants.isEmpty()) {
                                                invalidDocIds.add(doc.id)
                                            } else {
                                                list.add(t)
                                            }
                                        } catch (_: Exception) {
                                            invalidDocIds.add(doc.id)
                                        }
                                    } else {
                                        invalidDocIds.add(doc.id)
                                    }
                                }
                                val isFromCache = snapshot.metadata.isFromCache
                                val isLocalParentRole = appCtx
                                    .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                    .getString("key_saved_role", "")
                                    ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true

                                if (invalidDocIds.isNotEmpty() && !isFromCache && !isLocalParentRole) {
                                    deleteTournamentDocsFromFirestore(appCtx, classId, invalidDocIds)
                                }

                                val sorted = list.distinctBy { it.id }.sortedByDescending { it.createdAt }
                                if (isFromCache && sorted.isEmpty()) {
                                    val localCached = loadTournaments(appCtx, classId)
                                    if (localCached.isNotEmpty()) {
                                        dispatch(localCached)
                                        return@addSnapshotListener
                                    }
                                }
                                val merged = if (snapshot.documents.size >= 25 || isFromCache) {
                                    (sorted + loadTournaments(appCtx, classId))
                                        .distinctBy { it.id }
                                        .sortedByDescending { it.createdAt }
                                } else {
                                    sorted
                                }
                                // Firestore SSOT: Sunucu onaylıysa yerel önbelleği güncelle ve yalnızca öğretmen tarafında temizlik çalıştır
                                if (!isFromCache || sorted.isNotEmpty()) {
                                    saveTournamentsToLocalPrefsOnly(appCtx, classId, merged)
                                }
                                if (!isFromCache && !isLocalParentRole) {
                                    val isCompleteServerSnapshot = snapshot.documents.size < 25
                                    cleanupStaleAndOrphanedTournamentData(
                                        context = appCtx,
                                        classId = classId,
                                        pruneOrphanTournamentStars = isCompleteServerSnapshot
                                    )
                                }
                                dispatch(merged)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in observeFirestoreTournaments", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    fun observeFirestoreMatches(
        context: Context,
        tournamentId: String,
        onUpdate: (List<TournamentMatch>) -> Unit
    ): ListenerRegistration? {
        if (tournamentId.isBlank()) return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe(
            key = "matches:$tournamentId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("tournaments").document(tournamentId).collection("matches")
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "matches:$tournamentId")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val list = mutableListOf<TournamentMatch>()
                                for (doc in snapshot.documents) {
                                    val jsonStr = doc.getString("json")
                                    if (!jsonStr.isNullOrBlank()) {
                                        try {
                                            list.add(deserializeMatch(JSONObject(jsonStr), tournamentId))
                                        } catch (_: Exception) {}
                                    }
                                }
                                val sorted = list.distinctBy { it.id }.sortedWith(compareBy({ it.round }, { it.matchCode }))
                                // Firestore SSOT: Boş olsa bile yerel önbelleği güncelle
                                saveMatchesToLocalPrefsOnly(appCtx, tournamentId, sorted)
                                dispatch(sorted)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in observeFirestoreMatches", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = onUpdate
        )
    }
}
