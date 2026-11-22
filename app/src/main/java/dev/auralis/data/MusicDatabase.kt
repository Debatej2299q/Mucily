package dev.auralis.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Track::class, PlaylistEntity::class, PlaylistTrackEntity::class, HistoryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class MusicDatabase : RoomDatabase() {

    abstract fun dao(): MusicDao

    companion object {
        @Volatile
        private var instance: MusicDatabase? = null

        /**
         * Download rows used to be tagged with the engine name ("yt-dlp").
         * The tag is the app's name now, so relabel existing downloads
         * instead of leaving a mixed library behind. No schema change.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE tracks SET album = 'Mucily' WHERE album = 'yt-dlp'")
            }
        }

        fun build(context: Context): MusicDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MusicDatabase::class.java,
                    // Kept on purpose: the file name is where existing
                    // libraries (playlists, likes, plays) live.
                    "auralis.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
