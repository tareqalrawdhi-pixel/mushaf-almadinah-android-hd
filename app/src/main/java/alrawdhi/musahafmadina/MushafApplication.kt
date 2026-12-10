package alrawdhi.musahafmadina

import alrawdhi.musahafmadina.audio.AudioDownloadManager
import alrawdhi.musahafmadina.audio.AudioStorageManager
import alrawdhi.musahafmadina.audio.RecitationController
import alrawdhi.musahafmadina.data.local.MushafDatabase
import alrawdhi.musahafmadina.data.local.PreferencesRepository
import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.local.UserDataRepository
import alrawdhi.musahafmadina.sync.NearbySyncManager
import alrawdhi.musahafmadina.update.AppUpdateManager
import alrawdhi.musahafmadina.update.UpdateDownloadManager
import android.app.Application

class MushafApplication : Application() {

    val assetsRepository: QuranAssetsRepository by lazy {
        QuranAssetsRepository(this)
    }

    val database: MushafDatabase by lazy {
        MushafDatabase.getInstance(this)
    }

    val userDataRepository: UserDataRepository by lazy {
        UserDataRepository(
            bookmarkDao = database.bookmarkDao(),
            noteDao = database.noteDao(),
            downloadedAudioDao = database.downloadedAudioDao()
        )
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(this)
    }

    val audioStorageManager: AudioStorageManager by lazy {
        AudioStorageManager(this)
    }

    val recitationController: RecitationController by lazy {
        RecitationController(this, assetsRepository, audioStorageManager, preferencesRepository)
    }

    val downloadManager: AudioDownloadManager by lazy {
        AudioDownloadManager(this, database, audioStorageManager)
    }

    val nearbySyncManager: NearbySyncManager by lazy {
        NearbySyncManager(this)
    }

    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager()
    }

    val updateDownloadManager: UpdateDownloadManager by lazy {
        UpdateDownloadManager(this)
    }
}
