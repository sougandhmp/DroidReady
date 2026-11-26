package com.smp.droidready.domain.usecase

import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import javax.inject.Inject

/**
 * Ranks topics from weakest to strongest: most questions marked "Still learning" first,
 * then the smallest share learned. Topics without questions can't be judged.
 */
class WeakTopicsUseCase @Inject constructor() {
    operator fun invoke(content: StudyContent, progress: StudyProgress): List<String> =
        content.questions.groupBy { it.topicId }.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<Question>>> {
                    it.value.count { q -> q.id in progress.learning }
                }.thenBy {
                    it.value.count { q -> q.id in progress.mastered } / it.value.size.toDouble()
                }
            )
            .map { it.key }
}
