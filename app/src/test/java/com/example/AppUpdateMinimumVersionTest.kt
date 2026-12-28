package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.AppUpdateManager
import com.example.util.UpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateMinimumVersionTest {

    @Test
    fun formatVersionNameFromCode_matchesGradleBuildFormula() {
        assertEquals("1.0.85", AppUpdateManager.formatVersionNameFromCode(1085))
        assertEquals("1.01.00", AppUpdateManager.formatVersionNameFromCode(1100))
        assertEquals("1.02.30", AppUpdateManager.formatVersionNameFromCode(1230))
        assertEquals("1.10.05", AppUpdateManager.formatVersionNameFromCode(2005))
    }

    @Test
    fun isBelowMinimumVersion_enforcesStrictlyBelowMinimumByCodeAndName() {
        // Below 1.02.30 (1230) -> forced
        assertTrue(AppUpdateManager.isBelowMinimumVersion("1.02.29", 1229, "1.02.30", 1230))
        assertTrue(AppUpdateManager.isBelowMinimumVersion("1.0.85", 1085, "1.02.30", 1230))

        // At or above 1.02.30 (1230) -> allowed (not forced)
        assertFalse(AppUpdateManager.isBelowMinimumVersion("1.02.30", 1230, "1.02.30", 1230))
        assertFalse(AppUpdateManager.isBelowMinimumVersion("1.02.34", 1234, "1.02.30", 1230))

        // When only minSupportedVersionName is specified (e.g. "v1.02.30")
        assertTrue(AppUpdateManager.isBelowMinimumVersion("1.02.29", 1229, "v1.02.30", 0))
        assertFalse(AppUpdateManager.isBelowMinimumVersion("1.02.30", 1230, "v1.02.30", 0))
    }

    @Test
    fun updateInfo_withMinSupportedVersionNameOrCode_gatesOnlyOlderDevices() {
        val belowMin = UpdateInfo(
            isUpdateAvailable = true,
            currentVersionName = "1.02.25",
            currentVersionCode = 1225,
            latestVersionName = "1.02.40",
            latestVersionCode = 1240,
            downloadUrl = "https://github.com/CHNZL/biriz/releases/download/v1.02.40/Biriz.apk",
            releaseNotes = "> ⚠️ **Alt Sürüm Desteği:** `v1.02.30` altındaki sürümleri kullanan cihazların uygulamaya devam edebilmesi için güncellemesi gereklidir.",
            isMandatory = false,
            minSupportedVersionCode = 1230,
            minSupportedVersionName = "1.02.30"
        )
        assertTrue(belowMin.isMandatoryUpdate())
        assertEquals("v1.02.30", belowMin.effectiveMinSupportedLabel())
        // Ensure release notes callout alone does NOT trigger global mandatory detection on newer versions
        assertFalse(AppUpdateManager.detectMandatoryUpdate(belowMin.releaseTitle, belowMin.releaseNotes))

        val atMin = belowMin.copy(currentVersionName = "1.02.30", currentVersionCode = 1230)
        assertFalse(atMin.isMandatoryUpdate())

        val aboveMin = belowMin.copy(currentVersionName = "1.02.35", currentVersionCode = 1235)
        assertFalse(aboveMin.isMandatoryUpdate())

        // Latest release itself is never forced even if minSupportedVersionCode == latestVersionCode
        val onLatest = belowMin.copy(
            isUpdateAvailable = false,
            currentVersionName = "1.02.40",
            currentVersionCode = 1240,
            minSupportedVersionCode = 1240,
            minSupportedVersionName = "1.02.40"
        )
        assertFalse(onLatest.isMandatoryUpdate())
    }

    @Test
    fun parsePolicyMetadataFromNotes_extractsMinVersionAndStripsCommentFromBullets() {
        val notes = """
            ### 🚀 BİRİZ v1.02.40 — Mini Sınav ve Kota Güncellemesi
            > ⚠️ **Alt Sürüm Desteği:** `v1.02.30` altındaki sürümleri kullanan cihazların uygulamaya devam edebilmesi için güncellemesi gereklidir.

            #### ✨ Bu Sürümde Neler Değişti?
            - **Mini Sınav:** Art arda sıralı karma mini sınav desteği eklendi.

            <!-- biriz-update-policy:{"mandatory":false,"minSupportedVersionCode":1230,"minSupportedVersionName":"1.02.30","mandatoryReason":"v1.02.30 altındaki sürümler desteklenmemektedir."} -->
        """.trimIndent()

        val meta = AppUpdateManager.parsePolicyMetadataFromNotes(notes)
        assertFalse(meta.mandatory)
        assertEquals(1230, meta.minSupportedVersionCode)
        assertEquals("1.02.30", meta.minSupportedVersionName)
        assertEquals("v1.02.30 altındaki sürümler desteklenmemektedir.", meta.mandatoryReason)

        val parsedItems = AppUpdateManager.parseReleaseNotes(notes)
        assertEquals(1, parsedItems.size)
        assertEquals("Mini Sınav", parsedItems[0].title)
        assertFalse(parsedItems.any { it.summary.contains("biriz-update-policy") || it.title.contains("Alt Sürüm") })
    }

    @Test
    fun mandatoryPolicyCache_persistsAndRestoresFallbackSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppUpdateManager.clearMandatoryPolicyCache(context)

        val forced = UpdateInfo(
            isUpdateAvailable = true,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            latestVersionName = "9.99.99",
            latestVersionCode = 99999,
            downloadUrl = "https://github.com/CHNZL/biriz/releases/download/v9.99.99/Biriz.apk",
            releaseNotes = "Alt sürüm kilidi testi",
            isMandatory = false,
            minSupportedVersionCode = BuildConfig.VERSION_CODE + 10,
            minSupportedVersionName = "1.02.30",
            mandatoryReason = "v1.02.30 altı desteklenmiyor"
        )
        // Preview builds guard against self-locking; verify explicit helper call behavior cleanly
        if (AppUpdateManager.isPreviewBuild()) {
            AppUpdateManager.persistMandatoryPolicyIfNeeded(context, forced)
            assertNull(AppUpdateManager.loadCachedMandatoryFallback(context))
        } else {
            AppUpdateManager.persistMandatoryPolicyIfNeeded(context, forced)
            val restored = AppUpdateManager.loadCachedMandatoryFallback(context)
            assertNotNull(restored)
            assertTrue(restored!!.isMandatoryUpdate())
            assertEquals("v1.02.30", restored.effectiveMinSupportedLabel())
        }
    }
}
