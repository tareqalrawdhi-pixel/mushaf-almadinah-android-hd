package alrawdhi.musahafmadina.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY isKhatmahPin DESC, createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE page = :page LIMIT 1")
    suspend fun findByPage(page: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    @Query("DELETE FROM bookmarks WHERE isKhatmahPin = 1")
    suspend fun clearKhatmahPins()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Query(
        "SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' OR surahName LIKE '%' || :query || '%' ORDER BY updatedAt DESC"
    )
    fun searchNotes(query: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE surah = :surah AND ayah = :ayah ORDER BY updatedAt DESC")
    fun observeNotesForAyah(surah: Int, ayah: Int): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)
}

@Dao
interface DownloadedAudioDao {
    @Query("SELECT * FROM downloaded_audio WHERE reciterId = :reciterId ORDER BY surahNumber ASC")
    fun observeByReciter(reciterId: String): Flow<List<DownloadedAudioEntity>>

    @Query("SELECT * FROM downloaded_audio ORDER BY downloadedAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadedAudioEntity>>

    @Query("SELECT * FROM downloaded_audio")
    suspend fun getAllDownloadsOnce(): List<DownloadedAudioEntity>

    @Query("SELECT * FROM downloaded_audio WHERE reciterId = :reciterId AND surahNumber = :surahNumber LIMIT 1")
    suspend fun getDownloadedSurah(reciterId: String, surahNumber: Int): DownloadedAudioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DownloadedAudioEntity)

    @Query("DELETE FROM downloaded_audio WHERE reciterId = :reciterId AND surahNumber = :surahNumber")
    suspend fun delete(reciterId: String, surahNumber: Int)

    @Query("DELETE FROM downloaded_audio WHERE reciterId = :reciterId")
    suspend fun deleteAllForReciter(reciterId: String)
}
