package com.smp.droidready.domain.model

object Tracks {
    /** Shown first, in this order. Other tracks follow alphabetically. */
    private val known = listOf("junior", "senior", "system-design")

    /** The tracks that at least one of [questions] belongs to. */
    fun of(questions: List<Question>): List<String> = ordered(questions.flatMap { it.tracks })

    /** The tracks that at least one of [quiz] belongs to. */
    fun ofQuiz(quiz: List<QuizQuestion>): List<String> = ordered(quiz.flatMap { it.tracks })

    private fun ordered(tracks: List<String>): List<String> =
        tracks.distinct()
            .sortedWith(compareBy({ known.indexOf(it).let { i -> if (i < 0) known.size else i } }, { it }))

    /** "system-design" becomes "System design". */
    fun label(track: String): String =
        track.replace('-', ' ').replaceFirstChar { it.uppercase() }

    fun matches(question: Question, track: String?): Boolean =
        track == null || track in question.tracks
}
