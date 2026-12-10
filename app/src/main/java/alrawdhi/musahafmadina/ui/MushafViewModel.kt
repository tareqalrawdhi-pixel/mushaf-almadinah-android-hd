package alrawdhi.musahafmadina.ui

import alrawdhi.musahafmadina.MushafApplication
import alrawdhi.musahafmadina.audio.AudioDownloadWorker
import alrawdhi.musahafmadina.audio.AudioMigrationProgress
import alrawdhi.musahafmadina.audio.PlaybackUiState
import alrawdhi.musahafmadina.audio.ReciterStorageSummary
import alrawdhi.musahafmadina.audio.RepeatScope
import alrawdhi.musahafmadina.audio.StorageLocationStats
import alrawdhi.musahafmadina.data.local.BookmarkEntity
import alrawdhi.musahafmadina.data.local.DownloadedAudioEntity
import alrawdhi.musahafmadina.data.local.NoteEntity
import alrawdhi.musahafmadina.data.local.UserPreferences
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.AyahBound
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.JuzInfo
import alrawdhi.musahafmadina.data.model.PageFrameStyle
import alrawdhi.musahafmadina.data.model.ReadingDisplayMode
import alrawdhi.musahafmadina.data.model.ReadingThemeMode
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import alrawdhi.musahafmadina.data.model.ShareCardTheme
import alrawdhi.musahafmadina.data.model.SurahInfo
import alrawdhi.musahafmadina.data.model.TafsirSource
import alrawdhi.musahafmadina.reminders.ReminderScheduler
import alrawdhi.musahafmadina.share.AyahShareHelper
import alrawdhi.musahafmadina.sync.DiscoveredDevice
import alrawdhi.musahafmadina.sync.NearbySyncUiState
import alrawdhi.musahafmadina.update.AppReleaseInfo
import alrawdhi.musahafmadina.update.AppUpdateUiState
import alrawdhi.musahafmadina.update.UpdateDownloadProgress
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

data class PageMetadataUi(
    val page: Int = 1,
    val surahNumber: Int = 1,
    val surahName: String = "سُورَةُ ٱلْفَاتِحَةِ",
    val juzNumber: Int = 1,
    val hizbQuarter: Int = 1,
    val divisionMilestoneLabel: String? = null,
    val sajdahAyahs: List<AyahRecord> = emptyList(),
    val ayahs: List<AyahRecord> = emptyList(),
    val bounds: List<AyahBound> = emptyList()
)

data class AyahInspectionState(
    val ayah: AyahRecord,
    val surahName: String,
    val selectedSource: TafsirSource = TafsirSource.MUYASSAR,
    val tafsirText: String = "",
    val isLoading: Boolean = true
)

data class DownloadUiState(
    val selectedSurahs: Set<Int> = emptySet(),
    val selectedJuzs: Set<Int> = emptySet(),
    val isFullMushafSelected: Boolean = false,
    val estimatedSizeMb: Double = 0.0,
    val estimatedAyahCount: Int = 0,
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val currentSurahName: String = "",
    val currentSurahNumber: Int = 0,
    val queuedSurahs: Set<Int> = emptySet(),
    val downloadedSurahs: List<DownloadedAudioEntity> = emptyList()
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MushafViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MushafApplication
    private val assetsRepo = app.assetsRepository
    private val userDataRepo = app.userDataRepository
    private val prefsRepo = app.preferencesRepository
    private val storageManager = app.audioStorageManager
    private val recitationController = app.recitationController
    private val downloadManager = app.downloadManager
    private val nearbySyncManager = app.nearbySyncManager
    private val appUpdateManager = app.appUpdateManager
    private val updateDownloadManager = app.updateDownloadManager

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserPreferences()
    )

    val playbackState: StateFlow<PlaybackUiState> = recitationController.state

    val bookmarks: StateFlow<List<BookmarkEntity>> = userDataRepo.bookmarks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = _noteSearchQuery
        .flatMapLatest { q -> userDataRepo.searchNotes(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nearbySyncState: StateFlow<NearbySyncUiState> = nearbySyncManager.uiState

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _currentPage = MutableStateFlow(1)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _surahs = MutableStateFlow<List<SurahInfo>>(emptyList())
    val surahs: StateFlow<List<SurahInfo>> = _surahs.asStateFlow()

    private val _juzList = MutableStateFlow<List<JuzInfo>>(emptyList())
    val juzList: StateFlow<List<JuzInfo>> = _juzList.asStateFlow()

    private val _indexSearchQuery = MutableStateFlow("")
    val indexSearchQuery: StateFlow<String> = _indexSearchQuery.asStateFlow()

    private val _verseSearchResults = MutableStateFlow<List<AyahRecord>>(emptyList())
    val verseSearchResults: StateFlow<List<AyahRecord>> = _verseSearchResults.asStateFlow()

    private val _selectedAyah = MutableStateFlow<AyahRecord?>(null)
    val selectedAyah: StateFlow<AyahRecord?> = _selectedAyah.asStateFlow()

    private val _ayahInspection = MutableStateFlow<AyahInspectionState?>(null)
    val ayahInspection: StateFlow<AyahInspectionState?> = _ayahInspection.asStateFlow()

    private val _sharePreviewAyah = MutableStateFlow<AyahRecord?>(null)
    val sharePreviewAyah: StateFlow<AyahRecord?> = _sharePreviewAyah.asStateFlow()

    private val _noteEditorTarget = MutableStateFlow<Pair<AyahRecord, NoteEntity?>?>(null)
    val noteEditorTarget: StateFlow<Pair<AyahRecord, NoteEntity?>?> = _noteEditorTarget.asStateFlow()

    private val _syncToastMessage = MutableStateFlow<String?>(null)
    val syncToastMessage: StateFlow<String?> = _syncToastMessage.asStateFlow()

    private val _selectedDownloadSurahs = MutableStateFlow<Set<Int>>(emptySet())
    private val _selectedDownloadJuzs = MutableStateFlow<Set<Int>>(emptySet())
    private val _queuedDownloadSurahs = MutableStateFlow<Set<Int>>(emptySet())
    private val _storageStatsRefreshTrigger = MutableStateFlow(0)

    private val _migrationProgress = MutableStateFlow(AudioMigrationProgress())
    val migrationProgress: StateFlow<AudioMigrationProgress> = _migrationProgress.asStateFlow()

    private val _isSharingAudioBusy = MutableStateFlow(false)
    val isSharingAudioBusy: StateFlow<Boolean> = _isSharingAudioBusy.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    val updateDownloadProgress: StateFlow<UpdateDownloadProgress> = updateDownloadManager.progress

    private val _startupUpdateRelease = MutableStateFlow<AppReleaseInfo?>(null)
    val startupUpdateRelease: StateFlow<AppReleaseInfo?> = _startupUpdateRelease.asStateFlow()

    private val _companionLookupBusy = MutableStateFlow(false)
    val companionLookupBusy: StateFlow<Boolean> = _companionLookupBusy.asStateFlow()

    private var juzToSurahsMap: Map<Int, Set<Int>> = emptyMap()

    val storageStats: StateFlow<List<StorageLocationStats>> = combine(
        preferences,
        userDataRepo.allDownloads,
        _storageStatsRefreshTrigger
    ) { prefs, _, _ ->
        AudioStorageMode.entries.map { mode ->
            storageManager.getStatsForMode(
                mode = mode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri
            )
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reciterStorageSummaries: StateFlow<List<ReciterStorageSummary>> = userDataRepo.allDownloads
        .map { downloads ->
            downloads.groupBy { it.reciterId }.map { (reciterId, items) ->
                ReciterStorageSummary(
                    reciter = ReciterCatalog.byId(reciterId),
                    surahCount = items.size,
                    totalBytes = items.sumOf { it.totalBytes },
                    surahNumbers = items.map { it.surahNumber }.sorted()
                )
            }.sortedByDescending { it.totalBytes }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadUiState: StateFlow<DownloadUiState> = combine(
        combine(_selectedDownloadSurahs, _selectedDownloadJuzs, _queuedDownloadSurahs) { s, j, q -> Triple(s, j, q) },
        preferences,
        userDataRepo.allDownloads,
        downloadManager.observeWorkInfo()
    ) { selectionTriple, prefs, allDownloaded, workInfos ->
        val (selSurahs, selJuzs, queuedSet) = selectionTriple
        val reciter = ReciterCatalog.byId(prefs.selectedReciterId)
        val reciterDownloads = allDownloaded.filter { it.reciterId == reciter.id }
        val alreadyDownloadedIds = reciterDownloads.map { it.surahNumber }.toSet()

        val surahMap = _surahs.value.associateBy { it.number }
        val pendingIds = selSurahs - alreadyDownloadedIds
        val estimatedAyahs = pendingIds.sumOf { surahMap[it]?.ayahCount ?: 0 }
        val estimatedMb = (estimatedAyahs * reciter.kbPerAyahEstimate) / 1024.0

        val activeWork = workInfos.firstOrNull { it.state == WorkInfo.State.RUNNING }
            ?: workInfos.firstOrNull { it.state == WorkInfo.State.ENQUEUED }
        val progress = activeWork?.progress?.getInt(AudioDownloadWorker.KEY_PROGRESS_PERCENT, 0) ?: 0
        val currentSurah = activeWork?.progress?.getString(AudioDownloadWorker.KEY_CURRENT_SURAH_NAME) ?: ""
        val currentSurahNum = activeWork?.progress?.getInt(AudioDownloadWorker.KEY_CURRENT_SURAH_NUMBER, 0) ?: 0

        val activeQueued = if (activeWork != null) {
            queuedSet - alreadyDownloadedIds - setOf(currentSurahNum)
        } else {
            emptySet()
        }

        DownloadUiState(
            selectedSurahs = selSurahs,
            selectedJuzs = selJuzs,
            isFullMushafSelected = selSurahs.size == 114,
            estimatedSizeMb = estimatedMb,
            estimatedAyahCount = estimatedAyahs,
            isDownloading = activeWork != null,
            progressPercent = progress,
            currentSurahName = currentSurah,
            currentSurahNumber = currentSurahNum,
            queuedSurahs = activeQueued,
            downloadedSurahs = reciterDownloads
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownloadUiState())

    init {
        viewModelScope.launch {
            assetsRepo.ensureInitialized()
            val allSurahs = assetsRepo.getSurahs()
            val allJuzs = assetsRepo.getJuzList()
            val allAyahs = assetsRepo.getAllAyahs()
            juzToSurahsMap = allAyahs.groupBy { it.juz }
                .mapValues { (_, list) -> list.map { it.surah }.toSet() }

            _surahs.value = allSurahs
            _juzList.value = allJuzs
            val initialPrefs = prefsRepo.preferencesFlow.first()
            _currentPage.value = initialPrefs.lastPage
            _isReady.value = true

            // Auto-recover previously saved surahs from Download/app folders (e.g., after reinstall)
            launch {
                val res = storageManager.scanAndRecoverSavedAudio(
                    internalTreeUri = initialPrefs.internalDownloadsTreeUri,
                    externalTreeUri = initialPrefs.externalDownloadsTreeUri,
                    allSurahs = allSurahs
                )
                if (res.recoveredDownloads.isNotEmpty()) {
                    userDataRepo.upsertDownloadedSurahs(res.recoveredDownloads)
                    _storageStatsRefreshTrigger.update { it + 1 }
                }
            }

            // Silent startup update check respecting user snooze preference
            launch {
                val now = System.currentTimeMillis()
                if (now >= initialPrefs.updateSnoozeUntilMillis) {
                    val result = appUpdateManager.checkForUpdate()
                    if (result is AppUpdateUiState.UpdateAvailable) {
                        _appUpdateState.value = result
                        _startupUpdateRelease.value = result.release
                    }
                }
            }
        }

        // Observe prefs initial load to restore lastPage on cold start
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                if (!_isReady.value) {
                    _currentPage.value = prefs.lastPage
                }
            }
        }

        // Observe incoming nearby sync JSON & audio ZIP bundles
        viewModelScope.launch {
            nearbySyncManager.uiState.collect { syncState ->
                val incoming = syncState.pendingIncomingJson
                if (incoming != null) {
                    nearbySyncManager.consumePendingIncomingJson()
                    runCatching {
                        val summary = userDataRepo.importSyncJson(incoming)
                        _syncToastMessage.value =
                            "تمت المزامنة: ${summary.importedBookmarks} علامة و ${summary.importedNotes} ملاحظة (صفحة ${summary.lastPage})"
                    }.onFailure {
                        _syncToastMessage.value = "تعذر قراءة بيانات المزامنة المستلمة"
                    }
                }

                val incomingAudioZip = syncState.pendingIncomingAudioFile
                if (incomingAudioZip != null) {
                    nearbySyncManager.consumePendingIncomingAudioFile()
                    runCatching {
                        val prefs = preferences.value
                        val summary = storageManager.importAudioBundleZip(
                            zipFile = incomingAudioZip,
                            targetMode = prefs.audioStorageMode,
                            internalTreeUri = prefs.internalDownloadsTreeUri,
                            externalTreeUri = prefs.externalDownloadsTreeUri
                        )
                        userDataRepo.upsertDownloadedSurahs(summary.importedDownloads)
                        _storageStatsRefreshTrigger.update { it + 1 }
                        _syncToastMessage.value =
                            "تم استلام وحفظ ${summary.surahCount} سورة (${summary.ayahCount} آية) بصوت ${summary.reciterName}"
                    }.onFailure {
                        _syncToastMessage.value = "تعذر استيراد حزمة التلاوات المستلمة"
                    }
                    runCatching { incomingAudioZip.delete() }
                }
            }
        }

        viewModelScope.launch {
            recitationController.transitionNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _syncToastMessage.value = notice
                    recitationController.clearTransitionNotice()
                }
            }
        }
    }

    fun openPage(page: Int) {
        val safe = page.coerceIn(1, 604)
        _currentPage.value = safe
        viewModelScope.launch {
            prefsRepo.setLastPage(safe)
        }
    }

    fun selectAyah(ayah: AyahRecord?) {
        _selectedAyah.value = ayah
    }

    suspend fun loadPageMetadata(page: Int): PageMetadataUi {
        assetsRepo.ensureInitialized()
        val ayahs = assetsRepo.getAyahsForPage(page)
        val bounds = assetsRepo.getBoundsForPage(page)
        val first = ayahs.firstOrNull()
        val surahNum = first?.surah ?: 1
        val milestoneLabel = ayahs.firstNotNullOfOrNull { assetsRepo.milestoneLabelForAyah(it) }
        val sajdahAyahs = ayahs.filter { it.hasSajda }
        return PageMetadataUi(
            page = page,
            surahNumber = surahNum,
            surahName = assetsRepo.getSurahName(surahNum),
            juzNumber = first?.juz ?: 1,
            hizbQuarter = first?.hizbQuarter ?: 1,
            divisionMilestoneLabel = milestoneLabel,
            sajdahAyahs = sajdahAyahs,
            ayahs = ayahs,
            bounds = bounds
        )
    }

    suspend fun getMilestoneLabelForAyah(surah: Int, ayah: Int): String? {
        val record = assetsRepo.getAyah(surah, ayah) ?: return null
        return assetsRepo.milestoneLabelForAyah(record)
    }

    suspend fun getSajdahAlertForAyah(surah: Int, ayah: Int): Pair<AyahRecord, String>? {
        val record = assetsRepo.getAyah(surah, ayah) ?: return null
        val label = assetsRepo.sajdahLabelForAyah(record) ?: return null
        return record to label
    }

    suspend fun loadPageBitmap(page: Int): Bitmap? {
        return assetsRepo.loadPageBitmap(page)
    }

    fun getSurahName(surahNumber: Int): String = assetsRepo.getSurahName(surahNumber)

    fun updateIndexSearch(query: String) {
        _indexSearchQuery.value = query
        viewModelScope.launch {
            if (query.trim().length >= 2) {
                _verseSearchResults.value = assetsRepo.searchAyahs(query)
            } else {
                _verseSearchResults.value = emptyList()
            }
        }
    }

    fun updateNoteSearch(query: String) {
        _noteSearchQuery.value = query
    }

    // Tafsir & Word Meanings
    fun openTafsirForAyah(ayah: AyahRecord, source: TafsirSource = TafsirSource.MUYASSAR) {
        val surahName = assetsRepo.getSurahName(ayah.surah)
        _ayahInspection.value = AyahInspectionState(
            ayah = ayah,
            surahName = surahName,
            selectedSource = source,
            tafsirText = "",
            isLoading = true
        )
        viewModelScope.launch {
            val text = assetsRepo.getTafsirText(ayah.surah, ayah.ayah, source)
            _ayahInspection.update { current ->
                if (current?.ayah?.globalNumber == ayah.globalNumber) {
                    current.copy(selectedSource = source, tafsirText = text, isLoading = false)
                } else {
                    current
                }
            }
        }
    }

    fun switchTafsirSource(source: TafsirSource) {
        val current = _ayahInspection.value ?: return
        openTafsirForAyah(current.ayah, source)
    }

    fun navigateTafsirAyah(delta: Int) {
        val current = _ayahInspection.value ?: return
        viewModelScope.launch {
            val all = assetsRepo.getAllAyahs()
            val idx = all.indexOfFirst { it.globalNumber == current.ayah.globalNumber }
            val next = all.getOrNull(idx + delta) ?: return@launch
            openTafsirForAyah(next, current.selectedSource)
        }
    }

    fun closeTafsir() {
        _ayahInspection.value = null
    }

    // Bookmarks
    fun addQuickKhatmahBookmark(page: Int, surah: Int, ayah: Int) {
        viewModelScope.launch {
            val sName = assetsRepo.getSurahName(surah)
            userDataRepo.addBookmark(
                page = page,
                surah = surah,
                ayah = ayah,
                surahName = sName,
                label = "علامة الختمة",
                colorArgb = 0xFFC89B3C,
                isKhatmahPin = true
            )
            _syncToastMessage.value = "تم حفظ علامة الختمة عند الصفحة $page"
        }
    }

    fun addCustomBookmark(
        page: Int,
        surah: Int,
        ayah: Int,
        label: String,
        colorArgb: Long,
        isKhatmahPin: Boolean
    ) {
        viewModelScope.launch {
            val sName = assetsRepo.getSurahName(surah)
            userDataRepo.addBookmark(
                page = page,
                surah = surah,
                ayah = ayah,
                surahName = sName,
                label = label.ifBlank { "علامة محفوظة" },
                colorArgb = colorArgb,
                isKhatmahPin = isKhatmahPin
            )
            _syncToastMessage.value = "تمت إضافة العلامة في الصفحة $page"
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { userDataRepo.deleteBookmark(id) }
    }

    // Personal Notes
    fun openNoteEditor(ayah: AyahRecord, existing: NoteEntity? = null) {
        _noteEditorTarget.value = ayah to existing
    }

    fun closeNoteEditor() {
        _noteEditorTarget.value = null
    }

    fun saveNote(ayah: AyahRecord, existingId: Long, title: String, body: String, tags: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            userDataRepo.saveNote(
                id = existingId,
                surah = ayah.surah,
                ayah = ayah.ayah,
                page = ayah.page,
                surahName = assetsRepo.getSurahName(ayah.surah),
                title = title,
                body = body,
                tags = tags
            )
            _noteEditorTarget.value = null
            _syncToastMessage.value = "تم حفظ الملاحظة"
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { userDataRepo.deleteNote(id) }
    }

    // Sharing
    fun openShareSheet(ayah: AyahRecord) {
        _sharePreviewAyah.value = ayah
    }

    fun closeShareSheet() {
        _sharePreviewAyah.value = null
    }

    fun shareVerbatimText(context: Context, ayah: AyahRecord) {
        AyahShareHelper.shareVerbatimText(context, ayah, assetsRepo.getSurahName(ayah.surah))
    }

    fun shareDesignedCard(context: Context, ayah: AyahRecord, cardTheme: ShareCardTheme) {
        AyahShareHelper.shareDesignedCard(context, ayah, assetsRepo.getSurahName(ayah.surah), cardTheme)
    }

    fun shareTafsirText(context: Context, state: AyahInspectionState) {
        if (state.tafsirText.isBlank()) return
        AyahShareHelper.shareTafsirText(
            context = context,
            ayah = state.ayah,
            surahName = state.surahName,
            source = state.selectedSource,
            tafsirText = state.tafsirText
        )
    }

    fun copyTafsirText(context: Context, state: AyahInspectionState) {
        if (state.tafsirText.isBlank()) return
        AyahShareHelper.copyTafsirText(
            context = context,
            ayah = state.ayah,
            surahName = state.surahName,
            source = state.selectedSource,
            tafsirText = state.tafsirText
        )
        _syncToastMessage.value = "تم نسخ الآية و${state.selectedSource.arabicTitle}"
    }

    fun shareTafsirCard(context: Context, state: AyahInspectionState, cardTheme: ShareCardTheme) {
        if (state.tafsirText.isBlank()) return
        AyahShareHelper.shareTafsirCard(
            context = context,
            ayah = state.ayah,
            surahName = state.surahName,
            source = state.selectedSource,
            tafsirText = state.tafsirText,
            cardTheme = cardTheme
        )
    }

    // Audio playback
    fun togglePlayback(page: Int) {
        recitationController.togglePlayPause(page, preferences.value.selectedReciterId)
    }

    fun playFromAyah(ayah: AyahRecord) {
        _selectedAyah.value = ayah
        recitationController.playFromAyah(ayah.surah, ayah.ayah, preferences.value.selectedReciterId)
    }


    fun skipNextSurah() = recitationController.skipToNextSurah()
    fun skipPreviousSurah() = recitationController.skipToPreviousSurah()
    fun playSurah(surahNum: Int) = recitationController.playSurah(surahNum)

    fun skipNextAyah() = recitationController.skipToNextAyah()
    fun skipPreviousAyah() = recitationController.skipToPreviousAyah()
    fun toggleAyahRepeat3x() = recitationController.toggleAyahRepeat3x()
    fun configureRepeat(
        repeatScope: RepeatScope,
        scopeRepeatCount: Int,
        ayahRepeatCount: Int,
        fallbackPage: Int,
        startImmediately: Boolean = false
    ) {
        recitationController.configureRepeat(
            repeatScope = repeatScope,
            scopeRepeatCount = scopeRepeatCount,
            ayahRepeatCount = ayahRepeatCount,
            fallbackPage = fallbackPage,
            reciterId = preferences.value.selectedReciterId,
            startImmediately = startImmediately
        )
    }

    fun disableRepeat() = recitationController.disableAllRepeat()
    fun stopAudio() = recitationController.stopPlayback()
    fun clearAudioError() = recitationController.clearError()

    fun selectReciter(reciterId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedReciter(reciterId)
            recitationController.setReciter(reciterId)
        }
    }

    fun toggleFavoriteReciter(reciterId: String) {
        viewModelScope.launch {
            prefsRepo.toggleFavoriteReciter(reciterId)
        }
    }

    // Multi-Download Selection (Surahs, Juzs, Full Mushaf)
    fun toggleDownloadSurah(surahNumber: Int) {
        _selectedDownloadSurahs.update { current ->
            if (surahNumber in current) current - surahNumber else current + surahNumber
        }
    }

    fun toggleDownloadJuz(juzNumber: Int) {
        val juzSurahs = juzToSurahsMap[juzNumber].orEmpty()
        _selectedDownloadJuzs.update { currentJuzs ->
            val adding = juzNumber !in currentJuzs
            _selectedDownloadSurahs.update { curSurahs ->
                if (adding) curSurahs + juzSurahs else curSurahs - juzSurahs
            }
            if (adding) currentJuzs + juzNumber else currentJuzs - juzNumber
        }
    }

    fun toggleSelectAllMushaf() {
        val isAll = _selectedDownloadSurahs.value.size == 114
        if (isAll) {
            _selectedDownloadSurahs.value = emptySet()
            _selectedDownloadJuzs.value = emptySet()
        } else {
            _selectedDownloadSurahs.value = (1..114).toSet()
            _selectedDownloadJuzs.value = (1..30).toSet()
        }
    }

    fun clearDownloadSelection() {
        _selectedDownloadSurahs.value = emptySet()
        _selectedDownloadJuzs.value = emptySet()
    }

    fun startSelectedDownloads() {
        val selected = _selectedDownloadSurahs.value.sorted()
        if (selected.isEmpty()) return
        val prefs = preferences.value
        _queuedDownloadSurahs.update { it + selected }
        downloadManager.enqueueDownload(
            reciterId = prefs.selectedReciterId,
            surahNumbers = selected,
            storageMode = prefs.audioStorageMode,
            internalTreeUri = prefs.internalDownloadsTreeUri,
            externalTreeUri = prefs.externalDownloadsTreeUri,
            wifiOnly = prefs.downloadWifiOnly
        )
    }

    fun downloadSurahDirectly(surahNumber: Int) {
        val prefs = preferences.value
        _selectedDownloadSurahs.update { it - surahNumber }
        _queuedDownloadSurahs.update { it + surahNumber }
        downloadManager.enqueueDownload(
            reciterId = prefs.selectedReciterId,
            surahNumbers = listOf(surahNumber),
            storageMode = prefs.audioStorageMode,
            internalTreeUri = prefs.internalDownloadsTreeUri,
            externalTreeUri = prefs.externalDownloadsTreeUri,
            wifiOnly = prefs.downloadWifiOnly
        )
        _syncToastMessage.value = "بدأ تنزيل ${assetsRepo.getSurahName(surahNumber)}"
    }

    fun cancelDownloads() {
        _queuedDownloadSurahs.value = emptySet()
        downloadManager.cancelDownloads()
    }

    fun deleteDownloadedSurah(surahNumber: Int) {
        val prefs = preferences.value
        viewModelScope.launch {
            downloadManager.deleteDownloadedSurah(
                reciterId = prefs.selectedReciterId,
                surahNumber = surahNumber,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri
            )
            _storageStatsRefreshTrigger.update { it + 1 }
            _syncToastMessage.value = "تم حذف ${assetsRepo.getSurahName(surahNumber)} من الجهاز"
        }
    }

    fun deleteAllDownloadsForReciter(reciterId: String = preferences.value.selectedReciterId) {
        val prefs = preferences.value
        viewModelScope.launch {
            downloadManager.deleteAllForReciter(
                reciterId = reciterId,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri
            )
            _storageStatsRefreshTrigger.update { it + 1 }
            val recName = ReciterCatalog.byId(reciterId).arabicName
            _syncToastMessage.value = "تم حذف جميع تنزيلات القارئ $recName"
        }
    }

    // Storage Location, Migration, Wi-Fi Only & Offline-Only Modes
    fun setDownloadWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { prefsRepo.setDownloadWifiOnly(wifiOnly) }
    }

    fun setOfflineOnlyPlayback(offlineOnly: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOfflineOnlyPlayback(offlineOnly)
            _syncToastMessage.value = if (offlineOnly) {
                "تم تفعيل وضع عدم الاتصال فقط (إيقاف البث عبر الشبكة)"
            } else {
                "تم السماح بالتشغيل المتصل للسور غير المحملة"
            }
        }
    }

    fun selectAudioStorageLocation(mode: AudioStorageMode, pickedTreeUri: String = "") {
        viewModelScope.launch {
            val prefs = preferences.value
            val nextInternal = if (mode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL && pickedTreeUri.isNotBlank()) {
                pickedTreeUri
            } else {
                prefs.internalDownloadsTreeUri
            }
            val nextExternal = if (mode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && pickedTreeUri.isNotBlank()) {
                pickedTreeUri
            } else {
                prefs.externalDownloadsTreeUri
            }
            prefsRepo.setAudioStorageLocation(mode, pickedTreeUri)
            recitationController.onStorageLocationUpdated(
                mode = mode,
                internalTreeUri = nextInternal,
                externalTreeUri = nextExternal
            )
            rescanSavedAudioLibrary(showToast = false, overrideInternalUri = nextInternal, overrideExternalUri = nextExternal)
            _storageStatsRefreshTrigger.update { it + 1 }
            _syncToastMessage.value = "تم تعيين مسار الحفظ: ${mode.arabicLabel}"
        }
    }

    fun linkDownloadsFolderAndRecover(mode: AudioStorageMode, pickedTreeUri: String) {
        if (pickedTreeUri.isBlank()) return
        viewModelScope.launch {
            val prefs = preferences.value
            val nextInternal = if (mode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL) pickedTreeUri else prefs.internalDownloadsTreeUri
            val nextExternal = if (mode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL) pickedTreeUri else prefs.externalDownloadsTreeUri
            prefsRepo.setAudioStorageLocation(mode, pickedTreeUri)
            recitationController.onStorageLocationUpdated(mode, nextInternal, nextExternal)
            rescanSavedAudioLibrary(showToast = true, overrideInternalUri = nextInternal, overrideExternalUri = nextExternal)
        }
    }

    fun rescanSavedAudioLibrary(
        showToast: Boolean = true,
        overrideInternalUri: String? = null,
        overrideExternalUri: String? = null
    ) {
        viewModelScope.launch {
            assetsRepo.ensureInitialized()
            val allSurahs = if (_surahs.value.isNotEmpty()) _surahs.value else assetsRepo.getSurahs()
            val prefs = preferences.value
            val internalUri = overrideInternalUri ?: prefs.internalDownloadsTreeUri
            val externalUri = overrideExternalUri ?: prefs.externalDownloadsTreeUri
            storageManager.clearCaches()
            val scan = storageManager.scanAndRecoverSavedAudio(
                internalTreeUri = internalUri,
                externalTreeUri = externalUri,
                allSurahs = allSurahs
            )
            if (scan.recoveredDownloads.isNotEmpty()) {
                userDataRepo.upsertDownloadedSurahs(scan.recoveredDownloads)
            }
            _storageStatsRefreshTrigger.update { it + 1 }
            if (showToast) {
                _syncToastMessage.value = if (scan.recoveredDownloads.isNotEmpty()) {
                    "تم فحص المجلدات واستعادة ${scan.recoveredDownloads.size} سورة جاهزة دون إنترنت"
                } else {
                    "لم يتم العثور على سور مكتملة جديدة في المسارات المختارة"
                }
            }
        }
    }

    fun migrateAudioStorageTo(targetMode: AudioStorageMode, pickedTreeUri: String = "") {
        if (_migrationProgress.value.isMigrating) return
        viewModelScope.launch {
            val prefs = preferences.value
            val targetInternalUri = if (targetMode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL) {
                pickedTreeUri.ifBlank { prefs.internalDownloadsTreeUri }
            } else {
                prefs.internalDownloadsTreeUri
            }
            val targetExternalUri = if (targetMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL) {
                pickedTreeUri.ifBlank { prefs.externalDownloadsTreeUri }
            } else {
                prefs.externalDownloadsTreeUri
            }
            if (targetMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && targetExternalUri.isBlank()) {
                _syncToastMessage.value = "يرجى اختيار مجلد التنزيلات في الذاكرة الخارجية أولاً"
                return@launch
            }
            _migrationProgress.value = AudioMigrationProgress(
                isMigrating = true,
                movedCount = 0,
                totalCount = 0,
                statusText = "جاري تجهيز نقل التلاوات..."
            )
            val moved = storageManager.migrateAllSavedAudio(
                fromInternalTreeUri = prefs.internalDownloadsTreeUri,
                fromExternalTreeUri = prefs.externalDownloadsTreeUri,
                toMode = targetMode,
                toInternalTreeUri = targetInternalUri,
                toExternalTreeUri = targetExternalUri
            ) { done, total, label ->
                _migrationProgress.value = AudioMigrationProgress(
                    isMigrating = true,
                    movedCount = done,
                    totalCount = total,
                    statusText = label
                )
            }
            prefsRepo.setAudioStorageLocation(targetMode, pickedTreeUri)
            recitationController.onStorageLocationUpdated(
                mode = targetMode,
                internalTreeUri = targetInternalUri,
                externalTreeUri = targetExternalUri
            )
            _migrationProgress.value = AudioMigrationProgress()
            _storageStatsRefreshTrigger.update { it + 1 }
            _syncToastMessage.value = if (moved > 0) {
                "تم نقل $moved مقطعاً صوتياً وحفظ المسار الجديد (${targetMode.arabicLabel})"
            } else {
                "تم تحديث مسار الحفظ والتشغيل إلى: ${targetMode.arabicLabel}"
            }
        }
    }

    fun checkForAppUpdate() {
        if (_appUpdateState.value is AppUpdateUiState.Checking) return
        viewModelScope.launch {
            _appUpdateState.value = AppUpdateUiState.Checking
            _appUpdateState.value = appUpdateManager.checkForUpdate()
        }
    }

    fun startInAppUpdateDownload(release: AppReleaseInfo) {
        updateDownloadManager.startInAppDownload(release)
    }

    fun downloadCompanionEditionDirectly() {
        if (_companionLookupBusy.value) return
        viewModelScope.launch {
            _companionLookupBusy.value = true
            try {
                val release = appUpdateManager.fetchCompanionRelease()
                if (release != null) {
                    updateDownloadManager.startInAppDownload(
                        release = release,
                        targetDisplayTitle = alrawdhi.musahafmadina.update.AppUpdateManager.COMPANION_APP_TITLE,
                        apkFilePrefix = "MushafAlMadinah"
                    )
                    _syncToastMessage.value = "بدأ التنزيل المباشر لنسخة «${alrawdhi.musahafmadina.update.AppUpdateManager.COMPANION_APP_TITLE}» (v${release.versionName})"
                } else {
                    _syncToastMessage.value = "تعذر جلب رابط التنزيل المباشر حالياً، تحقق من الاتصال بالإنترنت."
                }
            } finally {
                _companionLookupBusy.value = false
            }
        }
    }

    fun installDownloadedUpdate() {
        val launched = updateDownloadManager.launchInstallOrPermissionSettings()
        if (!launched) {
            if (!updateDownloadManager.canInstallPackages()) {
                _syncToastMessage.value = "يرجى السماح للتطبيق بتثبيت التحديثات ثم العودة لإكمال التثبيت"
            } else {
                _syncToastMessage.value = "تعذر فتح حزمة التثبيت، أعد التحميل أو جرب رابط صفحة الإصدار"
            }
        }
    }

    fun dismissStartupUpdateDialog() {
        _startupUpdateRelease.value = null
    }

    fun snoozeStartupUpdate(days: Int, versionName: String) {
        _startupUpdateRelease.value = null
        viewModelScope.launch {
            val until = System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L
            prefsRepo.setUpdateSnooze(until, versionName)
        }
    }

    // Audio Sharing & Nearby Audio Bundle Transfer
    fun shareSurahAsSingleMp3(surah: SurahInfo) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val prefs = preferences.value
            val file = storageManager.buildSingleMergedSurahMp3(
                mode = prefs.audioStorageMode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri,
                reciterId = prefs.selectedReciterId,
                surahNumber = surah.number,
                surahName = surah.name,
                ayahCount = surah.ayahCount
            )
            _isSharingAudioBusy.value = false
            if (file != null) {
                storageManager.shareAudioFile(
                    file = file,
                    mimeType = "audio/mpeg",
                    chooserTitle = "مشاركة ${surah.name} (ملف MP3 يعمل في أي مشغل)"
                )
            } else {
                _syncToastMessage.value = "تعذر تجهيز ملف MP3 للسورة، تأكد من اكتمال تنزيلها"
            }
        }
    }

    fun shareSurahAsZipBundle(surah: SurahInfo) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val prefs = preferences.value
            val zip = storageManager.buildAudioBundleZip(
                mode = prefs.audioStorageMode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri,
                reciterId = prefs.selectedReciterId,
                surahNumbers = listOf(surah.number),
                assetsRepo = assetsRepo
            )
            _isSharingAudioBusy.value = false
            if (zip != null) {
                storageManager.shareAudioFile(
                    file = zip,
                    mimeType = "application/zip",
                    chooserTitle = "مشاركة حزمة ${surah.name} (للتطبيق أو فك الضغط)"
                )
            } else {
                _syncToastMessage.value = "تعذر تجهيز حزمة السورة"
            }
        }
    }

    fun shareReciterDownloadsAsZip(reciterId: String) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val prefs = preferences.value
            val all = userDataRepo.allDownloads.first()
            val surahNums = all.filter { it.reciterId == reciterId }.map { it.surahNumber }
            if (surahNums.isEmpty()) {
                _isSharingAudioBusy.value = false
                _syncToastMessage.value = "لا توجد سور منزلة لهذا القارئ"
                return@launch
            }
            val zip = storageManager.buildAudioBundleZip(
                mode = prefs.audioStorageMode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri,
                reciterId = reciterId,
                surahNumbers = surahNums,
                assetsRepo = assetsRepo
            )
            _isSharingAudioBusy.value = false
            if (zip != null) {
                val recName = ReciterCatalog.byId(reciterId).arabicName
                storageManager.shareAudioFile(
                    file = zip,
                    mimeType = "application/zip",
                    chooserTitle = "مشاركة تلاوات القارئ $recName (${surahNums.size} سورة)"
                )
            } else {
                _syncToastMessage.value = "تعذر إنشاء حزمة التلاوات"
            }
        }
    }

    fun sendSurahViaNearby(surah: SurahInfo, onNavigateToSync: () -> Unit) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val prefs = preferences.value
            val reciter = ReciterCatalog.byId(prefs.selectedReciterId)
            val zip = storageManager.buildAudioBundleZip(
                mode = prefs.audioStorageMode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri,
                reciterId = reciter.id,
                surahNumbers = listOf(surah.number),
                assetsRepo = assetsRepo
            )
            _isSharingAudioBusy.value = false
            if (zip != null) {
                nearbySyncManager.startSendingAudioFile(zip, "${surah.name} • ${reciter.arabicName}")
                onNavigateToSync()
            } else {
                _syncToastMessage.value = "تعذر تجهيز السورة للإرسال القريب"
            }
        }
    }

    fun sendReciterDownloadsViaNearby(reciterId: String, onNavigateToSync: () -> Unit) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val prefs = preferences.value
            val all = userDataRepo.allDownloads.first()
            val surahNums = all.filter { it.reciterId == reciterId }.map { it.surahNumber }
            if (surahNums.isEmpty()) {
                _isSharingAudioBusy.value = false
                _syncToastMessage.value = "لا توجد سور منزلة لهذا القارئ"
                return@launch
            }
            val zip = storageManager.buildAudioBundleZip(
                mode = prefs.audioStorageMode,
                internalTreeUri = prefs.internalDownloadsTreeUri,
                externalTreeUri = prefs.externalDownloadsTreeUri,
                reciterId = reciterId,
                surahNumbers = surahNums,
                assetsRepo = assetsRepo
            )
            _isSharingAudioBusy.value = false
            if (zip != null) {
                val recName = ReciterCatalog.byId(reciterId).arabicName
                nearbySyncManager.startSendingAudioFile(zip, "تلاوات $recName (${surahNums.size} سورة)")
                onNavigateToSync()
            } else {
                _syncToastMessage.value = "تعذر تجهيز حزمة التلاوات"
            }
        }
    }

    fun importAudioZipFromUri(context: Context, uri: Uri) {
        if (_isSharingAudioBusy.value) return
        viewModelScope.launch {
            _isSharingAudioBusy.value = true
            val summary = withContext(Dispatchers.IO) {
                val destDir = File(context.cacheDir, "incoming_audio").apply { mkdirs() }
                val tmpZip = File(destDir, "picked_${System.currentTimeMillis()}.zip")
                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        BufferedOutputStream(FileOutputStream(tmpZip)).use { out ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                            out.flush()
                        }
                    }
                    tmpZip.exists() && tmpZip.length() > 128
                }.getOrDefault(false)
                if (!copied) {
                    tmpZip.delete()
                    return@withContext null
                }
                val prefs = preferences.value
                val res = storageManager.importAudioBundleZip(
                    zipFile = tmpZip,
                    targetMode = prefs.audioStorageMode,
                    internalTreeUri = prefs.internalDownloadsTreeUri,
                    externalTreeUri = prefs.externalDownloadsTreeUri
                )
                tmpZip.delete()
                res
            }
            _isSharingAudioBusy.value = false
            if (summary != null && summary.ayahCount > 0) {
                userDataRepo.upsertDownloadedSurahs(summary.importedDownloads)
                _storageStatsRefreshTrigger.update { it + 1 }
                _syncToastMessage.value =
                    "تم استيراد ${summary.surahCount} سورة (${summary.ayahCount} آية) للقارئ ${summary.reciterName}"
            } else {
                _syncToastMessage.value = "لم يتم العثور على ملفات تلاوة صالحة داخل الحزمة المختارة"
            }
        }
    }

    // Preferences & Reminders
    fun cycleThemeMode() {
        val modes = ReadingThemeMode.entries
        val next = modes[(modes.indexOf(preferences.value.themeMode) + 1) % modes.size]
        setThemeMode(next)
    }

    fun setThemeMode(mode: ReadingThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDisplayMode(mode: ReadingDisplayMode) {
        viewModelScope.launch { prefsRepo.setDisplayMode(mode) }
    }

    fun setPageFrameStyle(style: PageFrameStyle) {
        viewModelScope.launch { prefsRepo.setPageFrameStyle(style) }
    }

    fun setFlexibleFontSize(sizeSp: Float) {
        viewModelScope.launch { prefsRepo.setFlexibleFontSize(sizeSp) }
    }

    fun setReversePortraitSwipe(reverse: Boolean) {
        viewModelScope.launch { prefsRepo.setReversePortraitSwipe(reverse) }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyReminder(enabled, hour, minute)
            ReminderScheduler.scheduleDailyReminder(getApplication(), enabled, hour, minute)
        }
    }

    fun updateFridayKahfReminder(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setFridayKahfReminder(enabled)
            ReminderScheduler.scheduleFridayKahfReminder(getApplication(), enabled)
        }
    }

    // Nearby Sync (Device-to-Device Only)
    fun startNearbySend() {
        viewModelScope.launch {
            val json = userDataRepo.exportSyncJson(_currentPage.value)
            nearbySyncManager.startSending(json)
        }
    }

    fun startNearbyReceive() {
        nearbySyncManager.startReceiving()
    }

    fun connectNearbyDevice(device: DiscoveredDevice) {
        nearbySyncManager.connectToDevice(device)
    }

    fun stopNearbySync() {
        nearbySyncManager.stopAll()
    }

    fun exportSyncFile(context: Context) {
        viewModelScope.launch {
            val json = userDataRepo.exportSyncJson(_currentPage.value)
            AyahShareHelper.shareJsonFile(context, "mushaf_madinah_sync.json", json)
        }
    }

    fun importSyncFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (json.isNullOrBlank()) {
                _syncToastMessage.value = "تعذر قراءة الملف المختار"
                return@launch
            }
            runCatching {
                val summary = userDataRepo.importSyncJson(json)
                _syncToastMessage.value =
                    "تم الاستيراد: ${summary.importedBookmarks} علامة و ${summary.importedNotes} ملاحظة"
            }.onFailure {
                _syncToastMessage.value = "صيغة ملف المزامنة غير صالحة"
            }
        }
    }

    fun clearToastMessage() {
        _syncToastMessage.value = null
    }

    override fun onCleared() {
        nearbySyncManager.stopAll()
        super.onCleared()
    }
}
