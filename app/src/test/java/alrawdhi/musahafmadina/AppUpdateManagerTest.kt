package alrawdhi.musahafmadina

import alrawdhi.musahafmadina.audio.AudioStorageManager
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.SurahInfo
import alrawdhi.musahafmadina.update.AppUpdateManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateManagerTest {

    @Test
    fun semanticVersionComparisonHandlesTagsAndBuilds() {
        assertTrue(AppUpdateManager.isRemoteVersionNewer("v1.0.2", 3, "1.0.1", 2))
        assertTrue(AppUpdateManager.isRemoteVersionNewer("1.1.0", 0, "1.0.1", 2))
        assertTrue(AppUpdateManager.isRemoteVersionNewer("1.0.1", 3, "1.0.1", 2))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("v1.0.1", 2, "1.0.1", 2))
        assertFalse(AppUpdateManager.isRemoteVersionNewer("1.0.0", 1, "1.0.1", 2))
    }

    @Test
    fun trustedHttpsUrlEnforcesHttpsAndKnownHosts() {
        assertTrue(
            AppUpdateManager.isTrustedHttpsUrl(
                "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/download/v1.0.1/MushafAlMadinahHD-v1.0.1-release.apk"
            )
        )
        assertTrue(
            AppUpdateManager.isTrustedHttpsUrl(
                "https://quran-madinah-site.vercel.app/api/release-info?edition=hd"
            )
        )
        assertTrue(AppUpdateManager.isTrustedHttpsUrl("https://files.manuscdn.com/user_upload_by_module/app.apk"))
        assertFalse(AppUpdateManager.isTrustedHttpsUrl("http://github.com/tareqalrawdhi-pixel/release.apk"))
        assertFalse(AppUpdateManager.isTrustedHttpsUrl("https://evil.example.com/fake.apk"))
    }

    @Test
    fun parsesHdGithubAndVercelPayloadsAndRejectsCompanionPayloads() {
        val hdGithubPayload = """
            {
              "tag_name": "v1.0.2",
              "html_url": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/tag/v1.0.2",
              "body": "تحسينات الصوتيات والأوفلاين لنسخة HD",
              "assets": [
                {
                  "name": "MushafAlMadinahHD-v1.0.2-release.apk",
                  "browser_download_url": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/download/v1.0.2/MushafAlMadinahHD-v1.0.2-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedGithub = AppUpdateManager.parseReleaseInfoJson(hdGithubPayload)
        assertNotNull(parsedGithub)
        assertEquals("1.0.2", parsedGithub?.versionName)
        assertEquals("تحسينات الصوتيات والأوفلاين لنسخة HD", parsedGithub?.releaseNotes)
        assertTrue(parsedGithub?.apkUrl?.contains("mushaf-almadinah-hd-android") == true)

        val vercelNestedPayload = """
            {
              "applicationId": "alrawdhi.musahafmadina",
              "version": "1.0.3",
              "apkUrl": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.3/MushafAlMadinah-v1.0.3-release.apk",
              "hd": {
                "applicationId": "alrawdhi.musahafmadina.hd",
                "version": "1.0.1",
                "versionCode": 2,
                "releaseNotes": "تحديث نسخة دقة HD",
                "apkUrl": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/download/v1.0.1/MushafAlMadinahHD-v1.0.1-release.apk"
              }
            }
        """.trimIndent()
        val parsedNested = AppUpdateManager.parseReleaseInfoJson(vercelNestedPayload)
        assertNotNull(parsedNested)
        assertEquals("1.0.1", parsedNested?.versionName)
        assertEquals(2, parsedNested?.versionCode)
        assertEquals("تحديث نسخة دقة HD", parsedNested?.releaseNotes)
        assertTrue(parsedNested?.apkUrl?.endsWith("MushafAlMadinahHD-v1.0.1-release.apk") == true)

        val legacyCompanionOnlyPayload = """
            {
              "applicationId": "alrawdhi.musahafmadina",
              "version": "1.0.9",
              "versionCode": 10,
              "apkUrl": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.9/MushafAlMadinah-v1.0.9-release.apk"
            }
        """.trimIndent()
        assertNull(AppUpdateManager.parseReleaseInfoJson(legacyCompanionOnlyPayload))

        val untrustedApkPayload = """
            {
              "version": "1.0.2",
              "versionCode": 3,
              "apkUrl": "https://untrusted.host/evil.apk",
              "sha256": "b4720424c9c61ff519570982548fe23fa1eb2f1d8035829b7c4646d8433846c3"
            }
        """.trimIndent()
        val parsedUntrusted = AppUpdateManager.parseReleaseInfoJson(untrustedApkPayload)
        assertNotNull(parsedUntrusted)
        assertNull(parsedUntrusted?.apkUrl)
        assertEquals(3, parsedUntrusted?.versionCode)
    }

    @Test
    fun parsesCompanionVercelAndGithubPayloads() {
        val liveVercelCompanionPayload = """
            {
              "tagName": "v1.0.3",
              "releaseName": "مصحف المدينة المنورة v1.0.3",
              "apkReady": true,
              "apkDownloadUrl": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.3/MushafAlMadinah-v1.0.3-release.apk",
              "releasesPageUrl": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases"
            }
        """.trimIndent()
        val parsedVercel = AppUpdateManager.parseCompanionReleaseInfoJson(liveVercelCompanionPayload)
        assertNotNull(parsedVercel)
        assertEquals("1.0.3", parsedVercel?.versionName)
        assertEquals(
            "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.3/MushafAlMadinah-v1.0.3-release.apk",
            parsedVercel?.apkUrl
        )
        assertEquals("مصحف المدينة المنورة v1.0.3", parsedVercel?.releaseNotes)

        val githubCompanionPayload = """
            {
              "tag_name": "v1.0.4",
              "html_url": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/tag/v1.0.4",
              "body": "تحديث جديد للنسخة",
              "assets": [
                {
                  "name": "MushafAlMadinah-v1.0.4-release.apk",
                  "browser_download_url": "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.4/MushafAlMadinah-v1.0.4-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedGithub = AppUpdateManager.parseCompanionReleaseInfoJson(githubCompanionPayload)
        assertNotNull(parsedGithub)
        assertEquals("1.0.4", parsedGithub?.versionName)
        assertEquals(
            "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.4/MushafAlMadinah-v1.0.4-release.apk",
            parsedGithub?.apkUrl
        )
    }

    @Test
    fun audioStorageModeLegacyMigrationAndRecoveryWork() {
        runBlocking {
        assertEquals(AudioStorageMode.APP_INTERNAL, AudioStorageMode.fromStoredName("INTERNAL"))
        assertEquals(AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL, AudioStorageMode.fromStoredName("CUSTOM_SAF"))
        assertEquals(AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL, AudioStorageMode.fromStoredName("EXTERNAL_APP"))
        assertEquals(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL, AudioStorageMode.fromStoredName("DEVICE_DOWNLOADS_INTERNAL"))
        assertEquals(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL, AudioStorageMode.fromStoredName(null))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val storageManager = AudioStorageManager(context)
        val dummyMp3 = ByteArray(1024) { 0x42 }

        // Save all 4 ayahs of Surah Al-Ikhlas (112) in APP_INTERNAL
        for (ayah in 1..4) {
            val saved = storageManager.saveAyahAudio(
                mode = AudioStorageMode.APP_INTERNAL,
                internalTreeUri = "",
                externalTreeUri = "",
                reciterId = "alafasy",
                surah = 112,
                ayah = ayah,
                bytes = dummyMp3
            )
            assertTrue(saved)
        }

        // Verify scanAndRecoverSavedAudio rebuilds the entity even with empty Room DB
        val surahs = listOf(SurahInfo(number = 112, name = "سُورَةُ ٱلْإِخْلَاصِ", isMeccan = true, ayahCount = 4, startPage = 604))
        val scanResult = storageManager.scanAndRecoverSavedAudio(
            internalTreeUri = "",
            externalTreeUri = "",
            allSurahs = surahs
        )
        assertEquals(1, scanResult.recoveredDownloads.size)
        val recovered = scanResult.recoveredDownloads.first()
        assertEquals("alafasy", recovered.reciterId)
        assertEquals(112, recovered.surahNumber)
        assertEquals(4, recovered.ayahCount)
        assertEquals(4096L, recovered.totalBytes)

        // Cleanup test audio files
        File(context.filesDir, "audio").deleteRecursively()
        }
    }
}
