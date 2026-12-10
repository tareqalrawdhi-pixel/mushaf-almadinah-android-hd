package alrawdhi.musahafmadina.update

import alrawdhi.musahafmadina.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkUrl: String?,
    val alternateApkUrl: String?,
    val releasePageUrl: String,
    val sha256: String?,
    val publishedAt: String?
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : AppUpdateUiState
    data class UpdateAvailable(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val release: AppReleaseInfo
    ) : AppUpdateUiState

    data class Error(val message: String) : AppUpdateUiState
}

class AppUpdateManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(): AppUpdateUiState = withContext(Dispatchers.IO) {
        val currentName = BuildConfig.VERSION_NAME
        val currentCode = BuildConfig.VERSION_CODE

        val primaryResult = fetchReleaseFromEndpoint(PRIMARY_RELEASE_INFO_URL)
        val fallbackResult = if (primaryResult == null || primaryResult.apkUrl.isNullOrBlank()) {
            fetchReleaseFromGithub()
        } else {
            null
        }

        val resolved = mergeReleaseInfo(primaryResult, fallbackResult)
            ?: return@withContext AppUpdateUiState.Error(
                "تعذر الوصول إلى تحديثات نسخة HD حالياً. تأكد من الاتصال بالإنترنت أو راجع صفحة الإصدارات الرسمية."
            )

        val isNewer = isRemoteVersionNewer(
            remoteVersionName = resolved.versionName,
            remoteVersionCode = resolved.versionCode,
            localVersionName = currentName,
            localVersionCode = currentCode
        )

        if (isNewer) {
            AppUpdateUiState.UpdateAvailable(
                currentVersionName = currentName,
                currentVersionCode = currentCode,
                release = resolved
            )
        } else {
            AppUpdateUiState.UpToDate(
                currentVersionName = currentName,
                currentVersionCode = currentCode
            )
        }
    }

    suspend fun fetchCompanionRelease(): AppReleaseInfo? = withContext(Dispatchers.IO) {
        val fromVercel = runCatching {
            if (!isTrustedHttpsUrl(COMPANION_RELEASE_INFO_URL)) return@runCatching null
            val request = Request.Builder()
                .url(COMPANION_RELEASE_INFO_URL)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return@runCatching null
                parseCompanionReleaseInfoJson(body)
            }
        }.getOrNull()

        if (fromVercel != null && isTrustedHttpsUrl(fromVercel.apkUrl)) {
            return@withContext fromVercel
        }

        val fromGithub = runCatching {
            if (!isTrustedHttpsUrl(COMPANION_GITHUB_LATEST_RELEASE_API)) return@runCatching null
            val request = Request.Builder()
                .url(COMPANION_GITHUB_LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return@runCatching null
                parseCompanionReleaseInfoJson(body)
            }
        }.getOrNull()

        fromGithub ?: fromVercel
    }

    private fun fetchReleaseFromEndpoint(url: String): AppReleaseInfo? {
        if (!isTrustedHttpsUrl(url)) return null
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return@runCatching null
                parseReleaseInfoJson(body)
            }
        }.getOrNull()
    }

    private fun fetchReleaseFromGithub(): AppReleaseInfo? {
        if (!isTrustedHttpsUrl(GITHUB_LATEST_RELEASE_API)) return null
        return runCatching {
            val request = Request.Builder()
                .url(GITHUB_LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return@runCatching null
                parseReleaseInfoJson(body)
            }
        }.getOrNull()
    }

    private fun mergeReleaseInfo(
        primary: AppReleaseInfo?,
        fallback: AppReleaseInfo?
    ): AppReleaseInfo? {
        if (primary == null) return fallback
        if (fallback == null) return primary
        val cmp = compareSemanticVersions(fallback.versionName, primary.versionName)
        if (cmp > 0) return fallback
        return primary.copy(
            apkUrl = primary.apkUrl ?: fallback.apkUrl,
            alternateApkUrl = primary.alternateApkUrl ?: fallback.alternateApkUrl,
            releaseNotes = primary.releaseNotes.ifBlank { fallback.releaseNotes },
            sha256 = primary.sha256 ?: fallback.sha256,
            publishedAt = primary.publishedAt ?: fallback.publishedAt
        )
    }

    companion object {
        const val EDITION_ID = "hd"
        const val EXPECTED_APPLICATION_ID = "alrawdhi.musahafmadina.hd"

        const val OFFICIAL_SITE_URL = "https://quran-madinah-site.vercel.app/"
        const val PRIMARY_RELEASE_INFO_URL = "https://quran-madinah-site.vercel.app/api/release-info?edition=hd"
        const val GITHUB_LATEST_RELEASE_API =
            "https://api.github.com/repos/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/latest"
        const val GITHUB_RELEASES_PAGE_URL =
            "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases"

        // Companion edition ("القرآن الكريم ـ المدينة المنورة") download references
        const val COMPANION_APP_TITLE = "القرآن الكريم ـ المدينة المنورة"
        const val COMPANION_RELEASE_INFO_URL = "https://quran-madinah-site.vercel.app/api/release-info"
        const val COMPANION_GITHUB_LATEST_RELEASE_API =
            "https://api.github.com/repos/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/latest"
        const val COMPANION_SITE_URL = "https://quran-madinah-site.vercel.app/"
        const val COMPANION_RELEASES_URL =
            "https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases"

        private val TRUSTED_HOSTS = setOf(
            "quran-madinah-site.vercel.app",
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "files.manuscdn.com"
        )

        fun isTrustedHttpsUrl(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            val host = trimmed
                .removePrefix("https://")
                .removePrefix("HTTPS://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
                .lowercase(Locale.US)
            return host in TRUSTED_HOSTS || host.endsWith(".githubusercontent.com")
        }

        fun parseReleaseInfoJson(rawJson: String): AppReleaseInfo? {
            return runCatching {
                val root = JSONObject(rawJson)
                val hdBlock = listOf("hd", "androidHd", "hdEdition")
                    .firstNotNullOfOrNull { key -> root.optJSONObject(key) }
                val targetObj = hdBlock ?: listOf("android", "latest", "release", "data")
                    .firstNotNullOfOrNull { key -> root.optJSONObject(key) }
                    ?: root

                // Reject legacy companion payload when checking for HD updates
                val payloadAppId = firstNonBlankString(targetObj, "applicationId", "packageId")
                    .ifBlank { firstNonBlankString(root, "applicationId", "packageId") }
                if (payloadAppId.isNotBlank() && payloadAppId != EXPECTED_APPLICATION_ID) {
                    return@runCatching null
                }

                val rawVersion = firstNonBlankString(
                    targetObj,
                    "versionName", "version", "tag_name", "latestVersion", "tag", "name"
                ).ifBlank {
                    firstNonBlankString(root, "versionName", "version", "tag_name", "latestVersion")
                }

                val cleanedVersion = normalizeVersionString(rawVersion)
                if (cleanedVersion.isBlank()) return@runCatching null

                val versionCode = listOf(
                    targetObj.optInt("versionCode", 0),
                    targetObj.optInt("buildNumber", 0),
                    targetObj.optInt("code", 0),
                    root.optInt("versionCode", 0)
                ).firstOrNull { it > 0 } ?: 0

                val directApkCandidate = firstNonBlankString(
                    targetObj,
                    "apkUrl", "apkDownloadUrl", "downloadUrl", "directApkUrl", "githubApkUrl", "url"
                ).ifBlank {
                    firstNonBlankString(root, "apkUrl", "apkDownloadUrl", "downloadUrl", "directApkUrl")
                }.takeIf { candidate ->
                    candidate.endsWith(".apk", ignoreCase = true) ||
                        candidate.contains("/releases/download/", ignoreCase = true)
                }

                val assetApkUrl = extractApkFromAssets(targetObj.optJSONArray("assets"))
                    ?: extractApkFromAssets(root.optJSONArray("assets"))

                val apkUrl = listOf(directApkCandidate, assetApkUrl)
                    .firstOrNull { url ->
                        isTrustedHttpsUrl(url) && !isCompanionEditionApkUrl(url)
                    }

                // If payload has no HD block and its only release/apk URL points strictly to the companion repo, ignore it
                if (hdBlock == null && directApkCandidate != null && isCompanionEditionApkUrl(directApkCandidate)) {
                    return@runCatching null
                }

                val altApk = firstNonBlankString(
                    targetObj,
                    "alternateApkUrl", "mirrorUrl", "backupApkUrl"
                ).ifBlank {
                    firstNonBlankString(root, "alternateApkUrl", "mirrorUrl", "backupApkUrl")
                }.takeIf { isTrustedHttpsUrl(it) && !isCompanionEditionApkUrl(it) }

                val releasePage = firstNonBlankString(
                    targetObj,
                    "releasePageUrl", "html_url", "releasesUrl"
                ).ifBlank {
                    firstNonBlankString(root, "releasePageUrl", "html_url", "releasesUrl")
                }.takeIf { isTrustedHttpsUrl(it) && !isCompanionEditionApkUrl(it) }
                    ?: GITHUB_RELEASES_PAGE_URL

                val notes = firstNonBlankString(
                    targetObj,
                    "releaseNotes", "changelog", "notes", "body", "description"
                ).ifBlank {
                    firstNonBlankString(root, "releaseNotes", "changelog", "notes", "body")
                }

                val sha256 = firstNonBlankString(
                    targetObj,
                    "sha256", "apkSha256", "checksum"
                ).ifBlank {
                    firstNonBlankString(root, "sha256", "apkSha256", "checksum")
                }.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F' } }

                val publishedAt = firstNonBlankString(
                    targetObj,
                    "publishedAt", "published_at", "updatedAt", "date"
                ).takeIf { it.isNotBlank() }

                AppReleaseInfo(
                    versionName = cleanedVersion,
                    versionCode = versionCode,
                    releaseNotes = notes,
                    apkUrl = apkUrl,
                    alternateApkUrl = altApk,
                    releasePageUrl = releasePage,
                    sha256 = sha256,
                    publishedAt = publishedAt
                )
            }.getOrNull()
        }

        fun parseCompanionReleaseInfoJson(rawJson: String): AppReleaseInfo? {
            return runCatching {
                val root = JSONObject(rawJson)
                val targetObj = listOf("madinah", "classic", "android", "release", "data")
                    .firstNotNullOfOrNull { key -> root.optJSONObject(key) }
                    ?: root

                val rawVersion = firstNonBlankString(
                    targetObj,
                    "tagName", "versionName", "version", "tag_name", "latestVersion", "tag", "name"
                ).ifBlank {
                    firstNonBlankString(root, "tagName", "versionName", "version", "tag_name", "releaseName")
                }
                val cleanedVersion = normalizeVersionString(rawVersion).ifBlank { "1.0.3" }
                val versionCode = listOf(
                    targetObj.optInt("versionCode", 0),
                    root.optInt("versionCode", 0)
                ).firstOrNull { it > 0 } ?: 0

                val directApkCandidate = firstNonBlankString(
                    targetObj,
                    "apkDownloadUrl", "apkUrl", "downloadUrl", "directApkUrl", "browser_download_url", "url"
                ).ifBlank {
                    firstNonBlankString(root, "apkDownloadUrl", "apkUrl", "downloadUrl", "directApkUrl")
                }.takeIf { candidate ->
                    candidate.endsWith(".apk", ignoreCase = true) ||
                        candidate.contains("/releases/download/", ignoreCase = true)
                }

                val assetApkUrl = extractApkFromAssets(targetObj.optJSONArray("assets"))
                    ?: extractApkFromAssets(root.optJSONArray("assets"))

                val apkUrl = listOf(directApkCandidate, assetApkUrl)
                    .firstOrNull { url -> isTrustedHttpsUrl(url) }
                    ?: return@runCatching null

                val releasePage = firstNonBlankString(
                    targetObj,
                    "releasesPageUrl", "releasePageUrl", "html_url", "releasesUrl"
                ).ifBlank {
                    firstNonBlankString(root, "releasesPageUrl", "releasePageUrl", "html_url", "releasesUrl")
                }.takeIf { isTrustedHttpsUrl(it) } ?: COMPANION_RELEASES_URL

                val notes = firstNonBlankString(
                    targetObj,
                    "releaseNotes", "changelog", "notes", "body", "releaseName"
                ).ifBlank { COMPANION_APP_TITLE }

                AppReleaseInfo(
                    versionName = cleanedVersion,
                    versionCode = versionCode,
                    releaseNotes = notes,
                    apkUrl = apkUrl,
                    alternateApkUrl = null,
                    releasePageUrl = releasePage,
                    sha256 = null,
                    publishedAt = firstNonBlankString(targetObj, "publishedAt", "published_at").takeIf { it.isNotBlank() }
                )
            }.getOrNull()
        }

        private fun isCompanionEditionApkUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val lower = url.lowercase(Locale.US)
            return lower.contains("/mushaf-almadinah-android/") && !lower.contains("mushaf-almadinah-hd")
        }

        private fun extractApkFromAssets(assets: JSONArray?): String? {
            if (assets == null) return null
            for (i in 0 until assets.length()) {
                val item = assets.optJSONObject(i) ?: continue
                val url = firstNonBlankString(item, "browser_download_url", "downloadUrl", "url")
                val name = firstNonBlankString(item, "name")
                if ((name.endsWith(".apk", ignoreCase = true) || url.endsWith(".apk", ignoreCase = true)) &&
                    isTrustedHttpsUrl(url)
                ) {
                    return url
                }
            }
            return null
        }

        private fun firstNonBlankString(obj: JSONObject, vararg keys: String): String {
            for (key in keys) {
                if (obj.has(key) && !obj.isNull(key)) {
                    val value = obj.optString(key, "").trim()
                    if (value.isNotEmpty() && value != "null") return value
                }
            }
            return ""
        }

        fun normalizeVersionString(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun compareSemanticVersions(remote: String, local: String): Int {
            val remoteParts = normalizeVersionString(remote)
                .split('.')
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val localParts = normalizeVersionString(local)
                .split('.')
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) return r.compareTo(l)
            }
            return 0
        }

        fun isRemoteVersionNewer(
            remoteVersionName: String,
            remoteVersionCode: Int,
            localVersionName: String,
            localVersionCode: Int
        ): Boolean {
            if (remoteVersionCode > 0 && remoteVersionCode > localVersionCode) {
                return true
            }
            val semCmp = compareSemanticVersions(remoteVersionName, localVersionName)
            if (semCmp > 0) return true
            return false
        }
    }
}
