package com.tiendatv.player.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        MediaItemEntity::class,
        MediaItemFtsEntity::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class,
        EpgProgramEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TiendaTvDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun epgDao(): EpgDao

    companion object {
        @Volatile
        private var INSTANCE: TiendaTvDatabase? = null

        private fun createFts4Unicode61(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `media_items_fts`")
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS `media_items_fts` USING FTS4(`name` TEXT NOT NULL, `plot` TEXT NOT NULL, tokenize=unicode61, content=`media_items`)"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_BEFORE_UPDATE BEFORE UPDATE ON `media_items` BEGIN DELETE FROM `media_items_fts` WHERE `docid`=OLD.`rowid`; END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_BEFORE_DELETE BEFORE DELETE ON `media_items` BEGIN DELETE FROM `media_items_fts` WHERE `docid`=OLD.`rowid`; END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_AFTER_UPDATE AFTER UPDATE ON `media_items` BEGIN INSERT INTO `media_items_fts`(`docid`, `name`, `plot`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`plot`); END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_AFTER_INSERT AFTER INSERT ON `media_items` BEGIN INSERT INTO `media_items_fts`(`docid`, `name`, `plot`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`plot`); END"
            )
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `media_items_fts` USING FTS4(`name` TEXT NOT NULL, `plot` TEXT NOT NULL, content=`media_items`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_BEFORE_UPDATE BEFORE UPDATE ON `media_items` BEGIN DELETE FROM `media_items_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_BEFORE_DELETE BEFORE DELETE ON `media_items` BEGIN DELETE FROM `media_items_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_AFTER_UPDATE AFTER UPDATE ON `media_items` BEGIN INSERT INTO `media_items_fts`(`docid`, `name`, `plot`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`plot`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_media_items_fts_AFTER_INSERT AFTER INSERT ON `media_items` BEGIN INSERT INTO `media_items_fts`(`docid`, `name`, `plot`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`plot`); END"
                )
            }
        }

        /**
         * Fast non-blocking migration (v2 -> v3): upgrades FTS4 table to unicode61 tokenizer
         * so Spanish/Portuguese accents and Ñ/ñ match case- and accent-insensitively.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createFts4Unicode61(db)
            }
        }

        /**
         * Fast non-blocking migration (v3 -> v4): adds Zero-Drop Multi-DNS backupServerUrls column to profiles.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `profiles` ADD COLUMN `backupServerUrls` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): TiendaTvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TiendaTvDatabase::class.java,
                    "tiendatv_player.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
