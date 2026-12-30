package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.auth.GoogleAuthHelper
import com.example.data.model.BranchStatus
import com.example.data.model.City
import com.example.data.model.ClassRoom
import com.example.data.model.ClassRoomDocument
import com.example.data.model.LinkedParentAccount
import com.example.data.model.School
import com.example.data.model.SchoolDocument
import com.example.data.model.Student
import com.example.data.model.UserRole
import com.example.BuildConfig
import com.example.util.AppDataWipeHelper
import com.example.util.AppUpdateManager
import com.example.util.ChatVisibilityHelper
import com.example.util.FirestoreQuotaGuard
import com.example.util.OperationType
import com.example.util.SmartBoardHelper
import com.example.util.TurkishTextHelper
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class ClassRegistryRepository(
    private val firestoreInstance: FirebaseFirestore? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val appContext: Context? = null
) {
    private val db: FirebaseFirestore
        get() = firestoreInstance ?: FirebaseFirestore.getInstance()

    // Secondary constructor using centralized FirestoreProvider
    constructor(context: Context) : this(
        firestoreInstance = try {
            com.example.util.FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        },
        appContext = context.applicationContext
    )

    val cities: List<City> = TurkeyGeoRepository.allCities

    private val _schools = MutableStateFlow<List<School>>(emptyList())
    val schools: StateFlow<List<School>> = _schools.asStateFlow()

    private val _registeredClasses = MutableStateFlow<List<ClassRoom>>(emptyList())
    val registeredClasses: StateFlow<List<ClassRoom>> = _registeredClasses.asStateFlow()

    val allSections: List<String> = ('A'..'Z').map { it.toString() }

    private var classroomsJob: kotlinx.coroutines.Job? = null
    private var schoolsJob: kotlinx.coroutines.Job? = null
    private var activeClassroomJob: kotlinx.coroutines.Job? = null
    private var activeClassroomId: String? = null
    private var setupWizardCityId: String? = null
    private val rosterSummaryDebounceJobs = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private val lastSyncedRosterSignatureByClass = java.util.concurrent.ConcurrentHashMap<String, String>()

    @Volatile
    var isAccountDeleting: Boolean = false
        private set

    init {
        try {
            Firebase.auth.addAuthStateListener { auth ->
                val user = auth.currentUser
                if (user == null) {
                    stopObserving()
                }
            }
        } catch (_: Exception) {}
    }

    private fun parseClassRoomFromDoc(doc: com.google.firebase.firestore.DocumentSnapshot): ClassRoom? {
        if (!doc.exists()) return null
        val cityName = doc.getString("cityName") ?: return null
        val districtName = doc.getString("districtName") ?: return null
        val schoolName = doc.getString("schoolName") ?: return null
        val gradeLevel = (doc.getLong("gradeLevel") ?: 1L).toInt()
        val section = doc.getString("section") ?: return null
        val teacherId = doc.getString("teacherId") ?: ""
        val teacherName = doc.getString("teacherName") ?: ""
        val teacherEmail = doc.getString("teacherEmail") ?: ""
        val inviteCode = doc.getString("inviteCode") ?: ""
        val teacherIsOnline = doc.getBoolean("teacherIsOnline") ?: false
        val teacherLastActiveMillis = doc.getLong("teacherLastActiveMillis")
        val deferralConfig = com.example.util.ParentNotificationDeferralConfig(
            enabled = doc.getBoolean("parentNotifDeferralEnabled") ?: false,
            startHour = (doc.getLong("parentNotifDeferralStartHour") ?: 21L).toInt().coerceIn(0, 23),
            startMinute = (doc.getLong("parentNotifDeferralStartMinute") ?: 0L).toInt().coerceIn(0, 59),
            deliverHour = (doc.getLong("parentNotifDeferralDeliverHour") ?: 10L).toInt().coerceIn(0, 23),
            deliverMinute = (doc.getLong("parentNotifDeferralDeliverMinute") ?: 0L).toInt().coerceIn(0, 59)
        )

        return ClassRoom(
            id = doc.id,
            cityName = cityName,
            districtName = districtName,
            schoolName = schoolName,
            gradeLevel = gradeLevel,
            section = section,
            teacherId = teacherId,
            teacherName = teacherName,
            teacherEmail = teacherEmail,
            inviteCode = inviteCode,
            isOccupied = true,
            teacherIsOnline = teacherIsOnline,
            teacherLastActiveMillis = teacherLastActiveMillis,
            parentNotificationDeferral = deferralConfig
        )
    }

    /**
     * Yalnızca kullanıcının aktif sınıf belgesini tekil olarak dinler.
     * Tüm Türkiye'deki sınıfları dinleyen global koleksiyon dinleyicisi yerine geçer.
     */
    fun observeActiveClassroom(classroomId: String) {
        val cleanId = classroomId.trim()
        if (cleanId.isBlank() || cleanId == "default") return
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (activeClassroomId == cleanId && activeClassroomJob?.isActive == true) return

        activeClassroomJob?.cancel()
        activeClassroomId = cleanId
        if (!isFirebaseAuthAvailable) return

        activeClassroomJob = db.collection("classrooms").document(cleanId)
            .snapshots()
            .onEach { doc ->
                val room = parseClassRoomFromDoc(doc)
                if (room != null) {
                    _registeredClasses.value = _registeredClasses.value.filterNot { it.id == cleanId } + room
                } else {
                    _registeredClasses.value = _registeredClasses.value.filterNot { it.id == cleanId }
                }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.GET, "classrooms/$cleanId")
                }
            }
            .launchIn(scope)
    }

    fun stopActiveClassroom() {
        activeClassroomJob?.cancel()
        activeClassroomJob = null
        activeClassroomId = null
    }

    /**
     * Uygulama uzun süre arka planda kaldığında canlı Firestore dinleyicilerini duraklatır;
     * bellekteki mevcut sınıf/öğrenci listelerini koruduğu için ön plana dönüşte ekran kırpışmaz.
     */
    fun pauseForegroundObservers() {
        activeClassroomJob?.cancel()
        activeClassroomJob = null
        activeClassroomId = null
        studentsJob?.cancel()
        studentsJob = null
        observedStudentsClassroomId = null
        classroomsJob?.cancel()
        classroomsJob = null
        schoolsJob?.cancel()
        schoolsJob = null
        setupWizardCityId = null
    }

    /**
     * Yalnızca sınıf kurulum sihirbazı açıkken ve seçilen il (`cityId`) belli olduğunda
     * o ile ait okulları ve şubeleri dinler; sihirbaz kapandığında dinleyiciyi kapatır.
     */
    fun startSetupWizardObserving(cityId: String? = null) {
        if (isAccountDeleting || isGlobalAccountDeleting || !isFirebaseAuthAvailable) return
        val normalizedCityId = cityId?.trim()?.takeIf { it.isNotBlank() }
        if (normalizedCityId == null) {
            // İl seçilmeden gereksiz koleksiyon dinleyicisi açma
            stopSetupWizardObserving()
            return
        }
        if (setupWizardCityId == normalizedCityId &&
            classroomsJob?.isActive == true &&
            schoolsJob?.isActive == true
        ) {
            return
        }

        classroomsJob?.cancel()
        schoolsJob?.cancel()
        setupWizardCityId = normalizedCityId

        classroomsJob = db.collection("classrooms")
            .whereEqualTo("cityId", normalizedCityId)
            .snapshots()
            .onEach { snapshot ->
                val list = snapshot.documents.mapNotNull { parseClassRoomFromDoc(it) }
                val activeOnly = activeClassroomId?.let { cid ->
                    _registeredClasses.value.firstOrNull { it.id == cid && list.none { r -> r.id == cid } }
                }
                _registeredClasses.value = if (activeOnly != null) list + activeOnly else list
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, "classrooms")
                }
            }
            .launchIn(scope)

        schoolsJob = db.collection("schools")
            .whereEqualTo("cityId", normalizedCityId)
            .snapshots()
            .onEach { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val cid = doc.getString("cityId") ?: return@mapNotNull null
                    val districtName = doc.getString("districtName") ?: return@mapNotNull null
                    val name = doc.getString("name") ?: return@mapNotNull null

                    School(
                        id = doc.id,
                        name = name,
                        cityName = doc.getString("cityName") ?: "",
                        districtName = districtName,
                        cityId = cid
                    )
                }
                _schools.value = list
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, "schools")
                }
            }
            .launchIn(scope)
    }

    fun stopSetupWizardObserving() {
        classroomsJob?.cancel()
        classroomsJob = null
        schoolsJob?.cancel()
        schoolsJob = null
        setupWizardCityId = null
        _schools.value = emptyList()
        val cid = activeClassroomId
        _registeredClasses.value = if (!cid.isNullOrBlank()) {
            _registeredClasses.value.filter { it.id == cid }
        } else {
            emptyList()
        }
    }

    private fun stopObserving() {
        stopSetupWizardObserving()
        stopActiveClassroom()
        _registeredClasses.value = emptyList()
        _schools.value = emptyList()
    }

    var isTestMode: Boolean = false
        private set
    var testUserId: String? = null
        private set

    fun enableTestMode(userId: String = "test_teacher_preview_uid") {
        isTestMode = true
        testUserId = userId
    }

    fun disableTestMode() {
        isTestMode = false
        testUserId = null
    }

    fun stopAllListenersForAccountDeletion() {
        isAccountDeleting = true
        isGlobalAccountDeleting = true
        stopObserving()
        studentsJob?.cancel()
        studentsJob = null
        observedStudentsClassroomId = null
        _students.value = emptyList()
        _registeredClasses.value = emptyList()
        com.example.util.FirestoreListenerHub.clearAll()
    }

    fun clearSessionCaches() {
        stopObserving()
        studentsJob?.cancel()
        studentsJob = null
        observedStudentsClassroomId = null
        _students.value = emptyList()
        _registeredClasses.value = emptyList()
        com.example.util.FirestoreListenerHub.clearAll()
        disableTestMode()
    }

    val defaultSampleClass: ClassRoom = ClassRoom(
        id = "58_merkez_suleyman_sami_kepenek_ilkokulu_4d",
        cityName = "SİVAS",
        districtName = "MERKEZ",
        schoolName = "SÜLEYMAN SAMİ KEPENEK İLKOKULU",
        gradeLevel = 4,
        section = "D",
        teacherName = "Cihan Özel",
        teacherEmail = "cihan.ozel10@gmail.com",
        inviteCode = "BRZ-4D-5844",
        studentCount = 25,
        isOccupied = true
    )

    val defaultSampleStudents: List<Student> = listOf(
        Student(
            id = "std_45",
            studentNumber = "45",
            fullName = "SEMİH AHMET KAVAKOĞLU",
            gender = "Erkek",
            parentInviteCode = "94K7P2MN",
            parentName = "Ahmet Kavakoğlu",
            parentEmail = "ahmet.kav@gmail.com",
            parentLinkedAt = "12 Ekim 2026, 14:20",
            parentLastLoginAt = "12 Ekim 2026, 14:20",
            linkedParents = listOf(
                LinkedParentAccount(
                    email = "ahmet.kav@gmail.com",
                    name = "Ahmet Kavakoğlu",
                    phone = "0532 111 22 33",
                    relationship = "Baba",
                    linkedAt = "12 Ekim 2026, 14:20",
                    lastLoginAt = "12 Ekim 2026, 14:20"
                ),
                LinkedParentAccount(
                    email = "zeynep.kav@gmail.com",
                    name = "Zeynep Kavakoğlu",
                    phone = "0533 222 33 44",
                    relationship = "Anne",
                    linkedAt = "14 Ekim 2026, 11:05",
                    lastLoginAt = "14 Ekim 2026, 11:05"
                )
            )
        ),
        Student(id = "std_326", studentNumber = "326", fullName = "GÜNEŞ DEMİR", gender = "Kız", parentInviteCode = "7M3K8Q2P", isPriority = true),
        Student(id = "std_402", studentNumber = "402", fullName = "AHMET ASAF IŞIK", gender = "Erkek", parentInviteCode = "TD8GDLU8"),
        Student(id = "std_403", studentNumber = "403", fullName = "AYŞE MİRAY BORHAN", gender = "Kız", parentInviteCode = "4K8M2P9R"),
        Student(id = "std_405", studentNumber = "405", fullName = "BAHATTİN SÜER", gender = "Erkek", parentInviteCode = "7N3Q6T8W"),
        Student(id = "std_406", studentNumber = "406", fullName = "DEFNE YARAMIŞ", gender = "Kız", parentInviteCode = "2R9V4X7Z"),
        Student(id = "std_407", studentNumber = "407", fullName = "EMİR ASAF AKKAŞ", gender = "Erkek", parentInviteCode = "8K3N9P2X"),
        Student(
            id = "std_408",
            studentNumber = "408",
            fullName = "KEVSER ÖZDEMİR",
            gender = "Kız",
            parentInviteCode = "5H2L9R4T",
            parentName = "Fatma Özdemir",
            parentEmail = "fatma.ozdemir@gmail.com",
            parentLinkedAt = "18 Ekim 2026, 10:00",
            parentLastLoginAt = "18 Ekim 2026, 10:00",
            linkedParents = listOf(
                LinkedParentAccount(
                    email = "fatma.ozdemir@gmail.com",
                    name = "Fatma Özdemir",
                    phone = "0555 333 44 55",
                    relationship = "Anne",
                    linkedAt = "18 Ekim 2026, 10:00",
                    lastLoginAt = "18 Ekim 2026, 10:00"
                )
            )
        ),
        Student(id = "std_409", studentNumber = "409", fullName = "MEHMET AKİF KILAVUZ", gender = "Erkek", parentInviteCode = "3V7W2X8Y"),
        Student(id = "std_411", studentNumber = "411", fullName = "MELİSA YÜCE", gender = "Kız", parentInviteCode = "6B4N9M1K"),
        Student(id = "std_413", studentNumber = "413", fullName = "MERT KARA", gender = "Erkek", parentInviteCode = "2P8Q5R3T"),
        Student(id = "std_414", studentNumber = "414", fullName = "METİN BARIŞ DUMAN", gender = "Erkek", parentInviteCode = "8M4K7P2N"),
        Student(id = "std_415", studentNumber = "415", fullName = "MİRA GÜLMEZ", gender = "Kız", parentInviteCode = "9X1Y4Z7W"),
        Student(id = "std_416", studentNumber = "416", fullName = "MUHAMMED ERTUĞRUL AYDIN", gender = "Erkek", parentInviteCode = "5T9R3K7L"),
        Student(id = "std_418", studentNumber = "418", fullName = "ÖMER SAKİ ÇETİN", gender = "Erkek", parentInviteCode = "4M6N8P2R"),
        Student(id = "std_420", studentNumber = "420", fullName = "YİĞİT EFE ŞEN", gender = "Erkek", parentInviteCode = "7T3K9L5Q"),
        Student(id = "std_421", studentNumber = "421", fullName = "ZEHRA CEYLAN", gender = "Kız", parentInviteCode = "6Q9M2N4P"),
        Student(id = "std_422", studentNumber = "422", fullName = "ZEYNEP İKRA DENİZ", gender = "Kız", parentInviteCode = "5R8W2V4X"),
        Student(id = "std_425", studentNumber = "425", fullName = "CANSEL VAROL", gender = "Kız", parentInviteCode = "3N6P9Q1M"),
        Student(id = "std_426", studentNumber = "426", fullName = "ELİF YAZICI", gender = "Kız", parentInviteCode = "8K4L7R2T"),
        Student(id = "std_429", studentNumber = "429", fullName = "DORUK KİRAZ", gender = "Erkek", parentInviteCode = "4T7R1K8L"),
        Student(id = "std_430", studentNumber = "430", fullName = "ZEYNEPSU ÇALIŞKAN", gender = "Kız", parentInviteCode = "2W5Y8Z3V"),
        Student(id = "std_441", studentNumber = "441", fullName = "KÜRŞAD ADEM CEBECİ", gender = "Erkek", parentInviteCode = "9V2X5Y7Z"),
        Student(id = "std_444", studentNumber = "444", fullName = "ESİLA ATMACA", gender = "Kız", parentInviteCode = "3P6Q8R1M"),
        Student(id = "std_555", studentNumber = "555", fullName = "ARAS GÖKKAYA", gender = "Erkek", parentInviteCode = "7K4L9N2T")
    )

    fun findInSampleStudents(
        sanitizedCode: String,
        currentUserEmail: String = "veli@biriz.app",
        currentUserFullName: String = "Öğrenci Velisi"
    ): Pair<Student, ClassRoom>? {
        val normTarget = TurkishTextHelper.normalizeVeliKatilimKodu(sanitizedCode)
        val match = defaultSampleStudents.firstOrNull { s ->
            val code = TurkishTextHelper.normalizeVeliKatilimKodu(s.parentInviteCode)
            val no = TurkishTextHelper.normalizeVeliKatilimKodu(s.studentNumber)
            val id = TurkishTextHelper.normalizeVeliKatilimKodu(s.id)
            code == normTarget || no == normTarget || id == normTarget
        } ?: return null

        val nowMillis = System.currentTimeMillis()
        val todayStr = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr")).format(java.util.Date(nowMillis))
        val lastLoginStr = todayStr
        val finalEmail = currentUserEmail.ifBlank { "veli@biriz.app" }
        val finalName = currentUserFullName.ifBlank { "Öğrenci Velisi" }

        val newParentAccount = LinkedParentAccount(
            email = finalEmail,
            name = finalName,
            phone = "",
            relationship = "Veli",
            linkedAt = todayStr,
            lastLoginAt = lastLoginStr,
            isOnline = true,
            lastActiveMillis = nowMillis
        )
        val updatedParents = listOf(newParentAccount) + match.allLinkedParents.filterNot { it.email.equals(finalEmail, ignoreCase = true) }
        val updatedStudent = match.copy(
            parentName = finalName,
            parentEmail = finalEmail,
            parentLinkedAt = todayStr,
            parentLastLoginAt = lastLoginStr,
            parentIsOnline = true,
            parentLastActiveMillis = nowMillis,
            linkedParents = updatedParents
        )
        _students.value = _students.value.map { if (it.id == updatedStudent.id) updatedStudent else it }
        if (_students.value.none { it.id == updatedStudent.id }) {
            _students.value = defaultSampleStudents.map { if (it.id == updatedStudent.id) updatedStudent else it }
        }
        return Pair(updatedStudent, defaultSampleClass)
    }

    fun syncLinkedStudentsWithParent(
        linkedStudentIds: List<String>,
        parentEmail: String = "veli@biriz.app",
        parentName: String = "Öğrenci Velisi"
    ) {
        if (linkedStudentIds.isEmpty()) return
        val nowMillis = System.currentTimeMillis()
        val todayStr = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr")).format(java.util.Date(nowMillis))
        val lastLoginStr = todayStr
        val finalEmail = parentEmail.ifBlank { "veli@biriz.app" }
        val finalName = parentName.ifBlank { "Öğrenci Velisi" }

        val account = LinkedParentAccount(
            email = finalEmail,
            name = finalName,
            phone = "",
            relationship = "Veli",
            linkedAt = todayStr,
            lastLoginAt = lastLoginStr,
            isOnline = true,
            lastActiveMillis = nowMillis
        )

        _students.value = _students.value.map { s ->
            if (s.id in linkedStudentIds) {
                val hasThisParent = s.allLinkedParents.any { it.email.equals(finalEmail, ignoreCase = true) }
                if (!hasThisParent) {
                    val updatedParents = listOf(account) + s.allLinkedParents.filterNot { it.email.equals(finalEmail, ignoreCase = true) }
                    s.copy(
                        parentName = s.parentName ?: finalName,
                        parentEmail = s.parentEmail ?: finalEmail,
                        parentLinkedAt = s.parentLinkedAt ?: todayStr,
                        parentLastLoginAt = lastLoginStr,
                        parentIsOnline = true,
                        parentLastActiveMillis = nowMillis,
                        linkedParents = updatedParents
                    )
                } else s
            } else s
        }
    }

    suspend fun findAndLinkStudentByCode(
        sanitizedCode: String,
        currentUserEmail: String,
        currentUserFullName: String
    ): Pair<Student, ClassRoom?>? {
        val normTarget = TurkishTextHelper.normalizeVeliKatilimKodu(sanitizedCode)
        if (normTarget.isBlank()) return null

        val nowMillis = System.currentTimeMillis()
        val todayStr = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr")).format(java.util.Date(nowMillis))
        val lastLoginStr = todayStr
        val finalEmail = currentUserEmail.ifBlank { "veli@biriz.app" }
        val finalName = currentUserFullName.ifBlank { "Öğrenci Velisi" }

        val newParentAccount = LinkedParentAccount(
            email = finalEmail,
            name = finalName,
            phone = "",
            relationship = "Veli",
            linkedAt = todayStr,
            lastLoginAt = lastLoginStr,
            isOnline = true,
            lastActiveMillis = nowMillis
        )

        // 1. Önce hafızadaki öğrencilerden kontrol et (eğer sınıf zaten yüklüyse)
        val inMemoryMatch = _students.value.firstOrNull { s ->
            val sc = TurkishTextHelper.normalizeVeliKatilimKodu(s.parentInviteCode)
            val no = TurkishTextHelper.normalizeVeliKatilimKodu(s.studentNumber)
            val id = TurkishTextHelper.normalizeVeliKatilimKodu(s.id)
            sc == normTarget || no == normTarget || id == normTarget
        }
        if (inMemoryMatch != null) {
            val matchedClass = _registeredClasses.value.firstOrNull() ?: defaultSampleClass
            val updatedParents = listOf(newParentAccount) + inMemoryMatch.allLinkedParents.filterNot { it.email.equals(finalEmail, ignoreCase = true) }
            val updatedStudent = inMemoryMatch.copy(
                parentName = finalName,
                parentEmail = finalEmail,
                parentLinkedAt = todayStr,
                parentLastLoginAt = lastLoginStr,
                parentIsOnline = true,
                parentLastActiveMillis = nowMillis,
                linkedParents = updatedParents
            )

            // Hem hafızadaki _students StateFlow'unu hem de varsa Firestore'u anında senkronize et
            _students.value = _students.value.map { if (it.id == updatedStudent.id) updatedStudent else it }

            if (Firebase.auth.currentUser != null) {
                try {
                    val classId = matchedClass.id
                    val sRef = db.collection("classrooms").document(classId).collection("students").document(updatedStudent.id)
                    val updatePayload = mapOf<String, Any?>(
                        "parentCode" to updatedStudent.parentInviteCode,
                        "parentInviteCode" to updatedStudent.parentInviteCode,
                        "parentEmail" to finalEmail,
                        "parentName" to finalName,
                        "parentLinkedAt" to todayStr,
                        "parentLastLoginAt" to lastLoginStr,
                        "parentIsOnline" to true,
                        "parentLastActiveMillis" to nowMillis,
                        "linkedParents" to updatedParents.map { p ->
                            mapOf(
                                "email" to p.email,
                                "name" to p.name,
                                "phone" to p.phone,
                                "relationship" to p.relationship,
                                "linkedAt" to p.linkedAt,
                                "lastLoginAt" to p.lastLoginAt,
                                "isOnline" to p.isOnline,
                                "lastActiveMillis" to p.lastActiveMillis
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    sRef.update(updatePayload).await()
                } catch (_: Exception) {}
            }
            return Pair(updatedStudent, matchedClass)
        }

        // 2. Önce collectionGroup indeksi ile doğrudan ilgili öğrenci belgesini ara (O(1) okuma)
        if (Firebase.auth.currentUser != null) {
            val uid = Firebase.auth.currentUser?.uid
            suspend fun linkMatchedStudentDoc(sDoc: com.google.firebase.firestore.DocumentSnapshot): Pair<Student, ClassRoom>? {
                val cDoc = withTimeoutOrNull(3500L) {
                    sDoc.reference.parent.parent?.get()?.await()
                } ?: return null
                if (!cDoc.exists()) return null

                val studentNo = (sDoc.getLong("studentNo") ?: 0L).toInt()
                val fullName = sDoc.getString("fullName") ?: ""
                val gender = sDoc.getString("gender") ?: "Erkek"
                val rawCode = sDoc.getString("parentCode")
                    ?: sDoc.getString("parentInviteCode")
                    ?: sDoc.getString("veliKodu")
                    ?: sDoc.getString("code")
                val normCode = TurkishTextHelper.normalizeVeliKatilimKodu(rawCode ?: "")
                val finalCode = if (normCode.isNotBlank()) normCode else normTarget
                val existingParents = parseLinkedParentsFromDoc(sDoc, includeLegacyFallback = true)
                val updatedParents = listOf(newParentAccount) + existingParents.filterNot {
                    it.email.equals(finalEmail, ignoreCase = true)
                }
                val updatePayload = mapOf<String, Any?>(
                    "parentCode" to finalCode,
                    "parentInviteCode" to finalCode,
                    "parentEmail" to finalEmail,
                    "parentName" to finalName,
                    "parentLinkedAt" to todayStr,
                    "parentLastLoginAt" to lastLoginStr,
                    "parentIsOnline" to true,
                    "parentLastActiveMillis" to nowMillis,
                    "linkedParents" to updatedParents.map { p ->
                        mapOf(
                            "email" to p.email,
                            "name" to p.name,
                            "phone" to p.phone,
                            "relationship" to p.relationship,
                            "linkedAt" to p.linkedAt,
                            "lastLoginAt" to p.lastLoginAt,
                            "isOnline" to p.isOnline,
                            "lastActiveMillis" to p.lastActiveMillis
                        )
                    },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    sDoc.reference.update(updatePayload).await()
                } catch (_: Exception) {}

                val classRoom = ClassRoom(
                    id = cDoc.id,
                    cityName = cDoc.getString("cityName") ?: "",
                    districtName = cDoc.getString("districtName") ?: "",
                    schoolName = cDoc.getString("schoolName") ?: "",
                    gradeLevel = (cDoc.getLong("gradeLevel") ?: 1L).toInt(),
                    section = cDoc.getString("section") ?: "A",
                    teacherName = cDoc.getString("teacherName") ?: "",
                    teacherEmail = cDoc.getString("teacherEmail") ?: "",
                    inviteCode = cDoc.getString("inviteCode") ?: "",
                    isOccupied = true
                )
                val student = Student(
                    id = sDoc.id,
                    studentNumber = studentNo.toString(),
                    fullName = fullName,
                    gender = gender,
                    parentInviteCode = finalCode,
                    parentName = finalName,
                    parentEmail = finalEmail,
                    parentLinkedAt = todayStr,
                    parentLastLoginAt = lastLoginStr,
                    parentIsOnline = true,
                    parentLastActiveMillis = nowMillis,
                    linkedParents = updatedParents
                )
                _students.value = _students.value.map { if (it.id == student.id) student else it }
                if (_students.value.none { it.id == student.id }) {
                    _students.value = _students.value + student
                }
                if (!uid.isNullOrBlank()) {
                    scope.launch {
                        saveParentLinkMetadataOnUserDoc(uid, classRoom.id, listOf(student.id), appendStudentIds = true)
                    }
                }
                observeActiveClassroom(classRoom.id)
                val existingParentIdsInClass = observedStudentsClassroomId
                    ?.takeIf { it.startsWith("parent:${classRoom.id}:") }
                    ?.substringAfter("parent:${classRoom.id}:")
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                observeStudentsForParent(classRoom.id, (existingParentIdsInClass + student.id).distinct())
                return Pair(student, classRoom)
            }

            var collectionGroupUnavailable =
                com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(appContext, "students_parentCode")
            if (!collectionGroupUnavailable) {
                try {
                    val byParentCode = withTimeoutOrNull(3500L) {
                        db.collectionGroup("students")
                            .whereEqualTo("parentCode", normTarget)
                            .limit(1)
                            .get()
                            .await()
                    }
                    val byInviteCode = if (byParentCode?.documents?.isNotEmpty() == true) {
                        null
                    } else {
                        withTimeoutOrNull(3500L) {
                            db.collectionGroup("students")
                                .whereEqualTo("parentInviteCode", normTarget)
                                .limit(1)
                                .get()
                                .await()
                        }
                    }
                    val cgMatch = byParentCode?.documents?.firstOrNull()
                        ?: byInviteCode?.documents?.firstOrNull()

                    if (cgMatch != null) {
                        val fastResult = linkMatchedStudentDoc(cgMatch)
                        if (fastResult != null) return fastResult
                    }
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isMissingIndexError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordMissingCollectionGroupIndex(appContext, "students_parentCode")
                        collectionGroupUnavailable = true
                    } else if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(appContext, "ClassRegistry.cgParentCode")
                    }
                }
            }

            // 3. Yedek: YALNIZCA koleksiyon grubu indeksi eksik/devre dışıysa sınırlı tarama yap.
            // İndeksler aktifken yanlış davet kodu girildiğinde tüm sınıfların taranıp gereksiz kota
            // tüketmesini önler.
            if (collectionGroupUnavailable && !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                try {
                    val classSnap = withTimeoutOrNull(4500L) {
                        db.collection("classrooms").limit(15L).get().await()
                    }
                    if (classSnap != null) {
                        val matchedPair = coroutineScope {
                            classSnap.documents.map { cDoc ->
                                async {
                                    val classId = cDoc.id
                                    val studentsSnap = withTimeoutOrNull(4000L) {
                                        db.collection("classrooms").document(classId)
                                            .collection("students").get().await()
                                    } ?: return@async null

                                    for (sDoc in studentsSnap.documents) {
                                        val studentNo = (sDoc.getLong("studentNo") ?: 0L).toInt()
                                        val rawCode = sDoc.getString("parentCode")
                                            ?: sDoc.getString("parentInviteCode")
                                            ?: sDoc.getString("veliKodu")
                                            ?: sDoc.getString("code")
                                        val normCode = TurkishTextHelper.normalizeVeliKatilimKodu(rawCode ?: "")
                                        val sNoStr = studentNo.toString()

                                        val isMatch = (normCode.isNotBlank() && normCode == normTarget) ||
                                            (sNoStr == normTarget) ||
                                            (sDoc.id == normTarget)

                                        if (isMatch) {
                                            return@async linkMatchedStudentDoc(sDoc)
                                        }
                                    }
                                    null
                                }
                            }.awaitAll().firstOrNull { it != null }
                        }

                        if (matchedPair != null) {
                            return matchedPair
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        // 4. Bulunamazsa örnek öğrenci listesinden kontrol et
        return findInSampleStudents(normTarget, currentUserEmail, currentUserFullName)
    }

    fun seedDefaultTestClassroom(userId: String = "test_teacher_preview_uid"): ClassRoom {
        _students.value = defaultSampleStudents
        _registeredClasses.value = _registeredClasses.value.filter { it.id != defaultSampleClass.id } + defaultSampleClass
        return defaultSampleClass
    }

    private fun requireUserId(): String {
        val fbUid = Firebase.auth.currentUser?.uid
        if (fbUid != null) return fbUid
        if (isTestMode) return testUserId ?: "test_teacher_preview_uid"
        throw IllegalStateException("İşlem için Google ile oturum açılmış olmalıdır.")
    }

    fun getBranchStatuses(
        cityName: String,
        districtName: String,
        schoolName: String,
        gradeLevel: Int
    ): List<BranchStatus> {
        val occupiedInSchool = _registeredClasses.value.filter {
            it.cityName.equals(cityName.trim(), ignoreCase = true) &&
            it.districtName.equals(districtName.trim(), ignoreCase = true) &&
            it.schoolName.equals(schoolName.trim(), ignoreCase = true) &&
            it.gradeLevel == gradeLevel
        }

        val occupiedMap = occupiedInSchool.associateBy { it.section.uppercase() }

        return allSections.map { sectionChar ->
            val occupiedClass = occupiedMap[sectionChar]
            BranchStatus(
                section = sectionChar,
                isOccupied = occupiedClass != null,
                assignedTeacherName = occupiedClass?.teacherName,
                assignedTeacherEmail = occupiedClass?.teacherEmail
            )
        }
    }

    fun checkConflict(
        cityName: String,
        districtName: String,
        schoolName: String,
        gradeLevel: Int,
        section: String
    ): ClassRoom? {
        return _registeredClasses.value.firstOrNull {
            it.cityName.equals(cityName.trim(), ignoreCase = true) &&
            it.districtName.equals(districtName.trim(), ignoreCase = true) &&
            it.schoolName.equals(schoolName.trim(), ignoreCase = true) &&
            it.gradeLevel == gradeLevel &&
            it.section.equals(section.trim(), ignoreCase = true)
        }
    }

    suspend fun addSchool(
        cityId: String,
        districtName: String,
        schoolName: String
    ): School {
        val uid = requireUserId()
        val normalizedName = TurkishTextHelper.toTurkishUpperCase(schoolName.trim())
        val docId = "${cityId}_${districtName.lowercase().replace(" ", "_")}_${normalizedName.lowercase().replace(" ", "_")}"
            .filter { it.isLetterOrDigit() || it == '_' }

        val cityName = TurkeyGeoRepository.allCities.firstOrNull { it.id == cityId }?.name ?: ""
        val newSchool = School(
            id = docId,
            name = normalizedName,
            cityName = cityName,
            districtName = districtName,
            cityId = cityId
        )

        if (Firebase.auth.currentUser != null) {
            val docRef = db.collection("schools").document(docId)
            val payload = mapOf(
                "cityId" to cityId,
                "districtName" to TurkishTextHelper.toTurkishUpperCase(districtName),
                "name" to normalizedName,
                "creatorId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                docRef.set(payload).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }
        }

        if (_schools.value.none { it.id == docId }) {
            _schools.value = _schools.value + newSchool
        }

        return newSchool
    }

    suspend fun registerClass(
        city: City,
        districtName: String,
        schoolName: String,
        gradeLevel: Int,
        section: String,
        teacherName: String,
        teacherEmail: String
    ): ClassRoom {
        val uid = requireUserId()
        val normalizedSchool = TurkishTextHelper.toTurkishUpperCase(schoolName.trim())
        val normalizedSection = section.uppercase().trim()
        val normalizedCity = TurkishTextHelper.toTurkishUpperCase(city.name)
        val normalizedDistrict = TurkishTextHelper.toTurkishUpperCase(districtName)

        val docId = "${city.id}_${districtName.lowercase().replace(" ", "_")}_${normalizedSchool.lowercase().replace(" ", "_")}_${gradeLevel}${normalizedSection.lowercase()}"
            .filter { it.isLetterOrDigit() || it == '_' }

        val existingConflict = checkConflict(
            cityName = normalizedCity,
            districtName = normalizedDistrict,
            schoolName = normalizedSchool,
            gradeLevel = gradeLevel,
            section = normalizedSection
        )
        if (existingConflict != null) {
            throw IllegalStateException(
                "Bu şube (${normalizedCity} / ${normalizedSchool} / ${gradeLevel}-${normalizedSection}) zaten ${existingConflict.teacherName} adlı öğretmene atanmıştır!"
            )
        }

        val inviteCode = "BRZ-${gradeLevel}${normalizedSection}-${city.id}${((1000..9999).random())}"

        val classRoom = ClassRoom(
            id = docId,
            cityName = normalizedCity,
            districtName = normalizedDistrict,
            schoolName = normalizedSchool,
            gradeLevel = gradeLevel,
            section = normalizedSection,
            teacherId = uid,
            teacherName = teacherName,
            teacherEmail = teacherEmail,
            inviteCode = inviteCode,
            isOccupied = true
        )

        if (Firebase.auth.currentUser != null) {
            val docRef = db.collection("classrooms").document(docId)
            try {
                val remoteExisting = withTimeoutOrNull(3000L) { docRef.get().await() }
                if (remoteExisting != null && remoteExisting.exists()) {
                    val existingTeacher = remoteExisting.getString("teacherName")?.takeIf { it.isNotBlank() } ?: "başka bir"
                    throw IllegalStateException(
                        "Bu şube (${normalizedCity} / ${normalizedSchool} / ${gradeLevel}-${normalizedSection}) zaten $existingTeacher adlı öğretmene atanmıştır!"
                    )
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (_: Exception) {}

            val classroomPayload = mapOf(
                "cityId" to city.id,
                "cityName" to normalizedCity,
                "districtName" to normalizedDistrict,
                "schoolName" to normalizedSchool,
                "gradeLevel" to gradeLevel,
                "section" to normalizedSection,
                "teacherId" to uid,
                "teacherName" to teacherName,
                "teacherEmail" to teacherEmail,
                "inviteCode" to inviteCode,
                "studentCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                docRef.set(classroomPayload).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }

            // Also update user profile to assign class
            if (!isAccountDeleting && !isGlobalAccountDeleting) {
                val userRef = db.collection("users").document(uid)
                val userPayload = mapOf(
                    "userId" to uid,
                    "fullName" to teacherName,
                    "email" to teacherEmail,
                    "role" to "TEACHER",
                    "kvkkAccepted" to true,
                    "assignedClassId" to docId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    userRef.set(userPayload, com.google.firebase.firestore.SetOptions.merge()).await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, userRef.path)
                }
            }
        }

        _registeredClasses.value = _registeredClasses.value.filter { it.id != docId } + classRoom
        observeActiveClassroom(docId)
        stopSetupWizardObserving()
        return classRoom
    }

    // --- Öğrenci Listesi Yönetimi (Firestore Subcollection) ---

    private val _students = MutableStateFlow<List<Student>>(emptyList())
    val students: StateFlow<List<Student>> = _students.asStateFlow()

    private var studentsJob: kotlinx.coroutines.Job? = null
    private var observedStudentsClassroomId: String? = null
    private val backfilledCodeStudentIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun observeStudents(classroomId: String) {
        val cleanId = classroomId.trim()
        if (cleanId.isBlank() || cleanId == "default") return
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (observedStudentsClassroomId == cleanId && studentsJob?.isActive == true) return

        studentsJob?.cancel()
        observedStudentsClassroomId = cleanId
        if (Firebase.auth.currentUser != null) {
            studentsJob = db.collection("classrooms").document(cleanId).collection("students")
                .snapshots()
                .onEach { snapshot ->
                    val isFromCache = snapshot.metadata.isFromCache
                    val savedRolePrefs = appContext?.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                    val savedRoleCode = savedRolePrefs?.getString("key_saved_role", null)
                        ?: savedRolePrefs?.getString("last_role", null)
                    val isLocalParentRole = savedRoleCode.equals("PARENT", ignoreCase = true) ||
                        savedRoleCode.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true)
                    val list = snapshot.documents.mapNotNull { doc ->
                        val studentNo = (doc.getLong("studentNo") ?: 0L).toInt()
                        val fullName = doc.getString("fullName") ?: return@mapNotNull null
                        val gender = doc.getString("gender") ?: "Erkek"
                        val rawCode = doc.getString("parentCode")
                            ?: doc.getString("parentInviteCode")
                            ?: doc.getString("veliKodu")
                            ?: doc.getString("code")
                        val parentCode = if (!rawCode.isNullOrBlank()) {
                            rawCode
                        } else {
                            val stable = TurkishTextHelper.generateVeliKatilimKodu()
                            val docKey = "$classroomId/${doc.id}"
                            if (!isFromCache && !isLocalParentRole && backfilledCodeStudentIds.add(docKey)) {
                                scope.launch {
                                    try {
                                        doc.reference.update(
                                            mapOf(
                                                "parentCode" to stable,
                                                "parentInviteCode" to stable
                                            )
                                        ).await()
                                    } catch (_: Exception) {
                                        backfilledCodeStudentIds.remove(docKey)
                                    }
                                }
                            }
                            stable
                        }
                        val parentName = doc.getString("parentName")
                        val parentEmail = doc.getString("parentEmail")
                        val parentLinkedAt = doc.getString("parentLinkedAt")
                        val parentLastLoginAt = doc.getString("parentLastLoginAt")
                        val hasTopOnlineField = doc.contains("parentIsOnline")
                        val parentIsOnline = doc.getBoolean("parentIsOnline") ?: false
                        val parentLastActiveMillis = doc.getLong("parentLastActiveMillis")
                        val parentAppVersionName = doc.getString("parentAppVersionName")
                        val parentAppVersionCode = (doc.getLong("parentAppVersionCode") ?: 0L).toInt()
                        @Suppress("UNCHECKED_CAST")
                        val rawLinkedParents = doc.get("linkedParents") as? List<Map<String, Any?>>
                        val parsedLinked = rawLinkedParents?.mapNotNull { map ->
                            val e = map["email"] as? String
                            val n = map["name"] as? String
                            if (!e.isNullOrBlank() && !n.isNullOrBlank()) {
                                val singleParent = rawLinkedParents.size <= 1
                                val pOnline = (map["isOnline"] as? Boolean)
                                    ?: if (hasTopOnlineField && singleParent) parentIsOnline else false
                                val pActiveMillis = (map["lastActiveMillis"] as? Number)?.toLong()
                                    ?: if (singleParent) parentLastActiveMillis else null
                                val pLastLogin = (map["lastLoginAt"] as? String)
                                    ?: if (singleParent) parentLastLoginAt else null
                                val pVerName = (map["appVersionName"] as? String)
                                    ?: if (singleParent) parentAppVersionName else null
                                val pVerCode = (map["appVersionCode"] as? Number)?.toInt()
                                    ?: if (singleParent) parentAppVersionCode else 0
                                LinkedParentAccount(
                                    email = e,
                                    name = n,
                                    phone = (map["phone"] as? String) ?: "",
                                    relationship = (map["relationship"] as? String) ?: "Veli",
                                    linkedAt = (map["linkedAt"] as? String) ?: "Bağlandı",
                                    lastLoginAt = pLastLogin,
                                    isOnline = pOnline,
                                    lastActiveMillis = pActiveMillis,
                                    appVersionName = pVerName,
                                    appVersionCode = pVerCode
                                )
                            } else null
                        } ?: emptyList()

                        Student(
                            id = doc.id,
                            studentNumber = studentNo.toString(),
                            fullName = fullName,
                            gender = gender,
                            parentInviteCode = parentCode,
                            parentName = parentName,
                            parentEmail = parentEmail,
                            parentPhone = doc.getString("parentPhone")?.trim()?.takeIf { it.isNotBlank() },
                            parentLinkedAt = parentLinkedAt,
                            parentLastLoginAt = parentLastLoginAt,
                            parentIsOnline = parentIsOnline,
                            parentLastActiveMillis = parentLastActiveMillis,
                            parentAppVersionName = parentAppVersionName,
                            parentAppVersionCode = parentAppVersionCode,
                            linkedParents = parsedLinked
                        )
                    }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
                    _students.value = list
                    if (!isFromCache && !isLocalParentRole) {
                        scheduleStudentsRosterSummarySync(cleanId, list)
                    }
                }
                .catch { error ->
                    if (error is Exception) {
                        handleFirestoreError(error, OperationType.LIST, "classrooms/$classroomId/students")
                    }
                }
                .launchIn(scope)
        }
    }

    /**
     * Sınıf kadro özetini (`classrooms/{classId}/meta/students_roster`) senkronize eder.
     * Doğum günü ve hediyeleşme ekranlarında arkadaş isimlerinin mevcut veli APK'larında da
     * güncelleme gerektirmeden görünmesi için `initializedByTeacher = false` yazılır; böylece
     * veli istemcileri sınıf öğrenci listesini tam isimleriyle yüklerken yıldız sıralaması,
     * oturma düzeni ve turnuva ekranları arayüz düzeyinde KVKK maskelemesini korur.
     */
    private fun loadPersistedRosterSignature(classroomId: String): String? {
        return try {
            appContext?.getSharedPreferences("biriz_roster_sync_prefs", Context.MODE_PRIVATE)
                ?.getString("roster_v2_sig_$classroomId", null)
        } catch (_: Exception) {
            null
        }
    }

    private fun savePersistedRosterSignature(classroomId: String, signature: String) {
        try {
            appContext?.getSharedPreferences("biriz_roster_sync_prefs", Context.MODE_PRIVATE)
                ?.edit()
                ?.putString("roster_v2_sig_$classroomId", signature)
                ?.apply()
        } catch (_: Exception) {
        }
    }

    private fun scheduleStudentsRosterSummarySync(classroomId: String, students: List<Student>) {
        if (classroomId.isBlank() || classroomId == "default") return
        val signature = buildStudentRosterSummarySignature(students)
        val cachedSig = lastSyncedRosterSignatureByClass[classroomId]
            ?: loadPersistedRosterSignature(classroomId)?.also {
                lastSyncedRosterSignatureByClass[classroomId] = it
            }
        if (cachedSig == signature) return

        rosterSummaryDebounceJobs[classroomId]?.cancel()
        rosterSummaryDebounceJobs[classroomId] = scope.launch {
            kotlinx.coroutines.delay(1_500L)
            if (lastSyncedRosterSignatureByClass[classroomId] == signature) return@launch
            if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return@launch
            try {
                val payload = mapOf(
                    "initializedByTeacher" to ROSTER_SUMMARY_INITIALIZED_BY_TEACHER,
                    "rosterV2Ready" to true,
                    "studentCount" to students.size,
                    "rosterJson" to serializeStudentRosterSummaryJson(students),
                    "rosterV2Json" to serializeStudentRosterSummaryV2Json(students),
                    "updatedAt" to System.currentTimeMillis()
                )
                db.collection("classrooms").document(classroomId)
                    .collection("meta").document("students_roster")
                    .set(payload, com.google.firebase.firestore.SetOptions.merge())
                    .await()
                lastSyncedRosterSignatureByClass[classroomId] = signature
                savePersistedRosterSignature(classroomId, signature)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Veli rolü için öğrenci listesini dinler:
     * - Kendi bağlı çocuğunun belgelerini (`students/{sId}`) anlık dinler.
     * - `meta/students_roster` üzerinde `initializedByTeacher == true` ise maskeli özet kullanır;
     *   `false` veya yoksa doğum günü/hediyeleşme arkadaş isimlerinin görünmesi için tam koleksiyona geçer.
     */
    fun observeStudentsForParent(classroomId: String, linkedStudentIds: Collection<String>) {
        val cleanId = classroomId.trim()
        if (cleanId.isBlank() || cleanId == "default") return
        if (isAccountDeleting || isGlobalAccountDeleting) return
        val cleanIds = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty()) {
            observeStudents(cleanId)
            return
        }
        val scopeKey = "parent:$cleanId:${cleanIds.joinToString(",")}"
        if (observedStudentsClassroomId == scopeKey && studentsJob?.isActive == true) return

        studentsJob?.cancel()
        observedStudentsClassroomId = scopeKey
        if (Firebase.auth.currentUser == null) return

        studentsJob = scope.launch {
            val mergeLock = Any()
            val ownStudentsById = LinkedHashMap<String, Student>()
            var rosterPlaceholders: List<Student> = emptyList()
            var fullCollectionStudents: List<Student> = emptyList()
            var legacyFallbackJob: kotlinx.coroutines.Job? = null
            val parentScope = this

            // Mevcut bellekteki bağlı öğrencileri başlangıçta koru (ekran kırpışmasını önle)
            _students.value.filter { it.id in cleanIds }.forEach { ownStudentsById[it.id] = it }

            fun publishMerged() {
                val merged = synchronized(mergeLock) {
                    val baseRoster = selectParentRosterBase(
                        rosterPlaceholders = rosterPlaceholders,
                        fullCollectionStudents = fullCollectionStudents
                    )
                    mergeParentStudentsWithRoster(
                        linkedStudents = ownStudentsById.values.toList(),
                        rosterPlaceholders = baseRoster
                    )
                }
                if (merged.isNotEmpty()) {
                    _students.value = merged
                }
            }

            // 1. Kendi bağlı öğrencilerinin belgelerini canlı dinle (genellikle 1 belge)
            cleanIds.forEach { sId ->
                launch {
                    db.collection("classrooms").document(cleanId)
                        .collection("students").document(sId)
                        .snapshots()
                        .onEach { doc ->
                            if (doc.exists()) {
                                val parsed = parseStudentFromDoc(doc)
                                synchronized(mergeLock) {
                                    ownStudentsById[sId] = parsed
                                }
                                publishMerged()
                            } else if (!doc.metadata.isFromCache) {
                                synchronized(mergeLock) {
                                    ownStudentsById.remove(sId)
                                }
                                publishMerged()
                            }
                        }
                        .catch { error ->
                            if (error is Exception) {
                                handleFirestoreError(error, OperationType.GET, "classrooms/$cleanId/students/$sId")
                            }
                        }
                        .collect {}
                }
            }

            // 2. Sınıf kadro özetini dinle; pasifse arkadaş isimleri için tam koleksiyona geç
            launch {
                db.collection("classrooms").document(cleanId)
                    .collection("meta").document("students_roster")
                    .snapshots()
                    .onEach { snap ->
                        val isFromCache = snap.metadata.isFromCache
                        val v2Ready = snap.exists() && snap.getBoolean("rosterV2Ready") == true
                        val parsedV2Roster = if (v2Ready) {
                            parseStudentRosterSummaryV2Json(snap.getString("rosterV2Json"))
                        } else {
                            emptyList()
                        }
                        val v2StudentCount = snap.getLong("studentCount") ?: -1L
                        val useV2Roster = v2Ready && (parsedV2Roster.isNotEmpty() || v2StudentCount == 0L)
                        val initialized = snap.exists() && snap.getBoolean("initializedByTeacher") == true
                        if (useV2Roster) {
                            legacyFallbackJob?.cancel()
                            legacyFallbackJob = null
                            synchronized(mergeLock) {
                                fullCollectionStudents = emptyList()
                                rosterPlaceholders = parsedV2Roster
                            }
                            publishMerged()
                        } else if (initialized) {
                            legacyFallbackJob?.cancel()
                            legacyFallbackJob = null
                            val parsedRoster = parseStudentRosterSummaryJson(snap.getString("rosterJson"))
                            synchronized(mergeLock) {
                                fullCollectionStudents = emptyList()
                                rosterPlaceholders = parsedRoster
                            }
                            publishMerged()
                        } else {
                            synchronized(mergeLock) {
                                rosterPlaceholders = emptyList()
                            }
                            if ((!isFromCache || snap.exists()) && legacyFallbackJob == null) {
                                legacyFallbackJob = parentScope.launch {
                                    db.collection("classrooms").document(cleanId)
                                        .collection("students")
                                        .snapshots()
                                        .onEach { fullSnap ->
                                            val fullList = fullSnap.documents.mapNotNull { doc ->
                                                val fullName = doc.getString("fullName") ?: return@mapNotNull null
                                                parseStudentFromDoc(doc).copy(fullName = fullName)
                                            }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
                                            if (fullList.isNotEmpty()) {
                                                synchronized(mergeLock) {
                                                    fullCollectionStudents = fullList
                                                }
                                                publishMerged()
                                            }
                                        }
                                        .catch { error ->
                                            if (error is Exception) {
                                                handleFirestoreError(error, OperationType.LIST, "classrooms/$cleanId/students")
                                            }
                                        }
                                        .collect {}
                                }
                            }
                        }
                    }
                    .catch { error ->
                        if (error is Exception) {
                            handleFirestoreError(error, OperationType.GET, "classrooms/$cleanId/meta/students_roster")
                        }
                    }
                    .collect {}
            }
        }
    }

    suspend fun addStudent(
        classroomId: String,
        studentNo: Int,
        fullName: String,
        gender: String
    ): Student {
        val uid = requireUserId()
        val normalizedName = TurkishTextHelper.toTurkishUpperCase(fullName.trim())
        val parentCode = TurkishTextHelper.generateVeliKatilimKodu()
        val fallbackId = "std_${System.currentTimeMillis()}_$studentNo"

        // Okul numarası tekillik kontrolü
        if (_students.value.any { it.studentNumber == studentNo.toString() }) {
            throw IllegalArgumentException("$studentNo numaralı öğrenci bu sınıfta zaten kayıtlıdır!")
        }

        val student = Student(
            id = fallbackId,
            studentNumber = studentNo.toString(),
            fullName = normalizedName,
            gender = if (gender.equals("Kız", ignoreCase = true)) "Kız" else "Erkek",
            parentInviteCode = parentCode
        )

        if (Firebase.auth.currentUser != null) {
            val studentDocRef = db.collection("classrooms").document(classroomId).collection("students").document()
            val payload = mapOf(
                "studentNo" to studentNo,
                "fullName" to normalizedName,
                "gender" to student.gender,
                "parentCode" to parentCode,
                "classroomId" to classroomId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                studentDocRef.set(payload).await()
                db.collection("classrooms").document(classroomId).update(
                    mapOf(
                        "studentCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, studentDocRef.path)
                throw e
            }

            return student.copy(id = studentDocRef.id)
        } else {
            _students.value = (_students.value + student).sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
            return student
        }
    }

    suspend fun editStudent(
        classroomId: String,
        studentId: String,
        newStudentNo: Int,
        newFullName: String,
        newGender: String
    ) {
        val normalizedName = TurkishTextHelper.toTurkishUpperCase(newFullName.trim())
        val normalizedGender = if (newGender.equals("Kız", ignoreCase = true)) "Kız" else "Erkek"

        // Numara değiştiyse başka öğrencide var mı kontrol et
        if (_students.value.any { it.id != studentId && it.studentNumber == newStudentNo.toString() }) {
            throw IllegalArgumentException("$newStudentNo numaralı başka bir öğrenci zaten mevcuttur!")
        }

        if (Firebase.auth.currentUser != null) {
            val studentRef = db.collection("classrooms").document(classroomId).collection("students").document(studentId)
            val updates = mapOf(
                "studentNo" to newStudentNo,
                "fullName" to normalizedName,
                "gender" to normalizedGender,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                studentRef.update(updates).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, studentRef.path)
                throw e
            }
        }

        _students.value = _students.value.map { current ->
            if (current.id == studentId) {
                current.copy(
                    studentNumber = newStudentNo.toString(),
                    fullName = normalizedName,
                    gender = normalizedGender
                )
            } else {
                current
            }
        }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
    }

    suspend fun addStudentsBatch(
        classroomId: String,
        studentsToAdd: List<Triple<Int, String, String>>
    ): Int {
        var addedCount = 0
        val existingNos = _students.value.map { it.studentNumber }.toMutableSet()

        for (item in studentsToAdd) {
            val (no, rawName, rawGender) = item
            if (existingNos.contains(no.toString())) {
                continue // zaten kayıtlı olanı atla
            }
            existingNos.add(no.toString())
            addStudent(classroomId, no, rawName, rawGender)
            addedCount++
        }
        return addedCount
    }

    suspend fun deleteStudent(classroomId: String, studentId: String) {
        if (Firebase.auth.currentUser != null) {
            val studentRef = db.collection("classrooms").document(classroomId).collection("students").document(studentId)
            try {
                studentRef.delete().await()
                db.collection("classrooms").document(classroomId).update(
                    mapOf(
                        "studentCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, studentRef.path)
                throw e
            }
        }
        _students.value = _students.value.filter { it.id != studentId }
    }

    suspend fun updateStudentParentInfo(
        classroomId: String,
        studentId: String,
        parentName: String?,
        parentEmail: String?,
        parentLinkedAt: String? = null,
        parentLastLoginAt: String? = null
    ) {
        val isDisconnecting = parentName == null && parentEmail == null
        val nowMillis = System.currentTimeMillis()
        val existingStudent = _students.value.find { it.id == studentId }
        val preservedPhone = existingStudent?.parentPhone?.trim().orEmpty()
        if (isFirebaseAuthAvailable) {
            val studentRef = db.collection("classrooms").document(classroomId).collection("students").document(studentId)
            val updates = if (isDisconnecting) {
                mutableMapOf<String, Any?>(
                    "parentName" to null,
                    "parentEmail" to null,
                    "parentLinkedAt" to null,
                    "parentLastLoginAt" to null,
                    "parentIsOnline" to false,
                    "parentLastActiveMillis" to null,
                    "linkedParents" to emptyList<Any>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mutableMapOf<String, Any?>(
                    "parentName" to parentName,
                    "parentEmail" to parentEmail,
                    "parentLinkedAt" to parentLinkedAt,
                    "parentLastLoginAt" to parentLastLoginAt,
                    "parentIsOnline" to true,
                    "parentLastActiveMillis" to nowMillis,
                    "linkedParents" to listOf(
                        mapOf(
                            "email" to (parentEmail ?: ""),
                            "name" to (parentName ?: ""),
                            "phone" to preservedPhone,
                            "relationship" to "Veli",
                            "linkedAt" to (parentLinkedAt ?: ""),
                            "lastLoginAt" to parentLastLoginAt,
                            "isOnline" to true,
                            "lastActiveMillis" to nowMillis
                        )
                    ),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            try {
                studentRef.update(updates).await()
                com.example.util.ClassActivityPulseHelper.markActivityWithDb(
                    db,
                    classroomId,
                    com.example.util.ActivityPulseDomain.STUDENTS
                )
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, studentRef.path)
            }
        }
        _students.value = _students.value.map { current ->
            if (current.id == studentId) {
                if (isDisconnecting) {
                    current.copy(
                        parentName = null,
                        parentEmail = null,
                        parentLinkedAt = null,
                        parentLastLoginAt = null,
                        parentIsOnline = false,
                        parentLastActiveMillis = null,
                        linkedParents = emptyList()
                    )
                } else {
                    val newAccount = LinkedParentAccount(
                        email = parentEmail ?: "veli@biriz.app",
                        name = parentName ?: "Öğrenci Velisi",
                        phone = preservedPhone,
                        linkedAt = parentLinkedAt ?: "Bağlandı",
                        lastLoginAt = parentLastLoginAt,
                        isOnline = true,
                        lastActiveMillis = nowMillis
                    )
                    current.copy(
                        parentName = parentName,
                        parentEmail = parentEmail,
                        parentLinkedAt = parentLinkedAt,
                        parentLastLoginAt = parentLastLoginAt,
                        parentIsOnline = true,
                        parentLastActiveMillis = nowMillis,
                        linkedParents = listOf(newAccount)
                    )
                }
            } else current
        }
    }

    /**
     * KOTA DOSTU VELİ TELEFON GÜNCELLEME (0 EKSTRA OKUMA, 1 YAZMA):
     * - Mevcut `classrooms/{classId}/students/{studentId}` belgesinde günceller.
     * - Yeni koleksiyon veya indeks oluşturmaz; `meta/students_roster` özetine telefon YAZMAZ (KVKK).
     * - `rawPhone` boş bırakılırsa kayıtlı telefon temizlenir.
     */
    suspend fun updateStudentParentPhone(
        classroomId: String,
        studentId: String,
        targetParentEmail: String?,
        rawPhone: String,
        relationship: String? = null
    ): Result<String> {
        val trimmedInput = rawPhone.trim()
        val formattedPhone = if (trimmedInput.isEmpty()) {
            ""
        } else {
            val digits = com.example.util.DirectWhatsAppHelper.normalizePhoneToWhatsAppDigits(trimmedInput)
                ?: return Result.failure(IllegalArgumentException("Geçerli bir telefon numarası girin (ör. 0532 123 45 67)."))
            com.example.util.DirectWhatsAppHelper.formatPhoneForDisplay(digits)
        }

        val currentStudent = _students.value.find { it.id == studentId }
            ?: return Result.failure(IllegalStateException("Öğrenci bellekte bulunamadı."))

        val cleanTargetEmail = targetParentEmail?.trim()?.takeIf { it.isNotBlank() }
        val cleanRel = relationship?.trim()?.takeIf { it.isNotBlank() }
        val currentLinked = currentStudent.allLinkedParents
        val matchedLinkedIndex = if (cleanTargetEmail != null) {
            currentLinked.indexOfFirst { it.email.equals(cleanTargetEmail, ignoreCase = true) }
        } else if (currentLinked.size == 1) {
            0
        } else {
            -1
        }

        val updatedLinked = if (matchedLinkedIndex >= 0) {
            currentLinked.mapIndexed { idx, acc ->
                if (idx == matchedLinkedIndex) {
                    acc.copy(
                        phone = formattedPhone,
                        relationship = cleanRel ?: acc.relationship
                    )
                } else acc
            }
        } else {
            currentStudent.linkedParents
        }

        val oldTargetDigits = if (matchedLinkedIndex >= 0) {
            com.example.util.DirectWhatsAppHelper.normalizePhoneToWhatsAppDigits(
                currentLinked[matchedLinkedIndex].phone
            )
        } else null
        val topDigits = com.example.util.DirectWhatsAppHelper.normalizePhoneToWhatsAppDigits(
            currentStudent.parentPhone
        )
        val deletingMatchingTopPhone = formattedPhone.isEmpty() &&
            oldTargetDigits != null &&
            oldTargetDigits == topDigits

        val shouldUpdateTopParentPhone = cleanTargetEmail == null ||
            currentLinked.size <= 1 ||
            cleanTargetEmail.equals(currentStudent.parentEmail, ignoreCase = true) ||
            currentStudent.parentPhone.isNullOrBlank() ||
            deletingMatchingTopPhone

        val updatedTopParentPhone = if (shouldUpdateTopParentPhone) {
            if (formattedPhone.isNotBlank()) {
                formattedPhone
            } else if (cleanTargetEmail == null) {
                null
            } else {
                // Silinen numara yerine başka bağlı velinin kayıtlı numarası varsa üst alanda onu tut, yoksa temizle
                updatedLinked
                    .firstOrNull { it.phone.isNotBlank() }
                    ?.phone
            }
        } else {
            currentStudent.parentPhone
        }

        if (isFirebaseAuthAvailable) {
            if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                return Result.failure(IllegalStateException("Bulut kotası geçici beklemede. Lütfen kısa süre sonra tekrar deneyin."))
            }
            val studentRef = db.collection("classrooms").document(classroomId).collection("students").document(studentId)
            val updates = mutableMapOf<String, Any?>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shouldUpdateTopParentPhone) {
                updates["parentPhone"] = updatedTopParentPhone
            }
            if (matchedLinkedIndex >= 0) {
                updates["linkedParents"] = updatedLinked.map { acc ->
                    mapOf(
                        "email" to acc.email,
                        "name" to acc.name,
                        "phone" to acc.phone,
                        "relationship" to acc.relationship,
                        "linkedAt" to acc.linkedAt,
                        "lastLoginAt" to acc.lastLoginAt,
                        "isOnline" to acc.isOnline,
                        "lastActiveMillis" to acc.lastActiveMillis,
                        "appVersionName" to acc.appVersionName,
                        "appVersionCode" to acc.appVersionCode
                    )
                }
            }
            try {
                studentRef.update(updates).await()
                com.example.util.ClassActivityPulseHelper.markActivityWithDb(
                    db,
                    classroomId,
                    com.example.util.ActivityPulseDomain.STUDENTS
                )
            } catch (e: Exception) {
                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded("ClassRegistryRepository.updateStudentParentPhone")
                }
                return Result.failure(e)
            }
        }

        _students.value = _students.value.map { s ->
            if (s.id == studentId) {
                s.copy(
                    parentPhone = updatedTopParentPhone,
                    linkedParents = if (matchedLinkedIndex >= 0) updatedLinked else s.linkedParents
                )
            } else s
        }
        return Result.success(formattedPhone)
    }

    /**
     * Velinin profilinden kendi telefon numarasını (ve isteğe bağlı yakınlık bilgisini)
     * sınıftaki bağlı tüm çocuklarına tek seferde (0 ekstra okuma) kaydeder.
     */
    suspend fun updateOwnParentPhoneAcrossStudents(
        classroomId: String,
        studentIds: List<String>,
        parentEmail: String,
        rawPhone: String,
        relationship: String? = null
    ): Result<String> {
        val cleanIds = studentIds.distinct().filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) {
            return Result.failure(IllegalStateException("Telefon numarası kaydedilecek bağlı öğrenci bulunamadı."))
        }
        var lastResult: Result<String> = Result.success("")
        for (sid in cleanIds) {
            val res = updateStudentParentPhone(
                classroomId = classroomId,
                studentId = sid,
                targetParentEmail = parentEmail,
                rawPhone = rawPhone,
                relationship = relationship
            )
            if (res.isFailure) return res
            lastResult = res
        }
        return lastResult
    }

    suspend fun unlinkParentFromStudent(
        classroomId: String?,
        studentId: String,
        parentEmail: String
    ) {
        if (isFirebaseAuthAvailable) {
            val disconnectPayload = mapOf<String, Any?>(
                "parentName" to null,
                "parentEmail" to null,
                "parentLinkedAt" to null,
                "parentLastLoginAt" to null,
                "parentIsOnline" to false,
                "parentLastActiveMillis" to null,
                "linkedParents" to emptyList<Any>(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                if (!classroomId.isNullOrBlank()) {
                    val studentRef = db.collection("classrooms").document(classroomId).collection("students").document(studentId)
                    studentRef.update(disconnectPayload).await()
                    com.example.util.ClassActivityPulseHelper.markActivityWithDb(
                        db,
                        classroomId,
                        com.example.util.ActivityPulseDomain.STUDENTS
                    )
                } else {
                    val classSnap = db.collection("classrooms").get().await()
                    for (cDoc in classSnap.documents) {
                        val studentRef = db.collection("classrooms").document(cDoc.id)
                            .collection("students").document(studentId)
                        val sDoc = studentRef.get().await()
                        if (sDoc.exists()) {
                            studentRef.update(disconnectPayload).await()
                            com.example.util.ClassActivityPulseHelper.markActivityWithDb(
                                db,
                                cDoc.id,
                                com.example.util.ActivityPulseDomain.STUDENTS
                            )
                            break
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        _students.value = _students.value.map { current ->
            if (current.id == studentId) {
                current.copy(
                    parentName = null,
                    parentEmail = null,
                    parentLinkedAt = null,
                    parentLastLoginAt = null,
                    parentIsOnline = false,
                    parentLastActiveMillis = null,
                    linkedParents = emptyList()
                )
            } else current
        }
    }

    /**
     * Veli cihazının kurulu uygulama sürümünü yalnızca sürüm kodu değiştiğinde öğrenci belgesine yazar.
     * - 0 ekstra Firestore okuma yapar (yerel SharedPreferences önbelleğiyle kontrol edilir).
     * - Yalnızca yeni sürüm kurulduğunda tek seferlik .update(...) çalıştırır.
     */
    suspend fun recordParentAppVersionIfChanged(
        context: Context,
        classroomId: String?,
        studentIds: List<String>,
        parentEmail: String
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (!isFirebaseAuthAvailable) return
        if (AppUpdateManager.isPreviewBuild()) return
        val cleanClassId = classroomId?.trim().orEmpty()
        val distinctIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanClassId.isBlank() || cleanClassId == "default" || distinctIds.isEmpty()) return
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return

        val verCode = BuildConfig.VERSION_CODE
        val verName = BuildConfig.VERSION_NAME.trim().ifBlank { verCode.toString() }
        if (verCode <= 0) return

        val prefs = context.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        val cacheKey = "key_synced_parent_app_ver_${cleanClassId}_${distinctIds.joinToString(",")}"
        if (prefs.getInt(cacheKey, 0) == verCode) {
            return
        }

        val cleanEmail = parentEmail.trim()
        val payload = mapOf(
            "parentAppVersionName" to verName,
            "parentAppVersionCode" to verCode
        )
        var allSucceeded = true
        coroutineScope {
            distinctIds.map { sId ->
                async {
                    try {
                        db.collection("classrooms")
                            .document(cleanClassId)
                            .collection("students")
                            .document(sId)
                            .update(payload)
                            .await()
                    } catch (e: Exception) {
                        allSucceeded = false
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded("parent_app_version")
                        }
                        Log.w("ClassRegistryRepo", "Parent app version sync failed for $sId: ${e.message}")
                    }
                }
            }.awaitAll()
        }
        if (allSucceeded) {
            prefs.edit().putInt(cacheKey, verCode).apply()
            _students.value = _students.value.map { current ->
                if (current.id in distinctIds) {
                    val updatedLinked = current.linkedParents.map { p ->
                        if (cleanEmail.isNotBlank() && p.email.trim().equals(cleanEmail, ignoreCase = true)) {
                            p.copy(appVersionName = verName, appVersionCode = verCode)
                        } else p
                    }
                    current.copy(
                        parentAppVersionName = verName,
                        parentAppVersionCode = verCode,
                        linkedParents = updatedLinked
                    )
                } else current
            }
        }
    }

    suspend fun updateParentPresence(
        classroomId: String?,
        studentIds: List<String>,
        parentEmail: String,
        parentName: String,
        isOnline: Boolean
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (studentIds.isEmpty()) return
        val nowMillis = System.currentTimeMillis()
        val nowFormatted = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr"))
            .format(java.util.Date(nowMillis))
        val cleanEmail = parentEmail.trim().ifBlank { "veli@biriz.app" }

        // 1. Update local _students StateFlow immediately (per-parent isolation)
        _students.value = _students.value.map { current ->
            if (current.id in studentIds && current.isParentLinked) {
                val updatedLinked = current.allLinkedParents.map { p ->
                    if (p.email.trim().equals(cleanEmail, ignoreCase = true) || current.allLinkedParents.size == 1) {
                        p.copy(
                            lastLoginAt = nowFormatted,
                            isOnline = isOnline,
                            lastActiveMillis = nowMillis
                        )
                    } else p
                }
                val anyOnline = updatedLinked.any { it.isCurrentlyActive(nowMillis) }
                current.copy(
                    parentLastLoginAt = nowFormatted,
                    parentIsOnline = anyOnline,
                    parentLastActiveMillis = nowMillis,
                    linkedParents = updatedLinked
                )
            } else current
        }

        // 2. Sync to Firestore in parallel across all linked students without blocking
        if (isFirebaseAuthAvailable && !isAccountDeleting && !isGlobalAccountDeleting && !classroomId.isNullOrBlank() && classroomId != "default") {
            val currentStudentsSnapshot = _students.value
            coroutineScope {
                studentIds.distinct().map { sId ->
                    async {
                        try {
                            val localStudent = currentStudentsSnapshot.find { it.id == sId }
                            if (localStudent != null && !localStudent.isParentLinked) {
                                return@async
                            }

                            val sRef = db.collection("classrooms").document(classroomId).collection("students").document(sId)
                            val effectiveLinkedParents = if (localStudent != null && localStudent.allLinkedParents.isNotEmpty()) {
                                localStudent.allLinkedParents
                            } else {
                                val remoteSnap = withTimeoutOrNull(2500L) { sRef.get().await() }
                                if (remoteSnap != null && remoteSnap.exists()) {
                                    parseLinkedParentsFromDoc(remoteSnap, includeLegacyFallback = true).map { p ->
                                        if (p.email.trim().equals(cleanEmail, ignoreCase = true)) {
                                            p.copy(
                                                lastLoginAt = nowFormatted,
                                                isOnline = isOnline,
                                                lastActiveMillis = nowMillis
                                            )
                                        } else p
                                    }
                                } else emptyList()
                            }

                            val anyOnline = if (effectiveLinkedParents.isNotEmpty()) {
                                effectiveLinkedParents.any { it.isCurrentlyActive(nowMillis) }
                            } else isOnline

                            val updates = mutableMapOf<String, Any?>(
                                "parentLastLoginAt" to nowFormatted,
                                "parentIsOnline" to anyOnline,
                                "parentLastActiveMillis" to nowMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )

                            if (effectiveLinkedParents.isNotEmpty()) {
                                updates["linkedParents"] = effectiveLinkedParents.map { p ->
                                    mapOf(
                                        "email" to p.email,
                                        "name" to p.name,
                                        "phone" to p.phone,
                                        "relationship" to p.relationship,
                                        "linkedAt" to p.linkedAt,
                                        "lastLoginAt" to (p.lastLoginAt ?: nowFormatted),
                                        "isOnline" to p.isOnline,
                                        "lastActiveMillis" to (p.lastActiveMillis ?: nowMillis)
                                    )
                                }
                            }

                            withTimeoutOrNull(3500L) {
                                sRef.update(updates).await()
                            }
                        } catch (_: Exception) {}
                    }
                }.awaitAll()
            }
        }
    }

    suspend fun updateTeacherPresence(
        classroomId: String?,
        isOnline: Boolean
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        val cid = classroomId?.trim().orEmpty()
        if (cid.isEmpty()) return
        val nowMillis = System.currentTimeMillis()

        // 1. Update local _registeredClasses immediately
        _registeredClasses.value = _registeredClasses.value.map { current ->
            if (current.id == cid) {
                current.copy(
                    teacherIsOnline = isOnline,
                    teacherLastActiveMillis = nowMillis
                )
            } else current
        }

        // 2. Sync to Firestore classrooms/{cid} so Parents see live teacher connectivity
        if (isFirebaseAuthAvailable && !isAccountDeleting && !isGlobalAccountDeleting && cid != "default") {
            try {
                db.collection("classrooms").document(cid)
                    .update(
                        mapOf(
                            "teacherIsOnline" to isOnline,
                            "teacherLastActiveMillis" to nowMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {}
        }
    }

    fun toggleStudentPriority(studentId: String): Boolean {
        var isNowPriority = false
        _students.value = _students.value.map { current ->
            if (current.id == studentId) {
                val updated = !current.isPriority
                isNowPriority = updated
                current.copy(isPriority = updated)
            } else current
        }
        return isNowPriority
    }

    // --- Profil & Cascade Delete İşlemleri ---

    suspend fun deleteTeacherRoleAndClassroom(classroomId: String, context: Context? = null) {
        val uid = requireUserId()
        studentsJob?.cancel()
        studentsJob = null
        observedStudentsClassroomId = null

        if (Firebase.auth.currentUser != null) {
            if (context != null) {
                try {
                    SmartBoardHelper.deleteUserSmartBoardTraces(
                        context = context,
                        ownedClassIds = setOf(classroomId),
                        teacherEmail = Firebase.auth.currentUser?.email.orEmpty(),
                        activeSessionCode = null
                    )
                } catch (_: Exception) {}
            }

            deleteOwnedClassroomCompletely(classroomId)

            val userRef = db.collection("users").document(uid)
            try {
                userRef.update(
                    mapOf(
                        "role" to "UYE",
                        "assignedClassId" to null,
                        "assignedSchoolId" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            }
        }

        _registeredClasses.value = _registeredClasses.value.filter { it.id != classroomId }
        _students.value = emptyList()
    }

    suspend fun deleteParentRoleAndUnlinkAll(userEmail: String, uid: String) {
        if (isFirebaseAuthAvailable) {
            val allClassIds = try {
                withTimeoutOrNull(6000L) {
                    db.collection("classrooms").get().await().documents.map { it.id }
                } ?: _registeredClasses.value.map { it.id }
            } catch (_: Exception) {
                _registeredClasses.value.map { it.id }
            }
            if (allClassIds.isNotEmpty() && userEmail.isNotBlank()) {
                purgeParentAndUserTracesInOtherClassrooms(
                    otherClassroomIds = allClassIds,
                    userEmail = userEmail,
                    uid = uid
                )
            }
            if (uid.isNotBlank()) {
                updateUserRole(uid, "UYE")
            }
        }
    }

    fun markTeacherOfflineFireAndForget(classroomId: String?) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        val cid = classroomId?.trim().orEmpty()
        if (cid.isBlank() || cid == "default") return
        val nowMillis = System.currentTimeMillis()
        scope.launch {
            if (isAccountDeleting || isGlobalAccountDeleting) return@launch
            withContext(NonCancellable) {
                try {
                    withTimeoutOrNull(2500L) {
                        db.collection("classrooms").document(cid)
                            .update(
                                mapOf(
                                    "teacherIsOnline" to false,
                                    "teacherLastActiveMillis" to nowMillis,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                } catch (_: Exception) {}
            }
        }
    }

    fun markParentOfflineFireAndForget(
        classroomId: String?,
        studentIds: List<String>,
        parentEmail: String
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return
        val cid = classroomId?.trim().orEmpty()
        if (cid.isBlank() || cid == "default" || studentIds.isEmpty()) return
        val nowMillis = System.currentTimeMillis()
        val nowFormatted = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr"))
            .format(java.util.Date(nowMillis))
        val cleanEmail = parentEmail.trim()
        val inMemoryStudentsById = _students.value.associateBy { it.id }
        scope.launch {
            withContext(NonCancellable) {
                for (sId in studentIds) {
                    try {
                        withTimeoutOrNull(2500L) {
                            val sRef = db.collection("classrooms").document(cid).collection("students").document(sId)
                            val existingParents = inMemoryStudentsById[sId]
                                ?.allLinkedParents
                                ?.takeIf { it.isNotEmpty() }
                                ?: run {
                                    val snap = sRef.get().await()
                                    if (!snap.exists()) return@withTimeoutOrNull
                                    parseLinkedParentsFromDoc(snap, includeLegacyFallback = true)
                                }
                            if (existingParents.isEmpty()) return@withTimeoutOrNull
                            val updatedParents = existingParents.map { p ->
                                if (cleanEmail.isBlank() || p.email.trim().equals(cleanEmail, ignoreCase = true)) {
                                    p.copy(
                                        lastLoginAt = nowFormatted,
                                        isOnline = false,
                                        lastActiveMillis = nowMillis
                                    )
                                } else p
                            }
                            val anyOnline = updatedParents.any { it.isCurrentlyActive(nowMillis) }
                            sRef.update(
                                mapOf(
                                    "parentLastLoginAt" to nowFormatted,
                                    "parentIsOnline" to anyOnline,
                                    "parentLastActiveMillis" to nowMillis,
                                    "linkedParents" to updatedParents.map { p ->
                                        mapOf(
                                            "email" to p.email,
                                            "name" to p.name,
                                            "phone" to p.phone,
                                            "relationship" to p.relationship,
                                            "linkedAt" to p.linkedAt,
                                            "lastLoginAt" to (p.lastLoginAt ?: nowFormatted),
                                            "isOnline" to p.isOnline,
                                            "lastActiveMillis" to (p.lastActiveMillis ?: nowMillis)
                                        )
                                    },
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    private suspend fun deleteAllDocsInCollection(collectionRef: CollectionReference) {
        try {
            var safetyPages = 0
            while (safetyPages < 25) {
                safetyPages++
                val snap = withTimeoutOrNull(9000L) {
                    collectionRef.limit(300).get().await()
                } ?: break
                if (snap.isEmpty) break

                val docs = snap.documents
                val batchCommitted = try {
                    withTimeoutOrNull(9000L) {
                        val batch = db.batch()
                        docs.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                        true
                    } ?: false
                } catch (_: Exception) {
                    false
                }

                if (!batchCommitted) {
                    // Fallback: tek tek sil
                    coroutineScope {
                        docs.chunked(25).forEach { miniChunk ->
                            miniChunk.map { doc ->
                                async {
                                    try {
                                        withTimeoutOrNull(3000L) { doc.reference.delete().await() }
                                    } catch (_: Exception) {}
                                }
                            }.awaitAll()
                        }
                    }
                }

                if (docs.size < 300) break
            }
        } catch (_: Exception) {}
    }

    private suspend fun deleteOwnedClassroomCompletely(classroomId: String) {
        if (classroomId.isBlank() || classroomId == "default") return
        val classRef = db.collection("classrooms").document(classroomId)
        val classesDocRef = db.collection("classes").document(classroomId)

        _registeredClasses.value = _registeredClasses.value.filterNot { it.id == classroomId }

        // 1. ÖNCELİK #1: Ana sınıf belgelerini (classrooms/{id} ve classes/{id}) İLK SANİYEDE sil!
        // Böylece alt koleksiyonlarda 1.500+ yıldız/kitap kaydı silinirken bile sınıf belgesi anında yok olur.
        try {
            withTimeoutOrNull(6000L) { classRef.delete().await() }
        } catch (_: Exception) {}
        try {
            withTimeoutOrNull(4000L) { classesDocRef.delete().await() }
        } catch (_: Exception) {}

        // 2. Kök tournaments/{tid} ve matches alt koleksiyonlarını paralel temizle
        try {
            val tournamentIds = mutableSetOf<String>()
            withTimeoutOrNull(5000L) {
                classRef.collection("tournaments").get().await().documents.forEach { tournamentIds.add(it.id) }
            }
            withTimeoutOrNull(5000L) {
                db.collection("tournaments").whereEqualTo("classId", classroomId).get().await().documents.forEach {
                    tournamentIds.add(it.id)
                }
            }
            if (tournamentIds.isNotEmpty()) {
                coroutineScope {
                    tournamentIds.map { tid ->
                        async {
                            deleteAllDocsInCollection(db.collection("tournaments").document(tid).collection("matches"))
                            try {
                                withTimeoutOrNull(4000L) { db.collection("tournaments").document(tid).delete().await() }
                            } catch (_: Exception) {}
                        }
                    }.awaitAll()
                }
            }
        } catch (_: Exception) {}

        // 3. Sınıfın tüm 14 alt koleksiyonunu PARALEL ve sayfalı (paginated) olarak temizle
        val subcollections = listOf(
            "students",
            "announcements",
            "messages",
            "chat_clear_state",
            "groups",
            "library_books",
            "reading_records",
            "lucky_student",
            "schedule",
            "seating",
            "stars",
            "star_records",
            "tournaments",
            "live_board"
        )
        coroutineScope {
            val subJobs = subcollections.map { sub ->
                async {
                    deleteAllDocsInCollection(classRef.collection(sub))
                }
            } + async {
                deleteAllDocsInCollection(classesDocRef.collection("live_board"))
            }
            subJobs.awaitAll()
        }

        // 4. Alt koleksiyon temizliği sırasında gecikmeli bir yazma ihtimaline karşı kök belgeleri son kez sil
        try {
            withTimeoutOrNull(5000L) { classRef.delete().await() }
        } catch (_: Exception) {}
        try {
            withTimeoutOrNull(4000L) { classesDocRef.delete().await() }
        } catch (_: Exception) {}
    }

    private suspend fun purgeParentAndUserTracesInOtherClassrooms(
        otherClassroomIds: List<String>,
        userEmail: String,
        uid: String
    ) {
        val cleanEmail = userEmail.trim()
        val parentClearKey = if (cleanEmail.isNotBlank()) {
            ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher = false, userEmail = cleanEmail)
        } else ""

        coroutineScope {
            otherClassroomIds.map { cid ->
                async {
                    withTimeoutOrNull(8000L) {
                        val classRef = db.collection("classrooms").document(cid)

                        // 1. Öğrencilerden veli e-postasını/profilini temizle (diğer veliler varsa koru)
                        if (cleanEmail.isNotBlank()) {
                            try {
                                val studentSnaps = classRef.collection("students").get().await()
                                for (sDoc in studentSnaps.documents) {
                                    val sParentEmail = sDoc.getString("parentEmail")?.trim().orEmpty()
                                    val existingParents = parseLinkedParentsFromDoc(sDoc, includeLegacyFallback = true)
                                    val hasEmail = sParentEmail.equals(cleanEmail, ignoreCase = true) ||
                                        existingParents.any { it.email.trim().equals(cleanEmail, ignoreCase = true) }

                                    if (hasEmail) {
                                        val remainingParents = existingParents.filterNot {
                                            it.email.trim().equals(cleanEmail, ignoreCase = true)
                                        }
                                        if (remainingParents.isEmpty()) {
                                            sDoc.reference.update(
                                                mapOf<String, Any?>(
                                                    "parentName" to null,
                                                    "parentEmail" to null,
                                                    "parentLinkedAt" to null,
                                                    "parentLastLoginAt" to null,
                                                    "parentIsOnline" to false,
                                                    "parentLastActiveMillis" to null,
                                                    "linkedParents" to emptyList<Any>(),
                                                    "updatedAt" to FieldValue.serverTimestamp()
                                                )
                                            ).await()
                                        } else {
                                            val primary = remainingParents.first()
                                            sDoc.reference.update(
                                                mapOf<String, Any?>(
                                                    "parentName" to primary.name,
                                                    "parentEmail" to primary.email,
                                                    "parentLinkedAt" to primary.linkedAt,
                                                    "parentLastLoginAt" to primary.lastLoginAt,
                                                    "parentIsOnline" to remainingParents.any { it.isOnline },
                                                    "parentLastActiveMillis" to primary.lastActiveMillis,
                                                    "linkedParents" to remainingParents.map { p ->
                                                        mapOf(
                                                            "email" to p.email,
                                                            "name" to p.name,
                                                            "phone" to p.phone,
                                                            "relationship" to p.relationship,
                                                            "linkedAt" to p.linkedAt,
                                                            "lastLoginAt" to p.lastLoginAt,
                                                            "isOnline" to p.isOnline,
                                                            "lastActiveMillis" to p.lastActiveMillis
                                                        )
                                                    },
                                                    "updatedAt" to FieldValue.serverTimestamp()
                                                )
                                            ).await()
                                        }
                                    }
                                }
                            } catch (_: Exception) {}

                            // 2. Bu velinin gönderdiği bireysel sohbet mesajlarını temizle
                            try {
                                val msgSnaps = classRef.collection("messages").get().await()
                                val toDelete = msgSnaps.documents.filter { d ->
                                    val isFromTeacher = d.getBoolean("isFromTeacher") ?: false
                                    val msgParentEmail = d.getString("parentEmail")?.trim().orEmpty()
                                    !isFromTeacher && msgParentEmail.equals(cleanEmail, ignoreCase = true)
                                }
                                toDelete.chunked(300).forEach { chunk ->
                                    val batch = db.batch()
                                    chunk.forEach { batch.delete(it.reference) }
                                    batch.commit().await()
                                }
                            } catch (_: Exception) {}
                        }

                        // 3. Kullanıcının chat_clear_state kayıtlarını temizle
                        val clearDocKeys = listOfNotNull(
                            parentClearKey.takeIf { it.isNotBlank() },
                            uid.takeIf { it.isNotBlank() }
                        ).distinct()
                        for (key in clearDocKeys) {
                            try {
                                classRef.collection("chat_clear_state").document(key).delete().await()
                            } catch (_: Exception) {}
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private fun deletedAccountTombstoneId(email: String, uid: String): String {
        val normEmail = email.trim().lowercase(java.util.Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]"), "_")
        return if (normEmail.isNotBlank()) "email_$normEmail" else "uid_$uid"
    }

    private suspend fun deleteFirestoreDocDirectRest(relativeDocPath: String, bearerToken: String? = null) = withContext(Dispatchers.IO) {
        if (isTestMode) return@withContext
        val cleanPath = relativeDocPath.trim('/')
        if (cleanPath.isBlank()) return@withContext
        try {
            val url = "https://firestore.googleapis.com/v1/projects/$DIRECT_REST_PROJECT_ID/databases/$DIRECT_REST_DB_ID/documents/$cleanPath"
            val reqBuilder = okhttp3.Request.Builder()
                .url(url)
                .delete()
            val tokenToUse = bearerToken ?: try {
                withTimeoutOrNull(1800L) {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                }
            } catch (_: Exception) {
                null
            }
            if (!tokenToUse.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $tokenToUse")
            }
            directRestHttpClient.newCall(reqBuilder.build()).execute().use { _ -> }
        } catch (_: Exception) {}
    }

    private suspend fun deleteUserDocumentEverywhere(userDocId: String, bearerToken: String? = null) {
        val cleanId = userDocId.trim()
        if (cleanId.isBlank()) return
        coroutineScope {
            val sdkJob = async {
                try {
                    withTimeoutOrNull(5000L) {
                        db.collection("users").document(cleanId).delete().await()
                    }
                } catch (_: Exception) {}
            }
            val restJob = async {
                deleteFirestoreDocDirectRest("users/$cleanId", bearerToken)
            }
            sdkJob.await()
            restJob.await()
        }
    }

    suspend fun clearAccountDeletionTombstone(uid: String, email: String) {
        if (!isFirebaseAuthAvailable) return
        val tombstoneId = deletedAccountTombstoneId(email, uid)
        try {
            withTimeoutOrNull(3000L) {
                db.collection("deleted_accounts").document(tombstoneId).delete().await()
            }
        } catch (_: Exception) {}
        deleteFirestoreDocDirectRest("deleted_accounts/$tombstoneId")
    }

    /**
     * Firebase Authentication'dan silinmiş olduğu halde Firestore `users` koleksiyonunda
     * kalmış olan aynı kullanıcıya ait eski UID/mezar taşı kayıtlarını kapsamlı ve kota dostu
     * (24 saatte bir / e-posta bazlı sorgu ile) temizler. Tüm `users` veya `classrooms`
     * koleksiyonunu taramaz.
     */
    suspend fun purgeStaleAndOrphanedUserDocuments(
        activeUid: String,
        activeEmail: String,
        force: Boolean = false
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting || !isFirebaseAuthAvailable) return
        if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return
        val rawEmail = activeEmail.trim()
        val cleanActiveEmail = rawEmail.lowercase(java.util.Locale.ROOT)
        if (activeUid.isBlank() && cleanActiveEmail.isBlank()) return

        // Olağan oturum açılışlarında en fazla 24 saatte bir çalışsın
        val prefs = appContext?.getSharedPreferences("biriz_repo_opt_prefs", Context.MODE_PRIVATE)
        val throttleKey = "last_orphan_purge_uid_$activeUid"
        val nowMs = System.currentTimeMillis()
        if (!force && prefs != null) {
            val lastRun = prefs.getLong(throttleKey, 0L)
            if (nowMs - lastRun < 24L * 60L * 60L * 1000L) {
                return
            }
        }

        val bearerToken = try {
            withTimeoutOrNull(2000L) {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }
        } catch (_: Exception) {
            null
        }

        val orphanUserIdsToDelete = linkedSetOf<String>()
        val orphanEmailsToUnlink = linkedSetOf<String>()
        val orphanClassIdsToDelete = linkedSetOf<String>()

        // 1. Sadece bu kullanıcının olası mezar taşını tek belge olarak oku
        val ownTombstoneId = deletedAccountTombstoneId(cleanActiveEmail, activeUid)
        val tombstoneDoc = try {
            withTimeoutOrNull(3000L) {
                db.collection("deleted_accounts").document(ownTombstoneId).get(Source.SERVER).await()
            }
        } catch (_: Exception) {
            null
        }
        if (tombstoneDoc != null && tombstoneDoc.exists()) {
            tombstoneDoc.getString("uid")?.trim()?.takeIf { it.isNotBlank() && it != activeUid }?.let {
                orphanUserIdsToDelete.add(it)
            }
            tombstoneDoc.getString("email")?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf {
                it.isNotBlank() && it != cleanActiveEmail
            }?.let {
                orphanEmailsToUnlink.add(it)
            }
            @Suppress("UNCHECKED_CAST")
            (tombstoneDoc.get("deletedUserDocIds") as? List<String>)?.forEach { id ->
                if (id.isNotBlank() && id != activeUid) orphanUserIdsToDelete.add(id)
            }
            @Suppress("UNCHECKED_CAST")
            (tombstoneDoc.get("deletedClassIds") as? List<String>)?.forEach { cid ->
                if (cid.isNotBlank() && cid != "default") orphanClassIdsToDelete.add(cid)
            }
        }

        // 2. Yalnızca aynı e-posta veya aynı userId'ye sahip eski duplicate users kayıtlarını sorgula
        val userDocCandidates = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
        val emailVariants = listOfNotNull(
            rawEmail.takeIf { it.isNotBlank() },
            cleanActiveEmail.takeIf { it.isNotBlank() }
        ).distinct()
        for (emailVariant in emailVariants) {
            try {
                val snap = withTimeoutOrNull(3500L) {
                    db.collection("users").whereEqualTo("email", emailVariant).limit(10).get().await()
                }
                snap?.documents?.forEach { userDocCandidates[it.id] = it }
            } catch (_: Exception) {}
        }
        if (activeUid.isNotBlank()) {
            try {
                val snap = withTimeoutOrNull(3000L) {
                    db.collection("users").whereEqualTo("userId", activeUid).limit(10).get().await()
                }
                snap?.documents?.forEach { userDocCandidates[it.id] = it }
            } catch (_: Exception) {}
        }

        userDocCandidates.values.forEach { uDoc ->
            val docId = uDoc.id
            if (docId == activeUid) return@forEach
            val docEmail = uDoc.getString("email")?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
            val docUserId = uDoc.getString("userId")?.trim().orEmpty()
            val isDuplicateOldUidForActiveUser = cleanActiveEmail.isNotBlank() && docEmail == cleanActiveEmail
            val isSameUidMismatch = docUserId == activeUid
            if (isDuplicateOldUidForActiveUser || isSameUidMismatch || docId in orphanUserIdsToDelete) {
                orphanUserIdsToDelete.add(docId)
            }
        }

        // 3. Tespit edilen aynı kullanıcıya ait eski duplicate users belgelerini sil
        if (orphanUserIdsToDelete.isNotEmpty()) {
            coroutineScope {
                orphanUserIdsToDelete.map { orphanId ->
                    async {
                        deleteUserDocumentEverywhere(orphanId, bearerToken)
                    }
                }.awaitAll()
            }
        }

        if (orphanEmailsToUnlink.isNotEmpty() && orphanClassIdsToDelete.isNotEmpty()) {
            for (orphanEmail in orphanEmailsToUnlink) {
                purgeParentAndUserTracesInOtherClassrooms(
                    otherClassroomIds = orphanClassIdsToDelete.toList(),
                    userEmail = orphanEmail,
                    uid = ""
                )
            }
        }

        prefs?.edit()?.putLong(throttleKey, nowMs)?.apply()
    }

    suspend fun deleteEntireAccount(
        context: Context? = null,
        currentRole: UserRole = UserRole.MEMBER,
        activeClassId: String? = null,
        activeBoardSessionCode: String? = null
    ) {
        val fbUser = Firebase.auth.currentUser
        val uid = fbUser?.uid ?: if (isTestMode) (testUserId ?: "test_uid") else requireUserId()
        val userEmail = fbUser?.email?.trim().orEmpty()
        val cleanEmail = userEmail.lowercase(java.util.Locale.ROOT)

        // 1. Tüm canlı Firestore dinleyicilerini ve arka plan yazmalarını İLK MİLİSANİYEDE durdur!
        // Böylece reauthenticate veya silme sırasında hiçbir dinleyici users/{uid} belgesini tekrar oluşturamaz.
        stopAllListenersForAccountDeletion()

        try {
            // 2. Oturum süresi eskidiyse (4 dk+) veritabanını silmeden önce güvenli Google doğrulaması iste.
            if (fbUser != null && context != null) {
                val lastSignIn = fbUser.metadata?.lastSignInTimestamp ?: 0L
                if (lastSignIn > 0L && (System.currentTimeMillis() - lastSignIn) > 4L * 60L * 1000L) {
                    val reauthed = GoogleAuthHelper.reauthenticateCurrentUser(context)
                    if (!reauthed) {
                        throw IllegalStateException("Güvenlik doğrulaması iptal edildiği için hesabınız silinmedi.")
                    }
                }
            }

            // Doğrulama sonrası güncel Bearer token'ı al (REST silme çağrıları için)
            val bearerToken = try {
                withTimeoutOrNull(2500L) {
                    fbUser?.getIdToken(false)?.await()?.token
                }
            } catch (_: Exception) {
                null
            }

            if (fbUser != null) {
                // 3. FCM tokenını en başta iptal et ki silme bittikten sonra onNewToken tetiklenmesin
                try {
                    withTimeoutOrNull(2500L) { FirebaseMessaging.getInstance().deleteToken().await() }
                } catch (_: Exception) {}

                // 4. Bu kullanıcıya veya e-postasına ait users belgelerini ve atanmış sınıfları kapsamlı ama hedefli sorgularla tespit et
                val matchedUserDocIds = linkedSetOf<String>()
                val assignedClassIdsFromUsers = linkedSetOf<String>()
                val linkedParentClassIdsFromUser = linkedSetOf<String>()
                if (uid.isNotBlank()) matchedUserDocIds.add(uid)

                try {
                    val directUserDoc = withTimeoutOrNull(4500L) {
                        db.collection("users").document(uid).get(Source.SERVER).await()
                    } ?: withTimeoutOrNull(3000L) {
                        db.collection("users").document(uid).get().await()
                    }
                    if (directUserDoc != null && directUserDoc.exists()) {
                        directUserDoc.getString("assignedClassId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                            assignedClassIdsFromUsers.add(it)
                        }
                        directUserDoc.getString("linkedClassroomId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                            linkedParentClassIdsFromUser.add(it)
                        }
                    }
                } catch (_: Exception) {}

                val emailVariants = listOfNotNull(
                    userEmail.takeIf { it.isNotBlank() },
                    cleanEmail.takeIf { it.isNotBlank() }
                ).distinct()
                for (emailVar in emailVariants) {
                    try {
                        val snap = withTimeoutOrNull(3500L) {
                            db.collection("users").whereEqualTo("email", emailVar).limit(10).get().await()
                        }
                        snap?.documents?.forEach { uDoc ->
                            matchedUserDocIds.add(uDoc.id)
                            uDoc.getString("assignedClassId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                                assignedClassIdsFromUsers.add(it)
                            }
                            uDoc.getString("linkedClassroomId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                                linkedParentClassIdsFromUser.add(it)
                            }
                        }
                    } catch (_: Exception) {}
                }

                // 5. Sahip olunan sınıfları ve paylaşılan sınıfları hedefli sorgularla ayır (Veli asla öğretmenin sınıfını silemez!)
                val ownedClassIds = linkedSetOf<String>()
                val otherClassIds = linkedSetOf<String>()
                ownedClassIds.addAll(assignedClassIdsFromUsers)

                val candidateOwnedDocs = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
                for (ownerUid in matchedUserDocIds) {
                    try {
                        val snap = withTimeoutOrNull(3500L) {
                            db.collection("classrooms").whereEqualTo("teacherId", ownerUid).limit(10).get().await()
                        }
                        snap?.documents?.forEach { candidateOwnedDocs[it.id] = it }
                    } catch (_: Exception) {}
                }
                for (emailVar in emailVariants) {
                    try {
                        val snap = withTimeoutOrNull(3500L) {
                            db.collection("classrooms").whereEqualTo("teacherEmail", emailVar).limit(10).get().await()
                        }
                        snap?.documents?.forEach { candidateOwnedDocs[it.id] = it }
                    } catch (_: Exception) {}
                }

                for (cDoc in candidateOwnedDocs.values) {
                    val docTeacherId = cDoc.getString("teacherId")?.trim().orEmpty()
                    val docTeacherEmail = cDoc.getString("teacherEmail")?.trim().orEmpty()
                    val isOwnerMatch = (docTeacherId.isNotBlank() && docTeacherId in matchedUserDocIds) ||
                        (cleanEmail.isNotBlank() && docTeacherEmail.equals(cleanEmail, ignoreCase = true)) ||
                        (cDoc.id in assignedClassIdsFromUsers)
                    if (isOwnerMatch) {
                        ownedClassIds.add(cDoc.id)
                    } else {
                        otherClassIds.add(cDoc.id)
                    }
                }

                if (currentRole == UserRole.TEACHER &&
                    !activeClassId.isNullOrBlank() &&
                    activeClassId != "default" &&
                    activeClassId !in otherClassIds
                ) {
                    ownedClassIds.add(activeClassId)
                }

                if (com.example.util.WebDataMigrationHelper.isTargetTeacherEmail(cleanEmail) &&
                    defaultSampleClass.id !in otherClassIds
                ) {
                    ownedClassIds.add(defaultSampleClass.id)
                }

                // Veli bağlantısı olan diğer sınıfları tespit et
                otherClassIds.addAll(linkedParentClassIdsFromUser.filterNot { it in ownedClassIds })
                if (!activeClassId.isNullOrBlank() && activeClassId != "default" && activeClassId !in ownedClassIds) {
                    otherClassIds.add(activeClassId)
                }
                if (!com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(appContext, "students_parentEmail")) {
                    for (emailVar in emailVariants) {
                        try {
                            val cgSnap = withTimeoutOrNull(3500L) {
                                db.collectionGroup("students").whereEqualTo("parentEmail", emailVar).limit(20).get().await()
                            }
                            cgSnap?.documents?.forEach { sDoc ->
                                val cid = sDoc.reference.parent.parent?.id
                                if (!cid.isNullOrBlank() && cid !in ownedClassIds) {
                                    otherClassIds.add(cid)
                                }
                            }
                        } catch (e: Exception) {
                            if (com.example.util.FirestoreQuotaGuard.isMissingIndexError(e)) {
                                com.example.util.FirestoreQuotaGuard.recordMissingCollectionGroupIndex(appContext, "students_parentEmail")
                                break
                            }
                        }
                    }
                }

                // 6. KÖK (users + classrooms) belgelerini İLK ADIMDA (kota harcamadan doğrudan) hem SDK hem REST ile sil!
                val tombstoneId = deletedAccountTombstoneId(cleanEmail, uid)

                coroutineScope {
                    matchedUserDocIds.map { uId ->
                        async { deleteUserDocumentEverywhere(uId, bearerToken) }
                    }.awaitAll()
                    ownedClassIds.map { cId ->
                        async {
                            try {
                                withTimeoutOrNull(4000L) { db.collection("classrooms").document(cId).delete().await() }
                            } catch (_: Exception) {}
                            deleteFirestoreDocDirectRest("classrooms/$cId", bearerToken)
                            try {
                                withTimeoutOrNull(3000L) { db.collection("classes").document(cId).delete().await() }
                            } catch (_: Exception) {}
                            deleteFirestoreDocDirectRest("classes/$cId", bearerToken)
                        }
                    }.awaitAll()
                }

                // 7. Akıllı Tahta oturumlarını ve chunk verilerini sil
                if (context != null) {
                    try {
                        SmartBoardHelper.deleteUserSmartBoardTraces(
                            context = context,
                            ownedClassIds = ownedClassIds,
                            teacherEmail = userEmail,
                            activeSessionCode = activeBoardSessionCode
                        )
                    } catch (e: Exception) {
                        Log.w("ClassRegistryRepo", "Failed clearing SmartBoard traces", e)
                    }
                }

                // 8. Öğretmene ait tüm sınıfları ve 14 alt koleksiyonunu paralel sil
                coroutineScope {
                    ownedClassIds.map { ownedId ->
                        async {
                            try {
                                deleteOwnedClassroomCompletely(ownedId)
                            } catch (e: Exception) {
                                Log.w("ClassRegistryRepo", "Failed deleting owned classroom $ownedId", e)
                            }
                        }
                    }.awaitAll()
                }

                // 9. Diğer sınıflardaki veli/mesaj/temizleme izlerini temizle
                purgeParentAndUserTracesInOtherClassrooms(
                    otherClassroomIds = otherClassIds.toList(),
                    userEmail = userEmail,
                    uid = uid
                )

                // 10. Kullanıcının oluşturduğu okul kayıtlarını temizle
                try {
                    withTimeoutOrNull(4500L) {
                        val schoolsSnap = db.collection("schools").whereEqualTo("creatorId", uid).get().await()
                        for (sDoc in schoolsSnap.documents) {
                            try {
                                sDoc.reference.delete().await()
                            } catch (_: Exception) {}
                            deleteFirestoreDocDirectRest("schools/${sDoc.id}", bearerToken)
                        }
                    }
                } catch (_: Exception) {}

                // 11. Kök users/{id} ve classrooms/{id} belgelerinin silindiğini hem SDK hem REST ile garanti altına al ve kuyruğu boşalt
                coroutineScope {
                    matchedUserDocIds.map { uId ->
                        async { deleteUserDocumentEverywhere(uId, bearerToken) }
                    }.awaitAll()
                    ownedClassIds.map { cId ->
                        async {
                            try {
                                withTimeoutOrNull(4000L) { db.collection("classrooms").document(cId).delete().await() }
                            } catch (_: Exception) {}
                            deleteFirestoreDocDirectRest("classrooms/$cId", bearerToken)
                        }
                    }.awaitAll()
                }
                try {
                    withTimeoutOrNull(3500L) { db.waitForPendingWrites().await() }
                } catch (_: Exception) {}

                // 12. Firebase Auth kullanıcı kaydını kalıcı olarak sil
                try {
                    fbUser.delete().await()
                } catch (e: FirebaseAuthRecentLoginRequiredException) {
                    if (context != null) {
                        val reauthed = GoogleAuthHelper.reauthenticateCurrentUser(context)
                        if (!reauthed) {
                            throw IllegalStateException("Verileriniz temizlendi; ancak kimlik kaydının silinmesi için Google doğrulaması gerekiyor.")
                        }
                        fbUser.delete().await()
                    } else {
                        throw e
                    }
                }

                // 13. Auth silindikten SONRA da REST üzerinden son kez users/{id} ve mezar taşı temizliği yap
                coroutineScope {
                    matchedUserDocIds.map { uId ->
                        async { deleteFirestoreDocDirectRest("users/$uId", bearerToken) }
                    }.awaitAll()
                    ownedClassIds.map { cId ->
                        async { deleteFirestoreDocDirectRest("classrooms/$cId", bearerToken) }
                    }.awaitAll()
                }
                try {
                    withTimeoutOrNull(2500L) { db.collection("deleted_accounts").document(tombstoneId).delete().await() }
                } catch (_: Exception) {}
                deleteFirestoreDocDirectRest("deleted_accounts/$tombstoneId", bearerToken)
            }

            // 14. Cihazdaki tüm yerel BİRİZ dosyalarını, bildirimleri, WorkManager işlerini ve önbelleği sil
            if (context != null) {
                AppDataWipeHelper.wipeAllLocalAppData(context)
            }

            clearSessionCaches()
        } finally {
            isAccountDeleting = false
            isGlobalAccountDeleting = false
        }
    }

    /**
     * Kullanıcı hesabını sildikten sonra aynı Google hesabıyla tekrar üye olduğunda
     * (yeni bir Firebase Auth UID aldığında veya deleted_accounts mezar taşı bulunduğunda),
     * önceki silinmiş hesaptan kalmış olabilecek tüm yetim (orphaned) Firestore verilerini
     * yalnızca ilgili kullanıcı/sınıf sorgularıyla temizler.
     */
    private suspend fun purgeOrphanedDataOnFreshRegistration(
        newUid: String,
        email: String,
        tombstoneDoc: com.google.firebase.firestore.DocumentSnapshot?
    ) {
        val rawEmail = email.trim()
        val cleanEmail = rawEmail.lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() && tombstoneDoc == null) return

        val hasTombstone = tombstoneDoc != null && tombstoneDoc.exists()
        val oldUids = linkedSetOf<String>()
        val tombstoneClassIds = linkedSetOf<String>()
        val linkedParentClassIds = linkedSetOf<String>()

        if (hasTombstone && tombstoneDoc != null) {
            tombstoneDoc.getString("uid")?.trim()?.takeIf { it.isNotBlank() }?.let { oldUids.add(it) }
            @Suppress("UNCHECKED_CAST")
            (tombstoneDoc.get("deletedUserDocIds") as? List<String>)?.forEach {
                if (it.isNotBlank()) oldUids.add(it)
            }
            @Suppress("UNCHECKED_CAST")
            (tombstoneDoc.get("deletedClassIds") as? List<String>)?.forEach {
                if (it.isNotBlank() && it != "default") tombstoneClassIds.add(it)
            }
        }

        val emailVariants = listOfNotNull(
            rawEmail.takeIf { it.isNotBlank() },
            cleanEmail.takeIf { it.isNotBlank() }
        ).distinct()

        // 1. Sadece e-postası eşleşen eski users belgelerini sorgula ve sil (tüm users koleksiyonunu okuma!)
        for (emailVar in emailVariants) {
            try {
                val usersSnap = withTimeoutOrNull(3500L) {
                    db.collection("users").whereEqualTo("email", emailVar).limit(10).get().await()
                }
                usersSnap?.documents?.forEach { uDoc ->
                    val docEmail = uDoc.getString("email")?.trim().orEmpty()
                    val isSameEmail = cleanEmail.isNotBlank() && docEmail.equals(cleanEmail, ignoreCase = true) && (uDoc.id != newUid || hasTombstone)
                    if (isSameEmail) {
                        oldUids.add(uDoc.id)
                        uDoc.getString("assignedClassId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                            tombstoneClassIds.add(it)
                        }
                        uDoc.getString("linkedClassroomId")?.trim()?.takeIf { it.isNotBlank() && it != "default" }?.let {
                            linkedParentClassIds.add(it)
                        }
                        deleteUserDocumentEverywhere(uDoc.id)
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. E-postası veya eski UID'si eşleşen yetim sınıfları hedefli sorguyla bul ve tamamen sil
        val orphanOwnedClassIds = linkedSetOf<String>()
        orphanOwnedClassIds.addAll(tombstoneClassIds)
        for (oldUid in oldUids) {
            try {
                val snap = withTimeoutOrNull(3500L) {
                    db.collection("classrooms").whereEqualTo("teacherId", oldUid).limit(10).get().await()
                }
                snap?.documents?.forEach { orphanOwnedClassIds.add(it.id) }
            } catch (_: Exception) {}
        }
        for (emailVar in emailVariants) {
            try {
                val snap = withTimeoutOrNull(3500L) {
                    db.collection("classrooms").whereEqualTo("teacherEmail", emailVar).limit(10).get().await()
                }
                snap?.documents?.forEach { cDoc ->
                    val docTeacherId = cDoc.getString("teacherId")?.trim().orEmpty()
                    if (docTeacherId in oldUids || docTeacherId != newUid || hasTombstone) {
                        orphanOwnedClassIds.add(cDoc.id)
                    }
                }
            } catch (_: Exception) {}
        }

        if (orphanOwnedClassIds.isNotEmpty()) {
            coroutineScope {
                orphanOwnedClassIds.map { cid ->
                    async {
                        try {
                            deleteOwnedClassroomCompletely(cid)
                        } catch (_: Exception) {}
                    }
                }.awaitAll()
            }
        }

        // 3. Diğer sınıflardaki eski veli bağlantılarını collectionGroup + known class ile temizle
        if (cleanEmail.isNotBlank()) {
            if (!com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(appContext, "students_parentEmail")) {
                for (emailVar in emailVariants) {
                    try {
                        val cgSnap = withTimeoutOrNull(3500L) {
                            db.collectionGroup("students").whereEqualTo("parentEmail", emailVar).limit(20).get().await()
                        }
                        cgSnap?.documents?.forEach { sDoc ->
                            val cid = sDoc.reference.parent.parent?.id
                            if (!cid.isNullOrBlank() && cid !in orphanOwnedClassIds) {
                                linkedParentClassIds.add(cid)
                            }
                        }
                    } catch (e: Exception) {
                        if (com.example.util.FirestoreQuotaGuard.isMissingIndexError(e)) {
                            com.example.util.FirestoreQuotaGuard.recordMissingCollectionGroupIndex(appContext, "students_parentEmail")
                            break
                        }
                    }
                }
            }
            val otherClassIds = linkedParentClassIds.filterNot { it in orphanOwnedClassIds }
            if (otherClassIds.isNotEmpty()) {
                purgeParentAndUserTracesInOtherClassrooms(
                    otherClassroomIds = otherClassIds,
                    userEmail = cleanEmail,
                    uid = newUid
                )
            }
        }

        // 4. Mezar taşını temizle
        if (hasTombstone && tombstoneDoc != null) {
            try {
                withTimeoutOrNull(3000L) { tombstoneDoc.reference.delete().await() }
            } catch (_: Exception) {}
            deleteFirestoreDocDirectRest("deleted_accounts/${tombstoneDoc.id}")
        }
    }

    private sealed class ProfileProbeResult {
        data class Existing(val profile: com.example.data.model.UserProfile) : ProfileProbeResult()
        object Missing : ProfileProbeResult()
    }

    private sealed class TombstoneProbeResult {
        data class Deleted(val snapshot: com.google.firebase.firestore.DocumentSnapshot? = null) : TombstoneProbeResult()
        object NotDeleted : TombstoneProbeResult()
    }

    private suspend fun getQuickBearerToken(): String? {
        return try {
            withTimeoutOrNull(1200L) {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun snapshotToUserProfile(
        snapshot: com.google.firebase.firestore.DocumentSnapshot,
        uid: String,
        fallbackName: String,
        fallbackEmail: String
    ): com.example.data.model.UserProfile {
        @Suppress("UNCHECKED_CAST")
        val rawLinkedStudentIds = (snapshot.get("linkedStudentIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return com.example.data.model.UserProfile(
            id = snapshot.id,
            userId = snapshot.getString("userId") ?: uid,
            fullName = snapshot.getString("fullName") ?: fallbackName,
            email = snapshot.getString("email") ?: fallbackEmail,
            role = snapshot.getString("role") ?: "UYE",
            kvkkAccepted = snapshot.getBoolean("kvkkAccepted") ?: false,
            assignedClassId = snapshot.getString("assignedClassId"),
            assignedSchoolId = snapshot.getString("assignedSchoolId"),
            linkedClassroomId = snapshot.getString("linkedClassroomId"),
            linkedStudentIds = rawLinkedStudentIds,
            isFreshRegistration = false,
            loadedFromCloud = true
        )
    }

    suspend fun ensureUserProfile(uid: String, fullName: String, email: String): com.example.data.model.UserProfile {
        if (isAccountDeleting || isGlobalAccountDeleting || Firebase.auth.currentUser == null) {
            return com.example.data.model.UserProfile(
                id = uid,
                userId = uid,
                fullName = fullName,
                email = email,
                role = "UYE",
                kvkkAccepted = false,
                isFreshRegistration = true
            )
        }

        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        val tombstoneId = deletedAccountTombstoneId(cleanEmail, uid)
        val userRef = db.collection("users").document(uid)
        val tombstoneRef = db.collection("deleted_accounts").document(tombstoneId)
        val ctx = appContext
        val bearerToken = getQuickBearerToken()

        val isQuotaCoolingDown = com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()
        var userConfirmedOnServer = false
        val userProbe: ProfileProbeResult? = run {
            val networkProbe: ProfileProbeResult? = if (isQuotaCoolingDown) {
                null
            } else {
                // Önce tek bir HTTPS REST okuması dene (2x paralel sunucu okumasını önler);
                // yalnızca REST ağ/zaman aşımı hatası verirse (kota hatası hariç) Firestore SDK'ya düş.
                var restAttempted = false
                var restQuotaHit = false
                val restResult: ProfileProbeResult? = if (ctx != null) {
                    restAttempted = true
                    when (
                        val res = com.example.util.FirestoreAuthRestHelper.fetchUserProfile(
                            context = ctx,
                            uid = uid,
                            fallbackName = fullName,
                            fallbackEmail = email,
                            bearerToken = bearerToken
                        )
                    ) {
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found ->
                            ProfileProbeResult.Existing(res.data)
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound ->
                            ProfileProbeResult.Missing
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                            if (com.example.util.FirestoreQuotaGuard.isQuotaRestError(res.httpCode, res.detail)) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fetchUserProfileREST")
                                restQuotaHit = true
                            }
                            null
                        }
                    }
                } else {
                    null
                }
                if (restResult != null || restQuotaHit || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                    restResult
                } else {
                    val snap = try {
                        withTimeoutOrNull(if (restAttempted) 4500L else 6500L) { userRef.get(Source.SERVER).await() }
                    } catch (e: Exception) {
                        if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fetchUserProfileSDK")
                        }
                        null
                    }
                    when {
                        snap != null && snap.exists() ->
                            ProfileProbeResult.Existing(snapshotToUserProfile(snap, uid, fullName, email))
                        snap != null && !snap.exists() ->
                            ProfileProbeResult.Missing
                        else -> null
                    }
                }
            }
            if (networkProbe != null) {
                if (networkProbe is ProfileProbeResult.Existing) {
                    userConfirmedOnServer = true
                }
                networkProbe
            } else {
                // Hem REST hem SDK sunucu çağrısı başarısız/kota soğumasındaysa yerel Firestore disk önbelleğini dene
                val cachedSnap = try {
                    withTimeoutOrNull(1200L) { userRef.get(Source.CACHE).await() }
                } catch (_: Exception) {
                    null
                }
                if (cachedSnap != null && cachedSnap.exists()) {
                    ProfileProbeResult.Existing(snapshotToUserProfile(cachedSnap, uid, fullName, email))
                } else {
                    null
                }
            }
        }

        // Aktif kullanıcının users/{uid} belgesi sunucuda doğrulandıysa her açılışta /deleted_accounts
        // okuması yaparak kota harcama (hesap silinirken users/{uid} silinir ve yeni girişte Missing döner).
        val tombstoneProbe: TombstoneProbeResult = if (
            userConfirmedOnServer || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()
        ) {
            TombstoneProbeResult.NotDeleted
        } else {
            var restQuotaHit = false
            val restTombstone: TombstoneProbeResult? = if (ctx != null) {
                when (
                    val res = com.example.util.FirestoreAuthRestHelper.checkDeletedAccountTombstone(
                        context = ctx,
                        tombstoneId = tombstoneId,
                        bearerToken = bearerToken
                    )
                ) {
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found ->
                        TombstoneProbeResult.Deleted(null)
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound ->
                        TombstoneProbeResult.NotDeleted
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                        if (com.example.util.FirestoreQuotaGuard.isQuotaRestError(res.httpCode, res.detail)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.tombstoneREST")
                            restQuotaHit = true
                        }
                        null
                    }
                }
            } else {
                null
            }
            if (restTombstone != null) {
                restTombstone
            } else if (restQuotaHit || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                TombstoneProbeResult.NotDeleted
            } else {
                val snap = try {
                    withTimeoutOrNull(3500L) { tombstoneRef.get(Source.SERVER).await() }
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.tombstoneSDK")
                    }
                    null
                }
                when {
                    snap != null && snap.exists() -> TombstoneProbeResult.Deleted(snap)
                    snap != null && !snap.exists() -> TombstoneProbeResult.NotDeleted
                    else -> TombstoneProbeResult.NotDeleted
                }
            }
        }

        if (isAccountDeleting || isGlobalAccountDeleting || Firebase.auth.currentUser?.uid != uid) {
            return com.example.data.model.UserProfile(
                id = uid,
                userId = uid,
                fullName = fullName,
                email = email,
                role = "UYE",
                kvkkAccepted = false,
                isFreshRegistration = true
            )
        }

        val wasAccountExplicitlyDeleted = tombstoneProbe is TombstoneProbeResult.Deleted
        val tombstoneSnap = (tombstoneProbe as? TombstoneProbeResult.Deleted)?.snapshot

        // Eğer kullanıcı profili gerçekten mevcut ve silme mezar taşı yoksa doğrudan döndür.
        // Yetim belge temizliği yalnızca yeni kayıt / hesap silme akışında çalıştırılır;
        // normal uygulama açılışlarında gereksiz users/classrooms koleksiyon sorgusu yapılmaz.
        if (!wasAccountExplicitlyDeleted && userProbe is ProfileProbeResult.Existing) {
            return userProbe.profile
        }

        val isBrandNewUserOnServer = userProbe is ProfileProbeResult.Missing

        // Güvenlik ağı: Hesap silinmemişse ama users/{uid} belgesi eksikse, önce bu UID'ye ait mevcut sınıf var mı kontrol et
        if (!wasAccountExplicitlyDeleted && isBrandNewUserOnServer) {
            val existingOwnedClass = findTeacherClassroom(
                uid = uid,
                teacherEmail = email,
                allowEmailFallbackForDifferentUid = false,
                allowFullCollectionScan = false
            )
            if (existingOwnedClass != null) {
                healTeacherUserAssignment(uid, existingOwnedClass.id)
                return com.example.data.model.UserProfile(
                    id = uid,
                    userId = uid,
                    fullName = fullName,
                    email = email,
                    role = "TEACHER",
                    kvkkAccepted = true,
                    assignedClassId = existingOwnedClass.id,
                    isFreshRegistration = false,
                    loadedFromCloud = true
                )
            }
        }

        // Eğer kullanıcı ilk kez kayıt oluyorsa veya hesabını sildikten sonra tekrar üye olduysa,
        // önceki hesaptan kalan yetim Firestore verilerini temizle ve sıfırdan başlat!
        if (wasAccountExplicitlyDeleted || isBrandNewUserOnServer) {
            purgeOrphanedDataOnFreshRegistration(
                newUid = uid,
                email = cleanEmail,
                tombstoneDoc = tombstoneSnap
            )
            scope.launch {
                purgeStaleAndOrphanedUserDocuments(activeUid = uid, activeEmail = cleanEmail, force = true)
            }

            if (isAccountDeleting || isGlobalAccountDeleting || Firebase.auth.currentUser?.uid != uid) {
                return com.example.data.model.UserProfile(
                    id = uid,
                    userId = uid,
                    fullName = fullName,
                    email = email,
                    role = "UYE",
                    kvkkAccepted = false,
                    isFreshRegistration = true
                )
            }

            val freshPayload = mapOf(
                "userId" to uid,
                "fullName" to fullName,
                "email" to email,
                "role" to "UYE",
                "kvkkAccepted" to false,
                "assignedClassId" to null,
                "assignedSchoolId" to null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                withTimeoutOrNull(4500L) {
                    userRef.set(freshPayload).await()
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, userRef.path)
            }

            return com.example.data.model.UserProfile(
                id = uid,
                userId = uid,
                fullName = fullName,
                email = email,
                role = "UYE",
                kvkkAccepted = false,
                assignedClassId = null,
                assignedSchoolId = null,
                isFreshRegistration = true,
                loadedFromCloud = true
            )
        }

        // Hem REST hem SDK hem önbellek başarısız olduysa ağ hatası sinyali ile dön
        return com.example.data.model.UserProfile(
            id = uid,
            userId = uid,
            fullName = fullName,
            email = email,
            role = "UYE",
            kvkkAccepted = false,
            isFreshRegistration = false,
            loadedFromCloud = false
        )
    }

    suspend fun fetchClassroomById(classroomId: String): ClassRoom? {
        if (classroomId.isBlank() || classroomId == "default") return null
        if (Firebase.auth.currentUser == null) {
            return _registeredClasses.value.firstOrNull { it.id == classroomId }
        }
        val ctx = appContext
        val bearerToken = getQuickBearerToken()

        val networkRoom: ClassRoom? = if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
            null
        } else {
            // Önce tek bir HTTPS REST okuması dene (paralel 2x sunucu okumasını önler);
            // yalnızca REST transport hatası verirse (NotFound / kota hatası hariç) SDK'ya düş.
            var restConclusive = false
            val restRoom: ClassRoom? = if (ctx != null) {
                when (
                    val res = com.example.util.FirestoreAuthRestHelper.fetchClassroomById(
                        context = ctx,
                        classroomId = classroomId,
                        bearerToken = bearerToken
                    )
                ) {
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> {
                        restConclusive = true
                        res.data
                    }
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                        restConclusive = true
                        null
                    }
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                        if (com.example.util.FirestoreQuotaGuard.isQuotaRestError(res.httpCode, res.detail)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fetchClassroomREST")
                            restConclusive = true
                        }
                        null
                    }
                }
            } else {
                null
            }
            if (restConclusive || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                restRoom
            } else {
                try {
                    val doc = withTimeoutOrNull(4500L) {
                        db.collection("classrooms").document(classroomId).get(Source.SERVER).await()
                    }
                    if (doc != null && doc.exists()) parseClassRoomFromDoc(doc) else null
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fetchClassroomSDK")
                    }
                    null
                }
            }
        }
        val foundRoom = networkRoom ?: try {
            val cached = withTimeoutOrNull(1200L) {
                db.collection("classrooms").document(classroomId).get(Source.CACHE).await()
            }
            if (cached != null && cached.exists()) parseClassRoomFromDoc(cached) else null
        } catch (_: Exception) {
            null
        }

        if (foundRoom != null) {
            if (_registeredClasses.value.none { it.id == foundRoom.id }) {
                _registeredClasses.value = _registeredClasses.value + foundRoom
            }
            return foundRoom
        }
        return _registeredClasses.value.firstOrNull { it.id == classroomId }
    }

    private fun docToClassRoom(doc: com.google.firebase.firestore.DocumentSnapshot, fallbackUid: String, fallbackEmail: String): ClassRoom {
        return ClassRoom(
            id = doc.id,
            cityName = doc.getString("cityName") ?: "",
            districtName = doc.getString("districtName") ?: "",
            schoolName = doc.getString("schoolName") ?: "",
            gradeLevel = (doc.getLong("gradeLevel") ?: 1L).toInt(),
            section = doc.getString("section") ?: "A",
            teacherId = doc.getString("teacherId") ?: fallbackUid,
            teacherName = doc.getString("teacherName") ?: "",
            teacherEmail = doc.getString("teacherEmail") ?: fallbackEmail,
            inviteCode = doc.getString("inviteCode") ?: "",
            isOccupied = true
        )
    }

    suspend fun findTeacherClassroom(
        uid: String,
        teacherEmail: String,
        allowEmailFallbackForDifferentUid: Boolean = false,
        allowFullCollectionScan: Boolean = true
    ): ClassRoom? {
        if (Firebase.auth.currentUser == null) {
            return _registeredClasses.value.firstOrNull {
                it.teacherId == uid ||
                (allowEmailFallbackForDifferentUid && teacherEmail.isNotBlank() && it.teacherEmail.equals(teacherEmail.trim(), ignoreCase = true))
            }
        }

        val cleanEmail = teacherEmail.trim()
        val lowerEmail = cleanEmail.lowercase(java.util.Locale.ROOT)
        val ctx = appContext
        val bearerToken = getQuickBearerToken()

        suspend fun queryClassroomSingleField(fieldPath: String, fieldValue: String): ClassRoom? {
            if (fieldValue.isBlank() || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return null
            if (ctx != null) {
                when (
                    val res = com.example.util.FirestoreAuthRestHelper.findTeacherClassroomByField(
                        context = ctx,
                        fieldPath = fieldPath,
                        fieldValue = fieldValue,
                        fallbackUid = uid,
                        fallbackEmail = cleanEmail,
                        bearerToken = bearerToken
                    )
                ) {
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> return res.data
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> return null
                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                        if (com.example.util.FirestoreQuotaGuard.isQuotaRestError(res.httpCode, res.detail)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.findTeacherClassroomREST_$fieldPath")
                            return null
                        }
                    }
                }
            }
            if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return null
            return try {
                val doc = withTimeoutOrNull(4000L) {
                    db.collection("classrooms").whereEqualTo(fieldPath, fieldValue).limit(1).get(Source.SERVER).await()
                }?.documents?.firstOrNull()
                if (doc != null && doc.exists()) docToClassRoom(doc, uid, cleanEmail) else null
            } catch (e: Exception) {
                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.findTeacherClassroomSDK_$fieldPath")
                }
                null
            }
        }

        // 1A. Önce yalnızca teacherId ile sorgula (aynı anda teacherEmail + SDK çift sorgusu çalıştırma)
        var resolvedRoom: ClassRoom? = if (uid.isNotBlank()) {
            queryClassroomSingleField("teacherId", uid)
        } else null

        // 1B. Yalnızca teacherId sonuç vermezse ve e-posta yedeğine izin verilmişse teacherEmail sorgula
        if (resolvedRoom == null && allowEmailFallbackForDifferentUid && cleanEmail.isNotBlank() &&
            !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()
        ) {
            val emailVariants = listOfNotNull(cleanEmail, lowerEmail.takeIf { it != cleanEmail }).distinct()
            for (emailVar in emailVariants) {
                resolvedRoom = queryClassroomSingleField("teacherEmail", emailVar)
                if (resolvedRoom != null || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) break
            }
        }

        if (resolvedRoom != null) {
            if (_registeredClasses.value.none { it.id == resolvedRoom.id }) {
                _registeredClasses.value = _registeredClasses.value + resolvedRoom
            }
            healTeacherUserAssignment(uid, resolvedRoom.id)
            return resolvedRoom
        }

        // 2. Yerel Firestore disk önbelleği (Source.CACHE) kontrolü (~10ms)
        try {
            val cachedByUid = if (uid.isNotBlank()) {
                withTimeoutOrNull(1200L) {
                    db.collection("classrooms").whereEqualTo("teacherId", uid).limit(1).get(Source.CACHE).await()
                }?.documents?.firstOrNull()
            } else null
            val cachedByEmail = if (cachedByUid == null && allowEmailFallbackForDifferentUid && cleanEmail.isNotBlank()) {
                withTimeoutOrNull(1200L) {
                    db.collection("classrooms").whereEqualTo("teacherEmail", cleanEmail).limit(1).get(Source.CACHE).await()
                }?.documents?.firstOrNull()
            } else null
            val cachedDoc = cachedByUid ?: cachedByEmail
            if (cachedDoc != null && cachedDoc.exists()) {
                val room = docToClassRoom(cachedDoc, uid, cleanEmail)
                if (_registeredClasses.value.none { it.id == room.id }) {
                    _registeredClasses.value = _registeredClasses.value + room
                }
                healTeacherUserAssignment(uid, room.id)
                return room
            }
        } catch (_: Exception) {}

        if (!allowFullCollectionScan || com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return null
        }

        // 3. Yalnızca gerektiğinde kısa süreli ve sınırlı genel tarama yedeği
        try {
            val allClassrooms = withTimeoutOrNull(3500L) {
                db.collection("classrooms").limit(25L).get().await()
            }
            val matchedDoc = allClassrooms?.documents?.firstOrNull { doc ->
                val docTeacherId = doc.getString("teacherId") ?: ""
                val docEmail = doc.getString("teacherEmail") ?: ""
                (uid.isNotBlank() && docTeacherId == uid) ||
                (allowEmailFallbackForDifferentUid && cleanEmail.isNotBlank() && docEmail.trim().equals(cleanEmail, ignoreCase = true))
            }
            if (matchedDoc != null && matchedDoc.exists()) {
                val room = docToClassRoom(matchedDoc, uid, teacherEmail)
                if (_registeredClasses.value.none { it.id == matchedDoc.id }) {
                    _registeredClasses.value = _registeredClasses.value + room
                }
                healTeacherUserAssignment(uid, room.id)
                return room
            }
        } catch (e: Exception) {
            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded("ClassRegistry.teacherFallbackScan")
            }
        }

        return null
    }

    private fun healTeacherUserAssignment(uid: String, classId: String) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (uid.isBlank() || classId.isBlank() || Firebase.auth.currentUser == null) return
        scope.launch {
            if (isAccountDeleting || isGlobalAccountDeleting) return@launch
            try {
                db.collection("users").document(uid).update(
                    mapOf(
                        "assignedClassId" to classId,
                        "role" to "TEACHER",
                        "kvkkAccepted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("classrooms").document(classId).update(
                    mapOf("teacherId" to uid)
                )
            } catch (_: Exception) {}
        }
    }

    suspend fun updateParentNotificationDeferral(
        classroomId: String,
        config: com.example.util.ParentNotificationDeferralConfig
    ): Result<Unit> {
        val cleanId = classroomId.trim()
        if (cleanId.isBlank() || cleanId == "default") {
            return Result.failure(IllegalArgumentException("Geçersiz sınıf kimliği"))
        }
        if (isAccountDeleting || isGlobalAccountDeleting) {
            return Result.success(Unit)
        }
        val normalized = config.copy(
            startHour = config.startHour.coerceIn(0, 23),
            startMinute = config.startMinute.coerceIn(0, 59),
            deliverHour = config.deliverHour.coerceIn(0, 23),
            deliverMinute = config.deliverMinute.coerceIn(0, 59)
        )
        _registeredClasses.value = _registeredClasses.value.map { room ->
            if (room.id == cleanId) room.copy(parentNotificationDeferral = normalized) else room
        }
        if (!isFirebaseAuthAvailable) return Result.success(Unit)
        return try {
            db.collection("classrooms").document(cleanId).update(
                mapOf(
                    "parentNotifDeferralEnabled" to normalized.enabled,
                    "parentNotifDeferralStartHour" to normalized.startHour,
                    "parentNotifDeferralStartMinute" to normalized.startMinute,
                    "parentNotifDeferralDeliverHour" to normalized.deliverHour,
                    "parentNotifDeferralDeliverMinute" to normalized.deliverMinute,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "classrooms/$cleanId")
            Result.failure(e)
        }
    }

    suspend fun updateKvkkConsent(uid: String, accepted: Boolean) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (isFirebaseAuthAvailable) {
            val userRef = db.collection("users").document(uid)
            try {
                userRef.update(
                    mapOf(
                        "kvkkAccepted" to accepted,
                        "termsAccepted" to accepted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            }
        }
    }

    private val isFirebaseAuthAvailable: Boolean
        get() = try {
            Firebase.auth.currentUser != null
        } catch (_: Throwable) {
            false
        }

    suspend fun updateUserRole(uid: String, role: String) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        if (isFirebaseAuthAvailable) {
            val userRef = db.collection("users").document(uid)
            val isActiveRole = role.equals("TEACHER", ignoreCase = true) ||
                role.equals("PARENT", ignoreCase = true) ||
                role.equals("OGRETMEN", ignoreCase = true) ||
                role.equals("VELI", ignoreCase = true)
            val payload = mutableMapOf<String, Any>(
                "role" to role,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isActiveRole) {
                payload["kvkkAccepted"] = true
                payload["termsAccepted"] = true
            }
            try {
                userRef.update(payload).await()
            } catch (_: Exception) {
                // Silinmiş bir kullanıcı belgesini SetOptions.merge() ile tekrar oluşturma!
            }
        }
    }

    suspend fun saveParentLinkMetadataOnUserDoc(
        uid: String,
        classroomId: String?,
        studentIds: List<String>,
        appendStudentIds: Boolean = false
    ) {
        if (isAccountDeleting || isGlobalAccountDeleting || !isFirebaseAuthAvailable) return
        if (uid.isBlank()) return
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val payload = mutableMapOf<String, Any?>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!classroomId.isNullOrBlank() && classroomId != "default") {
            payload["linkedClassroomId"] = classroomId.trim()
        }
        if (cleanIds.isNotEmpty()) {
            payload["linkedStudentIds"] = if (appendStudentIds) {
                FieldValue.arrayUnion(*cleanIds.toTypedArray())
            } else {
                cleanIds
            }
        } else if (!appendStudentIds) {
            payload["linkedStudentIds"] = emptyList<String>()
            if (classroomId.isNullOrBlank()) {
                payload["linkedClassroomId"] = null
            }
        }
        try {
            db.collection("users").document(uid).update(payload).await()
        } catch (_: Exception) {}
    }

    private fun parseStudentAndRoomPair(
        sDoc: com.google.firebase.firestore.DocumentSnapshot,
        cDoc: com.google.firebase.firestore.DocumentSnapshot,
        cleanEmail: String
    ): Pair<Student, ClassRoom>? {
        if (!sDoc.exists() || !cDoc.exists()) return null
        val sParentEmail = sDoc.getString("parentEmail")
        @Suppress("UNCHECKED_CAST")
        val rawLinked = sDoc.get("linkedParents") as? List<Map<String, Any?>>
        val anyLinkedEmail = rawLinked?.any {
            (it["email"] as? String)?.trim().equals(cleanEmail, ignoreCase = true)
        } == true

        if (!sParentEmail?.trim().equals(cleanEmail, ignoreCase = true) && !anyLinkedEmail) {
            return null
        }

        val sNo = (sDoc.getLong("studentNo") ?: 0L).toInt()
        val fullName = sDoc.getString("fullName") ?: ""
        val gender = sDoc.getString("gender") ?: "Erkek"
        val pCode = sDoc.getString("parentCode")
            ?: sDoc.getString("parentInviteCode")
            ?: ""
        val pName = sDoc.getString("parentName")
        val pLinkedAt = sDoc.getString("parentLinkedAt")
        val pLastLoginAt = sDoc.getString("parentLastLoginAt")
        val pIsOnline = sDoc.getBoolean("parentIsOnline") ?: false
        val pLastActiveMillis = sDoc.getLong("parentLastActiveMillis")

        val parsedLinked = rawLinked?.mapNotNull { map ->
            val e = map["email"] as? String
            val n = map["name"] as? String
            if (!e.isNullOrBlank() && !n.isNullOrBlank()) {
                LinkedParentAccount(
                    email = e,
                    name = n,
                    phone = (map["phone"] as? String) ?: "",
                    relationship = (map["relationship"] as? String) ?: "Veli",
                    linkedAt = (map["linkedAt"] as? String) ?: "Bağlandı",
                    lastLoginAt = map["lastLoginAt"] as? String,
                    isOnline = (map["isOnline"] as? Boolean) ?: pIsOnline,
                    lastActiveMillis = (map["lastActiveMillis"] as? Number)?.toLong() ?: pLastActiveMillis
                )
            } else null
        } ?: emptyList()

        val student = Student(
            id = sDoc.id,
            studentNumber = sNo.toString(),
            fullName = fullName,
            gender = gender,
            parentInviteCode = pCode,
            parentName = pName,
            parentEmail = sParentEmail,
            parentPhone = sDoc.getString("parentPhone")?.trim()?.takeIf { it.isNotBlank() },
            parentLinkedAt = pLinkedAt,
            parentLastLoginAt = pLastLoginAt,
            parentIsOnline = pIsOnline,
            parentLastActiveMillis = pLastActiveMillis,
            linkedParents = parsedLinked
        )
        val classRoom = ClassRoom(
            id = cDoc.id,
            cityName = cDoc.getString("cityName") ?: "",
            districtName = cDoc.getString("districtName") ?: "",
            schoolName = cDoc.getString("schoolName") ?: "",
            gradeLevel = (cDoc.getLong("gradeLevel") ?: 1L).toInt(),
            section = cDoc.getString("section") ?: "A",
            teacherName = cDoc.getString("teacherName") ?: "",
            teacherEmail = cDoc.getString("teacherEmail") ?: "",
            inviteCode = cDoc.getString("inviteCode") ?: "",
            isOccupied = true
        )
        return Pair(student, classRoom)
    }

    suspend fun findStudentsLinkedToParent(
        userEmail: String,
        preferredClassId: String? = null,
        preferredStudentIds: List<String> = emptyList()
    ): List<Pair<Student, ClassRoom>> {
        val results = mutableListOf<Pair<Student, ClassRoom>>()
        val cleanEmail = userEmail.trim()
        val lowerEmail = cleanEmail.lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank()) return results

        // 1. Hafızadaki öğrencilerden kontrol et
        val currentRoom = _registeredClasses.value.firstOrNull() ?: defaultSampleClass
        for (s in _students.value) {
            val matches = s.parentEmail?.trim().equals(cleanEmail, ignoreCase = true) ||
                s.allLinkedParents.any { it.email.trim().equals(cleanEmail, ignoreCase = true) }
            if (matches) {
                results.add(Pair(s, currentRoom))
            }
        }

        // 2. Örnek öğrencilerden kontrol et
        for (s in defaultSampleStudents) {
            val matches = s.parentEmail?.trim().equals(cleanEmail, ignoreCase = true) ||
                s.allLinkedParents.any { it.email.trim().equals(cleanEmail, ignoreCase = true) }
            if (matches && results.none { it.first.id == s.id }) {
                results.add(Pair(s, defaultSampleClass))
            }
        }

        if (isFirebaseAuthAvailable) {
            val uid = Firebase.auth.currentUser?.uid
            val cleanPreferredClassId = preferredClassId?.trim()?.takeIf { it.isNotBlank() && it != "default" }
            val cleanPreferredStudentIds = preferredStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val ctx = appContext
            val bearerToken = getQuickBearerToken()

            // 3A. Hızlı Yol 1: Kullanıcının kayıtlı linkedClassroomId + linkedStudentIds bilgisiyle doğrudan okuma.
            // Kota Koruması: Önce tek sefer REST dener; yalnızca ulaşım/ağ hatasında (kota hatası DEĞİLSE) SDK yedeğine düşer.
            if (cleanPreferredClassId != null) {
                val fastClassMatches: List<Pair<Student, ClassRoom>>? = if (cleanPreferredStudentIds.isNotEmpty()) {
                    var shouldFallbackSdk = ctx == null
                    var restResult: List<Pair<Student, ClassRoom>>? = null
                    if (ctx != null && !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                        when (val roomRes = com.example.util.FirestoreAuthRestHelper.fetchClassroomById(ctx, cleanPreferredClassId, bearerToken)) {
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> {
                                val room = roomRes.data
                                var anyStudentTransportError = false
                                var anyStudentQuotaError = false
                                val directStudents = coroutineScope {
                                    cleanPreferredStudentIds.map { sId ->
                                        async {
                                            when (
                                                val sRes = com.example.util.FirestoreAuthRestHelper.fetchStudentById(
                                                    context = ctx,
                                                    classroomId = cleanPreferredClassId,
                                                    studentId = sId,
                                                    bearerToken = bearerToken
                                                )
                                            ) {
                                                is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> sRes.data
                                                is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> null
                                                is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                                                    if (com.example.util.FirestoreQuotaGuard.isQuotaRestError(sRes.httpCode, sRes.detail)) {
                                                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentStudentREST")
                                                        anyStudentQuotaError = true
                                                    } else {
                                                        anyStudentTransportError = true
                                                    }
                                                    null
                                                }
                                            }
                                        }
                                    }.awaitAll().filterNotNull()
                                }
                                val matched = directStudents.filter { s ->
                                    s.parentEmail?.trim().equals(cleanEmail, ignoreCase = true) ||
                                        s.allLinkedParents.any { it.email.trim().equals(cleanEmail, ignoreCase = true) }
                                }.map { Pair(it, room) }
                                restResult = matched.takeIf { it.isNotEmpty() }
                                shouldFallbackSdk = restResult == null && anyStudentTransportError && !anyStudentQuotaError
                            }
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                                shouldFallbackSdk = false
                            }
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                                val isQuota = com.example.util.FirestoreQuotaGuard.isQuotaRestError(roomRes.httpCode, roomRes.detail)
                                if (isQuota) {
                                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentRoomREST")
                                }
                                shouldFallbackSdk = !isQuota
                            }
                        }
                    }
                    restResult ?: if (shouldFallbackSdk && !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                        try {
                            val classDoc = withTimeoutOrNull(3000L) {
                                db.collection("classrooms").document(cleanPreferredClassId).get().await()
                            } ?: withTimeoutOrNull(1000L) {
                                db.collection("classrooms").document(cleanPreferredClassId).get(Source.CACHE).await()
                            }
                            if (classDoc != null && classDoc.exists()) {
                                val directMatches = coroutineScope {
                                    cleanPreferredStudentIds.map { sId ->
                                        async {
                                            val sDoc = withTimeoutOrNull(2500L) {
                                                classDoc.reference.collection("students").document(sId).get().await()
                                            } ?: withTimeoutOrNull(1000L) {
                                                classDoc.reference.collection("students").document(sId).get(Source.CACHE).await()
                                            }
                                            if (sDoc != null) parseStudentAndRoomPair(sDoc, classDoc, cleanEmail) else null
                                        }
                                    }.awaitAll().filterNotNull()
                                }
                                directMatches.takeIf { it.isNotEmpty() }
                            } else null
                        } catch (e: Exception) {
                            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentDirect")
                            }
                            null
                        }
                    } else null
                } else {
                    var shouldFallbackSdk = ctx == null
                    var restResult: List<Pair<Student, ClassRoom>>? = null
                    if (ctx != null && !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                        when (val roomRes = com.example.util.FirestoreAuthRestHelper.fetchClassroomById(ctx, cleanPreferredClassId, bearerToken)) {
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> {
                                val room = roomRes.data
                                when (val stuRes = com.example.util.FirestoreAuthRestHelper.fetchStudentsInClassroom(ctx, cleanPreferredClassId, bearerToken)) {
                                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> {
                                        val matched = stuRes.data.filter { s ->
                                            s.parentEmail?.trim().equals(cleanEmail, ignoreCase = true) ||
                                                s.allLinkedParents.any { it.email.trim().equals(cleanEmail, ignoreCase = true) }
                                        }.map { Pair(it, room) }
                                        restResult = matched.takeIf { it.isNotEmpty() }
                                        shouldFallbackSdk = false
                                    }
                                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                                        shouldFallbackSdk = false
                                    }
                                    is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                                        val isQuota = com.example.util.FirestoreQuotaGuard.isQuotaRestError(stuRes.httpCode, stuRes.detail)
                                        if (isQuota) {
                                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentStudentsREST")
                                        }
                                        shouldFallbackSdk = !isQuota
                                    }
                                }
                            }
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                                shouldFallbackSdk = false
                            }
                            is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                                val isQuota = com.example.util.FirestoreQuotaGuard.isQuotaRestError(roomRes.httpCode, roomRes.detail)
                                if (isQuota) {
                                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentRoomScanREST")
                                }
                                shouldFallbackSdk = !isQuota
                            }
                        }
                    }
                    restResult ?: if (shouldFallbackSdk && !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                        try {
                            val classDoc = withTimeoutOrNull(3000L) {
                                db.collection("classrooms").document(cleanPreferredClassId).get().await()
                            } ?: withTimeoutOrNull(1000L) {
                                db.collection("classrooms").document(cleanPreferredClassId).get(Source.CACHE).await()
                            }
                            if (classDoc != null && classDoc.exists()) {
                                val studentsSnap = withTimeoutOrNull(3000L) {
                                    classDoc.reference.collection("students").get().await()
                                } ?: withTimeoutOrNull(1000L) {
                                    classDoc.reference.collection("students").get(Source.CACHE).await()
                                }
                                studentsSnap?.documents?.mapNotNull { sDoc ->
                                    parseStudentAndRoomPair(sDoc, classDoc, cleanEmail)
                                }?.takeIf { it.isNotEmpty() }
                            } else null
                        } catch (e: Exception) {
                            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.fastParentClassScan")
                            }
                            null
                        }
                    } else null
                }
                if (!fastClassMatches.isNullOrEmpty()) {
                    fastClassMatches.forEach { pair ->
                        if (results.none { it.first.id == pair.first.id }) {
                            results.add(pair)
                        }
                    }
                    val resolvedIds = fastClassMatches.map { it.first.id }.distinct()
                    val metadataUnchanged = cleanPreferredStudentIds.isNotEmpty() &&
                        resolvedIds.toSet() == cleanPreferredStudentIds.toSet()
                    if (!uid.isNullOrBlank() && !metadataUnchanged) {
                        scope.launch {
                            saveParentLinkMetadataOnUserDoc(uid, cleanPreferredClassId, resolvedIds)
                        }
                    }
                    observeActiveClassroom(cleanPreferredClassId)
                    return results
                }
            }

            // 3B. Hızlı Yol 2: Önce Direct HTTPS REST (:runQuery allDescendants), yalnızca ulaşım hatasında SDK yedeği.
            // Koleksiyon grubu indeksi yoksa (Enterprise Edition) tekrarlayan hatalı çağrıları 12 saat atlar.
            val cgPairs: List<Pair<Student, ClassRoom>>? = if (com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(ctx, "students_parentEmail") ||
                com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()
            ) {
                null
            } else {
                var shouldFallbackCgSdk = ctx == null
                var restCgResult: List<Pair<Student, ClassRoom>>? = null
                if (ctx != null) {
                    when (
                        val res = com.example.util.FirestoreAuthRestHelper.findStudentsLinkedToParentByEmail(
                            context = ctx,
                            userEmail = cleanEmail,
                            bearerToken = bearerToken
                        )
                    ) {
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Found -> {
                            restCgResult = res.data.takeIf { it.isNotEmpty() }
                            shouldFallbackCgSdk = false
                        }
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                            shouldFallbackCgSdk = false
                        }
                        is com.example.util.FirestoreAuthRestHelper.RestFetchResult.Error -> {
                            val isQuota = com.example.util.FirestoreQuotaGuard.isQuotaRestError(res.httpCode, res.detail)
                            if (isQuota) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.cgParentEmailREST")
                            }
                            shouldFallbackCgSdk = !isQuota &&
                                !com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(ctx, "students_parentEmail")
                        }
                    }
                }
                restCgResult ?: if (shouldFallbackCgSdk &&
                    !com.example.util.FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(ctx, "students_parentEmail") &&
                    !com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()
                ) {
                    try {
                        val emailVariants = listOfNotNull(cleanEmail, lowerEmail.takeIf { it != cleanEmail }).distinct()
                        val matchedStudentDocs = mutableListOf<com.google.firebase.firestore.DocumentSnapshot>()
                        for (emailVar in emailVariants) {
                            val cgSnap = withTimeoutOrNull(3000L) {
                                db.collectionGroup("students").whereEqualTo("parentEmail", emailVar).limit(10).get().await()
                            }
                            cgSnap?.documents?.forEach { doc ->
                                if (matchedStudentDocs.none { it.reference.path == doc.reference.path }) {
                                    matchedStudentDocs.add(doc)
                                }
                            }
                        }
                        if (matchedStudentDocs.isNotEmpty()) {
                            val classCache = mutableMapOf<String, com.google.firebase.firestore.DocumentSnapshot?>()
                            val built = mutableListOf<Pair<Student, ClassRoom>>()
                            for (sDoc in matchedStudentDocs) {
                                val cRef = sDoc.reference.parent.parent ?: continue
                                val cDoc = classCache.getOrPut(cRef.id) {
                                    withTimeoutOrNull(2500L) { cRef.get().await() }
                                } ?: continue
                                parseStudentAndRoomPair(sDoc, cDoc, cleanEmail)?.let { built.add(it) }
                            }
                            built.takeIf { it.isNotEmpty() }
                        } else null
                    } catch (e: Exception) {
                        if (com.example.util.FirestoreQuotaGuard.isMissingIndexError(e)) {
                            com.example.util.FirestoreQuotaGuard.recordMissingCollectionGroupIndex(ctx, "students_parentEmail")
                        } else if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(ctx, "ClassRegistry.cgParentEmail")
                        }
                        null
                    }
                } else null
            }
            if (!cgPairs.isNullOrEmpty()) {
                cgPairs.forEach { pair ->
                    if (results.none { it.first.id == pair.first.id }) {
                        results.add(pair)
                    }
                }
                val firstCid = cgPairs.first().second.id
                if (!uid.isNullOrBlank()) {
                    scope.launch {
                        saveParentLinkMetadataOnUserDoc(uid, firstCid, cgPairs.map { it.first.id })
                    }
                }
                observeActiveClassroom(firstCid)
                return results
            }

            // 3C. Sınırlı Yedek Tarama: İkinci veli (linkedParents dizisi) veya indeks dışı ilk kurulumlar için (maks 4.5 sn, maks 25 sınıf)
            if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                return results
            }
            try {
                withTimeoutOrNull(4500L) {
                    val classSnap = withTimeoutOrNull(2500L) {
                        db.collection("classrooms").limit(25L).get().await()
                    } ?: withTimeoutOrNull(1000L) {
                        db.collection("classrooms").limit(25L).get(Source.CACHE).await()
                    } ?: return@withTimeoutOrNull

                    val matchesPerClass = coroutineScope {
                        classSnap.documents.map { cDoc ->
                            async {
                                val classId = cDoc.id
                                val studentsSnap = withTimeoutOrNull(2500L) {
                                    db.collection("classrooms").document(classId)
                                        .collection("students").get().await()
                                } ?: return@async emptyList<Pair<Student, ClassRoom>>()

                                studentsSnap.documents.mapNotNull { sDoc ->
                                    parseStudentAndRoomPair(sDoc, cDoc, cleanEmail)
                                }
                            }
                        }.awaitAll()
                    }

                    val discovered = matchesPerClass.flatten()
                    discovered.forEach { pair ->
                        if (results.none { it.first.id == pair.first.id }) {
                            results.add(pair)
                        }
                    }
                    if (discovered.isNotEmpty()) {
                        val firstCid = discovered.first().second.id
                        if (!uid.isNullOrBlank()) {
                            scope.launch {
                                saveParentLinkMetadataOnUserDoc(uid, firstCid, discovered.map { it.first.id })
                            }
                        }
                        observeActiveClassroom(firstCid)
                    }
                }
            } catch (_: Exception) {}
        }

        return results
    }

    suspend fun saveFcmToken(uid: String, token: String) {
        if (isAccountDeleting || isGlobalAccountDeleting) return
        val cleanUid = uid.trim()
        val cleanToken = token.trim()
        if (cleanUid.isBlank() || cleanToken.isBlank()) return

        // Aynı kullanıcı + token zaten son 14 gün içinde Firestore'a kaydedildiyse her açılışta tekrar yazma
        val now = System.currentTimeMillis()
        val prefs = appContext?.getSharedPreferences("biriz_fcm_sync_prefs", Context.MODE_PRIVATE)
        val cachedSig = prefs?.getString("last_synced_sig", null)
        val cachedAt = prefs?.getLong("last_synced_at", 0L) ?: 0L
        val currentSig = "$cleanUid|$cleanToken"
        if (cachedSig == currentSig && (now - cachedAt) < 14L * 24L * 60L * 60L * 1000L) {
            return
        }

        try {
            db.collection("users").document(cleanUid)
                .update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "fcmUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            prefs?.edit()
                ?.putString("last_synced_sig", currentSig)
                ?.putLong("last_synced_at", now)
                ?.apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Web sisteminden aktarılan öğrencileri mevcut sınıftaki öğrencilerle (varsa bağlı velilerini ve ID'lerini koruyarak)
     * birleştirir, hem yerel _students StateFlow'una hem de Firestore'a toplu olarak yazar.
     */
    suspend fun syncMigratedStudentsToClassroom(
        classroomId: String,
        incomingStudents: List<Student>
    ): List<Student> {
        if (incomingStudents.isEmpty()) return _students.value

        val existingByNo = mutableMapOf<String, Student>()
        val duplicateDocIdsToRemove = mutableSetOf<String>()

        // 1. Önce hafızadaki mevcut öğrencileri al
        _students.value.forEach { st ->
            val no = st.studentNumber.trim()
            if (no.isNotBlank()) {
                val prev = existingByNo[no]
                if (prev == null || (!prev.isParentLinked && st.isParentLinked)) {
                    existingByNo[no] = st
                }
            }
        }

        // 2. Firebase oturumu açıksa Firestore'daki mevcut öğrenci belgelerini de kontrol et (bağlı veli ve belge ID'sini korumak için)
        if (classroomId.isNotBlank() && classroomId != "default" && isFirebaseAuthAvailable) {
            try {
                val snap = db.collection("classrooms").document(classroomId).collection("students").get().await()
                for (doc in snap.documents) {
                    val parsed = parseStudentFromDoc(doc, fallbackCode = TurkishTextHelper.generateVeliKatilimKodu())
                    val no = parsed.studentNumber.trim()
                    if (no.isBlank() || no == "0") continue
                    val prev = existingByNo[no]
                    if (prev == null) {
                        existingByNo[no] = parsed
                    } else if (!prev.isParentLinked && parsed.isParentLinked) {
                        if (prev.id != parsed.id) duplicateDocIdsToRemove.add(prev.id)
                        existingByNo[no] = parsed
                    } else if (prev.id != parsed.id) {
                        duplicateDocIdsToRemove.add(parsed.id)
                    }
                }
            } catch (_: Exception) {
            }
        }

        val sampleCodesByNo = defaultSampleStudents.associate { it.studentNumber.trim() to it.parentInviteCode }
        val resolvedStudents = incomingStudents.map { incoming ->
            val no = incoming.studentNumber.trim()
            val existing = existingByNo[no]
            val finalId = existing?.id?.takeIf { it.isNotBlank() } ?: incoming.id.ifBlank { "std_$no" }
            val finalCode = existing?.parentInviteCode?.takeIf { it.isNotBlank() }
                ?: sampleCodesByNo[no]?.takeIf { it.isNotBlank() }
                ?: incoming.parentInviteCode.ifBlank { TurkishTextHelper.generateVeliKatilimKodu() }

            Student(
                id = finalId,
                studentNumber = no,
                fullName = TurkishTextHelper.toTurkishUpperCase(incoming.fullName.trim()),
                gender = if (incoming.gender.equals("Kız", ignoreCase = true)) "Kız" else "Erkek",
                parentInviteCode = finalCode,
                isPriority = incoming.isPriority || (existing?.isPriority == true),
                isFixed = incoming.isFixed || (existing?.isFixed == true),
                parentName = existing?.parentName,
                parentEmail = existing?.parentEmail,
                parentPhone = existing?.parentPhone,
                parentLinkedAt = existing?.parentLinkedAt,
                parentLastLoginAt = existing?.parentLastLoginAt,
                parentIsOnline = existing?.parentIsOnline ?: false,
                parentLastActiveMillis = existing?.parentLastActiveMillis,
                linkedParents = existing?.linkedParents ?: emptyList()
            )
        }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }

        _students.value = resolvedStudents

        if (classroomId.isNotBlank() && classroomId != "default" && isFirebaseAuthAvailable) {
            try {
                val studentsCol = db.collection("classrooms").document(classroomId).collection("students")
                val batch = db.batch()
                resolvedStudents.forEach { st ->
                    val docRef = studentsCol.document(st.id)
                    val payload = mutableMapOf<String, Any?>(
                        "studentNo" to (st.studentNumber.toIntOrNull() ?: 0),
                        "fullName" to st.fullName,
                        "gender" to st.gender,
                        "parentCode" to st.parentInviteCode,
                        "parentInviteCode" to st.parentInviteCode,
                        "isPriority" to st.isPriority,
                        "isFixed" to st.isFixed,
                        "classroomId" to classroomId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!st.parentEmail.isNullOrBlank()) payload["parentEmail"] = st.parentEmail
                    if (!st.parentName.isNullOrBlank()) payload["parentName"] = st.parentName
                    if (!st.parentPhone.isNullOrBlank()) payload["parentPhone"] = st.parentPhone
                    if (!st.parentLinkedAt.isNullOrBlank()) payload["parentLinkedAt"] = st.parentLinkedAt
                    if (!st.parentLastLoginAt.isNullOrBlank()) payload["parentLastLoginAt"] = st.parentLastLoginAt
                    if (st.linkedParents.isNotEmpty()) {
                        payload["linkedParents"] = st.linkedParents.map { p ->
                            mapOf(
                                "email" to p.email,
                                "name" to p.name,
                                "phone" to p.phone,
                                "relationship" to p.relationship,
                                "linkedAt" to p.linkedAt,
                                "lastLoginAt" to p.lastLoginAt,
                                "isOnline" to p.isOnline,
                                "lastActiveMillis" to p.lastActiveMillis
                            )
                        }
                    }
                    batch.set(docRef, payload, com.google.firebase.firestore.SetOptions.merge())
                }
                duplicateDocIdsToRemove.forEach { dupId ->
                    if (dupId.isNotBlank() && resolvedStudents.none { it.id == dupId }) {
                        batch.delete(studentsCol.document(dupId))
                    }
                }
                batch.set(
                    db.collection("classrooms").document(classroomId),
                    mapOf(
                        "studentCount" to resolvedStudents.size,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                batch.commit().await()
            } catch (_: Exception) {
            }
        }

        return resolvedStudents
    }

    companion object {
        @Volatile
        var isGlobalAccountDeleting: Boolean = false

        private const val DIRECT_REST_PROJECT_ID = "gen-lang-client-0343498023"
        private const val DIRECT_REST_DB_ID = "ai-studio-android-biriz-caa1dae7-0ec2-4613-b717-5606838b083e"

        // Firebase Authentication'dan silinmiş olduğu halde önceki sürümlerde Firestore `users`
        // koleksiyonunda yetim kalmış olan geçersiz kullanıcı belge ID'leri
        private val KNOWN_ORPHANED_USER_DOC_IDS = setOf(
            "89IbYWXBr6XVZcjw1oCQbhoPF3t1",
            "J86gvskF6RhvZyCv8xu5TEfj4xY2",
            "XzdEVxDmrWRmUxYJvt81JIeQ7J42",
            "dfR2XykVw8XGPzaaXHDqNW20B393"
        )

        private val directRestHttpClient: okhttp3.OkHttpClient by lazy {
            okhttp3.OkHttpClient.Builder()
                .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
                .build()
        }

        internal fun parseLinkedParentsFromDoc(
            doc: com.google.firebase.firestore.DocumentSnapshot,
            includeLegacyFallback: Boolean = true
        ): List<LinkedParentAccount> {
            val parentName = doc.getString("parentName")?.trim()
            val parentEmail = doc.getString("parentEmail")?.trim()
            val parentLinkedAt = doc.getString("parentLinkedAt")
            val parentLastLoginAt = doc.getString("parentLastLoginAt")
            val hasTopOnlineField = doc.contains("parentIsOnline")
            val parentIsOnline = doc.getBoolean("parentIsOnline") ?: false
            val parentLastActiveMillis = doc.getLong("parentLastActiveMillis")
            val parentAppVersionName = doc.getString("parentAppVersionName")
            val parentAppVersionCode = (doc.getLong("parentAppVersionCode") ?: 0L).toInt()

            @Suppress("UNCHECKED_CAST")
            val rawLinkedParents = doc.get("linkedParents") as? List<Map<String, Any?>>
            val parsedLinked = rawLinkedParents?.mapNotNull { map ->
                val e = (map["email"] as? String)?.trim()
                val n = (map["name"] as? String)?.trim()
                if (!e.isNullOrBlank() && !n.isNullOrBlank()) {
                    val singleParent = rawLinkedParents.size <= 1
                    val pOnline = (map["isOnline"] as? Boolean)
                        ?: if (hasTopOnlineField && singleParent) parentIsOnline else false
                    val pActiveMillis = (map["lastActiveMillis"] as? Number)?.toLong()
                        ?: if (singleParent) parentLastActiveMillis else null
                    val pLastLogin = (map["lastLoginAt"] as? String)
                        ?: if (singleParent) parentLastLoginAt else null
                    val pVerName = (map["appVersionName"] as? String)
                        ?: if (singleParent) parentAppVersionName else null
                    val pVerCode = (map["appVersionCode"] as? Number)?.toInt()
                        ?: if (singleParent) parentAppVersionCode else 0
                    LinkedParentAccount(
                        email = e,
                        name = n,
                        phone = (map["phone"] as? String) ?: "",
                        relationship = (map["relationship"] as? String) ?: "Veli",
                        linkedAt = (map["linkedAt"] as? String) ?: "Bağlandı",
                        lastLoginAt = pLastLogin,
                        isOnline = pOnline,
                        lastActiveMillis = pActiveMillis,
                        appVersionName = pVerName,
                        appVersionCode = pVerCode
                    )
                } else null
            } ?: emptyList()

            if (!includeLegacyFallback || parsedLinked.isNotEmpty() || parentEmail.isNullOrBlank()) {
                return parsedLinked
            }
            return listOf(
                LinkedParentAccount(
                    email = parentEmail,
                    name = parentName?.takeIf { it.isNotBlank() } ?: "Öğrenci Velisi",
                    phone = doc.getString("parentPhone")?.trim().orEmpty(),
                    relationship = "Veli",
                    linkedAt = parentLinkedAt ?: "Bağlandı",
                    lastLoginAt = parentLastLoginAt,
                    isOnline = parentIsOnline,
                    lastActiveMillis = parentLastActiveMillis,
                    appVersionName = parentAppVersionName,
                    appVersionCode = parentAppVersionCode
                )
            )
        }

        internal fun parseStudentFromDoc(
            doc: com.google.firebase.firestore.DocumentSnapshot,
            fallbackCode: String = ""
        ): Student {
            val studentNo = (doc.getLong("studentNo") ?: 0L).toInt()
            val fullName = doc.getString("fullName") ?: ""
            val gender = doc.getString("gender") ?: "Erkek"
            val rawCode = doc.getString("parentCode")
                ?: doc.getString("parentInviteCode")
                ?: doc.getString("veliKodu")
                ?: doc.getString("code")
                ?: fallbackCode
            return Student(
                id = doc.id,
                studentNumber = studentNo.toString(),
                fullName = fullName,
                gender = gender,
                parentInviteCode = rawCode,
                parentName = doc.getString("parentName"),
                parentEmail = doc.getString("parentEmail"),
                parentPhone = doc.getString("parentPhone")?.trim()?.takeIf { it.isNotBlank() },
                parentLinkedAt = doc.getString("parentLinkedAt"),
                parentLastLoginAt = doc.getString("parentLastLoginAt"),
                parentIsOnline = doc.getBoolean("parentIsOnline") ?: false,
                parentLastActiveMillis = doc.getLong("parentLastActiveMillis"),
                parentAppVersionName = doc.getString("parentAppVersionName"),
                parentAppVersionCode = (doc.getLong("parentAppVersionCode") ?: 0L).toInt(),
                linkedParents = parseLinkedParentsFromDoc(doc, includeLegacyFallback = false)
            )
        }

        fun buildStudentRosterSummarySignature(students: List<Student>): String {
            if (students.isEmpty()) return "empty"
            return students
                .distinctBy { it.id }
                .sortedBy { it.id }
                .joinToString("|") { s ->
                    "${s.id}#${s.studentNumber}#${s.fullName}#${s.gender}"
                }
        }

        fun serializeStudentRosterSummaryJson(students: List<Student>): String {
            val arr = org.json.JSONArray()
            students
                .distinctBy { it.id }
                .sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
                .forEach { s ->
                    arr.put(
                        org.json.JSONObject().apply {
                            put("id", s.id)
                            put("studentNumber", s.studentNumber)
                            put("gender", s.gender)
                        }
                    )
                }
            return arr.toString()
        }

        fun parseStudentRosterSummaryJson(jsonStr: String?): List<Student> {
            if (jsonStr.isNullOrBlank()) return emptyList()
            return try {
                val arr = org.json.JSONArray(jsonStr)
                val result = mutableListOf<Student>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    if (id.isBlank()) continue
                    result.add(
                        Student(
                            id = id,
                            studentNumber = obj.optString("studentNumber", ""),
                            fullName = "Öğrenci",
                            gender = obj.optString("gender", "Erkek"),
                            parentInviteCode = ""
                        )
                    )
                }
                result.distinctBy { it.id }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
            } catch (_: Exception) {
                emptyList()
            }
        }

        /**
         * V2 kadro özeti: Doğum günü ve hediyeleşme ekranlarında arkadaş isimlerinin
         * tek Firestore okumasıyla (tüm students koleksiyonunu taramadan) eksiksiz
         * gösterilmesi için tam ad bilgisini taşır; eski APK'lar ise
         * `initializedByTeacher = false` kuralı sayesinde kesintisiz çalışmaya devam eder.
         */
        fun serializeStudentRosterSummaryV2Json(students: List<Student>): String {
            val arr = org.json.JSONArray()
            students
                .distinctBy { it.id }
                .sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
                .forEach { s ->
                    arr.put(
                        org.json.JSONObject().apply {
                            put("id", s.id)
                            put("studentNumber", s.studentNumber)
                            put("fullName", s.fullName)
                            put("gender", s.gender)
                        }
                    )
                }
            return arr.toString()
        }

        fun parseStudentRosterSummaryV2Json(jsonStr: String?): List<Student> {
            if (jsonStr.isNullOrBlank()) return emptyList()
            return try {
                val arr = org.json.JSONArray(jsonStr)
                val result = mutableListOf<Student>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    if (id.isBlank()) continue
                    val fullName = obj.optString("fullName", "").trim().ifBlank { "Öğrenci" }
                    result.add(
                        Student(
                            id = id,
                            studentNumber = obj.optString("studentNumber", ""),
                            fullName = fullName,
                            gender = obj.optString("gender", "Erkek"),
                            parentInviteCode = ""
                        )
                    )
                }
                result.distinctBy { it.id }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
            } catch (_: Exception) {
                emptyList()
            }
        }

        internal const val ROSTER_SUMMARY_INITIALIZED_BY_TEACHER = false

        fun selectParentRosterBase(
            rosterPlaceholders: List<Student>,
            fullCollectionStudents: List<Student>
        ): List<Student> {
            return if (rosterPlaceholders.isNotEmpty()) {
                rosterPlaceholders
            } else {
                fullCollectionStudents
            }
        }

        fun mergeParentStudentsWithRoster(
            linkedStudents: List<Student>,
            rosterPlaceholders: List<Student>
        ): List<Student> {
            val byId = LinkedHashMap<String, Student>()
            rosterPlaceholders.forEach { placeholder ->
                if (placeholder.id.isNotBlank()) {
                    byId[placeholder.id] = placeholder
                }
            }
            linkedStudents.forEach { own ->
                if (own.id.isNotBlank()) {
                    byId[own.id] = own
                }
            }
            return byId.values.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
        }
    }
}
