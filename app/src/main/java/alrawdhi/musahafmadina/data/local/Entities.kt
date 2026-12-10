package alrawdhi.musahafmadina.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["page", "surah", "ayah"], unique = false)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val page: Int,
    val surah: Int,
    val ayah: Int,
    val surahName: String,
    val label: String,
    val colorArgb: Long,
    val isKhatmahPin: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["surah", "ayah"])]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val surahName: String,
    val title: String,
    val body: String,
    val tags: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "downloaded_audio",
    primaryKeys = ["reciterId", "surahNumber"]
)
data class DownloadedAudioEntity(
    val reciterId: String,
    val surahNumber: Int,
    val ayahCount: Int,
    val totalBytes: Long,
    val downloadedAt: Long = System.currentTimeMillis()
)
