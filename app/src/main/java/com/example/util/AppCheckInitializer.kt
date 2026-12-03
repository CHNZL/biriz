package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// Firebase SDK ve test ortamı sözleşme anahtarları — değiştirilmemelidir.
const val APP_CHECK_DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// Test/emülatör ortamından geçerli debug token enjekte edilip edilmediğini ayırt eder.
private const val META_PREFS_NAME = "biriz_appcheck_meta"
private const val KEY_HARNESS_TOKEN_INJECTED = "harness_debug_token_injected"

internal enum class AppCheckProviderMode {
    DEBUG_WITH_INTENT_TOKEN,
    DEBUG_REUSE_HARNESS_TOKEN,
    RECAPTCHA,
    DEBUG_FALLBACK,
    NONE
}

internal fun resolveAppCheckProviderMode(
    isDebugBuild: Boolean,
    debugTokenFromIntent: String?,
    hadHarnessTokenPreviously: Boolean,
    recaptchaSiteKey: String?
): AppCheckProviderMode {
    val hasIntentToken = !debugTokenFromIntent.isNullOrBlank()
    val hasRecaptchaKey = !recaptchaSiteKey.isNullOrBlank()

    if (isDebugBuild) {
        return when {
            hasIntentToken -> AppCheckProviderMode.DEBUG_WITH_INTENT_TOKEN
            hadHarnessTokenPreviously -> AppCheckProviderMode.DEBUG_REUSE_HARNESS_TOKEN
            // Gerçek cihazlara kurulan debug/test APK'larında launch Intent'te debug token yoktur.
            // Kayıtsız rastgele debug token HTTP 403 / App Check token hatası vereceğinden
            // provisioned reCAPTCHA Enterprise sağlayıcısı kullanılır.
            hasRecaptchaKey -> AppCheckProviderMode.RECAPTCHA
            else -> AppCheckProviderMode.DEBUG_FALLBACK
        }
    }

    return if (hasRecaptchaKey) AppCheckProviderMode.RECAPTCHA else AppCheckProviderMode.NONE
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) return null
    return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}

@Volatile
private var installedProviderMode: AppCheckProviderMode? = null

@Volatile
private var lastRecaptchaKeyPresent: Boolean = false

@Volatile
private var lastDebuggableFlag: Boolean = BuildConfig.DEBUG

fun getAppCheckDiagnosticSummary(): String {
    val modeName = installedProviderMode?.name ?: "UNINITIALIZED"
    val keyStatus = if (lastRecaptchaKeyPresent) "ok" else "missing"
    return "mod=$modeName, debuggable=$lastDebuggableFlag, key=$keyStatus"
}

/**
 * Firebase AI Logic çağrıları için zorunlu App Check yapılandırması.
 * MainActivity.onCreate() içinde setContent, ViewModel ve tüm Firebase işlemlerinden ÖNCE çağrılır.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val debugToken = intent?.getStringExtra(APP_CHECK_DEBUG_TOKEN_EXTRA)?.trim()
        val recaptchaSiteKey = resolveRecaptchaSiteKey(context)
        val isAppDebuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        lastRecaptchaKeyPresent = !recaptchaSiteKey.isNullOrBlank()
        lastDebuggableFlag = isAppDebuggable

        val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
        val hadHarnessToken = metaPrefs.getBoolean(KEY_HARNESS_TOKEN_INJECTED, false)

        val targetMode = resolveAppCheckProviderMode(
            isDebugBuild = BuildConfig.DEBUG,
            debugTokenFromIntent = debugToken,
            hadHarnessTokenPreviously = hadHarnessToken,
            recaptchaSiteKey = recaptchaSiteKey
        )

        // Kamera/galeri dönüşünde Activity yeniden oluştuğunda aynı sağlayıcıyı tekrar kurup
        // fazladan token isteği tetiklemeyi önle (yeni Intent debug token gelirse her zaman güncelle).
        if (targetMode != AppCheckProviderMode.DEBUG_WITH_INTENT_TOKEN && installedProviderMode == targetMode) {
            return
        }

        when (targetMode) {
            AppCheckProviderMode.DEBUG_WITH_INTENT_TOKEN -> {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // KRİTİK: DebugAppCheckProviderFactory okumadan önce senkron yazım için commit() kullanılır.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_HARNESS_TOKEN_INJECTED, true)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderMode = targetMode
                Log.d(TAG, "App Check debug secret configured from Intent; DebugAppCheckProviderFactory installed.")
            }

            AppCheckProviderMode.DEBUG_REUSE_HARNESS_TOKEN -> {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderMode = targetMode
                Log.d(TAG, "Reusing persisted harness debug token; DebugAppCheckProviderFactory installed.")
            }

            AppCheckProviderMode.RECAPTCHA -> {
                val siteKey = recaptchaSiteKey ?: return
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                installedProviderMode = targetMode
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (debuggable=$isAppDebuggable).")
            }

            AppCheckProviderMode.DEBUG_FALLBACK -> {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderMode = targetMode
                Log.w(TAG, "No debug token and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            }

            AppCheckProviderMode.NONE -> {
                Log.e(TAG, "recaptcha_site_key string resource is missing or blank.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
