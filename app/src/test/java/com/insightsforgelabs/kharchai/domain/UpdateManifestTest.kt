package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateManifestTest {
    private val manifest = UpdateManifest(
        versionName = "0.2.1-friends-safe",
        versionCode = 25,
        apkUrl = "https://example.test/safe.apk",
        fullSmsVersionName = "0.2.1-friends",
        fullSmsVersionCode = 25,
        fullSmsApkUrl = "https://example.test/full.apk"
    )

    @Test
    fun `safe build selects only safe artifact`() {
        assertEquals(
            LatestInfo("0.2.1-friends-safe", 25, "https://example.test/safe.apk"),
            manifest.select(fullSms = false)
        )
    }

    @Test
    fun `fullSms build selects only fullSms artifact`() {
        assertEquals(
            LatestInfo("0.2.1-friends", 25, "https://example.test/full.apk"),
            manifest.select(fullSms = true)
        )
    }

    @Test
    fun `fullSms never falls back to safe artifact`() {
        val safeOnly = UpdateManifest("safe", 99, "https://example.test/safe.apk")
        assertNull(safeOnly.select(fullSms = true))
    }
}
