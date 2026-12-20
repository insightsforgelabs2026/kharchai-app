package com.insightsforgelabs.kharchai

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Source-level hygiene test: the safe flavor's main/AndroidManifest.xml must not
 * contain SMS or INTERNET permissions. Those live exclusively in fullSms/AndroidManifest.xml.
 */
class ManifestHygieneTest {

    @Test
    fun `main AndroidManifest contains no READ_SMS permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        if ("android.permission.READ_SMS" in manifest) {
            fail("main/AndroidManifest.xml must not declare READ_SMS — move it to src/fullSms/AndroidManifest.xml")
        }
    }

    @Test
    fun `main AndroidManifest contains no INTERNET permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        if ("android.permission.INTERNET" in manifest) {
            fail("main/AndroidManifest.xml must not declare INTERNET — move it to src/fullSms/AndroidManifest.xml")
        }
    }

    @Test
    fun `main AndroidManifest contains no RECEIVE_SMS permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        if ("android.permission.RECEIVE_SMS" in manifest) {
            fail("main/AndroidManifest.xml must not declare RECEIVE_SMS — move it to src/fullSms/AndroidManifest.xml")
        }
    }

    @Test
    fun `fullSms AndroidManifest contains READ_SMS and INTERNET`() {
        val manifest = File("src/fullSms/AndroidManifest.xml").readText()
        if ("android.permission.READ_SMS" !in manifest) {
            fail("fullSms/AndroidManifest.xml must declare READ_SMS")
        }
        if ("android.permission.INTERNET" !in manifest) {
            fail("fullSms/AndroidManifest.xml must declare INTERNET")
        }
        if ("android.permission.RECEIVE_SMS" !in manifest) {
            fail("fullSms/AndroidManifest.xml must declare RECEIVE_SMS")
        }
        if ("android.permission.REQUEST_INSTALL_PACKAGES" !in manifest) {
            fail("fullSms/AndroidManifest.xml must allow in-app APK updates")
        }
    }

    @Test
    fun `fullSms AndroidManifest receives download completion after process death`() {
        val manifest = File("src/fullSms/AndroidManifest.xml").readText()
        if (".domain.UpdateDownloadReceiver" !in manifest) {
            fail("fullSms/AndroidManifest.xml must register UpdateDownloadReceiver")
        }
        if ("android.intent.action.DOWNLOAD_COMPLETE" !in manifest) {
            fail("UpdateDownloadReceiver must handle DOWNLOAD_COMPLETE")
        }
    }
}
