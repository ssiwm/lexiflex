package com.engapp.lexiflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VocabEntryEntity::class,
        TrackEntity::class,
        TrackWordCrossRef::class,
        WritingSubmissionEntity::class,
        StudyLogEntity::class,
        SavedArticleEntity::class,
        RoleplayHistoryEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class LexiFlowDatabase : RoomDatabase() {
    abstract fun dao(): LexiFlowDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN visualScene TEXT NOT NULL DEFAULT 'prism'")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN visualMetaphor TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN audioUkUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN artAssetKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN customImagePath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE study_logs ADD COLUMN pointsEarned INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN frequencyRank INTEGER NOT NULL DEFAULT 9999")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN wordFamily TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN polishTrap TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN imagePrompt TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vocab_entries ADD COLUMN userNote TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_articles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        source TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        body TEXT NOT NULL,
                        isRead INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS roleplay_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        scenarioId TEXT NOT NULL,
                        scenarioTitle TEXT NOT NULL,
                        roleTitle TEXT NOT NULL,
                        registerBadge TEXT NOT NULL,
                        isCustomScenario INTEGER NOT NULL,
                        missionWordsJson TEXT NOT NULL,
                        usedWordsJson TEXT NOT NULL,
                        transcriptJson TEXT NOT NULL,
                        turnsCompleted INTEGER NOT NULL,
                        averageScore REAL NOT NULL,
                        summaryText TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_vocab_entries_state_next_review` ON `vocab_entries` (`knowledgeState`, `srsNextReviewAt`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: LexiFlowDatabase? = null

        fun getInstance(context: Context): LexiFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LexiFlowDatabase::class.java,
                    "lexiflow.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7
                    )
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
