package com.example.app.model.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DownloadedSongEntity::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migration 3 -> 4: thêm trạng thái tải (Media3 DownloadManager), dung lượng, link CDN, thời điểm tải.
         * Không xóa dữ liệu: các bài tải theo cách cũ (file .mp3) được đánh dấu COMPLETED và vẫn phát được.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_songs ADD COLUMN state TEXT NOT NULL DEFAULT 'COMPLETED'")
                db.execSQL("ALTER TABLE downloaded_songs ADD COLUMN bytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloaded_songs ADD COLUMN remoteUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloaded_songs ADD COLUMN downloadedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                .addMigrations(MIGRATION_3_4)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}