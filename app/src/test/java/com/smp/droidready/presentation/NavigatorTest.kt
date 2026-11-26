package com.smp.droidready.presentation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import com.smp.droidready.presentation.navigation.HomeKey
import com.smp.droidready.presentation.navigation.Navigator
import com.smp.droidready.presentation.navigation.ProfileKey
import com.smp.droidready.presentation.navigation.QuestionKey
import com.smp.droidready.presentation.navigation.QuizKey
import com.smp.droidready.presentation.navigation.ReaderKey
import com.smp.droidready.presentation.navigation.SavedKey
import com.smp.droidready.presentation.navigation.TabKey
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.presentation.navigation.TopicsKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NavigatorTest {
    private val stacks: Map<TabKey, MutableList<NavKey>> =
        listOf(HomeKey, TopicsKey, SavedKey, ProfileKey)
            .associateWith { mutableListOf<NavKey>(it) }
    private val navigator = Navigator(mutableStateOf(HomeKey), stacks)

    @Test
    fun eachTabKeepsItsHistoryAndTheAppIsLeftThroughHome() {
        navigator.selectTab(TopicsKey)
        navigator.open(TopicKey("kotlin"))
        navigator.selectTab(SavedKey)
        assertEquals(listOf(HomeKey, SavedKey), navigator.tabsInUse)

        navigator.selectTab(TopicsKey)
        assertEquals(TopicKey("kotlin"), navigator.current)

        navigator.back()
        assertEquals(TopicsKey, navigator.current)
        navigator.back()
        assertEquals(HomeKey, navigator.current)
        assertEquals(listOf(HomeKey), navigator.tabsInUse)
    }

    @Test
    fun choosingTheSelectedTabAgainReturnsToItsFirstScreen() {
        navigator.selectTab(SavedKey)
        navigator.open(QuestionKey("k1"))
        navigator.selectTab(SavedKey)
        assertEquals(listOf<NavKey>(SavedKey), stacks.getValue(SavedKey))
    }

    @Test
    fun choosingAnotherQuestionReplacesTheOneOnTop() {
        navigator.open(TopicKey("kotlin"))
        navigator.openQuestion(QuestionKey("k1", visit = 1))
        navigator.openQuestion(QuestionKey("k2", visit = 2))
        assertEquals(3, stacks.getValue(HomeKey).size)
        assertEquals(QuestionKey("k2", visit = 2), navigator.current)
    }

    @Test
    fun choosingTheSameQuestionAgainIsANewVisit() {
        // The screen may have moved on from the question it was opened at.
        assertNotEquals(QuestionKey("k1"), QuestionKey("k1"))
    }

    @Test
    fun closingAListAlsoClosesWhatItOpenedAndIsSafeToRepeat() {
        navigator.open(TopicKey("kotlin"))
        navigator.openQuestion(QuestionKey("k1"))
        navigator.close(TopicKey("kotlin"))
        navigator.close(TopicKey("kotlin"))
        assertEquals(listOf<NavKey>(HomeKey), stacks.getValue(HomeKey))
        // A tab's first screen can't be closed.
        navigator.close(HomeKey)
        assertEquals(HomeKey, navigator.current)
    }

    @Test
    fun dailyFiveReplacesAQuizAlreadyOpen() {
        navigator.open(TopicKey("kotlin"))
        navigator.open(QuizKey("kotlin", visit = 1))
        navigator.openDailyQuiz(QuizKey(visit = 2))
        assertEquals(listOf(HomeKey, TopicKey("kotlin"), QuizKey(visit = 2)), stacks.getValue(HomeKey))
    }

    @Test
    fun readingOnDoesNotPileUpNotes() {
        navigator.open(ReaderKey("a"))
        navigator.openNextNotes(ReaderKey("b"))
        assertEquals(listOf(HomeKey, ReaderKey("b")), stacks.getValue(HomeKey))
    }
}
