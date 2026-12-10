package alrawdhi.musahafmadina.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BookmarkEntity::class, NoteEntity::class, DownloadedAudioEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MushafDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun noteDao(): NoteDao
    abstract fun downloadedAudioDao(): DownloadedAudioDao

    companion object {
        @Volatile
        private var INSTANCE: MushafDatabase? = null

        fun getInstance(context: Context): MushafDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MushafDatabase::class.java,
                    "mushaf_madinah.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
