package com.smp.droidready.domain.model

/** A question's rating as it was, so that a new one can be undone. */
data class Rating(val mastered: Boolean = false, val reviewedAt: Long? = null)

/** What the user has done. It is stored on the device and survives content updates. */
data class StudyProgress(
    /** Questions the user marked "I know this". */
    val mastered: Set<String> = emptySet(),
    /** Questions the user reviewed and marked "Still learning". */
    val learning: Set<String> = emptySet(),
    val bookmarks: Set<String> = emptySet(),
    val doneTopics: Set<String> = emptySet(),
    val checkedItems: Set<String> = emptySet(),
    val lastTopic: String? = null,
    /** Every day with study activity. */
    val studyDays: Set<Long> = emptySet(),
    /** How many things were studied on each recent day. */
    val recentActivity: Map<Long, Int> = emptyMap(),
    /** For each topic, the block of its notes that was at the top of the screen last time. */
    val readingPositions: Map<String, Int> = emptyMap(),
    val quizAnswered: Int = 0,
    val quizCorrect: Int = 0,
) {
    /** Percentage of quiz answers that were right, or null before the first answer. */
    val quizScore: Int? get() = if (quizAnswered == 0) null else quizCorrect * 100 / quizAnswered
}
