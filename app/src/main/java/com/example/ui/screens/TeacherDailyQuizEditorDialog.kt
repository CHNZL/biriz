package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.QuizMediaAsset
import com.example.data.model.StarCategory
import com.example.ui.components.DailyQuizDatePickerCard
import com.example.ui.components.QuizAudioPlayerChip
import com.example.ui.components.QuizMediaPickerActionBar
import com.example.ui.components.QuizPhotoAttachmentView
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.QuizMediaHelper
import kotlinx.coroutines.delay
import java.util.UUID

private data class MediaAttachTarget(
    val questionId: String,
    val optionId: String? = null // null => sorunun kendisi
)

/**
 * Öğretmen için Günün Yıldızlı Soruları oluşturma / düzenleme tam ekran formu.
 * Sınırsız soru, toplu veya soru bazlı kategori & yıldız ödülü, bugün veya ileri tarih planlama,
 * tam puan bonusu, hem soru hem şık bazlı fotoğraf (galeri/kamera) ve ses kaydı destekler.
 */
@Composable
fun TeacherDailyQuizEditorScreen(
    classId: String,
    teacherName: String,
    initialQuiz: DailyQuiz?,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (DailyQuiz, Map<String, QuizMediaAsset>) -> Unit
) {
    val context = LocalContext.current

    fun createNewOption(index: Int, label: String = ""): DailyQuizOption {
        return DailyQuizOption(id = "opt_${UUID.randomUUID().toString().take(8)}_$index", text = label)
    }

    fun createNewQuestion(catId: String, stars: Int): DailyQuizQuestion {
        val opts = listOf(createNewOption(0), createNewOption(1), createNewOption(2))
        return DailyQuizQuestion(
            id = "q_${UUID.randomUUID().toString().take(8)}",
            type = DailyQuestionType.MULTIPLE_CHOICE,
            prompt = "",
            options = opts,
            correctOptionId = opts.first().id,
            categoryId = catId,
            starReward = stars.coerceAtLeast(1)
        )
    }

    var title by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.title ?: "Günün Yıldızlı Soruları")
    }
    var publishDateKey by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.publishDateKey ?: DailyQuizAnalyticsHelper.todayDateKey())
    }
    var defaultCategoryId by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.defaultCategoryId ?: "matematik")
    }
    var defaultStarReward by remember(initialQuiz?.id) {
        mutableIntStateOf((initialQuiz?.defaultStarReward ?: 1).coerceAtLeast(1))
    }
    var bonusEnabled by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.bonusEnabled ?: true)
    }
    var bonusStars by remember(initialQuiz?.id) {
        mutableIntStateOf((initialQuiz?.bonusStars ?: 2).coerceAtLeast(1))
    }
    var bonusCategoryId by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.bonusCategoryId ?: "ogretmen_ozel")
    }
    var shuffleOptions by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.shuffleOptions ?: false)
    }
    var questions by remember(initialQuiz?.id) {
        mutableStateOf(
            if (initialQuiz != null && initialQuiz.questions.isNotEmpty()) {
                initialQuiz.questions
            } else {
                listOf(createNewQuestion(initialQuiz?.defaultCategoryId ?: "matematik", initialQuiz?.defaultStarReward ?: 1))
            }
        )
    }

    // Yeni eklenen medya varlıkları (kaydedilince Firestore'a yüklenecek)
    var localMediaAssets by remember { mutableStateOf<Map<String, QuizMediaAsset>>(emptyMap()) }
    var pendingMediaTarget by remember { mutableStateOf<MediaAttachTarget?>(null) }
    var recordingTarget by remember { mutableStateOf<MediaAttachTarget?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    // Kategori seçici diyalog hedefi: "DEFAULT", "BONUS", veya "Q:<questionId>"
    var categoryPickerMode by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun attachMediaToTarget(target: MediaAttachTarget, asset: QuizMediaAsset, isImage: Boolean) {
        localMediaAssets = localMediaAssets + (asset.id to asset)
        questions = questions.map { q ->
            if (q.id != target.questionId) q
            else if (target.optionId == null) {
                if (isImage) q.copy(imageMediaId = asset.id) else q.copy(audioMediaId = asset.id)
            } else {
                q.copy(
                    options = q.options.map { opt ->
                        if (opt.id != target.optionId) opt
                        else if (isImage) opt.copy(imageMediaId = asset.id) else opt.copy(audioMediaId = asset.id)
                    }
                )
            }
        }
    }

    // Ses kaydı süresi sayacı + maksimum süre koruması
    LaunchedEffect(recordingTarget) {
        if (recordingTarget != null) {
            recordingSeconds = 0
            val maxSec = (QuizMediaHelper.MAX_AUDIO_DURATION_MS / 1000L).toInt()
            while (recordingTarget != null && recordingSeconds < maxSec) {
                delay(1000L)
                recordingSeconds += 1
            }
            val stillTarget = recordingTarget
            if (stillTarget != null) {
                val asset = QuizMediaHelper.stopAudioRecording(context, classId)
                recordingTarget = null
                if (asset != null) {
                    attachMediaToTarget(stillTarget, asset, isImage = false)
                    Toast.makeText(context, "Ses kaydı eklendi.", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            recordingSeconds = 0
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            QuizMediaHelper.cancelAudioRecording()
            QuizMediaHelper.stopAudioPlayback()
        }
    }

    BackHandler {
        QuizMediaHelper.cancelAudioRecording()
        QuizMediaHelper.stopAudioPlayback()
        onDismiss()
    }

    // 1) Galeri — sıfır depolama izni gerektiren Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (uri != null && target != null) {
            val asset = QuizMediaHelper.createCompressedImageAssetFromUri(context, classId, uri)
            if (asset != null) {
                attachMediaToTarget(target, asset, isImage = true)
            } else {
                Toast.makeText(context, "Görsel okunamadı. Lütfen başka bir fotoğraf seçin.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 2) Kamera — TakePicturePreview + runtime CAMERA izni
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (bitmap != null && target != null) {
            val asset = QuizMediaHelper.createCompressedImageAssetFromBitmap(context, classId, bitmap)
            if (asset != null) {
                attachMediaToTarget(target, asset, isImage = true)
            } else {
                Toast.makeText(context, "Fotoğraf işlenemedi.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            pendingMediaTarget = null
            Toast.makeText(context, "Kamera ile fotoğraf çekmek için kamera izni gereklidir.", Toast.LENGTH_SHORT).show()
        }
    }

    // 3) Mikrofon — runtime RECORD_AUDIO izni
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (granted && target != null) {
            if (QuizMediaHelper.startAudioRecording(context)) {
                recordingTarget = target
            } else {
                Toast.makeText(context, "Ses kaydı başlatılamadı.", Toast.LENGTH_SHORT).show()
            }
        } else if (!granted) {
            Toast.makeText(context, "Sesli soru/şık eklemek için mikrofon izni gereklidir.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchGalleryFor(target: MediaAttachTarget) {
        pendingMediaTarget = target
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchCameraFor(target: MediaAttachTarget) {
        pendingMediaTarget = target
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun toggleRecordAudioFor(target: MediaAttachTarget) {
        if (recordingTarget == target) {
            val asset = QuizMediaHelper.stopAudioRecording(context, classId)
            recordingTarget = null
            if (asset != null) {
                attachMediaToTarget(target, asset, isImage = false)
                Toast.makeText(context, "Ses kaydı eklendi.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Ses kaydı çok kısa olduğu için kaydedilemedi.", Toast.LENGTH_SHORT).show()
            }
            return
        }
        // Başka bir hedefte kayıt varsa önce kapat
        if (recordingTarget != null) {
            QuizMediaHelper.cancelAudioRecording()
            recordingTarget = null
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (QuizMediaHelper.startAudioRecording(context)) {
                recordingTarget = target
            } else {
                Toast.makeText(context, "Ses kaydı başlatılamadı.", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingMediaTarget = target
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun validateAndSave() {
        if (recordingTarget != null) {
            validationError = "Kaydetmeden önce devam eden ses kaydını bitirin."
            return
        }
        if (questions.isEmpty()) {
            validationError = "En az 1 soru eklemelisiniz."
            return
        }
        questions.forEachIndexed { idx, q ->
            val qNo = idx + 1
            val hasPromptContent = q.prompt.isNotBlank() || q.imageMediaId != null || q.audioMediaId != null
            if (!hasPromptContent) {
                validationError = "$qNo. soruda metin, görsel veya ses kaydı bulunmalıdır."
                return
            }
            when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val validOpts = q.options.filter { it.text.isNotBlank() || it.imageMediaId != null || it.audioMediaId != null }
                    if (validOpts.size < 2) {
                        validationError = "$qNo. soruda en az 2 dolu şık bulunmalıdır."
                        return
                    }
                    if (q.correctOptionId.isNullOrBlank() || validOpts.none { it.id == q.correctOptionId }) {
                        validationError = "$qNo. soru için doğru cevabı işaretleyin."
                        return
                    }
                }
                DailyQuestionType.SHORT_ANSWER -> {
                    if (q.correctTextAnswer.isBlank()) {
                        validationError = "$qNo. kısa cevap sorusu için beklenen doğru cevabı yazın."
                        return
                    }
                }
            }
        }

        val cleanedQuestions = questions.map { q ->
            when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val cleanOpts = q.options.filter { it.text.isNotBlank() || it.imageMediaId != null || it.audioMediaId != null }
                    q.copy(options = cleanOpts)
                }
                DailyQuestionType.SHORT_ANSWER -> q.copy(options = emptyList(), correctOptionId = null)
            }
        }

        val quiz = DailyQuiz(
            id = initialQuiz?.id ?: "dq_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            classId = classId,
            title = title.trim().ifBlank { "Günün Yıldızlı Soruları" },
            publishDateKey = publishDateKey,
            questions = cleanedQuestions,
            bonusEnabled = bonusEnabled,
            bonusStars = if (bonusEnabled) bonusStars.coerceAtLeast(1) else 0,
            bonusCategoryId = bonusCategoryId,
            defaultCategoryId = defaultCategoryId,
            defaultStarReward = defaultStarReward.coerceAtLeast(1),
            shuffleOptions = shuffleOptions,
            teacherName = teacherName,
            createdAt = initialQuiz?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        validationError = null
        onSave(quiz, localMediaAssets)
    }

    val bgColor = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val defaultCat = StarCategory.findById(defaultCategoryId)
    val bonusCat = StarCategory.findById(bonusCategoryId)
    val totalQuestionStars = questions.sumOf { it.starReward.coerceAtLeast(1) }
    val maxStars = totalQuestionStars + if (bonusEnabled) bonusStars else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // Üst Başlık & Kaydet Çubuğu
        Surface(
            color = cardBg,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            QuizMediaHelper.cancelAudioRecording()
                            QuizMediaHelper.stopAudioPlayback()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("quiz_editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri dön",
                            tint = textPrimary
                        )
                    }
                    Column {
                        Text(
                            text = if (initialQuiz == null) "Yeni Günün Soruları" else "Soruları Düzenle",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "${questions.size} Soru • Maks. $maxStars ⭐",
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }
                }
                Button(
                    onClick = { validateAndSave() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("quiz_editor_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kaydet", fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!validationError.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFEF4444))
                    ) {
                        Text(
                            text = "⚠️ $validationError",
                            color = Color(0xFFB91C1C),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }
            }

            // 1. Genel Ayarlar Kartı (Başlık + Tarih + Toplu Kategori/Yıldız + Tam Puan Bonusu)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Görev Başlığı") },
                            placeholder = { Text("Örn: 2 Nisan Günün Yıldızlı Soruları") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_title_input")
                        )

                        // Yayın Tarihi (Bugün veya İleri Tarih Planlama)
                        DailyQuizDatePickerCard(
                            publishDateKey = publishDateKey,
                            isDarkTheme = isDarkTheme,
                            onDateSelected = { publishDateKey = it }
                        )

                        HorizontalDivider(color = borderCol)

                        // Toplu Varsayılan Kategori & Yıldız Ödülü
                        Text(
                            text = "Toplu Kategori & Yıldız Ödülü",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategorySelectorChip(
                                category = defaultCat,
                                isDarkTheme = isDarkTheme,
                                onClick = { categoryPickerMode = "DEFAULT" },
                                modifier = Modifier.weight(1f)
                            )
                            StarStepperControl(
                                value = defaultStarReward,
                                minValue = 1,
                                maxValue = 10,
                                isDarkTheme = isDarkTheme,
                                onValueChange = { defaultStarReward = it }
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                questions = questions.map {
                                    it.copy(categoryId = defaultCategoryId, starReward = defaultStarReward)
                                }
                                Toast.makeText(
                                    context,
                                    "Tüm sorulara ${defaultCat.name} (+$defaultStarReward ⭐) uygulandı.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apply_bulk_category_button")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tüm Sorulara Uygula", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        HorizontalDivider(color = borderCol)

                        // Tam Puan Bonus Yıldızı Ayarı
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Hepsini Doğru Bilene Bonus Yıldız",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }
                                Text(
                                    text = "Tüm soruları eksiksiz bilen öğrenciye ek ödül verilir.",
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            }
                            Switch(
                                checked = bonusEnabled,
                                onCheckedChange = { bonusEnabled = it },
                                modifier = Modifier.testTag("bonus_stars_switch")
                            )
                        }

                        if (bonusEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategorySelectorChip(
                                    category = bonusCat,
                                    isDarkTheme = isDarkTheme,
                                    onClick = { categoryPickerMode = "BONUS" },
                                    modifier = Modifier.weight(1f)
                                )
                                StarStepperControl(
                                    value = bonusStars,
                                    minValue = 1,
                                    maxValue = 15,
                                    isDarkTheme = isDarkTheme,
                                    onValueChange = { bonusStars = it }
                                )
                            }
                        }

                        // Şıkları Karıştır Anahtarı
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Şıkları her öğrencide karıştır",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = textPrimary
                            )
                            Switch(
                                checked = shuffleOptions,
                                onCheckedChange = { shuffleOptions = it }
                            )
                        }
                    }
                }
            }

            // 2. Sorular Listesi (Sınırsız Soru)
            itemsIndexed(questions, key = { _, q -> q.id }) { qIndex, question ->
                QuestionEditorCard(
                    questionNumber = qIndex + 1,
                    canDelete = questions.size > 1,
                    classId = classId,
                    question = question,
                    localMediaAssets = localMediaAssets,
                    recordingTarget = recordingTarget,
                    recordingSeconds = recordingSeconds,
                    isDarkTheme = isDarkTheme,
                    onUpdateQuestion = { updated ->
                        questions = questions.map { if (it.id == updated.id) updated else it }
                    },
                    onDeleteQuestion = {
                        questions = questions.filterNot { it.id == question.id }
                    },
                    onPickCategory = {
                        categoryPickerMode = "Q:${question.id}"
                    },
                    onPickGallery = { optId -> launchGalleryFor(MediaAttachTarget(question.id, optId)) },
                    onTakeCamera = { optId -> launchCameraFor(MediaAttachTarget(question.id, optId)) },
                    onToggleRecord = { optId -> toggleRecordAudioFor(MediaAttachTarget(question.id, optId)) }
                )
            }

            // 3. Yeni Soru Ekle Düğmesi
            item {
                OutlinedButton(
                    onClick = {
                        questions = questions + createNewQuestion(defaultCategoryId, defaultStarReward)
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF0EA5E9)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("add_daily_question_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF0EA5E9))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Yeni Soru Ekle (${questions.size + 1}. Soru)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0EA5E9)
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // Kategori Seçici Diyaloğu
    val pickerMode = categoryPickerMode
    if (pickerMode != null) {
        val currentSelectedId = when {
            pickerMode == "DEFAULT" -> defaultCategoryId
            pickerMode == "BONUS" -> bonusCategoryId
            pickerMode.startsWith("Q:") -> {
                val qId = pickerMode.removePrefix("Q:")
                questions.firstOrNull { it.id == qId }?.categoryId ?: defaultCategoryId
            }
            else -> defaultCategoryId
        }
        StarCategoryPickerDialog(
            selectedCategoryId = currentSelectedId,
            isDarkTheme = isDarkTheme,
            onDismiss = { categoryPickerMode = null },
            onSelect = { chosen ->
                when {
                    pickerMode == "DEFAULT" -> defaultCategoryId = chosen.id
                    pickerMode == "BONUS" -> bonusCategoryId = chosen.id
                    pickerMode.startsWith("Q:") -> {
                        val qId = pickerMode.removePrefix("Q:")
                        questions = questions.map {
                            if (it.id == qId) it.copy(categoryId = chosen.id) else it
                        }
                    }
                }
                categoryPickerMode = null
            }
        )
    }
}

@Composable
private fun QuestionEditorCard(
    questionNumber: Int,
    canDelete: Boolean,
    classId: String,
    question: DailyQuizQuestion,
    localMediaAssets: Map<String, QuizMediaAsset>,
    recordingTarget: MediaAttachTarget?,
    recordingSeconds: Int,
    isDarkTheme: Boolean,
    onUpdateQuestion: (DailyQuizQuestion) -> Unit,
    onDeleteQuestion: () -> Unit,
    onPickCategory: () -> Unit,
    onPickGallery: (optionId: String?) -> Unit,
    onTakeCamera: (optionId: String?) -> Unit,
    onToggleRecord: (optionId: String?) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val cat = StarCategory.findById(question.categoryId)
    val catColor = Color(cat.colorHex)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, catColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Soru Başlığı + Silme
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(catColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$questionNumber",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = "$questionNumber. Soru",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDeleteQuestion) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Soruyu sil",
                            tint = Color(0xFFEF4444)
                        )
                    }
                }
            }

            // Soru Bazlı Kategori & Yıldız Seçimi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategorySelectorChip(
                    category = cat,
                    isDarkTheme = isDarkTheme,
                    onClick = onPickCategory,
                    modifier = Modifier.weight(1f)
                )
                StarStepperControl(
                    value = question.starReward,
                    minValue = 1,
                    maxValue = 10,
                    isDarkTheme = isDarkTheme,
                    onValueChange = { onUpdateQuestion(question.copy(starReward = it)) }
                )
            }

            // Soru Türü Seçici
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DailyQuestionType.entries.forEach { qType ->
                    val selected = question.type == qType
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (qType != question.type) {
                                val next = when (qType) {
                                    DailyQuestionType.TRUE_FALSE -> {
                                        val optT = DailyQuizOption("tf_true_${question.id}", "Doğru")
                                        val optF = DailyQuizOption("tf_false_${question.id}", "Yanlış")
                                        question.copy(
                                            type = qType,
                                            options = listOf(optT, optF),
                                            correctOptionId = optT.id
                                        )
                                    }
                                    DailyQuestionType.MULTIPLE_CHOICE -> {
                                        val opts = listOf(
                                            DailyQuizOption("opt_a_${question.id}", ""),
                                            DailyQuizOption("opt_b_${question.id}", ""),
                                            DailyQuizOption("opt_c_${question.id}", "")
                                        )
                                        question.copy(
                                            type = qType,
                                            options = opts,
                                            correctOptionId = opts.first().id
                                        )
                                    }
                                    DailyQuestionType.SHORT_ANSWER -> {
                                        question.copy(type = qType, options = emptyList(), correctOptionId = null)
                                    }
                                }
                                onUpdateQuestion(next)
                            }
                        },
                        label = { Text(qType.displayName, fontSize = 12.sp) }
                    )
                }
            }

            // Soru Metni
            OutlinedTextField(
                value = question.prompt,
                onValueChange = { onUpdateQuestion(question.copy(prompt = it)) },
                label = { Text("Soru Metni (Görsel veya ses de ekleyebilirsiniz)") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_prompt_input_$questionNumber")
            )

            // Soru Görseli & Ses Kaydı Ekleme Çubuğu
            val isRecordingQuestion = recordingTarget == MediaAttachTarget(question.id, null)
            QuizMediaPickerActionBar(
                isRecordingThisTarget = isRecordingQuestion,
                recordingSeconds = recordingSeconds,
                hasImage = question.imageMediaId != null,
                hasAudio = question.audioMediaId != null,
                isDarkTheme = isDarkTheme,
                onPickFromGallery = { onPickGallery(null) },
                onTakePhoto = { onTakeCamera(null) },
                onToggleRecordAudio = { onToggleRecord(null) }
            )

            // Eklenen Soru Görseli Önizlemesi
            if (!question.imageMediaId.isNullOrBlank()) {
                QuizPhotoAttachmentView(
                    classId = classId,
                    mediaId = question.imageMediaId,
                    localAssets = localMediaAssets,
                    isDarkTheme = isDarkTheme,
                    compact = true,
                    removable = true,
                    onRemove = { onUpdateQuestion(question.copy(imageMediaId = null)) }
                )
            }

            // Eklenen Soru Sesi Önizlemesi
            if (!question.audioMediaId.isNullOrBlank()) {
                QuizAudioPlayerChip(
                    classId = classId,
                    mediaId = question.audioMediaId,
                    localAssets = localMediaAssets,
                    label = "Soru Sesini Dinle",
                    isDarkTheme = isDarkTheme,
                    removable = true,
                    onRemove = { onUpdateQuestion(question.copy(audioMediaId = null)) }
                )
            }

            HorizontalDivider(color = borderCol)

            // Şıklar veya Kısa Cevap Alanı
            when (question.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    Text(
                        text = "Şıklar (Doğru cevabın yanındaki daireyi işaretleyin)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )

                    val letters = listOf("A", "B", "C", "D")
                    question.options.forEachIndexed { optIdx, opt ->
                        val isCorrect = question.correctOptionId == opt.id
                        val optBg = if (isCorrect) {
                            Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.16f else 0.08f)
                        } else {
                            if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                        }
                        val optBorder = if (isCorrect) Color(0xFF10B981) else borderCol

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = optBg,
                            border = BorderStroke(if (isCorrect) 1.5.dp else 1.dp, optBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = { onUpdateQuestion(question.copy(correctOptionId = opt.id)) },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Doğru cevap olarak işaretle",
                                            tint = if (isCorrect) Color(0xFF10B981) else textSecondary
                                        )
                                    }

                                    OutlinedTextField(
                                        value = opt.text,
                                        onValueChange = { newText ->
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(text = newText) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        },
                                        enabled = question.type == DailyQuestionType.MULTIPLE_CHOICE,
                                        placeholder = { Text("${letters.getOrElse(optIdx) { "${optIdx + 1}" }} şıkkı...") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (question.type == DailyQuestionType.MULTIPLE_CHOICE && question.options.size > 2) {
                                        IconButton(
                                            onClick = {
                                                val remaining = question.options.filterNot { it.id == opt.id }
                                                val nextCorrect = if (question.correctOptionId == opt.id) {
                                                    remaining.firstOrNull()?.id
                                                } else question.correctOptionId
                                                onUpdateQuestion(question.copy(options = remaining, correctOptionId = nextCorrect))
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Şıkkı sil",
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Şık için Fotoğraf & Ses Kaydı Ekleme (1. sınıflar ve görsel şıklar için)
                                if (question.type == DailyQuestionType.MULTIPLE_CHOICE) {
                                    val isRecOpt = recordingTarget == MediaAttachTarget(question.id, opt.id)
                                    QuizMediaPickerActionBar(
                                        isRecordingThisTarget = isRecOpt,
                                        recordingSeconds = recordingSeconds,
                                        hasImage = opt.imageMediaId != null,
                                        hasAudio = opt.audioMediaId != null,
                                        isDarkTheme = isDarkTheme,
                                        compact = true,
                                        onPickFromGallery = { onPickGallery(opt.id) },
                                        onTakePhoto = { onTakeCamera(opt.id) },
                                        onToggleRecordAudio = { onToggleRecord(opt.id) }
                                    )
                                }

                                if (!opt.imageMediaId.isNullOrBlank()) {
                                    QuizPhotoAttachmentView(
                                        classId = classId,
                                        mediaId = opt.imageMediaId,
                                        localAssets = localMediaAssets,
                                        isDarkTheme = isDarkTheme,
                                        compact = true,
                                        removable = true,
                                        onRemove = {
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(imageMediaId = null) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        }
                                    )
                                }

                                if (!opt.audioMediaId.isNullOrBlank()) {
                                    QuizAudioPlayerChip(
                                        classId = classId,
                                        mediaId = opt.audioMediaId,
                                        localAssets = localMediaAssets,
                                        label = "${letters.getOrElse(optIdx) { "" }} Şıkkı Sesi",
                                        isDarkTheme = isDarkTheme,
                                        removable = true,
                                        onRemove = {
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(audioMediaId = null) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (question.type == DailyQuestionType.MULTIPLE_CHOICE && question.options.size < 4) {
                        TextButton(
                            onClick = {
                                val nextOpt = DailyQuizOption(id = "opt_${UUID.randomUUID().toString().take(8)}", text = "")
                                onUpdateQuestion(question.copy(options = question.options + nextOpt))
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Şık Ekle (Maks. 4)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                DailyQuestionType.SHORT_ANSWER -> {
                    OutlinedTextField(
                        value = question.correctTextAnswer,
                        onValueChange = { onUpdateQuestion(question.copy(correctTextAnswer = it)) },
                        label = { Text("Beklenen Doğru Cevap") },
                        placeholder = { Text("Örn: 56 (Birden fazla yanıt için virgülle ayırın)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Opsiyonel Öğretmen Açıklaması (Çocuk "Cevapla"ya basınca gösterilir)
            OutlinedTextField(
                value = question.explanation,
                onValueChange = { onUpdateQuestion(question.copy(explanation = it)) },
                label = { Text("Cevap Sonrası Açıklama / İpucu (İsteğe Bağlı)") },
                placeholder = { Text("Örn: 7 x 8 = 56 olduğu için doğru yanıt B şıkkıdır.") },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CategorySelectorChip(
    category: StarCategory,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = catColor.copy(alpha = if (isDarkTheme) 0.2f else 0.12f),
        border = BorderStroke(1.dp, catColor.copy(alpha = 0.5f)),
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = catColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = category.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color.White else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StarStepperControl(
    value: Int,
    minValue: Int,
    maxValue: Int,
    isDarkTheme: Boolean,
    onValueChange: (Int) -> Unit
) {
    val bg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFFFFBEB)
    val border = Color(0xFFF59E0B).copy(alpha = 0.55f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = { if (value > minValue) onValueChange(value - 1) },
                enabled = value > minValue,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Yıldız azalt", modifier = Modifier.size(16.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "+$value",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                )
            }
            IconButton(
                onClick = { if (value < maxValue) onValueChange(value + 1) },
                enabled = value < maxValue,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Yıldız artır", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StarCategoryPickerDialog(
    selectedCategoryId: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelect: (StarCategory) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Yıldız Kategorisi Seç",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        text = "Dersler",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                    )
                }
                val academic = StarCategory.ALL_CATEGORIES.filter { it.isAcademic }
                val values = StarCategory.ALL_CATEGORIES.filterNot { it.isAcademic }
                items(academic.size) { idx ->
                    val cat = academic[idx]
                    CategoryDialogRow(cat, cat.id == selectedCategoryId, isDarkTheme) { onSelect(cat) }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Değerler ve Örnek Davranışlar",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                    )
                }
                items(values.size) { idx ->
                    val cat = values[idx]
                    CategoryDialogRow(cat, cat.id == selectedCategoryId, isDarkTheme) { onSelect(cat) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

@Composable
private fun CategoryDialogRow(
    category: StarCategory,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val catColor = Color(category.colorHex)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) catColor.copy(alpha = 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, catColor) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(category.icon, contentDescription = null, tint = catColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = category.name,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (isDarkTheme) Color.White else Color(0xFF0F172A),
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Seçili", tint = catColor, modifier = Modifier.size(18.dp))
            }
        }
    }
}
