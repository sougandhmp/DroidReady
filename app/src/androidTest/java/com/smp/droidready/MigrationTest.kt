package com.smp.droidready

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.smp.droidready.data.local.DroidReadyDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), DroidReadyDatabase::class.java,
    )

    @Test
    fun version1To2KeepsContentAndUserState() {
        helper.createDatabase(NAME, 1).apply {
            execSQL("INSERT INTO questions VALUES ('q', 't', 0, 'Why?', 'Because.', 'Easy')")
            execSQL("INSERT INTO quiz_questions VALUES ('z', 't', 0, '?', NULL, '[\"a\",\"b\"]', 1, 'e')")
            execSQL("INSERT INTO question_state VALUES ('q', 1, 1, 42)")
            close()
        }

        // Also checks that the result matches the version 2 schema exactly.
        val db = helper.runMigrationsAndValidate(NAME, 2, true, DroidReadyDatabase.MIGRATION_1_2)

        db.query("SELECT isBookmarked, isMastered, lastReviewed FROM question_state").use {
            it.moveToFirst()
            assertEquals(listOf(1L, 1L, 42L), (0..2).map(it::getLong))
        }
        db.query("SELECT text, tracks, why FROM questions").use {
            it.moveToFirst()
            assertEquals("Why?", it.getString(0))
            assertEquals("[]", it.getString(1))
            assertNull(it.getString(2))
        }
        db.query("SELECT COUNT(*) FROM quiz_questions WHERE tracks = '[]'").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    @Test
    fun version2To3AddsQuizNotesAndKeepsUserState() {
        helper.createDatabase(NAME, 2).apply {
            execSQL(
                "INSERT INTO quiz_questions (id, topicId, position, question, options, answer, " +
                    "explanation, tracks) VALUES ('z', 't', 0, '?', '[\"a\",\"b\"]', 1, 'e', '[]')"
            )
            execSQL("INSERT INTO question_state VALUES ('q', 1, 0, 42)")
            close()
        }

        val db = helper.runMigrationsAndValidate(NAME, 3, true, DroidReadyDatabase.MIGRATION_2_3)

        db.query("SELECT isBookmarked, isMastered, lastReviewed FROM question_state").use {
            it.moveToFirst()
            assertEquals(listOf(1L, 0L, 42L), (0..2).map(it::getLong))
        }
        db.query("SELECT explanation, why, mistake FROM quiz_questions").use {
            it.moveToFirst()
            assertEquals("e", it.getString(0))
            assertNull(it.getString(1))
            assertNull(it.getString(2))
        }
    }

    @Test
    fun version3To4AddsBugLinesAndKeepsUserState() {
        helper.createDatabase(NAME, 3).apply {
            execSQL(
                "INSERT INTO quiz_questions (id, topicId, position, question, options, answer, " +
                    "explanation, tracks, why) VALUES ('z', 't', 0, '?', '[]', 0, 'e', '[]', 'W')"
            )
            execSQL("INSERT INTO question_state VALUES ('q', 1, 1, 42)")
            close()
        }

        val db = helper.runMigrationsAndValidate(NAME, 4, true, DroidReadyDatabase.MIGRATION_3_4)

        db.query("SELECT why, bugLines FROM quiz_questions").use {
            it.moveToFirst()
            assertEquals("W", it.getString(0))
            assertEquals("[]", it.getString(1))
        }
        db.query("SELECT isBookmarked, lastReviewed FROM question_state").use {
            it.moveToFirst()
            assertEquals(listOf(1L, 42L), (0..1).map(it::getLong))
        }
    }

    /** An app that skipped a release upgrades in two steps. */
    @Test
    fun version1To3RunsBothMigrations() {
        helper.createDatabase(NAME, 1).apply {
            execSQL("INSERT INTO question_state VALUES ('q', 1, 1, 42)")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            NAME, 3, true, DroidReadyDatabase.MIGRATION_1_2, DroidReadyDatabase.MIGRATION_2_3,
        )

        db.query("SELECT COUNT(*) FROM question_state").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    private companion object {
        const val NAME = "migration-test"
    }
}
