package com.smp.droidready.domain.usecase

import javax.inject.Inject
import com.smp.droidready.domain.model.QuizQuestion
import kotlin.random.Random

/**
 * Picks up to [SIZE] questions and shuffles their options. The same seed always gives
 * the same quiz. A mixed quiz (no topic) covers as many topics as it can. With
 * [weakestFirst], it takes its topics from the start of that list. With [track], it
 * only picks questions from that track.
 */
class BuildQuizUseCase @Inject constructor() {
    operator fun invoke(
        all: List<QuizQuestion>,
        topicId: String?,
        seed: Long,
        weakestFirst: List<String> = emptyList(),
        track: String? = null,
    ): List<QuizQuestion> {
        val random = Random(seed)
        val shuffled = all
            .filter { topicId == null || it.topicId == topicId }
            .filter { track == null || track in it.tracks }
            .shuffled(random)
        val spread = if (topicId == null) {
            val rank = weakestFirst.withIndex().associate { it.value to it.index }
            // Sorting is stable, so without a focus the shuffled order remains.
            val firstPerTopic = shuffled.distinctBy { it.topicId }
                .sortedBy { rank[it.topicId] ?: rank.size }
            firstPerTopic + (shuffled - firstPerTopic.toSet())
        } else {
            shuffled
        }
        return spread.take(SIZE).map { question ->
            val order = question.options.indices.shuffled(random)
            question.copy(
                options = order.map { question.options[it] },
                answer = order.indexOf(question.answer),
            )
        }
    }

    companion object {
        const val SIZE = 5
    }
}
