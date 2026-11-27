package dev.mucily.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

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

        private const val DB_NAME = "mucily.db"
        private const val LEGACY_DB_NAME = "auralis.db"

        /**
         * The database file was named after the old brand. Move it once, on
         * the first launch after the rename, so upgrades keep their library,
         * playlists, likes and listening history. The old file is left in
         * place as a backup.
         */
        private fun migrateLegacyDatabase(context: Context) {
            val target = context.getDatabasePath(DB_NAME)
            if (target.exists()) return
            val source = context.getDatabasePath(LEGACY_DB_NAME)
            if (!source.exists()) return
            target.parentFile?.mkdirs()
            for (suffix in listOf("", "-wal", "-shm")) {
                val from = File(source.path + suffix)
                if (from.exists()) {
                    runCatching { from.copyTo(File(target.path + suffix), overwrite = true) }
                }
            }
        }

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
                instance ?: run {
                    migrateLegacyDatabase(context.applicationContext)
                    Room.databaseBuilder(
                        context.applicationContext,
                        MusicDatabase::class.java,
                        DB_NAME,
                    )
                        .addMigrations(MIGRATION_1_2)
                        .fallbackToDestructiveMigration()
                        .build()
                        .also { instance = it }
                }
            }
    }
}
