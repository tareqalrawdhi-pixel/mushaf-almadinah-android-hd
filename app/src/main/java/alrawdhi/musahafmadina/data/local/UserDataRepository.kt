package alrawdhi.musahafmadina.data.local

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class UserDataRepository(
    private val bookmarkDao: BookmarkDao,
    private val noteDao: NoteDao,
    private val downloadedAudioDao: DownloadedAudioDao
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAllBookmarks()
    val notes: Flow<List<NoteEntity>> = noteDao.observeAllNotes()
    val allDownloads: Flow<List<DownloadedAudioEntity>> = downloadedAudioDao.observeAllDownloads()

    fun searchNotes(query: String): Flow<List<NoteEntity>> {
        return if (query.isBlank()) noteDao.observeAllNotes() else noteDao.searchNotes(query.trim())
    }

    fun observeDownloadsForReciter(reciterId: String): Flow<List<DownloadedAudioEntity>> {
        return downloadedAudioDao.observeByReciter(reciterId)
    }

    suspend fun upsertDownloadedSurahs(entries: List<DownloadedAudioEntity>) {
        entries.forEach { downloadedAudioDao.upsert(it) }
    }

    suspend fun getAllDownloadsOnce(): List<DownloadedAudioEntity> {
        return downloadedAudioDao.getAllDownloadsOnce()
    }

    suspend fun deleteDownloadedSurahRecord(reciterId: String, surahNumber: Int) {
        downloadedAudioDao.delete(reciterId, surahNumber)
    }

    suspend fun addBookmark(
        page: Int,
        surah: Int,
        ayah: Int,
        surahName: String,
        label: String,
        colorArgb: Long,
        isKhatmahPin: Boolean = false
    ) {
        if (isKhatmahPin) {
            bookmarkDao.clearKhatmahPins()
        }
        bookmarkDao.insertBookmark(
            BookmarkEntity(
                page = page,
                surah = surah,
                ayah = ayah,
                surahName = surahName,
                label = label,
                colorArgb = colorArgb,
                isKhatmahPin = isKhatmahPin
            )
        )
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteBookmarkById(id)
    }

    suspend fun saveNote(
        id: Long = 0,
        surah: Int,
        ayah: Int,
        page: Int,
        surahName: String,
        title: String,
        body: String,
        tags: String
    ) {
        val entity = NoteEntity(
            id = id,
            surah = surah,
            ayah = ayah,
            page = page,
            surahName = surahName,
            title = title.trim(),
            body = body.trim(),
            tags = tags.trim(),
            updatedAt = System.currentTimeMillis()
        )
        if (id == 0L) noteDao.insertNote(entity) else noteDao.updateNote(entity)
    }

    suspend fun deleteNote(id: Long) {
        noteDao.deleteNoteById(id)
    }

    suspend fun exportSyncJson(lastPage: Int): String {
        val bookmarksList = bookmarkDao.getAllBookmarksOnce()
        val notesList = noteDao.getAllNotesOnce()
        val root = JSONObject()
        root.put("version", 1)
        root.put("lastPage", lastPage)
        root.put("exportedAt", System.currentTimeMillis())

        val bArray = JSONArray()
        for (b in bookmarksList) {
            bArray.put(
                JSONObject().apply {
                    put("page", b.page)
                    put("surah", b.surah)
                    put("ayah", b.ayah)
                    put("surahName", b.surahName)
                    put("label", b.label)
                    put("colorArgb", b.colorArgb)
                    put("isKhatmahPin", b.isKhatmahPin)
                    put("createdAt", b.createdAt)
                }
            )
        }
        root.put("bookmarks", bArray)

        val nArray = JSONArray()
        for (n in notesList) {
            nArray.put(
                JSONObject().apply {
                    put("surah", n.surah)
                    put("ayah", n.ayah)
                    put("page", n.page)
                    put("surahName", n.surahName)
                    put("title", n.title)
                    put("body", n.body)
                    put("tags", n.tags)
                    put("updatedAt", n.updatedAt)
                }
            )
        }
        root.put("notes", nArray)
        return root.toString()
    }

    suspend fun importSyncJson(json: String): SyncImportSummary {
        val root = JSONObject(json)
        val lastPage = root.optInt("lastPage", 1).coerceIn(1, 604)

        val existingBookmarks = bookmarkDao.getAllBookmarksOnce()
        val bArray = root.optJSONArray("bookmarks") ?: JSONArray()
        var importedBookmarks = 0
        for (i in 0 until bArray.length()) {
            val obj = bArray.getJSONObject(i)
            val page = obj.getInt("page")
            val surah = obj.getInt("surah")
            val ayah = obj.getInt("ayah")
            val label = obj.optString("label", "علامة")
            val isPin = obj.optBoolean("isKhatmahPin", false)
            val duplicate = existingBookmarks.any {
                it.page == page && it.surah == surah && it.ayah == ayah && it.label == label
            }
            if (!duplicate) {
                if (isPin) bookmarkDao.clearKhatmahPins()
                bookmarkDao.insertBookmark(
                    BookmarkEntity(
                        page = page,
                        surah = surah,
                        ayah = ayah,
                        surahName = obj.optString("surahName", ""),
                        label = label,
                        colorArgb = obj.optLong("colorArgb", 0xFFC89B3C),
                        isKhatmahPin = isPin,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                importedBookmarks++
            }
        }

        val existingNotes = noteDao.getAllNotesOnce()
        val nArray = root.optJSONArray("notes") ?: JSONArray()
        var importedNotes = 0
        for (i in 0 until nArray.length()) {
            val obj = nArray.getJSONObject(i)
            val surah = obj.getInt("surah")
            val ayah = obj.getInt("ayah")
            val body = obj.getString("body")
            val duplicate = existingNotes.any {
                it.surah == surah && it.ayah == ayah && it.body == body
            }
            if (!duplicate) {
                noteDao.insertNote(
                    NoteEntity(
                        surah = surah,
                        ayah = ayah,
                        page = obj.optInt("page", 1),
                        surahName = obj.optString("surahName", ""),
                        title = obj.optString("title", ""),
                        body = body,
                        tags = obj.optString("tags", ""),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                importedNotes++
            }
        }

        return SyncImportSummary(
            lastPage = lastPage,
            importedBookmarks = importedBookmarks,
            importedNotes = importedNotes
        )
    }
}

data class SyncImportSummary(
    val lastPage: Int,
    val importedBookmarks: Int,
    val importedNotes: Int
)
