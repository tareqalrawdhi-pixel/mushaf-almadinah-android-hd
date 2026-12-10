package alrawdhi.musahafmadina.audio

import alrawdhi.musahafmadina.data.local.PreferencesRepository
import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.local.UserPreferences
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import alrawdhi.musahafmadina.data.model.ReciterInfo
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class RepeatScope(val arabicLabel: String) {
    CONTINUOUS("تلاوة متصلة"),
    PAGE("تكرار الصفحة"),
    SURAH("تكرار السورة")
}

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasActiveQueue: Boolean = false,
    val currentSurah: Int = 1,
    val currentAyah: Int = 1,
    val currentPage: Int = 1,
    val currentSurahName: String = "",
    val reciterId: String = ReciterCatalog.reciters.first().id,
    val isPlayingOffline: Boolean? = null,
    val repeatScope: RepeatScope = RepeatScope.CONTINUOUS,
    val scopeRepeatCount: Int = 0, // 0 = infinite (∞), 2..10 = fixed cycles
    val currentScopeCycle: Int = 1,
    val ayahRepeatCount: Int = 1, // 1 = no ayah repeat, 3/5/7 = fixed, 0 = infinite (∞)
    val currentAyahRepeat: Int = 0,
    val activeScopePage: Int = 0,
    val activeScopeSurah: Int = 0,
    val errorMessage: String? = null
) {
    val isRepeatActive: Boolean
        get() = repeatScope != RepeatScope.CONTINUOUS || ayahRepeatCount != 1

    val isAyahRepeat3x: Boolean
        get() = ayahRepeatCount == 3
}

class RecitationController(
    private val context: Context,
    private val assetsRepo: QuranAssetsRepository,
    private val storageManager: AudioStorageManager,
    private val prefsRepo: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var currentPrefs: UserPreferences = UserPreferences()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _transitionNotice = MutableStateFlow<String?>(null)
    val transitionNotice: StateFlow<String?> = _transitionNotice.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var queuedAyahs: List<AyahRecord> = emptyList()

    // Tracks continuous playback session across batches and downloaded-surah wraparound
    private var continuousAnchorGlobal: Int = 0
    private var offlineSessionWrapped: Boolean = false
    private var isAdvancingBatch: Boolean = false

    init {
        scope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                currentPrefs = prefs
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update { it.copy(isBuffering = buffering) }
            if (playbackState == Player.STATE_ENDED) {
                val st = _state.value
                if (st.repeatScope == RepeatScope.CONTINUOUS &&
                    st.ayahRepeatCount != 0 &&
                    queuedAyahs.isNotEmpty() &&
                    !isAdvancingBatch
                ) {
                    continueContinuousPlaybackIfNeeded()
                } else {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            currentAyahRepeat = 0,
                            currentScopeCycle = 1
                        )
                    }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController
            val st = _state.value
            val prevSurah = st.currentSurah
            if (controller != null &&
                controller.currentMediaItemIndex == 0 &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                st.repeatScope != RepeatScope.CONTINUOUS &&
                st.ayahRepeatCount != 0
            ) {
                advanceScopeCycle(controller)
            }
            syncCurrentItemFromMediaItem(mediaItem)

            val newSurah = mediaItem?.mediaMetadata?.extras?.getInt("surah", 0) ?: 0
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                currentPrefs.offlineOnlyPlayback &&
                st.repeatScope == RepeatScope.CONTINUOUS &&
                prevSurah in 1..114 &&
                newSurah in 1..114 &&
                newSurah != prevSurah &&
                (newSurah != prevSurah + 1 || newSurah < prevSurah)
            ) {
                _transitionNotice.value =
                    "وضع الأوفلاين: الانتقال إلى ${assetsRepo.getSurahName(newSurah)}"
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION) return
            val controller = mediaController ?: return
            val st = _state.value
            if (st.ayahRepeatCount == 0) {
                _state.update { it.copy(currentAyahRepeat = (it.currentAyahRepeat + 1).coerceAtLeast(1)) }
            } else if (controller.mediaItemCount == 1 && st.repeatScope != RepeatScope.CONTINUOUS) {
                advanceScopeCycle(controller)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "تعذر تشغيل التلاوة. تأكد من الاتصال بالإنترنت أو حمل السورة للاستماع دون اتصال."
                )
            }
        }
    }

    private fun advanceScopeCycle(controller: MediaController) {
        val st = _state.value
        val nextCycle = st.currentScopeCycle + 1
        _state.update { it.copy(currentScopeCycle = nextCycle) }
        if (st.scopeRepeatCount > 0 && nextCycle >= st.scopeRepeatCount) {
            controller.repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    private suspend fun getOrConnectController(): MediaController {
        mediaController?.let { return it }
        val token = SessionToken(context, ComponentName(context, RecitationPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            future.addListener({
                runCatching { future.get() }
                    .onSuccess { controller ->
                        mediaController = controller
                        controller.addListener(playerListener)
                        if (cont.isActive) cont.resumeWith(Result.success(controller))
                    }
                    .onFailure { err ->
                        if (cont.isActive) cont.resumeWith(Result.failure(err))
                    }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    fun clearTransitionNotice() {
        _transitionNotice.value = null
    }

    fun onStorageLocationUpdated(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String
    ) {
        val updatedPrefs = currentPrefs.copy(
            audioStorageMode = mode,
            internalDownloadsTreeUri = internalTreeUri,
            externalDownloadsTreeUri = externalTreeUri
        )
        currentPrefs = updatedPrefs

        val controller = mediaController ?: return
        val st = _state.value
        val snapshotAyahs = queuedAyahs
        if (!st.hasActiveQueue || snapshotAyahs.isEmpty() || controller.mediaItemCount == 0) return

        val curSurah = st.currentSurah
        val curAyah = st.currentAyah
        val wasPlaying = controller.isPlaying
        val positionMs = controller.currentPosition.coerceAtLeast(0L)
        val reciter = ReciterCatalog.byId(st.reciterId)
        val ayahRepeatCount = st.ayahRepeatCount
        val repeatScope = st.repeatScope
        val scopeRepeatCount = st.scopeRepeatCount
        val curScopeCycle = st.currentScopeCycle

        scope.launch {
            val newMediaItems = withContext(Dispatchers.IO) {
                buildMediaItems(snapshotAyahs, reciter, ayahRepeatCount, updatedPrefs)
            }
            if (newMediaItems.isEmpty()) return@launch
            val targetMediaIdx = newMediaItems.indexOfFirst { item ->
                val extras = item.mediaMetadata.extras
                extras?.getInt("surah", 0) == curSurah && extras.getInt("ayah", 0) == curAyah
            }.coerceAtLeast(0)
            val isOffline = newMediaItems.getOrNull(targetMediaIdx)
                ?.mediaMetadata?.extras?.getBoolean("isOffline", false) ?: false

            controller.setMediaItems(newMediaItems, targetMediaIdx, positionMs)
            controller.repeatMode = computeRepeatMode(repeatScope, scopeRepeatCount, curScopeCycle, ayahRepeatCount)
            controller.prepare()
            if (wasPlaying) {
                controller.play()
            }
            _state.update { it.copy(isPlayingOffline = isOffline, errorMessage = null) }
        }
    }

    private fun continueContinuousPlaybackIfNeeded() {
        val lastAyah = queuedAyahs.lastOrNull() ?: run {
            _state.update { it.copy(isPlaying = false, isBuffering = false, currentAyahRepeat = 0, currentScopeCycle = 1) }
            return
        }
        val st = _state.value
        val prefs = currentPrefs
        val maxAyahs = if (st.ayahRepeatCount > 1) 80 else 120

        isAdvancingBatch = true
        scope.launch {
            try {
                assetsRepo.ensureInitialized()
                val allAyahs = assetsRepo.getAllAyahs()
                val reciter = ReciterCatalog.byId(st.reciterId)

                val nextBatch: List<AyahRecord> = withContext(Dispatchers.IO) {
                    if (prefs.offlineOnlyPlayback) {
                        val (batch, wrappedNow) = buildNextOfflineBatchAfter(
                            allAyahs = allAyahs,
                            afterGlobal = lastAyah.globalNumber,
                            anchorGlobal = continuousAnchorGlobal,
                            alreadyWrapped = offlineSessionWrapped,
                            reciterId = reciter.id,
                            prefs = prefs,
                            maxAyahs = maxAyahs
                        )
                        offlineSessionWrapped = wrappedNow
                        batch
                    } else {
                        val lastIdx = allAyahs.indexOfFirst { it.globalNumber == lastAyah.globalNumber }
                        if (lastIdx >= 0 && lastIdx + 1 < allAyahs.size) {
                            allAyahs.subList(lastIdx + 1, minOf(lastIdx + 1 + maxAyahs, allAyahs.size))
                        } else {
                            emptyList()
                        }
                    }
                }

                if (nextBatch.isEmpty()) {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            currentAyahRepeat = 0,
                            currentScopeCycle = 1
                        )
                    }
                    return@launch
                }

                val firstNext = nextBatch.first()
                if (prefs.offlineOnlyPlayback &&
                    firstNext.surah != lastAyah.surah &&
                    (firstNext.surah != lastAyah.surah + 1 || firstNext.surah < lastAyah.surah)
                ) {
                    _transitionNotice.value =
                        "وضع الأوفلاين: الانتقال إلى ${assetsRepo.getSurahName(firstNext.surah)}"
                }

                playQueueWithScope(
                    ayahs = nextBatch,
                    startAyahIndex = 0,
                    reciterId = reciter.id,
                    repeatScope = RepeatScope.CONTINUOUS,
                    scopeRepeatCount = 0,
                    ayahRepeatCount = st.ayahRepeatCount,
                    scopePage = 0,
                    scopeSurah = 0,
                    alreadyFilteredForOffline = true
                )
            } finally {
                isAdvancingBatch = false
            }
        }
    }

    fun playFromAyah(surah: Int, ayah: Int, reciterId: String) {
        scope.launch {
            assetsRepo.ensureInitialized()
            val allAyahs = assetsRepo.getAllAyahs()
            val st = _state.value
            val prefs = currentPrefs
            val startRecord = allAyahs.firstOrNull { it.surah == surah && it.ayah == ayah }
                ?: allAyahs.firstOrNull()
                ?: return@launch

            when (st.repeatScope) {
                RepeatScope.PAGE -> {
                    val pageAyahs = assetsRepo.getAyahsForPage(startRecord.page)
                    val startOffset = pageAyahs.indexOfFirst { it.surah == startRecord.surah && it.ayah == startRecord.ayah }
                        .coerceAtLeast(0)
                    playQueueWithScope(
                        ayahs = pageAyahs,
                        startAyahIndex = startOffset,
                        reciterId = reciterId,
                        repeatScope = RepeatScope.PAGE,
                        scopeRepeatCount = st.scopeRepeatCount,
                        ayahRepeatCount = st.ayahRepeatCount,
                        scopePage = startRecord.page,
                        scopeSurah = 0
                    )
                }
                RepeatScope.SURAH -> {
                    val surahAyahs = allAyahs.filter { it.surah == startRecord.surah }
                    val startOffset = surahAyahs.indexOfFirst { it.surah == startRecord.surah && it.ayah == startRecord.ayah }
                        .coerceAtLeast(0)
                    playQueueWithScope(
                        ayahs = surahAyahs,
                        startAyahIndex = startOffset,
                        reciterId = reciterId,
                        repeatScope = RepeatScope.SURAH,
                        scopeRepeatCount = st.scopeRepeatCount,
                        ayahRepeatCount = st.ayahRepeatCount,
                        scopePage = 0,
                        scopeSurah = startRecord.surah
                    )
                }
                RepeatScope.CONTINUOUS -> {
                    val maxAyahs = if (st.ayahRepeatCount > 1) 80 else 120
                    continuousAnchorGlobal = startRecord.globalNumber
                    offlineSessionWrapped = false

                    if (prefs.offlineOnlyPlayback) {
                        val startDownloaded = withContext(Dispatchers.IO) {
                            storageManager.isAyahDownloaded(
                                prefs.audioStorageMode,
                                prefs.internalDownloadsTreeUri,
                                prefs.externalDownloadsTreeUri,
                                reciterId,
                                startRecord.surah,
                                startRecord.ayah
                            )
                        }
                        if (!startDownloaded) {
                            val reciter = ReciterCatalog.byId(reciterId)
                            _state.update {
                                it.copy(
                                    isPlaying = false,
                                    isBuffering = false,
                                    errorMessage = "وضع عدم الاتصال فقط مفعّل: هذه الآية غير محفوظة لدى ${reciter.arabicName}. قم بتنزيل السورة أو أوقف الوضع للبث."
                                )
                            }
                            return@launch
                        }
                        val (slice, wrappedNow) = withContext(Dispatchers.IO) {
                            buildInitialOfflineContinuousSlice(
                                allAyahs = allAyahs,
                                startRecord = startRecord,
                                reciterId = reciterId,
                                prefs = prefs,
                                maxAyahs = maxAyahs
                            )
                        }
                        offlineSessionWrapped = wrappedNow
                        playQueueWithScope(
                            ayahs = slice,
                            startAyahIndex = 0,
                            reciterId = reciterId,
                            repeatScope = RepeatScope.CONTINUOUS,
                            scopeRepeatCount = 0,
                            ayahRepeatCount = st.ayahRepeatCount,
                            scopePage = 0,
                            scopeSurah = 0,
                            alreadyFilteredForOffline = true
                        )
                    } else {
                        val startIndex = allAyahs.indexOfFirst { it.surah == startRecord.surah && it.ayah == startRecord.ayah }
                            .takeIf { it >= 0 } ?: 0
                        val slice = allAyahs.subList(startIndex, minOf(startIndex + maxAyahs, allAyahs.size))
                        playQueueWithScope(
                            ayahs = slice,
                            startAyahIndex = 0,
                            reciterId = reciterId,
                            repeatScope = RepeatScope.CONTINUOUS,
                            scopeRepeatCount = 0,
                            ayahRepeatCount = st.ayahRepeatCount,
                            scopePage = 0,
                            scopeSurah = 0
                        )
                    }
                }
            }
        }
    }

    fun playPage(page: Int, reciterId: String) {
        scope.launch {
            assetsRepo.ensureInitialized()
            val pageAyahs = assetsRepo.getAyahsForPage(page)
            val first = pageAyahs.firstOrNull() ?: return@launch
            playFromAyah(first.surah, first.ayah, reciterId)
        }
    }

    private suspend fun playQueueWithScope(
        ayahs: List<AyahRecord>,
        startAyahIndex: Int,
        reciterId: String,
        repeatScope: RepeatScope,
        scopeRepeatCount: Int,
        ayahRepeatCount: Int,
        scopePage: Int,
        scopeSurah: Int,
        alreadyFilteredForOffline: Boolean = false
    ) {
        if (ayahs.isEmpty()) return
        val initialIdx = startAyahIndex.coerceIn(0, ayahs.lastIndex)
        val reciter = ReciterCatalog.byId(reciterId)
        val prefs = currentPrefs

        val (effectiveAyahs, safeAyahIdx) = if (prefs.offlineOnlyPlayback && !alreadyFilteredForOffline) {
            val startTarget = ayahs[initialIdx]
            val startDownloaded = withContext(Dispatchers.IO) {
                storageManager.isAyahDownloaded(
                    prefs.audioStorageMode,
                    prefs.internalDownloadsTreeUri,
                    prefs.externalDownloadsTreeUri,
                    reciter.id,
                    startTarget.surah,
                    startTarget.ayah
                )
            }
            if (!startDownloaded) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "وضع عدم الاتصال فقط مفعّل: هذه الآية غير محفوظة لدى ${reciter.arabicName}. قم بتنزيل السورة أو أوقف الوضع للبث."
                    )
                }
                return
            }
            val downloadedSet = withContext(Dispatchers.IO) {
                storageManager.getDownloadedSurahNumbers(
                    prefs.audioStorageMode,
                    prefs.internalDownloadsTreeUri,
                    prefs.externalDownloadsTreeUri,
                    reciter.id
                )
            }
            val offlineFiltered = withContext(Dispatchers.IO) {
                val tail = ayahs.drop(initialIdx).filter { rec ->
                    rec.surah in downloadedSet &&
                        storageManager.isAyahDownloaded(
                            prefs.audioStorageMode,
                            prefs.internalDownloadsTreeUri,
                            prefs.externalDownloadsTreeUri,
                            reciter.id,
                            rec.surah,
                            rec.ayah
                        )
                }
                if (repeatScope == RepeatScope.CONTINUOUS) {
                    tail
                } else {
                    ayahs.filter { rec ->
                        rec.surah in downloadedSet &&
                            storageManager.isAyahDownloaded(
                                prefs.audioStorageMode,
                                prefs.internalDownloadsTreeUri,
                                prefs.externalDownloadsTreeUri,
                                reciter.id,
                                rec.surah,
                                rec.ayah
                            )
                    }
                }
            }
            val newIdx = if (repeatScope == RepeatScope.CONTINUOUS) {
                0
            } else {
                offlineFiltered.indexOfFirst { it.surah == startTarget.surah && it.ayah == startTarget.ayah }
                    .coerceAtLeast(0)
            }
            offlineFiltered to newIdx
        } else {
            ayahs to initialIdx
        }

        if (effectiveAyahs.isEmpty()) return
        queuedAyahs = effectiveAyahs
        val mediaItems = withContext(Dispatchers.IO) {
            buildMediaItems(effectiveAyahs, reciter, ayahRepeatCount, prefs)
        }
        val perAyahCopies = if (ayahRepeatCount > 1) ayahRepeatCount else 1
        val startMediaIdx = (safeAyahIdx * perAyahCopies).coerceIn(0, mediaItems.lastIndex)

        runCatching {
            val controller = getOrConnectController()
            controller.setMediaItems(mediaItems, startMediaIdx, 0L)
            controller.repeatMode = computeRepeatMode(repeatScope, scopeRepeatCount, currentCycle = 1, ayahRepeatCount)
            controller.prepare()
            controller.play()

            val firstItem = effectiveAyahs[safeAyahIdx]
            val isOffline = mediaItems[startMediaIdx].mediaMetadata.extras?.getBoolean("isOffline", false) ?: false
            _state.update {
                it.copy(
                    hasActiveQueue = true,
                    isPlaying = true,
                    isBuffering = !isOffline,
                    currentSurah = firstItem.surah,
                    currentAyah = firstItem.ayah,
                    currentPage = firstItem.page,
                    currentSurahName = assetsRepo.getSurahName(firstItem.surah),
                    reciterId = reciter.id,
                    isPlayingOffline = isOffline,
                    repeatScope = repeatScope,
                    scopeRepeatCount = scopeRepeatCount,
                    currentScopeCycle = 1,
                    ayahRepeatCount = ayahRepeatCount,
                    currentAyahRepeat = if (ayahRepeatCount != 1) 1 else 0,
                    activeScopePage = scopePage,
                    activeScopeSurah = scopeSurah,
                    errorMessage = null
                )
            }
        }.onFailure {
            _state.update {
                it.copy(errorMessage = "تعذر تشغيل مشغل التلاوة")
            }
        }
    }

    private fun buildInitialOfflineContinuousSlice(
        allAyahs: List<AyahRecord>,
        startRecord: AyahRecord,
        reciterId: String,
        prefs: UserPreferences,
        maxAyahs: Int
    ): Pair<List<AyahRecord>, Boolean> {
        val downloadedSurahs = storageManager.getDownloadedSurahNumbers(
            prefs.audioStorageMode,
            prefs.internalDownloadsTreeUri,
            prefs.externalDownloadsTreeUri,
            reciterId
        )
        if (downloadedSurahs.isEmpty()) return emptyList<AyahRecord>() to false

        val collected = ArrayList<AyahRecord>(maxAyahs)
        // 1. Forward from startRecord to end of Mushaf (jumping over non-downloaded surahs)
        for (rec in allAyahs) {
            if (rec.globalNumber < startRecord.globalNumber) continue
            if (rec.surah !in downloadedSurahs) continue
            if (storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciterId, rec.surah, rec.ayah)) {
                collected.add(rec)
                if (collected.size >= maxAyahs) return collected to false
            }
        }
        // 2. Wrap around once to downloaded surahs before startRecord (if any)
        var wrapped = false
        for (rec in allAyahs) {
            if (rec.globalNumber >= startRecord.globalNumber) break
            if (rec.surah !in downloadedSurahs) continue
            if (storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciterId, rec.surah, rec.ayah)) {
                wrapped = true
                collected.add(rec)
                if (collected.size >= maxAyahs) return collected to true
            }
        }
        return collected to wrapped
    }

    private fun buildNextOfflineBatchAfter(
        allAyahs: List<AyahRecord>,
        afterGlobal: Int,
        anchorGlobal: Int,
        alreadyWrapped: Boolean,
        reciterId: String,
        prefs: UserPreferences,
        maxAyahs: Int
    ): Pair<List<AyahRecord>, Boolean> {
        val downloadedSurahs = storageManager.getDownloadedSurahNumbers(
            prefs.audioStorageMode,
            prefs.internalDownloadsTreeUri,
            prefs.externalDownloadsTreeUri,
            reciterId
        )
        if (downloadedSurahs.isEmpty()) return emptyList<AyahRecord>() to alreadyWrapped

        val collected = ArrayList<AyahRecord>(maxAyahs)
        var wrapped = alreadyWrapped

        if (!alreadyWrapped) {
            // Continue forward from afterGlobal to end of Mushaf
            for (rec in allAyahs) {
                if (rec.globalNumber <= afterGlobal) continue
                if (rec.surah !in downloadedSurahs) continue
                if (storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciterId, rec.surah, rec.ayah)) {
                    collected.add(rec)
                    if (collected.size >= maxAyahs) return collected to false
                }
            }
            // Wrap around to downloaded surahs before anchorGlobal
            for (rec in allAyahs) {
                if (rec.globalNumber >= anchorGlobal) break
                if (rec.surah !in downloadedSurahs) continue
                if (storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciterId, rec.surah, rec.ayah)) {
                    wrapped = true
                    collected.add(rec)
                    if (collected.size >= maxAyahs) return collected to true
                }
            }
        } else {
            // Already wrapped: continue in [afterGlobal + 1 .. anchorGlobal - 1]
            for (rec in allAyahs) {
                if (rec.globalNumber <= afterGlobal) continue
                if (rec.globalNumber >= anchorGlobal) break
                if (rec.surah !in downloadedSurahs) continue
                if (storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciterId, rec.surah, rec.ayah)) {
                    collected.add(rec)
                    if (collected.size >= maxAyahs) return collected to true
                }
            }
        }
        return collected to wrapped
    }

    private fun computeRepeatMode(
        repeatScope: RepeatScope,
        scopeRepeatCount: Int,
        currentCycle: Int,
        ayahRepeatCount: Int
    ): Int {
        return when {
            ayahRepeatCount == 0 -> Player.REPEAT_MODE_ONE
            repeatScope == RepeatScope.CONTINUOUS -> Player.REPEAT_MODE_OFF
            scopeRepeatCount == 0 -> Player.REPEAT_MODE_ALL
            currentCycle < scopeRepeatCount -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun buildMediaItems(
        ayahs: List<AyahRecord>,
        reciter: ReciterInfo,
        ayahRepeatCount: Int,
        prefs: UserPreferences = currentPrefs
    ): List<MediaItem> {
        return if (ayahRepeatCount <= 1) {
            ayahs.map { record ->
                buildMediaItem(record, reciter, repeatIndex = 0, totalAyahRepeats = ayahRepeatCount, prefs = prefs)
            }
        } else {
            ayahs.flatMap { record ->
                (1..ayahRepeatCount).map { rep ->
                    buildMediaItem(record, reciter, repeatIndex = rep, totalAyahRepeats = ayahRepeatCount, prefs = prefs)
                }
            }
        }
    }

    fun configureRepeat(
        repeatScope: RepeatScope,
        scopeRepeatCount: Int,
        ayahRepeatCount: Int,
        fallbackPage: Int,
        reciterId: String,
        startImmediately: Boolean = false
    ) {
        scope.launch {
            assetsRepo.ensureInitialized()
            val allAyahs = assetsRepo.getAllAyahs()
            val st = _state.value
            val prefs = currentPrefs
            val hasQueue = st.hasActiveQueue && mediaController != null && (mediaController?.mediaItemCount ?: 0) > 0

            val targetPage = if (hasQueue) st.currentPage else fallbackPage
            val pageAyahs = assetsRepo.getAyahsForPage(targetPage)
            val targetSurah = if (hasQueue) st.currentSurah else (pageAyahs.firstOrNull()?.surah ?: 1)

            val scopePage = if (repeatScope == RepeatScope.PAGE) targetPage else 0
            val scopeSurah = if (repeatScope == RepeatScope.SURAH) targetSurah else 0

            _state.update {
                it.copy(
                    repeatScope = repeatScope,
                    scopeRepeatCount = if (repeatScope == RepeatScope.CONTINUOUS) 0 else scopeRepeatCount,
                    currentScopeCycle = 1,
                    ayahRepeatCount = ayahRepeatCount,
                    currentAyahRepeat = if (ayahRepeatCount != 1 && hasQueue) 1 else 0,
                    activeScopePage = scopePage,
                    activeScopeSurah = scopeSurah
                )
            }

            if (!hasQueue) {
                if (startImmediately) {
                    val startRecord = when (repeatScope) {
                        RepeatScope.PAGE -> pageAyahs.firstOrNull()
                        RepeatScope.SURAH -> allAyahs.firstOrNull { it.surah == targetSurah }
                        RepeatScope.CONTINUOUS -> pageAyahs.firstOrNull()
                    } ?: return@launch
                    playFromAyah(startRecord.surah, startRecord.ayah, reciterId)
                }
                return@launch
            }

            val controller = mediaController ?: return@launch
            val reciter = ReciterCatalog.byId(st.reciterId)
            val curSurah = st.currentSurah
            val curAyah = st.currentAyah
            val curRecord = allAyahs.firstOrNull { it.surah == curSurah && it.ayah == curAyah }
                ?: allAyahs.firstOrNull()
                ?: return@launch

            val targetAyahs: List<AyahRecord> = withContext(Dispatchers.IO) {
                when (repeatScope) {
                    RepeatScope.PAGE -> {
                        if (prefs.offlineOnlyPlayback) {
                            pageAyahs.filter {
                                storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciter.id, it.surah, it.ayah)
                            }
                        } else pageAyahs
                    }
                    RepeatScope.SURAH -> {
                        val surahAyahs = allAyahs.filter { it.surah == targetSurah }
                        if (prefs.offlineOnlyPlayback) {
                            surahAyahs.filter {
                                storageManager.isAyahDownloaded(prefs.audioStorageMode, prefs.internalDownloadsTreeUri, prefs.externalDownloadsTreeUri, reciter.id, it.surah, it.ayah)
                            }
                        } else surahAyahs
                    }
                    RepeatScope.CONTINUOUS -> {
                        val maxAyahs = if (ayahRepeatCount > 1) 80 else 120
                        continuousAnchorGlobal = curRecord.globalNumber
                        if (prefs.offlineOnlyPlayback) {
                            val (slice, wrappedNow) = buildInitialOfflineContinuousSlice(
                                allAyahs = allAyahs,
                                startRecord = curRecord,
                                reciterId = reciter.id,
                                prefs = prefs,
                                maxAyahs = maxAyahs
                            )
                            offlineSessionWrapped = wrappedNow
                            slice
                        } else {
                            offlineSessionWrapped = false
                            val idx = allAyahs.indexOfFirst { it.surah == curSurah && it.ayah == curAyah }.coerceAtLeast(0)
                            allAyahs.subList(idx, minOf(idx + maxAyahs, allAyahs.size))
                        }
                    }
                }
            }
            if (targetAyahs.isEmpty()) return@launch

            val curIdxInTarget = targetAyahs.indexOfFirst { it.surah == curSurah && it.ayah == curAyah }
            if (curIdxInTarget >= 0) {
                queuedAyahs = targetAyahs
                val curMediaIdx = controller.currentMediaItemIndex.coerceIn(0, controller.mediaItemCount - 1)
                val activeRecord = targetAyahs[curIdxInTarget]

                val (remainingCurrentReps, itemsAfter, itemsBefore) = withContext(Dispatchers.IO) {
                    val rem = if (ayahRepeatCount > 1) {
                        val alreadyAt = st.currentAyahRepeat.coerceAtLeast(1)
                        if (alreadyAt < ayahRepeatCount) {
                            ((alreadyAt + 1)..ayahRepeatCount).map { rep ->
                                buildMediaItem(activeRecord, reciter, repeatIndex = rep, totalAyahRepeats = ayahRepeatCount, prefs = prefs)
                            }
                        } else emptyList()
                    } else emptyList()

                    val after = buildMediaItems(
                        targetAyahs.subList(curIdxInTarget + 1, targetAyahs.size),
                        reciter,
                        ayahRepeatCount,
                        prefs
                    )
                    val before = if (repeatScope != RepeatScope.CONTINUOUS && curIdxInTarget > 0) {
                        buildMediaItems(
                            targetAyahs.subList(0, curIdxInTarget),
                            reciter,
                            ayahRepeatCount,
                            prefs
                        )
                    } else emptyList()
                    Triple(rem, after, before)
                }

                controller.replaceMediaItems(curMediaIdx + 1, controller.mediaItemCount, remainingCurrentReps + itemsAfter)
                if (curMediaIdx > 0 || itemsBefore.isNotEmpty()) {
                    controller.replaceMediaItems(0, curMediaIdx, itemsBefore)
                }
                controller.repeatMode = computeRepeatMode(repeatScope, scopeRepeatCount, currentCycle = 1, ayahRepeatCount)
                if (startImmediately && !controller.isPlaying) {
                    controller.play()
                }
            } else {
                val first = targetAyahs.first()
                playFromAyah(first.surah, first.ayah, st.reciterId)
            }
        }
    }

    fun disableAllRepeat() {
        val st = _state.value
        _state.update {
            it.copy(
                repeatScope = RepeatScope.CONTINUOUS,
                scopeRepeatCount = 0,
                currentScopeCycle = 1,
                ayahRepeatCount = 1,
                currentAyahRepeat = 0,
                activeScopePage = 0,
                activeScopeSurah = 0
            )
        }
        val controller = mediaController ?: return
        if (!st.hasActiveQueue || controller.mediaItemCount == 0) return
        configureRepeat(
            repeatScope = RepeatScope.CONTINUOUS,
            scopeRepeatCount = 0,
            ayahRepeatCount = 1,
            fallbackPage = st.currentPage,
            reciterId = st.reciterId,
            startImmediately = false
        )
    }

    fun toggleAyahRepeat3x() {
        val st = _state.value
        val nextAyahRepeat = if (st.ayahRepeatCount == 3) 1 else 3
        configureRepeat(
            repeatScope = st.repeatScope,
            scopeRepeatCount = st.scopeRepeatCount,
            ayahRepeatCount = nextAyahRepeat,
            fallbackPage = st.currentPage,
            reciterId = st.reciterId,
            startImmediately = false
        )
    }

    fun togglePlayPause(fallbackPage: Int, reciterId: String) {
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playPage(fallbackPage, reciterId)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playerError != null || controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            if (controller.playbackState == Player.STATE_ENDED) {
                _state.update { it.copy(currentScopeCycle = 1) }
                val st = _state.value
                controller.repeatMode = computeRepeatMode(
                    st.repeatScope,
                    st.scopeRepeatCount,
                    currentCycle = 1,
                    st.ayahRepeatCount
                )
                controller.seekTo(0, 0L)
            }
            controller.play()
        }
    }

    fun skipToNextSurah() {
        scope.launch {
            assetsRepo.ensureInitialized()
            val curSurah = _state.value.currentSurah
            val reciterId = _state.value.reciterId
            val prefs = currentPrefs
            val allAyahs = assetsRepo.getAllAyahs()

            if (prefs.offlineOnlyPlayback) {
                val downloaded = withContext(Dispatchers.IO) {
                    storageManager.getDownloadedSurahNumbers(
                        prefs.audioStorageMode,
                        prefs.internalDownloadsTreeUri,
                        prefs.externalDownloadsTreeUri,
                        reciterId
                    ).sorted()
                }
                if (downloaded.isEmpty()) {
                    _state.update {
                        it.copy(errorMessage = "لا توجد سور محمّلة لهذا القارئ في وضع عدم الاتصال.")
                    }
                    return@launch
                }
                val targetSurah = downloaded.firstOrNull { it > curSurah }
                    ?: downloaded.firstOrNull { it != curSurah }
                    ?: run {
                        _transitionNotice.value = "السورة الحالية هي الوحيدة المحمّلة لدى هذا القارئ"
                        return@launch
                    }
                val firstAyah = allAyahs.firstOrNull { it.surah == targetSurah } ?: return@launch
                playFromAyah(firstAyah.surah, firstAyah.ayah, reciterId)
                return@launch
            }

            if (curSurah < 114) {
                val nextSurah = curSurah + 1
                val firstAyah = allAyahs.firstOrNull { it.surah == nextSurah }
                if (firstAyah != null) {
                    playFromAyah(firstAyah.surah, firstAyah.ayah, reciterId)
                }
            }
        }
    }

    fun skipToPreviousSurah() {
        scope.launch {
            assetsRepo.ensureInitialized()
            val curSurah = _state.value.currentSurah
            val reciterId = _state.value.reciterId
            val prefs = currentPrefs
            val allAyahs = assetsRepo.getAllAyahs()

            if (prefs.offlineOnlyPlayback) {
                val downloaded = withContext(Dispatchers.IO) {
                    storageManager.getDownloadedSurahNumbers(
                        prefs.audioStorageMode,
                        prefs.internalDownloadsTreeUri,
                        prefs.externalDownloadsTreeUri,
                        reciterId
                    ).sorted()
                }
                if (downloaded.isEmpty()) {
                    _state.update {
                        it.copy(errorMessage = "لا توجد سور محمّلة لهذا القارئ في وضع عدم الاتصال.")
                    }
                    return@launch
                }
                val targetSurah = downloaded.lastOrNull { it < curSurah }
                    ?: downloaded.lastOrNull { it != curSurah }
                    ?: run {
                        _transitionNotice.value = "السورة الحالية هي الوحيدة المحمّلة لدى هذا القارئ"
                        return@launch
                    }
                val firstAyah = allAyahs.firstOrNull { it.surah == targetSurah } ?: return@launch
                playFromAyah(firstAyah.surah, firstAyah.ayah, reciterId)
                return@launch
            }

            if (curSurah > 1) {
                val prevSurah = curSurah - 1
                val firstAyah = allAyahs.firstOrNull { it.surah == prevSurah }
                if (firstAyah != null) {
                    playFromAyah(firstAyah.surah, firstAyah.ayah, reciterId)
                }
            }
        }
    }

    fun playSurah(surahNumber: Int) {
        scope.launch {
            assetsRepo.ensureInitialized()
            val allAyahs = assetsRepo.getAllAyahs()
            val firstAyah = allAyahs.firstOrNull { it.surah == surahNumber }
            if (firstAyah != null) {
                playFromAyah(firstAyah.surah, firstAyah.ayah, _state.value.reciterId)
            }
        }
    }

    fun skipToNextAyah() {
        val controller = mediaController ?: return
        val curIdx = controller.currentMediaItemIndex
        val curSurah = _state.value.currentSurah
        val curAyah = _state.value.currentAyah
        for (i in (curIdx + 1) until controller.mediaItemCount) {
            val extras = controller.getMediaItemAt(i).mediaMetadata.extras ?: continue
            if (extras.getInt("surah", 0) != curSurah || extras.getInt("ayah", 0) != curAyah) {
                controller.seekTo(i, 0L)
                return
            }
        }
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (_state.value.repeatScope == RepeatScope.CONTINUOUS && _state.value.ayahRepeatCount != 0) {
            continueContinuousPlaybackIfNeeded()
        }
    }

    fun skipToPreviousAyah() {
        val controller = mediaController ?: return
        val curIdx = controller.currentMediaItemIndex
        val curSurah = _state.value.currentSurah
        val curAyah = _state.value.currentAyah
        var targetSurah = 0
        var targetAyah = 0
        var firstIdxOfPrevAyah = -1
        for (i in (curIdx - 1) downTo 0) {
            val extras = controller.getMediaItemAt(i).mediaMetadata.extras ?: continue
            val s = extras.getInt("surah", 0)
            val a = extras.getInt("ayah", 0)
            if (targetSurah == 0) {
                if (s != curSurah || a != curAyah) {
                    targetSurah = s
                    targetAyah = a
                    firstIdxOfPrevAyah = i
                }
            } else if (s == targetSurah && a == targetAyah) {
                firstIdxOfPrevAyah = i
            } else {
                break
            }
        }
        if (firstIdxOfPrevAyah >= 0) {
            controller.seekTo(firstIdxOfPrevAyah, 0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        }
    }

    fun stopPlayback() {
        mediaController?.pause()
        mediaController?.stop()
        mediaController?.repeatMode = Player.REPEAT_MODE_OFF
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                hasActiveQueue = false,
                isPlayingOffline = null,
                currentAyahRepeat = 0,
                currentScopeCycle = 1
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun setReciter(reciterId: String) {
        val wasPlaying = _state.value.isPlaying
        val currentSurah = _state.value.currentSurah
        val currentAyah = _state.value.currentAyah
        _state.update { it.copy(reciterId = reciterId) }
        if (wasPlaying) {
            playFromAyah(currentSurah, currentAyah, reciterId)
        }
    }

    private fun syncCurrentItemFromMediaItem(mediaItem: MediaItem?) {
        val extras = mediaItem?.mediaMetadata?.extras ?: return
        val surah = extras.getInt("surah", 0)
        val ayah = extras.getInt("ayah", 0)
        val page = extras.getInt("page", 0)
        val repeatIndex = extras.getInt("repeatIndex", 0)
        val isOffline = extras.getBoolean("isOffline", false)
        if (surah > 0 && ayah > 0 && page > 0) {
            _state.update {
                it.copy(
                    hasActiveQueue = true,
                    currentSurah = surah,
                    currentAyah = ayah,
                    currentPage = page,
                    currentSurahName = assetsRepo.getSurahName(surah),
                    isPlayingOffline = isOffline,
                    currentAyahRepeat = when {
                        it.ayahRepeatCount == 0 -> 1
                        it.ayahRepeatCount > 1 -> repeatIndex.coerceIn(1, it.ayahRepeatCount)
                        else -> 0
                    },
                    errorMessage = null
                )
            }
        }
    }

    private fun buildMediaItem(
        record: AyahRecord,
        reciter: ReciterInfo,
        repeatIndex: Int = 0,
        totalAyahRepeats: Int = 1,
        prefs: UserPreferences = currentPrefs
    ): MediaItem {
        val localUri = storageManager.resolvePlaybackUri(
            mode = prefs.audioStorageMode,
            internalTreeUri = prefs.internalDownloadsTreeUri,
            externalTreeUri = prefs.externalDownloadsTreeUri,
            reciterId = reciter.id,
            surah = record.surah,
            ayah = record.ayah
        )
        val isOffline = localUri != null
        val uri = localUri ?: Uri.parse(remoteAyahUrl(reciter.everyAyahFolder, record.surah, record.ayah))
        val surahName = assetsRepo.getSurahName(record.surah)
        val extras = Bundle().apply {
            putInt("surah", record.surah)
            putInt("ayah", record.ayah)
            putInt("page", record.page)
            putInt("repeatIndex", repeatIndex)
            putBoolean("isOffline", isOffline)
        }
        val titleText = if (totalAyahRepeats > 1 && repeatIndex in 1..totalAyahRepeats) {
            "$surahName - آية ${record.ayah} ($repeatIndex/$totalAyahRepeats)"
        } else {
            "$surahName - آية ${record.ayah}"
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(titleText)
            .setArtist(reciter.arabicName)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId("${reciter.id}:${record.surah}:${record.ayah}:$repeatIndex")
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun release() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
    }

    companion object {
        fun localAudioFile(context: Context, reciterId: String, surah: Int, ayah: Int): File {
            val dir = File(context.filesDir, String.format(Locale.US, "audio/%s/%03d", reciterId, surah))
            return File(dir, String.format(Locale.US, "%03d%03d.mp3", surah, ayah))
        }

        fun remoteAyahUrl(folder: String, surah: Int, ayah: Int): String {
            return String.format(Locale.US, "https://everyayah.com/data/%s/%03d%03d.mp3", folder, surah, ayah)
        }
    }
}
