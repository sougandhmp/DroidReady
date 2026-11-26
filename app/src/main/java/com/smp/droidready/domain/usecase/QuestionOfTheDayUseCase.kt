package com.smp.droidready.domain.usecase

import com.smp.droidready.domain.model.Question
import javax.inject.Inject
import kotlin.random.Random

/** The same question all day, and a well-mixed choice from one day to the next. */
class QuestionOfTheDayUseCase @Inject constructor() {
    operator fun invoke(questions: List<Question>, day: Long): Question? {
        if (questions.isEmpty()) return null
        // Sorted, so the pick doesn't depend on the order questions were published in.
        return questions.sortedBy { it.id }[Random(day).nextInt(questions.size)]
    }
}
