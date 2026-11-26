package com.smp.droidready.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.savedstate.compose.serialization.serializers.MutableStateSerializer

private val tabKeys = listOf(HomeKey, TopicsKey, SavedKey, ProfileKey)

/** The selected tab and every tab's history. Both survive process death. */
@Composable
fun rememberNavigator(): Navigator {
    val tab = rememberSerializable(serializer = MutableStateSerializer(NavKeySerializer())) {
        mutableStateOf<NavKey>(HomeKey)
    }
    // The list never changes, so each stack is remembered in the same place every time.
    val stacks = tabKeys.associateWith { rememberNavBackStack(it) }
    return remember(tab) { Navigator(tab, stacks) }
}

/**
 * Changes where the app is. Each tab keeps its own history, and the app is left
 * through Home.
 */
class Navigator(
    selectedTab: MutableState<NavKey>,
    val stacks: Map<TabKey, MutableList<NavKey>>,
) {
    private var selected: NavKey by selectedTab

    val tab: TabKey get() = selected as TabKey

    /** The histories on screen: Home's underneath, then the selected tab's. */
    val tabsInUse: List<TabKey> get() = if (tab == HomeKey) listOf(HomeKey) else listOf(HomeKey, tab)

    private val stack: MutableList<NavKey> get() = stacks.getValue(tab)

    /** The screen on top. */
    val current: NavKey get() = stack.last()

    /** Choosing the selected tab again goes back to its first screen. */
    fun selectTab(key: TabKey) {
        if (key == tab) {
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
        } else {
            selected = key
        }
    }

    fun open(key: NavKey) {
        if (current != key) stack.add(key)
    }

    /** Takes the place of a question on top, so choosing from a list doesn't pile them up. */
    fun openQuestion(key: QuestionKey) {
        if (current is QuestionKey) stack[stack.lastIndex] = key else stack.add(key)
    }

    /** Takes the place of the notes on top, so reading on doesn't pile them up. */
    fun openNextNotes(key: ReaderKey) {
        if (current is ReaderKey) stack[stack.lastIndex] = key else stack.add(key)
    }

    /** Replaces a quiz already open, and whatever was opened from it, with Daily 5. */
    fun openDailyQuiz(key: QuizKey) {
        val quiz = stack.indexOfLast { it is QuizKey }
        if (quiz > 0) {
            while (stack.size > quiz) stack.removeAt(stack.lastIndex)
        }
        stack.add(key)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else selected = HomeKey
    }

    /**
     * Closes [key] and anything opened from it. A list beside a question isn't on top, so
     * its own back button must not just remove the top screen. Closing twice is harmless.
     */
    fun close(key: NavKey) {
        val index = stack.lastIndexOf(key)
        if (index > 0) {
            while (stack.size > index) stack.removeAt(stack.lastIndex)
        }
    }
}
