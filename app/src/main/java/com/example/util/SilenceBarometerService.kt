package com.example.util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections

/**
 * Telefon ekranı kilitlendiğinde veya uygulama arka plana alındığında dahi
 * Sınıf Sessizlik Barometresi mikrofon ölçümünü, sakin kalma sayacını,
 * öğretmen ses kalibrasyonunu ve Akıllı Tahta canlı yayınını kesintisiz sürdüren
 * Ön Plan Servisi (`foregroundServiceType="microphone"`).
 */
class SilenceBarometerService : Service() {

    data class BarometerState(
        val isServiceRunning: Boolean = false,
        val isListening: Boolean = false,
        val noiseLevel: Int = 16,
        val decibels: Int = 38,
        val meterError: String? = null,
        val calmThresholdPercent: Int = SilenceBarometerEngine.levelForStep(SilenceBarometerEngine.DEFAULT_STEP).calmThreshold,
        val calibrationOffsetDb: Int = 0,
        val isCalibratingVoice: Boolean = false,
        val calibrationProgress: Float = 0f,
        val lastCalibrationNote: String? = null,
        val targetMinutes: Int = 10,
        val rewardStarCount: Int = 5,
        val calmSeconds: Int = 0,
        val starAwardedThisSession: Boolean = false,
        val awardedStudentCount: Int? = null,
        val awardedStarCount: Int? = null,
        val castToBoard: Boolean = false,
        val classId: String = "",
        val sessionCode: String? = null
    ) {
        val activeLevel: SilenceBarometerEngine.SensitivityLevel?
            get() = SilenceBarometerEngine.findLevelForThreshold(calmThresholdPercent)

        val nearestStep: Int
            get() = SilenceBarometerEngine.nearestStepForThreshold(calmThresholdPercent)

        val calmThresholdDb: Int
            get() = SilenceBarometerEngine.thresholdPercentToDb(calmThresholdPercent)

        val currentZone: SilenceBarometerEngine.SilenceZone
            get() = SilenceBarometerEngine.classifyZone(noiseLevel, calmThresholdPercent)

        val targetSeconds: Int
            get() = (targetMinutes * 60).coerceAtLeast(60)

        val isGoalConfigLocked: Boolean
            get() = isListening || calmSeconds > 0 || starAwardedThisSession

        val goalReached: Boolean
            get() = calmSeconds >= targetSeconds

        val earnedProgress: SilenceBarometerEngine.EarnedStarProgress
            get() = SilenceBarometerEngine.computeEarnedStarProgress(
                calmSeconds = calmSeconds,
                targetSeconds = targetSeconds,
                maxRewardStars = rewardStarCount
            )

        val canAwardStars: Boolean
            get() = (!isListening || goalReached) &&
                earnedProgress.earnedStars > 0 &&
                !starAwardedThisSession
    }

    companion object {
        private const val TAG = "SilenceBarometerSvc"
        private const val CHANNEL_ID = "biriz_silence_barometer_channel"
        private const val NOTIFICATION_ID = 4402
        private const val WAKE_LOCK_TIMEOUT_MS = 2 * 60 * 60_000L // Azami 2 saat emniyet sınırı
        private const val CALIBRATION_DURATION_MS = 3000L

        private const val PREFS_NAME = "biriz_silence_barometer_prefs"
        private const val KEY_CALM_THRESHOLD = "calm_threshold_percent"
        private const val KEY_OFFSET_DB = "calibration_offset_db"
        private const val KEY_TARGET_MINUTES = "target_minutes"
        private const val KEY_REWARD_STARS = "reward_star_count"
        private const val KEY_CALIBRATION_NOTE = "calibration_note"
        private const val KEY_CAST_PREF = "cast_to_board_pref"

        val REWARD_STAR_OPTIONS: List<Int> = listOf(5, 10, 15, 20)

        private const val ACTION_START_LISTENING = "com.example.action.SILENCE_BAROMETER_START"
        private const val ACTION_PAUSE_LISTENING = "com.example.action.SILENCE_BAROMETER_PAUSE"
        private const val ACTION_STOP_SESSION = "com.example.action.SILENCE_BAROMETER_STOP"
        private const val ACTION_START_CALIBRATION = "com.example.action.SILENCE_BAROMETER_CALIBRATE"
        private const val ACTION_CANCEL_CALIBRATION = "com.example.action.SILENCE_BAROMETER_CANCEL_CALIBRATE"

        private const val EXTRA_CLASS_ID = "extra_class_id"
        private const val EXTRA_SESSION_CODE = "extra_session_code"
        private const val EXTRA_CAST_TO_BOARD = "extra_cast_to_board"
        private const val EXTRA_STOP_BOARD_CAST = "extra_stop_board_cast"

        @Volatile
        private var prefsLoaded = false

        @Volatile
        private var savedCastPref: Boolean? = null

        @Volatile
        private var lastSmoothedRawDb: Double = 38.0

        private val _state = MutableStateFlow(BarometerState())
        val state: StateFlow<BarometerState> = _state.asStateFlow()

        fun ensurePreferencesLoaded(context: Context) {
            if (prefsLoaded) return
            val appCtx = context.applicationContext ?: context
            runCatching {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val defaultThreshold = SilenceBarometerEngine.levelForStep(SilenceBarometerEngine.DEFAULT_STEP).calmThreshold
                val savedThreshold = prefs.getInt(KEY_CALM_THRESHOLD, defaultThreshold).coerceIn(
                    SilenceBarometerEngine.MIN_CALM_THRESHOLD,
                    SilenceBarometerEngine.MAX_CALM_THRESHOLD
                )
                val savedOffset = prefs.getInt(KEY_OFFSET_DB, 0).coerceIn(
                    SilenceBarometerEngine.MIN_OFFSET_DB,
                    SilenceBarometerEngine.MAX_OFFSET_DB
                )
                val savedTarget = prefs.getInt(KEY_TARGET_MINUTES, 10).coerceIn(1, 60)
                val savedRewardStars = prefs.getInt(KEY_REWARD_STARS, 5).let {
                    if (it in REWARD_STAR_OPTIONS) it else 5
                }
                val savedNote = prefs.getString(KEY_CALIBRATION_NOTE, null)?.takeIf { it.isNotBlank() }
                if (prefs.contains(KEY_CAST_PREF)) {
                    savedCastPref = prefs.getBoolean(KEY_CAST_PREF, true)
                }
                prefsLoaded = true
                _state.update { cur ->
                    val (pct, db) = SilenceBarometerEngine.applyDbCalibration(lastSmoothedRawDb, savedOffset)
                    val nextCast = if (!cur.sessionCode.isNullOrBlank() && savedCastPref != null && !cur.isServiceRunning) {
                        savedCastPref!!
                    } else {
                        cur.castToBoard
                    }
                    cur.copy(
                        calmThresholdPercent = savedThreshold,
                        calibrationOffsetDb = savedOffset,
                        targetMinutes = savedTarget,
                        rewardStarCount = savedRewardStars,
                        lastCalibrationNote = cur.lastCalibrationNote ?: savedNote,
                        castToBoard = nextCast,
                        noiseLevel = if (cur.isListening) cur.noiseLevel else pct,
                        decibels = if (cur.isListening) cur.decibels else db
                    )
                }
            }
        }

        private fun savePreferences(context: Context) {
            val appCtx = context.applicationContext ?: context
            val cur = _state.value
            runCatching {
                val editor = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_CALM_THRESHOLD, cur.calmThresholdPercent)
                    .putInt(KEY_OFFSET_DB, cur.calibrationOffsetDb)
                    .putInt(KEY_TARGET_MINUTES, cur.targetMinutes)
                    .putInt(KEY_REWARD_STARS, cur.rewardStarCount)
                if (cur.lastCalibrationNote.isNullOrBlank()) {
                    editor.remove(KEY_CALIBRATION_NOTE)
                } else {
                    editor.putString(KEY_CALIBRATION_NOTE, cur.lastCalibrationNote)
                }
                savedCastPref?.let { editor.putBoolean(KEY_CAST_PREF, it) }
                editor.apply()
            }
        }

        fun syncBoardContext(
            classId: String,
            sessionCode: String?,
            defaultCastToBoard: Boolean? = null
        ) {
            _state.update { cur ->
                val boardConnected = !sessionCode.isNullOrBlank()
                val nextCast = when {
                    !boardConnected -> false
                    !cur.isServiceRunning && !cur.isListening && savedCastPref != null -> savedCastPref!!
                    defaultCastToBoard != null && !cur.isServiceRunning && !cur.isListening -> defaultCastToBoard
                    else -> cur.castToBoard
                }
                cur.copy(
                    classId = classId,
                    sessionCode = sessionCode,
                    castToBoard = nextCast
                )
            }
        }

        fun startListening(
            context: Context,
            classId: String,
            sessionCode: String?,
            castToBoard: Boolean
        ) {
            val appCtx = context.applicationContext ?: context
            ensurePreferencesLoaded(appCtx)
            if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                _state.update {
                    it.copy(
                        isListening = false,
                        meterError = "Mikrofon izni gerekli."
                    )
                }
                return
            }

            _state.update {
                val shouldReset = it.goalReached || it.starAwardedThisSession
                it.copy(
                    classId = classId,
                    sessionCode = sessionCode,
                    castToBoard = castToBoard && !sessionCode.isNullOrBlank(),
                    calmSeconds = if (shouldReset) 0 else it.calmSeconds,
                    starAwardedThisSession = if (shouldReset) false else it.starAwardedThisSession,
                    awardedStudentCount = if (shouldReset) null else it.awardedStudentCount,
                    awardedStarCount = if (shouldReset) null else it.awardedStarCount,
                    meterError = null
                )
            }

            val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                action = ACTION_START_LISTENING
                putExtra(EXTRA_CLASS_ID, classId)
                putExtra(EXTRA_SESSION_CODE, sessionCode ?: "")
                putExtra(EXTRA_CAST_TO_BOARD, castToBoard && !sessionCode.isNullOrBlank())
            }
            launchServiceCompat(appCtx, intent, fallbackError = "Arka plan mikrofon ölçümü başlatılamadı.")
        }

        fun startVoiceCalibration(
            context: Context,
            classId: String,
            sessionCode: String?,
            castToBoard: Boolean
        ) {
            val appCtx = context.applicationContext ?: context
            ensurePreferencesLoaded(appCtx)
            if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                _state.update {
                    it.copy(
                        isCalibratingVoice = false,
                        calibrationProgress = 0f,
                        meterError = "Ses kalibrasyonu için mikrofon izni gerekli."
                    )
                }
                return
            }

            _state.update {
                it.copy(
                    classId = classId,
                    sessionCode = sessionCode,
                    castToBoard = castToBoard && !sessionCode.isNullOrBlank(),
                    isCalibratingVoice = true,
                    calibrationProgress = 0f,
                    lastCalibrationNote = null,
                    meterError = null
                )
            }

            val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                action = ACTION_START_CALIBRATION
                putExtra(EXTRA_CLASS_ID, classId)
                putExtra(EXTRA_SESSION_CODE, sessionCode ?: "")
                putExtra(EXTRA_CAST_TO_BOARD, castToBoard && !sessionCode.isNullOrBlank())
            }
            launchServiceCompat(appCtx, intent, fallbackError = "Ses kalibrasyonu başlatılamadı.")
        }

        fun cancelVoiceCalibration(context: Context) {
            val appCtx = context.applicationContext ?: context
            _state.update {
                it.copy(
                    isCalibratingVoice = false,
                    calibrationProgress = 0f
                )
            }
            if (_state.value.isServiceRunning) {
                val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                    action = ACTION_CANCEL_CALIBRATION
                }
                runCatching { appCtx.startService(intent) }
            }
        }

        private fun launchServiceCompat(appCtx: Context, intent: Intent, fallbackError: String) {
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService failed, fallback startService: ${e.message}")
                runCatching { appCtx.startService(intent) }
                    .onFailure {
                        _state.update { cur ->
                            cur.copy(
                                isListening = false,
                                isCalibratingVoice = false,
                                calibrationProgress = 0f,
                                meterError = fallbackError
                            )
                        }
                    }
            }
        }

        fun pauseListening(context: Context) {
            val appCtx = context.applicationContext ?: context
            _state.update {
                it.copy(
                    isListening = false,
                    isCalibratingVoice = false,
                    calibrationProgress = 0f
                )
            }
            val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                action = ACTION_PAUSE_LISTENING
            }
            runCatching { appCtx.startService(intent) }
        }

        fun stopSession(
            context: Context,
            stopBoardCast: Boolean = true
        ) {
            val appCtx = context.applicationContext ?: context
            val cur = _state.value
            val hadCast = stopBoardCast && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()
            if (hadCast) {
                runCatching {
                    SmartBoardHelper.stopBoardCast(appCtx, cur.classId, cur.sessionCode)
                }
            }
            _state.update {
                BarometerState(
                    calmThresholdPercent = it.calmThresholdPercent,
                    calibrationOffsetDb = it.calibrationOffsetDb,
                    lastCalibrationNote = it.lastCalibrationNote,
                    targetMinutes = it.targetMinutes,
                    rewardStarCount = it.rewardStarCount,
                    castToBoard = savedCastPref ?: it.castToBoard,
                    classId = it.classId,
                    sessionCode = it.sessionCode
                )
            }
            val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                action = ACTION_STOP_SESSION
                putExtra(EXTRA_STOP_BOARD_CAST, stopBoardCast)
            }
            if (cur.isServiceRunning) {
                runCatching { appCtx.startService(intent) }
                    .onFailure {
                        runCatching { appCtx.stopService(Intent(appCtx, SilenceBarometerService::class.java)) }
                    }
            } else {
                runCatching { appCtx.stopService(Intent(appCtx, SilenceBarometerService::class.java)) }
            }
        }

        fun selectStep(context: Context, step: Int) {
            val level = SilenceBarometerEngine.levelForStep(step)
            updateCalmThreshold(context, level.calmThreshold)
        }

        fun updateCalmThreshold(context: Context, thresholdPercent: Int) {
            val clamped = thresholdPercent.coerceIn(
                SilenceBarometerEngine.MIN_CALM_THRESHOLD,
                SilenceBarometerEngine.MAX_CALM_THRESHOLD
            )
            _state.update { it.copy(calmThresholdPercent = clamped) }
            savePreferences(context)
        }

        fun updateCalibrationOffset(context: Context, offsetDb: Int) {
            val clamped = offsetDb.coerceIn(
                SilenceBarometerEngine.MIN_OFFSET_DB,
                SilenceBarometerEngine.MAX_OFFSET_DB
            )
            _state.update { cur ->
                val (pct, db) = SilenceBarometerEngine.applyDbCalibration(lastSmoothedRawDb, clamped)
                cur.copy(
                    calibrationOffsetDb = clamped,
                    noiseLevel = pct,
                    decibels = db,
                    lastCalibrationNote = null
                )
            }
            savePreferences(context)
        }

        fun resetCalibration(context: Context) {
            _state.update { cur ->
                val (pct, db) = SilenceBarometerEngine.applyDbCalibration(lastSmoothedRawDb, 0)
                cur.copy(
                    calibrationOffsetDb = 0,
                    noiseLevel = pct,
                    decibels = db,
                    lastCalibrationNote = null
                )
            }
            savePreferences(context)
        }

        fun updateTargetMinutes(minutes: Int, context: Context? = null): Boolean {
            if (_state.value.isGoalConfigLocked) return false
            _state.update { it.copy(targetMinutes = minutes.coerceIn(1, 60)) }
            if (context != null) {
                savePreferences(context)
            }
            return true
        }

        fun updateRewardStarCount(stars: Int, context: Context? = null): Boolean {
            if (_state.value.isGoalConfigLocked) return false
            val validStars = if (stars in REWARD_STAR_OPTIONS) stars else 5
            _state.update { it.copy(rewardStarCount = validStars) }
            if (context != null) {
                savePreferences(context)
            }
            return true
        }

        fun updateCastToBoard(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext ?: context
            val cur = _state.value
            val boardConnected = !cur.sessionCode.isNullOrBlank()
            val nextEnabled = enabled && boardConnected
            savedCastPref = enabled
            _state.update { it.copy(castToBoard = nextEnabled) }
            savePreferences(appCtx)
            if (!nextEnabled && boardConnected && cur.classId.isNotBlank()) {
                SmartBoardHelper.stopBoardCast(appCtx, cur.classId, cur.sessionCode)
            }
        }

        fun resetCounter() {
            _state.update {
                it.copy(
                    calmSeconds = 0,
                    starAwardedThisSession = false,
                    awardedStudentCount = null,
                    awardedStarCount = null
                )
            }
        }

        fun markStarAwarded(
            context: Context? = null,
            awardedCount: Int? = null,
            awardedStars: Int? = null
        ) {
            _state.update {
                val resolvedStars = awardedStars ?: it.earnedProgress.earnedStars
                it.copy(
                    starAwardedThisSession = true,
                    awardedStudentCount = awardedCount,
                    awardedStarCount = resolvedStars
                )
            }
            val appCtx = context?.applicationContext ?: context
            val cur = _state.value
            if (appCtx != null && cur.castToBoard && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    val prog = cur.earnedProgress
                    SmartBoardHelper.castSilenceBarometerToBoard(
                        context = appCtx,
                        classId = cur.classId,
                        sessionCode = cur.sessionCode,
                        levelPercent = cur.noiseLevel,
                        decibels = cur.decibels,
                        zone = cur.currentZone,
                        calmSeconds = cur.calmSeconds,
                        targetSeconds = cur.targetSeconds,
                        isListening = cur.isListening,
                        starAwarded = true,
                        rewardStars = cur.rewardStarCount,
                        earnedStars = prog.earnedStars,
                        litSegments = prog.litSegments,
                        awardedStars = cur.awardedStarCount ?: prog.earnedStars
                    )
                }
            }
        }

        fun formatSignedDb(offsetDb: Int): String {
            return when {
                offsetDb > 0 -> "+$offsetDb dB"
                offsetDb < 0 -> "$offsetDb dB"
                else -> "0 dB"
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var liveSession: SilenceBarometerEngine.LiveSession? = null
    private var timerJob: Job? = null
    private var castJob: Job? = null
    private var calibrationJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val calibrationSamples = Collections.synchronizedList(mutableListOf<Double>())

    private var lastNotificationUpdateMs: Long = 0L
    private var lastNotificationZoneId: String = ""
    private var lastCastSentAtMs: Long = 0L
    private var lastCastZoneId: String = ""
    private var lastCastListening: Boolean? = null
    private var lastCastStarAwarded: Boolean? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensurePreferencesLoaded(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LISTENING -> {
                if (!prepareForegroundMic(intent)) return START_NOT_STICKY
                if (!_state.value.isListening || liveSession == null) {
                    beginActiveMeasurement()
                }
                return START_NOT_STICKY
            }

            ACTION_START_CALIBRATION -> {
                if (!prepareForegroundMic(intent)) return START_NOT_STICKY
                if (!_state.value.isListening || liveSession == null) {
                    beginActiveMeasurement()
                }
                beginVoiceCalibrationWindow()
                return START_NOT_STICKY
            }

            ACTION_CANCEL_CALIBRATION -> {
                calibrationJob?.cancel()
                calibrationJob = null
                calibrationSamples.clear()
                _state.update {
                    it.copy(
                        isCalibratingVoice = false,
                        calibrationProgress = 0f
                    )
                }
                return START_NOT_STICKY
            }

            ACTION_PAUSE_LISTENING -> {
                pauseActiveMeasurement()
                return START_NOT_STICKY
            }

            ACTION_STOP_SESSION -> {
                val stopCast = intent.getBooleanExtra(EXTRA_STOP_BOARD_CAST, true)
                shutdownAll(stopCast)
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun prepareForegroundMic(intent: Intent): Boolean {
        val cid = intent.getStringExtra(EXTRA_CLASS_ID).orEmpty().ifBlank { _state.value.classId }
        val sCode = intent.getStringExtra(EXTRA_SESSION_CODE)?.takeIf { it.isNotBlank() } ?: _state.value.sessionCode
        val cast = intent.getBooleanExtra(EXTRA_CAST_TO_BOARD, _state.value.castToBoard) && !sCode.isNullOrBlank()
        _state.update {
            it.copy(
                classId = cid,
                sessionCode = sCode,
                castToBoard = cast
            )
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _state.update {
                it.copy(
                    isServiceRunning = false,
                    isListening = false,
                    isCalibratingVoice = false,
                    calibrationProgress = 0f,
                    meterError = "Mikrofon izni gerekli."
                )
            }
            stopForegroundCompat()
            stopSelf()
            return false
        }

        startForegroundMicrophoneNotification()
        return true
    }

    private fun startForegroundMicrophoneNotification() {
        val notification = buildNotification(_state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        try {
            val existing = wakeLock
            if (existing != null && existing.isHeld) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Biriz:SilenceBarometerWakeLock").apply {
                setReferenceCounted(false)
                acquire(WAKE_LOCK_TIMEOUT_MS)
            }
            wakeLock = lock
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire wake lock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    private fun beginActiveMeasurement() {
        stopLoopsOnly()
        acquireWakeLock()

        _state.update {
            it.copy(
                isServiceRunning = true,
                isListening = true,
                meterError = null
            )
        }

        val session = SilenceBarometerEngine.LiveSession(serviceScope)
        liveSession = session
        session.start(
            onReading = { _, _ ->
                // Kalibrasyon ofseti uygulanan gerçek zamanlı çıktı onRawSample üzerinden güncellenir
            },
            onError = { err ->
                calibrationJob?.cancel()
                calibrationJob = null
                _state.update { cur ->
                    cur.copy(
                        isListening = false,
                        isServiceRunning = false,
                        isCalibratingVoice = false,
                        calibrationProgress = 0f,
                        meterError = err
                    )
                }
                stopLoopsOnly()
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
            },
            onRawSample = { rawDb, smoothedRawDb ->
                lastSmoothedRawDb = smoothedRawDb
                val curState = _state.value
                if (curState.isCalibratingVoice) {
                    synchronized(calibrationSamples) {
                        calibrationSamples.add(rawDb)
                    }
                }
                val (lvl, db) = SilenceBarometerEngine.applyDbCalibration(
                    rawDb = smoothedRawDb,
                    calibrationOffsetDb = curState.calibrationOffsetDb
                )
                _state.update { cur ->
                    if (!cur.isListening) cur else cur.copy(noiseLevel = lvl, decibels = db)
                }
            }
        )

        // Monotonik zamanlı Sakin Kalma Sayacı + Bildirim Yenileyici (ekran kapalıyken de kesintisiz çalışır)
        timerJob = serviceScope.launch {
            var lastTickElapsedMs = SystemClock.elapsedRealtime()
            var calmCarryMs = 0L

            while (isActive && _state.value.isListening) {
                delay(500L)
                val nowElapsed = SystemClock.elapsedRealtime()
                val deltaMs = (nowElapsed - lastTickElapsedMs).coerceAtLeast(0L)
                lastTickElapsedMs = nowElapsed

                val snapshot = _state.value
                if (!snapshot.isListening) break

                val zoneNow = snapshot.currentZone
                val (addSeconds, nextCarry) = SilenceBarometerEngine.accumulateCalmMillis(
                    isCalmZone = !snapshot.isCalibratingVoice && zoneNow == SilenceBarometerEngine.SilenceZone.CALM,
                    deltaMs = deltaMs,
                    carryMs = calmCarryMs
                )
                calmCarryMs = nextCarry

                if (addSeconds > 0) {
                    _state.update { cur ->
                        val nextCalm = (cur.calmSeconds + addSeconds).coerceAtMost(cur.targetSeconds)
                        cur.copy(calmSeconds = nextCalm)
                    }
                }

                val updated = _state.value
                if (updated.calmSeconds >= updated.targetSeconds) {
                    completeGoalAndPause()
                    break
                }

                val nowWall = System.currentTimeMillis()
                if (updated.currentZone.id != lastNotificationZoneId || nowWall - lastNotificationUpdateMs >= 2000L) {
                    lastNotificationZoneId = updated.currentZone.id
                    lastNotificationUpdateMs = nowWall
                    refreshNotification(updated)
                }
            }
        }

        // Akıllı Tahta Canlı Yayını (ekran kilitli olsa da tahtayı canlı günceller)
        castJob = serviceScope.launch {
            while (isActive && _state.value.isListening) {
                val cur = _state.value
                val boardConnected = !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()
                if (boardConnected && cur.castToBoard && !cur.isCalibratingVoice) {
                    val now = System.currentTimeMillis()
                    val zone = cur.currentZone
                    val prog = cur.earnedProgress
                    val shouldSend = zone.id != lastCastZoneId ||
                        lastCastListening != cur.isListening ||
                        lastCastStarAwarded != cur.starAwardedThisSession ||
                        (now - lastCastSentAtMs >= 1800L)
                    if (shouldSend) {
                        lastCastSentAtMs = now
                        lastCastZoneId = zone.id
                        lastCastListening = cur.isListening
                        lastCastStarAwarded = cur.starAwardedThisSession
                        SmartBoardHelper.castSilenceBarometerToBoard(
                            context = applicationContext,
                            classId = cur.classId,
                            sessionCode = cur.sessionCode,
                            levelPercent = cur.noiseLevel,
                            decibels = cur.decibels,
                            zone = zone,
                            calmSeconds = cur.calmSeconds,
                            targetSeconds = cur.targetSeconds,
                            isListening = cur.isListening,
                            starAwarded = cur.starAwardedThisSession,
                            rewardStars = cur.rewardStarCount,
                            earnedStars = prog.earnedStars,
                            litSegments = prog.litSegments,
                            awardedStars = cur.awardedStarCount
                        )
                    }
                }
                delay(450L)
            }
        }
    }

    private fun completeGoalAndPause() {
        calibrationJob?.cancel()
        calibrationJob = null
        calibrationSamples.clear()
        castJob?.cancel()
        castJob = null
        liveSession?.stop()
        liveSession = null
        releaseWakeLock()

        _state.update {
            it.copy(
                calmSeconds = it.targetSeconds,
                isListening = false,
                isServiceRunning = false,
                isCalibratingVoice = false,
                calibrationProgress = 0f
            )
        }
        val cur = _state.value
        val prog = cur.earnedProgress
        if (cur.castToBoard && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                SmartBoardHelper.castSilenceBarometerToBoard(
                    context = applicationContext,
                    classId = cur.classId,
                    sessionCode = cur.sessionCode,
                    levelPercent = cur.noiseLevel,
                    decibels = cur.decibels,
                    zone = SilenceBarometerEngine.SilenceZone.CALM,
                    calmSeconds = cur.calmSeconds,
                    targetSeconds = cur.targetSeconds,
                    isListening = false,
                    starAwarded = cur.starAwardedThisSession,
                    rewardStars = cur.rewardStarCount,
                    earnedStars = prog.earnedStars,
                    litSegments = prog.litSegments,
                    awardedStars = cur.awardedStarCount
                )
            }
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun beginVoiceCalibrationWindow() {
        calibrationJob?.cancel()
        synchronized(calibrationSamples) {
            calibrationSamples.clear()
        }
        _state.update {
            it.copy(
                isCalibratingVoice = true,
                calibrationProgress = 0f,
                lastCalibrationNote = null
            )
        }

        calibrationJob = serviceScope.launch {
            val steps = 30
            val stepMs = CALIBRATION_DURATION_MS / steps
            for (step in 1..steps) {
                delay(stepMs)
                if (!isActive || !_state.value.isCalibratingVoice) return@launch
                _state.update { it.copy(calibrationProgress = (step.toFloat() / steps.toFloat()).coerceIn(0f, 1f)) }
            }

            val samplesSnapshot = synchronized(calibrationSamples) { calibrationSamples.toList() }
            calibrationSamples.clear()

            val currentThreshold = _state.value.calmThresholdPercent
            val res = SilenceBarometerEngine.calibrateFromTeacherVoiceSamples(
                rawDbSamples = samplesSnapshot,
                currentThresholdPercent = currentThreshold
            )
            val thresholdDb = SilenceBarometerEngine.thresholdPercentToDb(res.recommendedThresholdPercent)
            val note = "Sesinize göre kalibre edildi (${formatSignedDb(res.offsetDb)} • Sakin sınırı ≤ $thresholdDb dB)"

            _state.update { cur ->
                val (pct, db) = SilenceBarometerEngine.applyDbCalibration(lastSmoothedRawDb, res.offsetDb)
                cur.copy(
                    calibrationOffsetDb = res.offsetDb,
                    calmThresholdPercent = res.recommendedThresholdPercent,
                    noiseLevel = pct,
                    decibels = db,
                    isCalibratingVoice = false,
                    calibrationProgress = 0f,
                    lastCalibrationNote = note
                )
            }
            savePreferences(applicationContext)
            refreshNotification(_state.value)
        }
    }

    private fun pauseActiveMeasurement() {
        calibrationJob?.cancel()
        calibrationJob = null
        calibrationSamples.clear()
        stopLoopsOnly()
        releaseWakeLock()
        _state.update {
            it.copy(
                isListening = false,
                isServiceRunning = false,
                isCalibratingVoice = false,
                calibrationProgress = 0f
            )
        }
        val cur = _state.value
        val prog = cur.earnedProgress
        if (cur.castToBoard && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                SmartBoardHelper.castSilenceBarometerToBoard(
                    context = applicationContext,
                    classId = cur.classId,
                    sessionCode = cur.sessionCode,
                    levelPercent = cur.noiseLevel,
                    decibels = cur.decibels,
                    zone = cur.currentZone,
                    calmSeconds = cur.calmSeconds,
                    targetSeconds = cur.targetSeconds,
                    isListening = false,
                    starAwarded = cur.starAwardedThisSession,
                    rewardStars = cur.rewardStarCount,
                    earnedStars = prog.earnedStars,
                    litSegments = prog.litSegments,
                    awardedStars = cur.awardedStarCount
                )
            }
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun shutdownAll(stopBoardCast: Boolean) {
        val cur = _state.value
        calibrationJob?.cancel()
        calibrationJob = null
        calibrationSamples.clear()
        stopLoopsOnly()
        releaseWakeLock()
        if (stopBoardCast && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
            SmartBoardHelper.stopBoardCast(applicationContext, cur.classId, cur.sessionCode)
        }
        _state.update {
            BarometerState(
                calmThresholdPercent = it.calmThresholdPercent,
                calibrationOffsetDb = it.calibrationOffsetDb,
                lastCalibrationNote = it.lastCalibrationNote,
                targetMinutes = it.targetMinutes,
                rewardStarCount = it.rewardStarCount,
                castToBoard = savedCastPref ?: it.castToBoard,
                classId = it.classId,
                sessionCode = it.sessionCode
            )
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun stopLoopsOnly() {
        timerJob?.cancel()
        timerJob = null
        castJob?.cancel()
        castJob = null
        liveSession?.stop()
        liveSession = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sınıf Sessizlik Barometresi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ekran kilitliyken sınıf sessizlik ölçümünü canlı tutar"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(st: BarometerState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseIntent = Intent(this, SilenceBarometerService::class.java).apply {
            action = ACTION_PAUSE_LISTENING
        }
        val pausePending = PendingIntent.getService(
            this,
            1,
            pauseIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, SilenceBarometerService::class.java).apply {
            action = ACTION_STOP_SESSION
            putExtra(EXTRA_STOP_BOARD_CAST, true)
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val zone = st.currentZone
        val calmMin = st.calmSeconds / 60
        val calmSec = st.calmSeconds % 60
        val timeText = String.format("%02d:%02d / %02d:00", calmMin, calmSec, st.targetMinutes)
        val boardHint = if (st.castToBoard && !st.sessionCode.isNullOrBlank()) " • Tahtada canlı" else ""
        val titleText = if (st.isCalibratingVoice) {
            "🎙️ Ses Kalibrasyonu Yapılıyor…"
        } else {
            "${zone.emoji} Sessizlik Barometresi: ${zone.label}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_biriz_emblem)
            .setContentTitle(titleText)
            .setContentText("Ses: %${st.noiseLevel} (~${st.decibels} dB) • Sakin: $timeText$boardHint")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "⏸️ Duraklat", pausePending)
            .addAction(0, "⏹️ Bitir", stopPending)
            .build()
    }

    private fun refreshNotification(st: BarometerState) {
        try {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.notify(NOTIFICATION_ID, buildNotification(st))
        } catch (_: Exception) {}
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        calibrationJob?.cancel()
        calibrationJob = null
        stopLoopsOnly()
        releaseWakeLock()
        _state.update {
            it.copy(
                isServiceRunning = false,
                isListening = false,
                isCalibratingVoice = false,
                calibrationProgress = 0f
            )
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
