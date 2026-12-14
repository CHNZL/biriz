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

/**
 * Telefon ekranı kilitlendiğinde veya uygulama arka plana alındığında dahi
 * Sınıf Sessizlik Barometresi mikrofon ölçümünü, sakin kalma sayacını ve
 * Akıllı Tahta canlı yayınını kesintisiz sürdüren Ön Plan Servisi (`foregroundServiceType="microphone"`).
 */
class SilenceBarometerService : Service() {

    data class BarometerState(
        val isServiceRunning: Boolean = false,
        val isListening: Boolean = false,
        val noiseLevel: Int = 16,
        val decibels: Int = 38,
        val meterError: String? = null,
        val sensitivity: SilenceBarometerEngine.SensitivityPreset = SilenceBarometerEngine.SensitivityPreset.NORMAL,
        val targetMinutes: Int = 10,
        val calmSeconds: Int = 0,
        val starAwardedThisSession: Boolean = false,
        val castToBoard: Boolean = false,
        val classId: String = "",
        val sessionCode: String? = null
    ) {
        val currentZone: SilenceBarometerEngine.SilenceZone
            get() = SilenceBarometerEngine.classifyZone(noiseLevel, sensitivity.calmThreshold)

        val targetSeconds: Int
            get() = (targetMinutes * 60).coerceAtLeast(60)
    }

    companion object {
        private const val TAG = "SilenceBarometerSvc"
        private const val CHANNEL_ID = "biriz_silence_barometer_channel"
        private const val NOTIFICATION_ID = 4402
        private const val WAKE_LOCK_TIMEOUT_MS = 2 * 60 * 60_000L // Azami 2 saat emniyet sınırı

        private const val ACTION_START_LISTENING = "com.example.action.SILENCE_BAROMETER_START"
        private const val ACTION_PAUSE_LISTENING = "com.example.action.SILENCE_BAROMETER_PAUSE"
        private const val ACTION_STOP_SESSION = "com.example.action.SILENCE_BAROMETER_STOP"

        private const val EXTRA_CLASS_ID = "extra_class_id"
        private const val EXTRA_SESSION_CODE = "extra_session_code"
        private const val EXTRA_CAST_TO_BOARD = "extra_cast_to_board"
        private const val EXTRA_STOP_BOARD_CAST = "extra_stop_board_cast"

        private val _state = MutableStateFlow(BarometerState())
        val state: StateFlow<BarometerState> = _state.asStateFlow()

        fun syncBoardContext(
            classId: String,
            sessionCode: String?,
            defaultCastToBoard: Boolean? = null
        ) {
            _state.update { cur ->
                val boardConnected = !sessionCode.isNullOrBlank()
                val nextCast = when {
                    !boardConnected -> false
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
                it.copy(
                    classId = classId,
                    sessionCode = sessionCode,
                    castToBoard = castToBoard && !sessionCode.isNullOrBlank(),
                    meterError = null
                )
            }

            val intent = Intent(appCtx, SilenceBarometerService::class.java).apply {
                action = ACTION_START_LISTENING
                putExtra(EXTRA_CLASS_ID, classId)
                putExtra(EXTRA_SESSION_CODE, sessionCode ?: "")
                putExtra(EXTRA_CAST_TO_BOARD, castToBoard && !sessionCode.isNullOrBlank())
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService failed, fallback startService: ${e.message}")
                runCatching { appCtx.startService(intent) }
                    .onFailure {
                        _state.update { cur ->
                            cur.copy(
                                isListening = false,
                                meterError = "Arka plan mikrofon ölçümü başlatılamadı."
                            )
                        }
                    }
            }
        }

        fun pauseListening(context: Context) {
            val appCtx = context.applicationContext ?: context
            _state.update { it.copy(isListening = false) }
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
                    sensitivity = it.sensitivity,
                    targetMinutes = it.targetMinutes,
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

        fun updateSensitivity(sensitivity: SilenceBarometerEngine.SensitivityPreset) {
            _state.update { it.copy(sensitivity = sensitivity) }
        }

        fun updateTargetMinutes(minutes: Int) {
            _state.update { it.copy(targetMinutes = minutes.coerceIn(1, 60)) }
        }

        fun updateCastToBoard(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext ?: context
            val cur = _state.value
            val boardConnected = !cur.sessionCode.isNullOrBlank()
            val nextEnabled = enabled && boardConnected
            _state.update { it.copy(castToBoard = nextEnabled) }
            if (!nextEnabled && boardConnected && cur.classId.isNotBlank()) {
                SmartBoardHelper.stopBoardCast(appCtx, cur.classId, cur.sessionCode)
            }
        }

        fun resetCounter() {
            _state.update {
                it.copy(
                    calmSeconds = 0,
                    starAwardedThisSession = false
                )
            }
        }

        fun markStarAwarded() {
            _state.update { it.copy(starAwardedThisSession = true) }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var liveSession: SilenceBarometerEngine.LiveSession? = null
    private var timerJob: Job? = null
    private var castJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var lastNotificationUpdateMs: Long = 0L
    private var lastNotificationZoneId: String = ""
    private var lastCastSentAtMs: Long = 0L
    private var lastCastZoneId: String = ""
    private var lastCastListening: Boolean? = null
    private var lastCastStarAwarded: Boolean? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LISTENING -> {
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
                            meterError = "Mikrofon izni gerekli."
                        )
                    }
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundMicrophoneNotification()
                beginActiveMeasurement()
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
            onReading = { lvl, db ->
                _state.update { cur ->
                    if (!cur.isListening) cur else cur.copy(noiseLevel = lvl, decibels = db)
                }
            },
            onError = { err ->
                _state.update { cur ->
                    cur.copy(
                        isListening = false,
                        isServiceRunning = false,
                        meterError = err
                    )
                }
                stopLoopsOnly()
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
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
                    isCalmZone = zoneNow == SilenceBarometerEngine.SilenceZone.CALM,
                    deltaMs = deltaMs,
                    carryMs = calmCarryMs
                )
                calmCarryMs = nextCarry

                if (addSeconds > 0) {
                    _state.update { cur ->
                        cur.copy(calmSeconds = cur.calmSeconds + addSeconds)
                    }
                }

                val updated = _state.value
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
                if (boardConnected && cur.castToBoard) {
                    val now = System.currentTimeMillis()
                    val zone = cur.currentZone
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
                            starAwarded = cur.starAwardedThisSession
                        )
                    }
                }
                delay(450L)
            }
        }
    }

    private fun pauseActiveMeasurement() {
        stopLoopsOnly()
        releaseWakeLock()
        _state.update {
            it.copy(
                isListening = false,
                isServiceRunning = false
            )
        }
        val cur = _state.value
        if (cur.castToBoard && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
            serviceScope.launch {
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
                    starAwarded = cur.starAwardedThisSession
                )
            }
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun shutdownAll(stopBoardCast: Boolean) {
        val cur = _state.value
        stopLoopsOnly()
        releaseWakeLock()
        if (stopBoardCast && !cur.sessionCode.isNullOrBlank() && cur.classId.isNotBlank()) {
            SmartBoardHelper.stopBoardCast(applicationContext, cur.classId, cur.sessionCode)
        }
        _state.update {
            BarometerState(
                sensitivity = it.sensitivity,
                targetMinutes = it.targetMinutes,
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

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_biriz_emblem)
            .setContentTitle("${zone.emoji} Sessizlik Barometresi: ${zone.label}")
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
        stopLoopsOnly()
        releaseWakeLock()
        _state.update { it.copy(isServiceRunning = false, isListening = false) }
        serviceScope.cancel()
        super.onDestroy()
    }
}
