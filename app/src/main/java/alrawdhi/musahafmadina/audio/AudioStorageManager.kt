package alrawdhi.musahafmadina.audio

import alrawdhi.musahafmadina.data.local.DownloadedAudioEntity
import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import alrawdhi.musahafmadina.data.model.ReciterInfo
import alrawdhi.musahafmadina.data.model.SurahInfo
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class StorageLocationStats(
    val mode: AudioStorageMode,
    val isAvailable: Boolean,
    val pathLabel: String,
    val availableBytes: Long,
    val usedAudioBytes: Long
)

data class ReciterStorageSummary(
    val reciter: ReciterInfo,
    val surahCount: Int,
    val totalBytes: Long,
    val surahNumbers: List<Int>
)

data class AudioMigrationProgress(
    val isMigrating: Boolean = false,
    val movedCount: Int = 0,
    val totalCount: Int = 0,
    val statusText: String = ""
)

data class ImportedAudioSummary(
    val reciterName: String,
    val reciterId: String,
    val surahCount: Int,
    val ayahCount: Int,
    val importedDownloads: List<DownloadedAudioEntity>
)

data class ScanRecoveryResult(
    val recoveredDownloads: List<DownloadedAudioEntity>,
    val partialSurahCount: Int
)

class AudioStorageManager(private val context: Context) {

    private val safDirCache = ConcurrentHashMap<String, Uri>()
    private val safWriteLock = Any()

    // In-memory index for MediaStore.Downloads entries: key = "reciterId|surah|ayah"
    private val mediaStoreUriCache = ConcurrentHashMap<String, MediaStoreAudioEntry>()
    @Volatile
    private var mediaStoreCacheLoaded = false

    private data class MediaStoreAudioEntry(
        val uri: Uri,
        val sizeBytes: Long,
        val reciterId: String,
        val surah: Int,
        val ayah: Int
    )

    fun clearCaches() {
        safDirCache.clear()
        mediaStoreUriCache.clear()
        mediaStoreCacheLoaded = false
    }

    fun hasRemovableSdCard(): Boolean {
        val dirs = context.getExternalFilesDirs(null).filterNotNull()
        return dirs.drop(1).any { dir ->
            runCatching { Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED }.getOrDefault(false)
        }
    }

    fun getRemovableSdRootDir(): File? {
        val dirs = context.getExternalFilesDirs(null).filterNotNull()
        return dirs.drop(1).firstOrNull { dir ->
            runCatching { Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED }.getOrDefault(false)
        }
    }

    fun getFileAudioRoot(mode: AudioStorageMode): File? {
        return when (mode) {
            AudioStorageMode.APP_INTERNAL -> File(context.filesDir, "audio")
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    File(downloads, APP_FOLDER_NAME)
                } else {
                    null
                }
            }
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> null
        }
    }

    fun resolveLocalFile(mode: AudioStorageMode, reciterId: String, surah: Int, ayah: Int): File? {
        val root = getFileAudioRoot(mode) ?: return null
        val dir = File(root, String.format(Locale.US, "%s/%03d", reciterId, surah))
        return File(dir, String.format(Locale.US, "%03d%03d.mp3", surah, ayah))
    }

    fun getStatsForMode(
        mode: AudioStorageMode,
        internalTreeUri: String = "",
        externalTreeUri: String = ""
    ): StorageLocationStats {
        return when (mode) {
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> {
                val downloadsDir = runCatching {
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                }.getOrNull()
                val avail = if (downloadsDir != null && downloadsDir.exists()) {
                    safeAvailableBytes(downloadsDir)
                } else {
                    safeAvailableBytes(context.filesDir)
                }
                val tree = internalTreeUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                val hasValidTree = tree != null && hasPersistableAccess(tree)
                val usedBytes = computeMediaStoreTotalSize() +
                    (if (hasValidTree && tree != null) computeSafAudioSize(tree) else 0L) +
                    (getFileAudioRoot(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL)?.let { computeDirectorySize(it) } ?: 0L)

                val label = if (hasValidTree) {
                    val folderLabel = tree?.lastPathSegment?.substringAfter(':') ?: APP_FOLDER_NAME
                    "مربوط: $folderLabel"
                } else {
                    "Download/$APP_FOLDER_NAME"
                }
                StorageLocationStats(
                    mode = mode,
                    isAvailable = true,
                    pathLabel = label,
                    availableBytes = avail,
                    usedAudioBytes = usedBytes
                )
            }
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> {
                val tree = externalTreeUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                val valid = tree != null && hasPersistableAccess(tree)
                val sdDir = getRemovableSdRootDir()
                val usedSafBytes = if (valid && tree != null) computeSafAudioSize(tree) else 0L
                val avail = if (sdDir != null) safeAvailableBytes(sdDir) else 0L
                val label = when {
                    valid -> tree?.lastPathSegment?.substringAfter(':') ?: "مجلد الذاكرة الخارجية المختار"
                    sdDir != null -> "بطاقة SD متوفرة — اضغط لاختيار مجلد الحفظ"
                    else -> "اختر مجلد الذاكرة الخارجية أو بطاقة SD"
                }
                StorageLocationStats(
                    mode = mode,
                    isAvailable = true,
                    pathLabel = label,
                    availableBytes = avail,
                    usedAudioBytes = usedSafBytes
                )
            }
            AudioStorageMode.APP_INTERNAL -> {
                val root = File(context.filesDir, "audio")
                StorageLocationStats(
                    mode = mode,
                    isAvailable = true,
                    pathLabel = "ملفات التطبيق الداخلية (تُحذف عند إزالة التطبيق)",
                    availableBytes = safeAvailableBytes(context.filesDir),
                    usedAudioBytes = computeDirectorySize(root)
                )
            }
        }
    }

    fun hasPersistableAccess(treeUri: Uri): Boolean {
        val persisted = context.contentResolver.persistedUriPermissions
        return persisted.any { it.uri == treeUri && it.isReadPermission && it.isWritePermission }
    }

    fun getDownloadedSurahNumbers(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String
    ): Set<Int> {
        val result = mutableSetOf<Int>()

        // 1. App internal + legacy file roots
        collectAllReadableFileRoots().forEach { root ->
            val recDir = File(root, reciterId)
            if (recDir.exists() && recDir.isDirectory) {
                recDir.listFiles()?.forEach { surahDir ->
                    if (surahDir.isDirectory) {
                        val surahNum = surahDir.name.toIntOrNull()
                        if (surahNum != null && surahNum in 1..114) {
                            val hasAudio = surahDir.listFiles()?.any {
                                it.isFile && it.extension.equals("mp3", ignoreCase = true) && it.length() > 512
                            } == true
                            if (hasAudio) result.add(surahNum)
                        }
                    }
                }
            }
        }

        // 2. MediaStore.Downloads (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ensureMediaStoreIndexLoaded()
            mediaStoreUriCache.values.forEach { entry ->
                if (entry.reciterId == reciterId && entry.surah in 1..114 && entry.sizeBytes > 512L) {
                    result.add(entry.surah)
                }
            }
        }

        // 3. SAF trees (Internal Downloads recovery & External Downloads SD)
        listOf(internalTreeUri, externalTreeUri).filter { it.isNotBlank() }.distinct().forEach { rawUri ->
            collectSurahsInSafTree(rawUri, reciterId, result)
        }

        // Ensure `mode` parameter is referenced cleanly (prioritized via resolvePlaybackUri)
        if (mode == AudioStorageMode.APP_INTERNAL && result.isEmpty()) {
            return emptySet()
        }
        return result
    }

    private fun collectSurahsInSafTree(rawTreeUri: String, reciterId: String, outSet: MutableSet<Int>) {
        runCatching {
            val tree = Uri.parse(rawTreeUri)
            if (!hasPersistableAccess(tree)) return
            val appRoot = findExistingSafAppRoot(tree) ?: return
            val recDir = findExistingChildDir(tree, appRoot, reciterId) ?: return
            listSafChildren(tree, recDir).filter { it.isDir }.forEach { surahNode ->
                val surahNum = surahNode.name.toIntOrNull()
                if (surahNum != null && surahNum in 1..114) {
                    val hasAudio = listSafChildren(tree, surahNode.uri).any {
                        !it.isDir && it.name.endsWith(".mp3", ignoreCase = true)
                    }
                    if (hasAudio) outSet.add(surahNum)
                }
            }
        }
    }

    fun isAyahDownloaded(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        ayah: Int
    ): Boolean {
        return resolvePlaybackUri(mode, internalTreeUri, externalTreeUri, reciterId, surah, ayah) != null
    }

    fun resolvePlaybackUri(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        ayah: Int
    ): Uri? {
        // 1. Check active configured mode first
        findUriInMode(mode, internalTreeUri, externalTreeUri, reciterId, surah, ayah)?.let { return it }

        // 2. Fallback across all other accessible roots so no previously downloaded audio is missed
        if (mode != AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL) {
            findUriInMode(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL, internalTreeUri, externalTreeUri, reciterId, surah, ayah)
                ?.let { return it }
        }
        if (mode != AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && externalTreeUri.isNotBlank()) {
            findUriInMode(AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL, internalTreeUri, externalTreeUri, reciterId, surah, ayah)
                ?.let { return it }
        }
        if (mode != AudioStorageMode.APP_INTERNAL) {
            findUriInMode(AudioStorageMode.APP_INTERNAL, internalTreeUri, externalTreeUri, reciterId, surah, ayah)
                ?.let { return it }
        }

        // Legacy external app dir fallback if user upgraded from an older version
        findUriInLegacyExternalAppDirs(reciterId, surah, ayah)?.let { return it }
        return null
    }

    private fun findUriInMode(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        ayah: Int
    ): Uri? {
        return when (mode) {
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> {
                if (internalTreeUri.isNotBlank()) {
                    val tree = Uri.parse(internalTreeUri)
                    if (hasPersistableAccess(tree)) {
                        findSafAudioFileUri(tree, reciterId, surah, ayah)?.let { return it }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    findMediaStoreAudioUri(reciterId, surah, ayah)?.let { return it }
                }
                val directFile = resolveLocalFile(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL, reciterId, surah, ayah)
                if (directFile != null && directFile.exists() && directFile.length() > 512L) {
                    Uri.fromFile(directFile)
                } else {
                    null
                }
            }
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> {
                if (externalTreeUri.isBlank()) return null
                val tree = Uri.parse(externalTreeUri)
                if (!hasPersistableAccess(tree)) return null
                findSafAudioFileUri(tree, reciterId, surah, ayah)
            }
            AudioStorageMode.APP_INTERNAL -> {
                val f = resolveLocalFile(AudioStorageMode.APP_INTERNAL, reciterId, surah, ayah)
                if (f != null && f.exists() && f.length() > 512L) Uri.fromFile(f) else null
            }
        }
    }

    private fun findUriInLegacyExternalAppDirs(reciterId: String, surah: Int, ayah: Int): Uri? {
        return context.getExternalFilesDirs(null).filterNotNull().firstNotNullOfOrNull { base ->
            val mounted = runCatching {
                Environment.getExternalStorageState(base) == Environment.MEDIA_MOUNTED
            }.getOrDefault(false)
            if (!mounted) return@firstNotNullOfOrNull null
            val f = File(base, String.format(Locale.US, "audio/%s/%03d/%03d%03d.mp3", reciterId, surah, surah, ayah))
            if (f.exists() && f.length() > 512L) Uri.fromFile(f) else null
        }
    }

    suspend fun saveAyahAudio(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        ayah: Int,
        bytes: ByteArray
    ): Boolean = withContext(Dispatchers.IO) {
        when (mode) {
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> {
                // Prefer linked SAF Downloads tree if user granted one (seamless post-reinstall write)
                if (internalTreeUri.isNotBlank()) {
                    val tree = Uri.parse(internalTreeUri)
                    if (hasPersistableAccess(tree)) {
                        return@withContext writeSafAudioFile(tree, reciterId, surah, ayah, bytes)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    writeMediaStoreDownloadsAudio(reciterId, surah, ayah, bytes)
                } else {
                    val target = resolveLocalFile(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL, reciterId, surah, ayah)
                    val wroteDirect = if (target != null) writeAtomicLocalFile(target, bytes) else false
                    wroteDirect
                }
            }
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> {
                if (externalTreeUri.isBlank()) return@withContext false
                val tree = Uri.parse(externalTreeUri)
                if (!hasPersistableAccess(tree)) return@withContext false
                writeSafAudioFile(tree, reciterId, surah, ayah, bytes)
            }
            AudioStorageMode.APP_INTERNAL -> {
                val target = resolveLocalFile(AudioStorageMode.APP_INTERNAL, reciterId, surah, ayah)
                    ?: return@withContext false
                writeAtomicLocalFile(target, bytes)
            }
        }
    }

    private fun writeAtomicLocalFile(target: File, bytes: ByteArray): Boolean {
        return runCatching {
            target.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeBytes(bytes)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }.getOrDefault(false)
    }

    fun getSavedAyahBytes(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        ayah: Int
    ): ByteArray? {
        val uri = resolvePlaybackUri(mode, internalTreeUri, externalTreeUri, reciterId, surah, ayah) ?: return null
        return runCatching {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).takeIf { f -> f.exists() && f.length() > 512L }?.readBytes() }
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.size > 512 }
            }
        }.getOrNull()
    }

    fun verifySurahComplete(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int,
        expectedAyahCount: Int
    ): Boolean {
        for (ayah in 1..expectedAyahCount) {
            if (!isAyahDownloaded(mode, internalTreeUri, externalTreeUri, reciterId, surah, ayah)) {
                return false
            }
        }
        return true
    }

    suspend fun scanAndRecoverSavedAudio(
        internalTreeUri: String,
        externalTreeUri: String,
        allSurahs: List<SurahInfo>
    ): ScanRecoveryResult = withContext(Dispatchers.IO) {
        val surahMap = allSurahs.associateBy { it.number }
        // (reciterId, surahNum) -> map of ayahNum -> byteSize (deduplicated across roots)
        val collected = HashMap<Pair<String, Int>, HashMap<Int, Long>>()

        fun recordFile(recId: String, surahNum: Int, ayahNum: Int, size: Long) {
            if (surahNum !in 1..114 || ayahNum <= 0 || size <= 512L) return
            val key = recId to surahNum
            val ayahMap = collected.getOrPut(key) { HashMap() }
            val prev = ayahMap[ayahNum] ?: 0L
            if (size > prev) ayahMap[ayahNum] = size
        }

        // 1. Scan internal & legacy file roots
        collectAllReadableFileRoots().forEach { root ->
            if (!root.exists()) return@forEach
            root.listFiles()?.filter { it.isDirectory }?.forEach { recDir ->
                val recId = recDir.name
                recDir.listFiles()?.filter { it.isDirectory }?.forEach { surahDir ->
                    val surahNum = surahDir.name.toIntOrNull() ?: return@forEach
                    surahDir.listFiles()?.filter {
                        it.isFile && it.extension.equals("mp3", ignoreCase = true) && it.length() > 512L
                    }?.forEach { mp3 ->
                        val ayahNum = mp3.nameWithoutExtension.takeLast(3).toIntOrNull() ?: return@forEach
                        recordFile(recId, surahNum, ayahNum, mp3.length())
                    }
                }
            }
        }

        // 2. Scan MediaStore.Downloads
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            refreshMediaStoreIndex()
            mediaStoreUriCache.values.forEach { entry ->
                recordFile(entry.reciterId, entry.surah, entry.ayah, entry.sizeBytes)
            }
        }

        // 3. Scan granted SAF folders (Internal Downloads + External SD)
        listOf(internalTreeUri, externalTreeUri).filter { it.isNotBlank() }.distinct().forEach { rawUri ->
            runCatching {
                val tree = Uri.parse(rawUri)
                if (!hasPersistableAccess(tree)) return@runCatching
                val appRoot = findExistingSafAppRoot(tree) ?: return@runCatching
                listSafChildren(tree, appRoot).filter { it.isDir }.forEach { recNode ->
                    val recId = recNode.name
                    listSafChildren(tree, recNode.uri).filter { it.isDir }.forEach { surahNode ->
                        val surahNum = surahNode.name.toIntOrNull() ?: return@forEach
                        listSafChildren(tree, surahNode.uri).filter {
                            !it.isDir && it.name.endsWith(".mp3", ignoreCase = true)
                        }.forEach { fileNode ->
                            val ayahNum = fileNode.name
                                .removeSuffix(".mp3")
                                .removeSuffix(".MP3")
                                .takeLast(3)
                                .toIntOrNull() ?: return@forEach
                            val sz = if (fileNode.sizeBytes > 0L) fileNode.sizeBytes else 1024L
                            recordFile(recId, surahNum, ayahNum, sz)
                        }
                    }
                }
            }
        }

        val recovered = mutableListOf<DownloadedAudioEntity>()
        var partialCount = 0
        collected.forEach { (key, ayahMap) ->
            val (recId, surahNum) = key
            val info = surahMap[surahNum] ?: return@forEach
            if (info.ayahCount > 0 && ayahMap.size >= info.ayahCount) {
                recovered.add(
                    DownloadedAudioEntity(
                        reciterId = recId,
                        surahNumber = surahNum,
                        ayahCount = info.ayahCount,
                        totalBytes = ayahMap.values.sum()
                    )
                )
            } else if (ayahMap.isNotEmpty()) {
                partialCount++
            }
        }

        ScanRecoveryResult(
            recoveredDownloads = recovered.sortedWith(compareBy({ it.reciterId }, { it.surahNumber })),
            partialSurahCount = partialCount
        )
    }

    suspend fun deleteSurah(
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surah: Int
    ) = withContext(Dispatchers.IO) {
        val surahSeg = String.format(Locale.US, "%03d", surah)

        // Delete from file roots (App internal + legacy downloads/external)
        collectAllReadableFileRoots().forEach { root ->
            File(root, "$reciterId/$surahSeg").deleteRecursively()
        }

        // Delete from MediaStore.Downloads
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            deleteMediaStoreSurah(reciterId, surah)
        }

        // Delete from granted SAF trees
        listOf(internalTreeUri, externalTreeUri).filter { it.isNotBlank() }.distinct().forEach { rawUri ->
            runCatching {
                val tree = Uri.parse(rawUri)
                if (!hasPersistableAccess(tree)) return@runCatching
                val appRoot = findExistingSafAppRoot(tree) ?: return@runCatching
                val recDir = findExistingChildDir(tree, appRoot, reciterId) ?: return@runCatching
                val surahDir = findExistingChildDir(tree, recDir, surahSeg) ?: return@runCatching
                DocumentsContract.deleteDocument(context.contentResolver, surahDir)
            }
        }
        safDirCache.clear()
    }

    suspend fun deleteAllForReciter(
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String
    ) = withContext(Dispatchers.IO) {
        collectAllReadableFileRoots().forEach { root ->
            File(root, reciterId).deleteRecursively()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            deleteMediaStoreReciter(reciterId)
        }

        listOf(internalTreeUri, externalTreeUri).filter { it.isNotBlank() }.distinct().forEach { rawUri ->
            runCatching {
                val tree = Uri.parse(rawUri)
                if (!hasPersistableAccess(tree)) return@runCatching
                val appRoot = findExistingSafAppRoot(tree) ?: return@runCatching
                val recDir = findExistingChildDir(tree, appRoot, reciterId) ?: return@runCatching
                DocumentsContract.deleteDocument(context.contentResolver, recDir)
            }
        }
        safDirCache.clear()
    }

    suspend fun migrateAllSavedAudio(
        fromInternalTreeUri: String,
        fromExternalTreeUri: String,
        toMode: AudioStorageMode,
        toInternalTreeUri: String,
        toExternalTreeUri: String,
        onProgress: (moved: Int, total: Int, label: String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        if (toMode == AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL && toExternalTreeUri.isBlank()) {
            return@withContext 0
        }
        safDirCache.clear()

        data class AudioItemRef(
            val reciterId: String,
            val surah: Int,
            val ayah: Int,
            val readBytes: () -> ByteArray?,
            val deleteSource: () -> Unit
        )

        val items = mutableListOf<AudioItemRef>()
        val targetFileRootCanonical = getFileAudioRoot(toMode)?.let {
            runCatching { it.canonicalPath }.getOrDefault(it.absolutePath)
        }

        // 1. Collect from file roots (App internal, API<29 Downloads, legacy external app dirs)
        val fileRoots = collectAllReadableFileRoots().filter { root ->
            val rootCanon = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
            targetFileRootCanonical == null || rootCanon != targetFileRootCanonical
        }
        fileRoots.forEach { root ->
            if (!root.exists()) return@forEach
            root.listFiles()?.filter { it.isDirectory }?.forEach { recDir ->
                val recId = recDir.name
                recDir.listFiles()?.filter { it.isDirectory }?.forEach { surahDir ->
                    val surahNum = surahDir.name.toIntOrNull() ?: return@forEach
                    surahDir.listFiles()?.filter {
                        it.isFile && it.extension.equals("mp3", ignoreCase = true) && it.length() > 512L
                    }?.forEach { mp3 ->
                        val ayahNum = mp3.nameWithoutExtension.takeLast(3).toIntOrNull() ?: return@forEach
                        items.add(
                            AudioItemRef(
                                reciterId = recId,
                                surah = surahNum,
                                ayah = ayahNum,
                                readBytes = { runCatching { mp3.readBytes() }.getOrNull() },
                                deleteSource = { mp3.delete() }
                            )
                        )
                    }
                }
            }
        }

        // 2. Collect from MediaStore.Downloads if not targeting MediaStore Downloads directly
        val targetUsesMediaStore = toMode == AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL &&
            toInternalTreeUri.isBlank() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !targetUsesMediaStore) {
            refreshMediaStoreIndex()
            mediaStoreUriCache.values.forEach { entry ->
                items.add(
                    AudioItemRef(
                        reciterId = entry.reciterId,
                        surah = entry.surah,
                        ayah = entry.ayah,
                        readBytes = {
                            runCatching {
                                context.contentResolver.openInputStream(entry.uri)?.use { it.readBytes() }
                            }.getOrNull()
                        },
                        deleteSource = {
                            runCatching { context.contentResolver.delete(entry.uri, null, null) }
                            mediaStoreUriCache.remove(cacheKey(entry.reciterId, entry.surah, entry.ayah))
                        }
                    )
                )
            }
        }

        // 3. Collect from SAF trees not equal to destination SAF tree
        val destSafUri = when (toMode) {
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> toInternalTreeUri
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> toExternalTreeUri
            AudioStorageMode.APP_INTERNAL -> ""
        }
        val sourceSafUris = listOf(fromInternalTreeUri, fromExternalTreeUri)
            .filter { it.isNotBlank() && it != destSafUri }
            .distinct()

        sourceSafUris.forEach { rawTree ->
            val tree = Uri.parse(rawTree)
            if (hasPersistableAccess(tree)) {
                val appRoot = findExistingSafAppRoot(tree) ?: return@forEach
                listSafChildren(tree, appRoot).filter { it.isDir }.forEach { recNode ->
                    val recId = recNode.name
                    listSafChildren(tree, recNode.uri).filter { it.isDir }.forEach { surahNode ->
                        val surahNum = surahNode.name.toIntOrNull() ?: return@forEach
                        listSafChildren(tree, surahNode.uri).filter {
                            !it.isDir && it.name.endsWith(".mp3", ignoreCase = true)
                        }.forEach { fileNode ->
                            val ayahNum = fileNode.name
                                .removeSuffix(".mp3")
                                .removeSuffix(".MP3")
                                .takeLast(3)
                                .toIntOrNull() ?: return@forEach
                            items.add(
                                AudioItemRef(
                                    reciterId = recId,
                                    surah = surahNum,
                                    ayah = ayahNum,
                                    readBytes = {
                                        runCatching {
                                            context.contentResolver.openInputStream(fileNode.uri)?.use { it.readBytes() }
                                        }.getOrNull()
                                    },
                                    deleteSource = {
                                        runCatching {
                                            DocumentsContract.deleteDocument(context.contentResolver, fileNode.uri)
                                        }
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

        val total = items.size
        if (total == 0) {
            safDirCache.clear()
            return@withContext 0
        }

        var moved = 0
        items.forEachIndexed { idx, ref ->
            val bytes = ref.readBytes()
            if (bytes != null && bytes.size > 512) {
                val saved = saveAyahAudio(
                    mode = toMode,
                    internalTreeUri = toInternalTreeUri,
                    externalTreeUri = toExternalTreeUri,
                    reciterId = ref.reciterId,
                    surah = ref.surah,
                    ayah = ref.ayah,
                    bytes = bytes
                )
                val verifiedUri = if (saved) {
                    findUriInMode(toMode, toInternalTreeUri, toExternalTreeUri, ref.reciterId, ref.surah, ref.ayah)
                } else {
                    null
                }
                if (saved && verifiedUri != null) {
                    moved++
                    runCatching { ref.deleteSource() }
                }
            }
            if ((idx + 1) % 5 == 0 || idx + 1 == total) {
                val recName = ReciterCatalog.byId(ref.reciterId).arabicName
                onProgress(moved, total, "$recName • سورة ${ref.surah}")
            }
        }

        fileRoots.forEach { cleanEmptyDirs(it) }
        safDirCache.clear()
        moved
    }

    suspend fun buildSingleMergedSurahMp3(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surahNumber: Int,
        surahName: String,
        ayahCount: Int
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
        val reciter = ReciterCatalog.byId(reciterId)
        val safeSurah = surahName.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
        val safeReciter = reciter.arabicName.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
        val outFile = File(dir, "${safeSurah}_$safeReciter.mp3")
        var wroteAny = false
        FileOutputStream(outFile).use { fos ->
            BufferedOutputStream(fos).use { bos ->
                for (ayah in 1..ayahCount) {
                    val bytes = getSavedAyahBytes(
                        mode = mode,
                        internalTreeUri = internalTreeUri,
                        externalTreeUri = externalTreeUri,
                        reciterId = reciterId,
                        surah = surahNumber,
                        ayah = ayah
                    ) ?: continue
                    val stripped = stripId3v2IfPresent(bytes)
                    bos.write(stripped)
                    wroteAny = true
                }
                bos.flush()
            }
        }
        if (wroteAny && outFile.length() > 512) outFile else {
            outFile.delete()
            null
        }
    }

    suspend fun buildAudioBundleZip(
        mode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String,
        reciterId: String,
        surahNumbers: List<Int>,
        assetsRepo: QuranAssetsRepository
    ): File? = withContext(Dispatchers.IO) {
        assetsRepo.ensureInitialized()
        val surahInfos = assetsRepo.getSurahs().associateBy { it.number }
        val dir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
        val suffix = if (surahNumbers.size == 1) "surah_${surahNumbers.first()}" else "collection_${surahNumbers.size}"
        val zipFile = File(dir, "mushaf_audio_${reciterId}_$suffix.zip")

        val manifestSurahs = JSONArray()
        var totalFiles = 0

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            for (surahNum in surahNumbers.sorted()) {
                val info = surahInfos[surahNum] ?: continue
                var surahBytes = 0L
                var surahFiles = 0
                for (ayah in 1..info.ayahCount) {
                    val bytes = getSavedAyahBytes(
                        mode = mode,
                        internalTreeUri = internalTreeUri,
                        externalTreeUri = externalTreeUri,
                        reciterId = reciterId,
                        surah = surahNum,
                        ayah = ayah
                    ) ?: continue
                    val entryName = String.format(Locale.US, "audio/%s/%03d/%03d%03d.mp3", reciterId, surahNum, surahNum, ayah)
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(bytes)
                    zos.closeEntry()
                    surahBytes += bytes.size
                    surahFiles++
                    totalFiles++
                }
                if (surahFiles > 0) {
                    manifestSurahs.put(
                        JSONObject().apply {
                            put("surahNumber", surahNum)
                            put("ayahCount", surahFiles)
                            put("totalBytes", surahBytes)
                        }
                    )
                }
            }
            val manifest = JSONObject().apply {
                put("version", 1)
                put("reciterId", reciterId)
                put("surahs", manifestSurahs)
            }
            zos.putNextEntry(ZipEntry("audio_manifest.json"))
            zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        if (totalFiles > 0 && zipFile.exists() && zipFile.length() > 128) zipFile else {
            zipFile.delete()
            null
        }
    }

    suspend fun importAudioBundleZip(
        zipFile: File,
        targetMode: AudioStorageMode,
        internalTreeUri: String,
        externalTreeUri: String
    ): ImportedAudioSummary = withContext(Dispatchers.IO) {
        var detectedReciterId: String? = null
        val surahCounts = mutableMapOf<Int, Int>()
        val surahBytes = mutableMapOf<Int, Long>()
        var totalAyahs = 0

        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                if (!entry.isDirectory && name.endsWith(".mp3")) {
                    val parts = name.trimStart('/').split('/')
                    if (parts.size >= 4 && parts[0] == "audio") {
                        val recId = parts[1]
                        val surahNum = parts[2].toIntOrNull()
                        val ayahNum = parts.last().removeSuffix(".mp3").takeLast(3).toIntOrNull()
                        if (surahNum != null && ayahNum != null) {
                            val bytes = zis.readBytes()
                            if (bytes.size > 512) {
                                val saved = saveAyahAudio(
                                    mode = targetMode,
                                    internalTreeUri = internalTreeUri,
                                    externalTreeUri = externalTreeUri,
                                    reciterId = recId,
                                    surah = surahNum,
                                    ayah = ayahNum,
                                    bytes = bytes
                                )
                                if (saved) {
                                    detectedReciterId = recId
                                    surahCounts[surahNum] = (surahCounts[surahNum] ?: 0) + 1
                                    surahBytes[surahNum] = (surahBytes[surahNum] ?: 0L) + bytes.size
                                    totalAyahs++
                                }
                            }
                        }
                    }
                } else if (!entry.isDirectory && name == "audio_manifest.json") {
                    val json = zis.readBytes().toString(Charsets.UTF_8)
                    runCatching {
                        val obj = JSONObject(json)
                        if (detectedReciterId == null) {
                            detectedReciterId = obj.optString("reciterId").takeIf { it.isNotBlank() }
                        }
                    }
                }
                zis.closeEntry()
            }
        }

        val finalReciterId = detectedReciterId ?: ReciterCatalog.reciters.first().id
        val reciterName = ReciterCatalog.byId(finalReciterId).arabicName
        val entities = surahCounts.keys.sorted().map { surahNum ->
            DownloadedAudioEntity(
                reciterId = finalReciterId,
                surahNumber = surahNum,
                ayahCount = surahCounts[surahNum] ?: 0,
                totalBytes = surahBytes[surahNum] ?: 0L
            )
        }
        ImportedAudioSummary(
            reciterName = reciterName,
            reciterId = finalReciterId,
            surahCount = entities.size,
            ayahCount = totalAyahs,
            importedDownloads = entities
        )
    }

    fun shareAudioFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun collectAllReadableFileRoots(): List<File> {
        return buildList {
            getFileAudioRoot(AudioStorageMode.APP_INTERNAL)?.let { add(it) }
            getFileAudioRoot(AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL)?.let { add(it) }
            context.getExternalFilesDirs(null).filterNotNull().forEach { base ->
                if (runCatching { Environment.getExternalStorageState(base) == Environment.MEDIA_MOUNTED }.getOrDefault(false)) {
                    add(File(base, "audio"))
                }
            }
        }.distinctBy { it.absolutePath }
    }

    private fun cacheKey(reciterId: String, surah: Int, ayah: Int): String {
        return "$reciterId|$surah|$ayah"
    }

    // --- MediaStore.Downloads Helpers (API 29+, Zero Broad Permissions) ---

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun ensureMediaStoreIndexLoaded() {
        if (!mediaStoreCacheLoaded) {
            refreshMediaStoreIndex()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun refreshMediaStoreIndex() {
        val map = HashMap<String, MediaStoreAudioEntry>()
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.RELATIVE_PATH,
            MediaStore.Downloads.SIZE
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%$APP_FOLDER_NAME%")
        runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.RELATIVE_PATH)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val relPath = cursor.getString(pathCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    if (size <= 512L) continue

                    val parsed = parseReciterSurahFromRelativePath(relPath) ?: continue
                    val (reciterId, surahNum) = parsed
                    val ayahNum = displayName
                        .removeSuffix(".mp3")
                        .removeSuffix(".MP3")
                        .takeLast(3)
                        .toIntOrNull() ?: continue
                    val uri = ContentUris.withAppendedId(collection, id)
                    map[cacheKey(reciterId, surahNum, ayahNum)] = MediaStoreAudioEntry(
                        uri = uri,
                        sizeBytes = size,
                        reciterId = reciterId,
                        surah = surahNum,
                        ayah = ayahNum
                    )
                }
            }
        }
        mediaStoreUriCache.clear()
        mediaStoreUriCache.putAll(map)
        mediaStoreCacheLoaded = true
    }

    private fun parseReciterSurahFromRelativePath(relPath: String): Pair<String, Int>? {
        val parts = relPath.trimEnd('/').split('/').filter { it.isNotBlank() }
        val appIdx = parts.indexOfFirst { it in KNOWN_APP_FOLDER_NAMES }
        if (appIdx >= 0 && appIdx + 2 < parts.size) {
            val reciterId = parts[appIdx + 1]
            val surahNum = parts[appIdx + 2].toIntOrNull() ?: return null
            if (surahNum in 1..114) return reciterId to surahNum
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findMediaStoreAudioUri(reciterId: String, surah: Int, ayah: Int): Uri? {
        ensureMediaStoreIndexLoaded()
        return mediaStoreUriCache[cacheKey(reciterId, surah, ayah)]?.uri
    }

    private fun computeMediaStoreTotalSize(): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0L
        ensureMediaStoreIndexLoaded()
        return mediaStoreUriCache.values.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeMediaStoreDownloadsAudio(
        reciterId: String,
        surah: Int,
        ayah: Int,
        bytes: ByteArray
    ): Boolean {
        val surahSeg = String.format(Locale.US, "%03d", surah)
        val fileName = String.format(Locale.US, "%03d%03d.mp3", surah, ayah)
        val relPath = "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER_NAME/$reciterId/$surahSeg/"
        val key = cacheKey(reciterId, surah, ayah)

        // Reuse existing owned MediaStore entry if present to avoid "(1)" duplicates
        findMediaStoreAudioUri(reciterId, surah, ayah)?.let { existingUri ->
            val updated = runCatching {
                context.contentResolver.openOutputStream(existingUri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                true
            }.getOrDefault(false)
            if (updated) {
                mediaStoreUriCache[key] = MediaStoreAudioEntry(existingUri, bytes.size.toLong(), reciterId, surah, ayah)
                return true
            }
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val insertedUri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return false

        return runCatching {
            resolver.openOutputStream(insertedUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IllegalStateException("Failed to open MediaStore output stream")

            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)
            mediaStoreUriCache[key] = MediaStoreAudioEntry(insertedUri, bytes.size.toLong(), reciterId, surah, ayah)
            true
        }.getOrElse {
            runCatching { resolver.delete(insertedUri, null, null) }
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteMediaStoreSurah(reciterId: String, surah: Int) {
        ensureMediaStoreIndexLoaded()
        val matching = mediaStoreUriCache.values.filter { it.reciterId == reciterId && it.surah == surah }
        matching.forEach { entry ->
            runCatching { context.contentResolver.delete(entry.uri, null, null) }
            mediaStoreUriCache.remove(cacheKey(entry.reciterId, entry.surah, entry.ayah))
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteMediaStoreReciter(reciterId: String) {
        ensureMediaStoreIndexLoaded()
        val matching = mediaStoreUriCache.values.filter { it.reciterId == reciterId }
        matching.forEach { entry ->
            runCatching { context.contentResolver.delete(entry.uri, null, null) }
            mediaStoreUriCache.remove(cacheKey(entry.reciterId, entry.surah, entry.ayah))
        }
    }

    // --- Common Byte & File Helpers ---

    private fun stripId3v2IfPresent(bytes: ByteArray): ByteArray {
        if (bytes.size > 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
                ((bytes[7].toInt() and 0x7F) shl 14) or
                ((bytes[8].toInt() and 0x7F) shl 7) or
                (bytes[9].toInt() and 0x7F)
            val totalTag = 10 + tagSize
            if (totalTag in 10 until bytes.size) {
                return bytes.copyOfRange(totalTag, bytes.size)
            }
        }
        return bytes
    }

    private fun safeAvailableBytes(dir: File): Long {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    private fun computeDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    private fun cleanEmptyDirs(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                cleanEmptyDirs(child)
                if (child.listFiles()?.isEmpty() == true) {
                    child.delete()
                }
            }
        }
    }

    // --- SAF Helpers (Smart Root Detection + Post-Uninstall Recovery) ---

    private data class SafChildNode(val uri: Uri, val name: String, val isDir: Boolean, val sizeBytes: Long)

    private fun treeRootUri(treeUri: Uri): Uri {
        return DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
    }

    private fun findExistingSafAppRoot(treeUri: Uri): Uri? {
        val cacheKey = "$treeUri|__APP_ROOT__"
        safDirCache[cacheKey]?.let { return it }

        val rootDoc = treeRootUri(treeUri)
        val rootSegName = treeUri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: ""
        val children = listSafChildren(treeUri, rootDoc)

        // Case 1: User picked the app folder itself directly (e.g. "Download/القرآن الكريم - دقة HD")
        val resolved = if (rootSegName in KNOWN_APP_FOLDER_NAMES ||
            children.any { it.isDir && it.name in KNOWN_RECITER_IDS }
        ) {
            rootDoc
        } else {
            // Case 2: App folder is a subfolder inside the picked directory (e.g. inside SD Card or Downloads)
            children.firstOrNull { it.isDir && it.name in KNOWN_APP_FOLDER_NAMES }?.uri
        }

        if (resolved != null) {
            safDirCache[cacheKey] = resolved
        }
        return resolved
    }

    private fun findOrCreateSafAppRoot(treeUri: Uri): Uri? {
        synchronized(safWriteLock) {
            findExistingSafAppRoot(treeUri)?.let { return it }
            val rootDoc = treeRootUri(treeUri)
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                rootDoc,
                DocumentsContract.Document.MIME_TYPE_DIR,
                APP_FOLDER_NAME
            ) ?: return null
            safDirCache["$treeUri|__APP_ROOT__"] = created
            return created
        }
    }

    private fun findExistingChildDir(treeUri: Uri, parentUri: Uri, name: String): Uri? {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: ""
        val key = "$treeUri|$parentId|$name"
        safDirCache[key]?.let { return it }
        val found = listSafChildren(treeUri, parentUri).firstOrNull { it.isDir && it.name == name }?.uri
        if (found != null) safDirCache[key] = found
        return found
    }

    private fun findOrCreateChildDir(treeUri: Uri, parentUri: Uri, name: String): Uri? {
        synchronized(safWriteLock) {
            findExistingChildDir(treeUri, parentUri, name)?.let { return it }
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                name
            ) ?: return null
            val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: ""
            safDirCache["$treeUri|$parentId|$name"] = created
            return created
        }
    }

    private fun computeSafAudioSize(treeUri: Uri): Long {
        return runCatching {
            val appRoot = findExistingSafAppRoot(treeUri) ?: return@runCatching 0L
            var total = 0L
            listSafChildren(treeUri, appRoot).filter { it.isDir }.forEach { recNode ->
                listSafChildren(treeUri, recNode.uri).filter { it.isDir }.forEach { surahNode ->
                    listSafChildren(treeUri, surahNode.uri).filter { !it.isDir }.forEach { fileNode ->
                        total += fileNode.sizeBytes.coerceAtLeast(0L)
                    }
                }
            }
            total
        }.getOrDefault(0L)
    }

    private fun listSafChildren(treeUri: Uri, parentDocUri: Uri): List<SafChildNode> {
        val parentDocId = runCatching { DocumentsContract.getDocumentId(parentDocUri) }
            .getOrElse { DocumentsContract.getTreeDocumentId(treeUri) }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val result = mutableListOf<SafChildNode>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0)
                    val name = cursor.getString(1) ?: ""
                    val mime = cursor.getString(2) ?: ""
                    val sizeBytes = if (!cursor.isNull(3)) cursor.getLong(3) else 0L
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    result.add(
                        SafChildNode(
                            uri = childUri,
                            name = name,
                            isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                            sizeBytes = sizeBytes
                        )
                    )
                }
            }
        }
        return result
    }

    private fun findSafAudioFileUri(treeUri: Uri, reciterId: String, surah: Int, ayah: Int): Uri? {
        val surahSeg = String.format(Locale.US, "%03d", surah)
        val fileName = String.format(Locale.US, "%03d%03d.mp3", surah, ayah)
        val appRoot = findExistingSafAppRoot(treeUri) ?: return null
        val recDir = findExistingChildDir(treeUri, appRoot, reciterId) ?: return null
        val surahDir = findExistingChildDir(treeUri, recDir, surahSeg) ?: return null
        return listSafChildren(treeUri, surahDir).firstOrNull {
            !it.isDir && (it.name == fileName || it.name == "$fileName.mp3")
        }?.uri
    }

    private fun querySafDocumentSize(docUri: Uri): Long? {
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    private fun writeSafAudioFile(treeUri: Uri, reciterId: String, surah: Int, ayah: Int, bytes: ByteArray): Boolean {
        val surahSeg = String.format(Locale.US, "%03d", surah)
        val fileName = String.format(Locale.US, "%03d%03d.mp3", surah, ayah)
        val appRoot = findOrCreateSafAppRoot(treeUri) ?: return false
        val recDir = findOrCreateChildDir(treeUri, appRoot, reciterId) ?: return false
        val surahDir = findOrCreateChildDir(treeUri, recDir, surahSeg) ?: return false

        val existing = listSafChildren(treeUri, surahDir).firstOrNull {
            !it.isDir && (it.name == fileName || it.name == "$fileName.mp3")
        }?.uri
        val targetUri = existing ?: synchronized(safWriteLock) {
            DocumentsContract.createDocument(context.contentResolver, surahDir, "audio/mpeg", fileName)
        } ?: return false
        return runCatching {
            val out = context.contentResolver.openOutputStream(targetUri, "wt")
                ?: context.contentResolver.openOutputStream(targetUri, "w")
                ?: return@runCatching false
            out.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
            val size = querySafDocumentSize(targetUri)
            size == null || size > 512L
        }.getOrDefault(false)
    }

    companion object {
        const val APP_FOLDER_NAME = "القرآن الكريم - دقة HD"
        private val KNOWN_APP_FOLDER_NAMES = setOf(
            APP_FOLDER_NAME,
            "القرآن الكريم ـ دقة HD",
            "MushafAlMadinahHD",
            "MushafMadinahAudio"
        )
        private val KNOWN_RECITER_IDS by lazy {
            ReciterCatalog.reciters.map { it.id }.toSet()
        }
    }
}
