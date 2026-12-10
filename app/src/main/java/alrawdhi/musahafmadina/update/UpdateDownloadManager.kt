package alrawdhi.musahafmadina.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class UpdateDownloadStatus {
    IDLE,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

data class UpdateDownloadProgress(
    val status: UpdateDownloadStatus = UpdateDownloadStatus.IDLE,
    val targetTitle: String = "القرآن الكريم ـ دقة HD",
    val versionName: String = "",
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val localFilePath: String? = null,
    val errorMessage: String? = null
)

class UpdateDownloadManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val _progress = MutableStateFlow(UpdateDownloadProgress())
    val progress: StateFlow<UpdateDownloadProgress> = _progress.asStateFlow()

    private var pollJob: Job? = null

    init {
        resumeTrackingIfNeeded()
    }

    fun resumeTrackingIfNeeded() {
        val activeId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        val versionName = prefs.getString(KEY_VERSION_NAME, "").orEmpty()
        val targetTitle = prefs.getString(KEY_TARGET_TITLE, DEFAULT_APP_TITLE) ?: DEFAULT_APP_TITLE
        val filePath = prefs.getString(KEY_LOCAL_FILE_PATH, null)
        if (activeId > 0L) {
            startPolling(activeId, targetTitle, versionName, filePath)
        } else if (!filePath.isNullOrBlank()) {
            val f = File(filePath)
            if (f.exists() && f.length() > 1024L && versionName.isNotBlank()) {
                _progress.value = UpdateDownloadProgress(
                    status = UpdateDownloadStatus.COMPLETED,
                    targetTitle = targetTitle,
                    versionName = versionName,
                    progressPercent = 100,
                    downloadedBytes = f.length(),
                    totalBytes = f.length(),
                    localFilePath = filePath
                )
            }
        }
    }

    fun startInAppDownload(
        release: AppReleaseInfo,
        targetDisplayTitle: String = DEFAULT_APP_TITLE,
        apkFilePrefix: String = "MushafAlMadinahHD"
    ) {
        val url = listOf(release.apkUrl, release.alternateApkUrl)
            .firstOrNull { AppUpdateManager.isTrustedHttpsUrl(it) }
        if (url == null) {
            _progress.value = UpdateDownloadProgress(
                status = UpdateDownloadStatus.FAILED,
                targetTitle = targetDisplayTitle,
                versionName = release.versionName,
                errorMessage = "لا يوجد رابط مباشر موثوق لملف التثبيت (APK)."
            )
            return
        }

        val updatesDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "updates")
        if (!updatesDir.exists()) updatesDir.mkdirs()

        val safeVer = release.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val destFile = File(updatesDir, "${apkFilePrefix}-v$safeVer.apk")
        if (destFile.exists()) {
            destFile.delete()
        }

        // Cancel any previous in-flight download
        val prevId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (prevId > 0L) {
            runCatching { dm.remove(prevId) }
        }

        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("$targetDisplayTitle (v${release.versionName})")
            .setDescription("جاري التنزيل المباشر...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType("application/vnd.android.package-archive")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            .setDestinationUri(Uri.fromFile(destFile))

        val downloadId = runCatching { dm.enqueue(request) }.getOrElse {
            _progress.value = UpdateDownloadProgress(
                status = UpdateDownloadStatus.FAILED,
                targetTitle = targetDisplayTitle,
                versionName = release.versionName,
                errorMessage = "تعذر بدء التنزيل المباشر: ${it.message ?: "خطأ غير معروف"}"
            )
            return
        }

        prefs.edit()
            .putLong(KEY_DOWNLOAD_ID, downloadId)
            .putString(KEY_TARGET_TITLE, targetDisplayTitle)
            .putString(KEY_VERSION_NAME, release.versionName)
            .putString(KEY_LOCAL_FILE_PATH, destFile.absolutePath)
            .apply()

        _progress.value = UpdateDownloadProgress(
            status = UpdateDownloadStatus.DOWNLOADING,
            targetTitle = targetDisplayTitle,
            versionName = release.versionName,
            progressPercent = 0,
            localFilePath = destFile.absolutePath
        )

        startPolling(downloadId, targetDisplayTitle, release.versionName, destFile.absolutePath)
    }

    private fun startPolling(
        downloadId: Long,
        targetTitle: String,
        versionName: String,
        localFilePath: String?
    ) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                var finished = false
                runCatching {
                    dm.query(query)?.use { cursor ->
                        if (!cursor.moveToFirst()) {
                            prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
                            _progress.value = UpdateDownloadProgress(status = UpdateDownloadStatus.IDLE)
                            finished = true
                            return@use
                        }
                        val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val pct = if (total > 0L) ((soFar * 100L) / total).toInt().coerceIn(0, 100) else 0

                        when (status) {
                            DownloadManager.STATUS_RUNNING,
                            DownloadManager.STATUS_PENDING,
                            DownloadManager.STATUS_PAUSED -> {
                                _progress.value = UpdateDownloadProgress(
                                    status = UpdateDownloadStatus.DOWNLOADING,
                                    targetTitle = targetTitle,
                                    versionName = versionName,
                                    progressPercent = pct,
                                    downloadedBytes = soFar,
                                    totalBytes = total.coerceAtLeast(0L),
                                    localFilePath = localFilePath
                                )
                            }
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
                                _progress.value = UpdateDownloadProgress(
                                    status = UpdateDownloadStatus.COMPLETED,
                                    targetTitle = targetTitle,
                                    versionName = versionName,
                                    progressPercent = 100,
                                    downloadedBytes = soFar,
                                    totalBytes = total.coerceAtLeast(soFar),
                                    localFilePath = localFilePath
                                )
                                finished = true
                            }
                            DownloadManager.STATUS_FAILED -> {
                                prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
                                _progress.value = UpdateDownloadProgress(
                                    status = UpdateDownloadStatus.FAILED,
                                    targetTitle = targetTitle,
                                    versionName = versionName,
                                    errorMessage = "فشل تحميل الملف. يمكنك المحاولة مرة أخرى أو التحميل من صفحة الإصدار."
                                )
                                finished = true
                            }
                        }
                    }
                }.onFailure {
                    prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
                    finished = true
                }
                if (finished) break
                delay(450L)
            }
        }
    }

    fun resetState() {
        pollJob?.cancel()
        val activeId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (activeId > 0L) {
            runCatching { dm.remove(activeId) }
        }
        prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
        _progress.value = UpdateDownloadProgress()
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun launchInstallOrPermissionSettings(): Boolean {
        if (!canInstallPackages() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(settingsIntent)
                false
            }.getOrDefault(false)
        }

        val path = _progress.value.localFilePath ?: return false
        val apkFile = File(path)
        if (!apkFile.exists() || apkFile.length() <= 1024L) return false

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val DEFAULT_APP_TITLE = "القرآن الكريم ـ دقة HD"
        private const val PREFS_NAME = "mushaf_hd_update_prefs"
        private const val KEY_DOWNLOAD_ID = "active_download_id"
        private const val KEY_TARGET_TITLE = "active_target_title"
        private const val KEY_VERSION_NAME = "active_version_name"
        private const val KEY_LOCAL_FILE_PATH = "active_local_file_path"
    }
}
