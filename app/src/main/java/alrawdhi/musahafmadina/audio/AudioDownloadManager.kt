package alrawdhi.musahafmadina.audio

import alrawdhi.musahafmadina.data.local.DownloadedAudioEntity
import alrawdhi.musahafmadina.data.local.MushafDatabase
import alrawdhi.musahafmadina.data.local.PreferencesRepository
import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class AudioDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reciterId = inputData.getString(KEY_RECITER_ID) ?: return@withContext Result.failure()
        val surahs = inputData.getIntArray(KEY_SURAH_NUMBERS) ?: return@withContext Result.failure()
        val reciter = ReciterCatalog.byId(reciterId)

        val prefs = PreferencesRepository(applicationContext).preferencesFlow.first()
        val storageMode = inputData.getString(KEY_STORAGE_MODE)?.let { modeName ->
            AudioStorageMode.fromStoredName(modeName)
        } ?: prefs.audioStorageMode
        val internalTreeUri = inputData.getString(KEY_INTERNAL_TREE_URI) ?: prefs.internalDownloadsTreeUri
        val externalTreeUri = inputData.getString(KEY_EXTERNAL_TREE_URI) ?: prefs.externalDownloadsTreeUri

        val storageManager = AudioStorageManager(applicationContext)
        val assetsRepo = QuranAssetsRepository(applicationContext)
        assetsRepo.ensureInitialized()
        val db = MushafDatabase.getInstance(applicationContext)
        val dao = db.downloadedAudioDao()

        val surahInfos = assetsRepo.getSurahs().associateBy { it.number }
        val totalAyahs = surahs.sumOf { surahInfos[it]?.ayahCount ?: 0 }.coerceAtLeast(1)
        val completedAyahs = AtomicInteger(0)

        setForeground(createForegroundInfo(reciter.arabicName, 0, totalAyahs))

        val semaphore = Semaphore(3)

        for (surahNum in surahs) {
            if (isStopped) return@withContext Result.failure()
            val info = surahInfos[surahNum] ?: continue
            val existing = dao.getDownloadedSurah(reciterId, surahNum)
            if (existing != null &&
                existing.ayahCount >= info.ayahCount &&
                storageManager.verifySurahComplete(storageMode, internalTreeUri, externalTreeUri, reciterId, surahNum, info.ayahCount)
            ) {
                completedAyahs.addAndGet(info.ayahCount)
                continue
            }

            val surahBytes = AtomicLong(0L)
            val anyFailed = AtomicBoolean(false)

            coroutineScope {
                val jobs = (1..info.ayahCount).map { ayahNum ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            if (isStopped || anyFailed.get()) return@withPermit
                            val existingBytes = storageManager.getSavedAyahBytes(
                                mode = storageMode,
                                internalTreeUri = internalTreeUri,
                                externalTreeUri = externalTreeUri,
                                reciterId = reciterId,
                                surah = surahNum,
                                ayah = ayahNum
                            )
                            if (existingBytes != null && existingBytes.size > 512) {
                                surahBytes.addAndGet(existingBytes.size.toLong())
                            } else {
                                val url = RecitationController.remoteAyahUrl(reciter.everyAyahFolder, surahNum, ayahNum)
                                val request = Request.Builder().url(url).build()
                                val savedSize = runCatching {
                                    client.newCall(request).execute().use { resp ->
                                        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                                        val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty body")
                                        if (bytes.size <= 512) throw IllegalStateException("Corrupt small audio")
                                        val ok = storageManager.saveAyahAudio(
                                            mode = storageMode,
                                            internalTreeUri = internalTreeUri,
                                            externalTreeUri = externalTreeUri,
                                            reciterId = reciterId,
                                            surah = surahNum,
                                            ayah = ayahNum,
                                            bytes = bytes
                                        )
                                        if (!ok) throw IllegalStateException("Storage write failed")
                                        bytes.size.toLong()
                                    }
                                }.getOrNull()

                                if (savedSize == null) {
                                    anyFailed.set(true)
                                    return@withPermit
                                }
                                surahBytes.addAndGet(savedSize)
                            }

                            val doneCount = completedAyahs.incrementAndGet()
                            if (doneCount % 3 == 0 || doneCount == totalAyahs) {
                                val progress = ((doneCount * 100f) / totalAyahs).toInt().coerceIn(0, 100)
                                setProgress(
                                    Data.Builder()
                                        .putInt(KEY_PROGRESS_PERCENT, progress)
                                        .putString(KEY_CURRENT_SURAH_NAME, info.name)
                                        .putInt(KEY_CURRENT_SURAH_NUMBER, info.number)
                                        .putInt(KEY_COMPLETED_AYAHS, doneCount)
                                        .putInt(KEY_TOTAL_AYAHS, totalAyahs)
                                        .build()
                                )
                                setForeground(
                                    createForegroundInfo(
                                        "${reciter.arabicName} • ${info.name}",
                                        doneCount,
                                        totalAyahs
                                    )
                                )
                            }
                        }
                    }
                }
                jobs.awaitAll()
            }

            if (isStopped) return@withContext Result.failure()
            if (anyFailed.get()) return@withContext Result.retry()

            dao.upsert(
                DownloadedAudioEntity(
                    reciterId = reciterId,
                    surahNumber = surahNum,
                    ayahCount = info.ayahCount,
                    totalBytes = surahBytes.get()
                )
            )
        }

        Result.success()
    }

    private fun createForegroundInfo(subtitle: String, done: Int, total: Int): ForegroundInfo {
        val channelId = "audio_download_channel"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "تنزيل التلاوات", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("جاري تحميل التلاوات للاستماع دون إنترنت")
            .setContentText(subtitle)
            .setProgress(total, done, total <= 0)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(202, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(202, notification)
        }
    }

    companion object {
        const val WORK_NAME = "mushaf_audio_download"
        const val KEY_RECITER_ID = "reciter_id"
        const val KEY_SURAH_NUMBERS = "surah_numbers"
        const val KEY_STORAGE_MODE = "storage_mode"
        const val KEY_INTERNAL_TREE_URI = "internal_tree_uri"
        const val KEY_EXTERNAL_TREE_URI = "external_tree_uri"
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_CURRENT_SURAH_NAME = "current_surah_name"
        const val KEY_CURRENT_SURAH_NUMBER = "current_surah_number"
        const val KEY_COMPLETED_AYAHS = "completed_ayahs"
        const val KEY_TOTAL_AYAHS = "total_ayahs"
    }
}

class AudioDownloadManager(
    private val context: Context,
    private val db: MushafDatabase,
    private val storageManager: AudioStorageManager
) {
    private val workManager = WorkManager.getInstance(context)

    fun observeWorkInfo(): Flow<List<WorkInfo>> {
        return workManager.getWorkInfosForUniqueWorkFlow(AudioDownloadWorker.WORK_NAME)
    }

    fun enqueueDownload(
        reciterId: String,
        surahNumbers: List<Int>,
        storageMode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        wifiOnly: Boolean
    ) {
        if (surahNumbers.isEmpty()) return
        val data = Data.Builder()
            .putString(AudioDownloadWorker.KEY_RECITER_ID, reciterId)
            .putIntArray(AudioDownloadWorker.KEY_SURAH_NUMBERS, surahNumbers.distinct().sorted().toIntArray())
            .putString(AudioDownloadWorker.KEY_STORAGE_MODE, storageMode.name)
            .putString(AudioDownloadWorker.KEY_INTERNAL_TREE_URI, internalTreeUri)
            .putString(AudioDownloadWorker.KEY_EXTERNAL_TREE_URI, externalTreeUri)
            .build()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(data)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(AudioDownloadWorker.WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun cancelDownloads() {
        workManager.cancelUniqueWork(AudioDownloadWorker.WORK_NAME)
    }

    suspend fun deleteDownloadedSurah(
        reciterId: String,
        surahNumber: Int,
        internalTreeUri: String,
        externalTreeUri: String
    ) = withContext(Dispatchers.IO) {
        storageManager.deleteSurah(internalTreeUri, externalTreeUri, reciterId, surahNumber)
        db.downloadedAudioDao().delete(reciterId, surahNumber)
    }

    suspend fun deleteAllForReciter(
        reciterId: String,
        internalTreeUri: String,
        externalTreeUri: String
    ) = withContext(Dispatchers.IO) {
        storageManager.deleteAllForReciter(internalTreeUri, externalTreeUri, reciterId)
        db.downloadedAudioDao().deleteAllForReciter(reciterId)
    }
}
