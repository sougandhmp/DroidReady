package com.smp.droidready.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The database holds the user's [QuestionStateEntity] rows next to downloaded content.
 * A schema change therefore needs a real migration: never use destructive migration.
 */
@Database(
    entities = [
        TopicEntity::class,
        QuestionEntity::class,
        QuizQuestionEntity::class,
        QuestionStateEntity::class,
    ],
    version = 4,
)
abstract class DroidReadyDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao

    abstract fun questionStateDao(): QuestionStateDao

    companion object {
        const val DATABASE_NAME = "droidready.db"

        /** Adds question details. The user's question_state table is not touched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "questions ADD COLUMN tracks TEXT NOT NULL DEFAULT '[]'",
                    "questions ADD COLUMN why TEXT",
                    "questions ADD COLUMN mistake TEXT",
                    "questions ADD COLUMN reviewed TEXT",
                    "questions ADD COLUMN followUp TEXT",
                    "questions ADD COLUMN code TEXT",
                    "quiz_questions ADD COLUMN tracks TEXT NOT NULL DEFAULT '[]'",
                    "quiz_questions ADD COLUMN kind TEXT",
                ).forEach { db.execSQL("ALTER TABLE $it") }
            }
        }

        /** Adds "why they ask this" and the common mistake to quiz questions. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quiz_questions ADD COLUMN why TEXT")
                db.execSQL("ALTER TABLE quiz_questions ADD COLUMN mistake TEXT")
            }
        }

        /** Adds the lines that answer a "find the bug" question. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE quiz_questions ADD COLUMN bugLines TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        fun create(context: Context): DroidReadyDatabase =
            Room.databaseBuilder(context, DroidReadyDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
