package com.smp.droidready.data.preferences

import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.domain.model.SpeechPitch
import com.smp.droidready.domain.model.SpeechAccent
import javax.inject.Inject
import javax.inject.Singleton
import com.smp.droidready.domain.model.Question
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The saved content version. */
interface ContentVersionStore {
    suspend fun contentVersion(): Int?

    suspend fun setContentVersion(version: Int)

    suspend fun setLastSynced(time: Long)

    fun lastSyncedTime(): Flow<Long?>
}

/** Question state that earlier versions of the app kept in preferences. */
data class LegacyQuestionState(
    val mastered: Set<String> = emptySet(),
    val learning: Set<String> = emptySet(),
    val bookmarks: Set<String> = emptySet(),
) {
    val isEmpty get() = mastered.isEmpty() && learning.isEmpty() && bookmarks.isEmpty()
}

/**
 * Settings, the content version and study totals, in Preferences DataStore. State for
 * individual questions is kept in Room.
 */
@Singleton
class PreferencesStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ContentVersionStore {
    private val data: Flow<Preferences> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val settings: Flow<Settings> = data.map { prefs ->
        Settings(
            name = prefs[NAME].orEmpty(),
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[THEME] }
                ?: ThemeMode.System,
            textSize = TextSize.entries.firstOrNull { it.name == prefs[TEXT_SIZE] }
                ?: TextSize.Default,
            onboarded = prefs[ONBOARDED] ?: false,
            targetRole = prefs[TARGET_ROLE].orEmpty(),
            interviewDay = prefs[INTERVIEW_DAY],
            dailyReminder = prefs[DAILY_REMINDER] ?: false,
            wifiOnly = prefs[WIFI_ONLY] ?: false,
            showAllDetails = prefs[SHOW_ALL_DETAILS] ?: false,
            speech = SpeechSettings(
                speed = SpeechSpeed.entries.firstOrNull { it.name == prefs[SPEECH_SPEED] }
                    ?: SpeechSpeed.PhoneDefault,
                pitch = SpeechPitch.entries.firstOrNull { it.name == prefs[SPEECH_PITCH] }
                    ?: SpeechPitch.PhoneDefault,
                accent = SpeechAccent.entries.firstOrNull { it.name == prefs[SPEECH_ACCENT] }
                    ?: SpeechAccent.American,
                announceCode = prefs[SPEECH_ANNOUNCE_CODE] ?: true,
            ),
        )
    }.distinctUntilChanged()

    /** Progress without the per-question sets, which come from Room. */
    val totals: Flow<StudyProgress> = data.map { prefs ->
        StudyProgress(
            lastTopic = prefs[LAST_TOPIC],
            doneTopics = prefs[DONE_TOPICS].orEmpty(),
            checkedItems = prefs[CHECKED_ITEMS].orEmpty(),
            studyDays = prefs[STUDY_DAYS].orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            recentActivity = prefs[ACTIVITY].orEmpty()
                .mapNotNull { it.substringBefore(':').toLongOrNull() }
                .groupingBy { it }
                .eachCount(),
            readingPositions = prefs[READING_POSITIONS].orEmpty().mapNotNull { entry ->
                val block = entry.substringAfterLast('=').toIntOrNull()
                block?.let { entry.substringBeforeLast('=') to it }
            }.toMap(),
            quizAnswered = prefs[QUIZ_ANSWERED] ?: 0,
            quizCorrect = prefs[QUIZ_CORRECT] ?: 0,
        )
    }.distinctUntilChanged()

    override suspend fun contentVersion(): Int? = data.first()[CONTENT_VERSION]

    override suspend fun setContentVersion(version: Int) {
        // Unlike the user's actions, a failure here is reported to the caller.
        dataStore.edit { it[CONTENT_VERSION] = version }
    }

    override fun lastSyncedTime(): Flow<Long?> =
        data.map { it[LAST_SYNCED] }.distinctUntilChanged()

    override suspend fun setLastSynced(time: Long) = edit { it[LAST_SYNCED] = time }

    suspend fun setName(name: String) = edit { it[NAME] = name }

    suspend fun setTargetRole(role: String) = edit { it[TARGET_ROLE] = role }

    suspend fun setInterviewDay(day: Long?) = edit {
        if (day == null) it.remove(INTERVIEW_DAY) else it[INTERVIEW_DAY] = day
    }

    suspend fun setDailyReminder(enabled: Boolean) = edit { it[DAILY_REMINDER] = enabled }

    suspend fun setWifiOnly(enabled: Boolean) = edit { it[WIFI_ONLY] = enabled }

    suspend fun setShowAllDetails(enabled: Boolean) = edit { it[SHOW_ALL_DETAILS] = enabled }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[THEME] = mode.name }

    suspend fun setTextSize(size: TextSize) = edit { it[TEXT_SIZE] = size.name }

    suspend fun setSpeech(speech: SpeechSettings) = edit {
        it[SPEECH_SPEED] = speech.speed.name
        it[SPEECH_PITCH] = speech.pitch.name
        it[SPEECH_ACCENT] = speech.accent.name
        it[SPEECH_ANNOUNCE_CODE] = speech.announceCode
    }

    suspend fun setOnboarded() = edit { it[ONBOARDED] = true }

    suspend fun setLastTopic(id: String) = edit { it[LAST_TOPIC] = id }

    suspend fun setTopicDone(id: String, done: Boolean) = edit { it.toggle(DONE_TOPICS, id, done) }

    /** One entry per topic, as "topicId=block". */
    suspend fun setReadingPosition(topicId: String, block: Int) = edit { prefs ->
        val others = prefs[READING_POSITIONS].orEmpty().filterNot { it.substringBeforeLast('=') == topicId }
        prefs[READING_POSITIONS] = others.toSet() + "$topicId=$block"
    }

    suspend fun setItemChecked(key: String, checked: Boolean) =
        edit { it.toggle(CHECKED_ITEMS, key, checked) }

    suspend fun recordActivity(today: Long, id: String) = edit { it.addActivity(today, id) }

    suspend fun recordQuizAnswer(id: String, correct: Boolean, today: Long) = edit {
        it[QUIZ_ANSWERED] = (it[QUIZ_ANSWERED] ?: 0) + 1
        if (correct) it[QUIZ_CORRECT] = (it[QUIZ_CORRECT] ?: 0) + 1
        it.addActivity(today, "quiz-$id")
    }

    suspend fun legacyQuestionState(): LegacyQuestionState = data.first().let {
        LegacyQuestionState(
            mastered = it[LEGACY_LEARNED].orEmpty(),
            learning = it[LEGACY_LEARNING].orEmpty(),
            bookmarks = it[LEGACY_BOOKMARKS].orEmpty(),
        )
    }

    suspend fun clearLegacyQuestionState() = edit {
        it.remove(LEGACY_LEARNED)
        it.remove(LEGACY_LEARNING)
        it.remove(LEGACY_BOOKMARKS)
    }

    private fun MutablePreferences.toggle(
        key: Preferences.Key<Set<String>>,
        value: String,
        present: Boolean,
    ) {
        val current = this[key].orEmpty()
        this[key] = if (present) current + value else current - value
    }

    /** Counts each item once per day and forgets detail older than the weekly chart needs. */
    private fun MutablePreferences.addActivity(today: Long, id: String) {
        toggle(STUDY_DAYS, today.toString(), true)
        val recent = this[ACTIVITY].orEmpty().filter {
            (it.substringBefore(':').toLongOrNull() ?: 0) > today - KEEP_DAYS
        }
        this[ACTIVITY] = recent.toSet() + "$today:$id"
    }

    private suspend fun edit(transform: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(transform)
        } catch (_: IOException) {
            // The change is not saved; the UI keeps showing the stored state.
        }
    }

    private companion object {
        const val KEEP_DAYS = 7
        // A new key makes an upgraded app download again, to get the new question fields.
        val CONTENT_VERSION = intPreferencesKey("content_version_4")
        val LAST_SYNCED = longPreferencesKey("last_synced")
        val TARGET_ROLE = stringPreferencesKey("target_role")
        val INTERVIEW_DAY = longPreferencesKey("interview_day")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val SHOW_ALL_DETAILS = booleanPreferencesKey("show_all_details")
        val NAME = stringPreferencesKey("name")
        val THEME = stringPreferencesKey("theme")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val SPEECH_SPEED = stringPreferencesKey("speech_speed")
        val SPEECH_PITCH = stringPreferencesKey("speech_pitch")
        val SPEECH_ACCENT = stringPreferencesKey("speech_accent")
        val SPEECH_ANNOUNCE_CODE = booleanPreferencesKey("speech_announce_code")
        val LAST_TOPIC = stringPreferencesKey("last_topic")
        val LEGACY_LEARNED = stringSetPreferencesKey("learned")
        val LEGACY_LEARNING = stringSetPreferencesKey("learning")
        val LEGACY_BOOKMARKS = stringSetPreferencesKey("bookmarks")
        val DONE_TOPICS = stringSetPreferencesKey("done_topics")
        val CHECKED_ITEMS = stringSetPreferencesKey("checked_items")
        val READING_POSITIONS = stringSetPreferencesKey("reading_positions")
        val STUDY_DAYS = stringSetPreferencesKey("study_days")
        val ACTIVITY = stringSetPreferencesKey("recent_activity")
        val QUIZ_ANSWERED = intPreferencesKey("quiz_answered")
        val QUIZ_CORRECT = intPreferencesKey("quiz_correct")
    }
}
