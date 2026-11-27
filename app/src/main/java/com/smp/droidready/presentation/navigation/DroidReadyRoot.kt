package com.smp.droidready.presentation.navigation

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.recalculateWindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldValue
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.smp.droidready.R
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.presentation.ProblemReport
import com.smp.droidready.presentation.components.LimitedTextScale
import com.smp.droidready.presentation.home.HomeEffect
import com.smp.droidready.presentation.home.HomeScreen
import com.smp.droidready.presentation.home.HomeViewModel
import com.smp.droidready.presentation.mvi.CollectEffects
import com.smp.droidready.presentation.mvi.MviViewModel
import com.smp.droidready.presentation.profile.ProfileEffect
import com.smp.droidready.presentation.profile.ProfileScreen
import com.smp.droidready.presentation.profile.ProfileViewModel
import com.smp.droidready.presentation.question.QuestionEffect
import com.smp.droidready.presentation.question.QuestionScreen
import com.smp.droidready.presentation.question.QuestionViewModel
import com.smp.droidready.presentation.quiz.QuizEffect
import com.smp.droidready.presentation.quiz.QuizScreen
import com.smp.droidready.presentation.quiz.QuizViewModel
import com.smp.droidready.presentation.reader.ReaderEffect
import com.smp.droidready.presentation.reader.ReaderScreen
import com.smp.droidready.presentation.reader.ReaderViewModel
import com.smp.droidready.presentation.saved.SavedEffect
import com.smp.droidready.presentation.saved.SavedScreen
import com.smp.droidready.presentation.saved.SavedViewModel
import com.smp.droidready.presentation.topic.TopicEffect
import com.smp.droidready.presentation.topic.TopicScreen
import com.smp.droidready.presentation.topic.TopicViewModel
import com.smp.droidready.presentation.topics.TopicsEffect
import com.smp.droidready.presentation.topics.TopicsScreen
import com.smp.droidready.presentation.topics.TopicsViewModel
import com.smp.droidready.presentation.welcome.WelcomeEffect
import com.smp.droidready.presentation.welcome.WelcomeScreen
import com.smp.droidready.presentation.welcome.WelcomeViewModel

/** The navigation items. Practice has no history: it opens a quiz over the current tab. */
private enum class Tab(val key: TabKey?, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Home(HomeKey, R.string.home, R.drawable.ic_home),
    Topics(TopicsKey, R.string.topics, R.drawable.ic_topics),
    Practice(null, R.string.practice, R.drawable.ic_practice),
    Saved(SavedKey, R.string.saved, R.drawable.ic_bookmark),
    Profile(ProfileKey, R.string.profile, R.drawable.ic_person),
}

/** [settings] is null until read, so a returning user never sees the welcome screen flash. */
@Composable
fun DroidReadyRoot(
    settings: Settings?,
    requestedQuestion: String? = null,
    onQuestionOpened: () -> Unit = {},
    requestedDailyQuiz: Boolean = false,
    onDailyQuizOpened: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (settings == null) return@Surface
        // Decided once: saving that onboarding is done must not remove the screen by itself.
        var welcoming by rememberSaveable { mutableStateOf(!settings.onboarded) }
        if (welcoming) {
            Welcome(onFinished = { welcoming = false })
        } else {
            AppNavigation(
                requestedQuestion, onQuestionOpened,
                requestedDailyQuiz, onDailyQuizOpened,
            )
        }
    }
}

/** Shown instead of the app, so there is nothing to go back to. */
@Composable
private fun Welcome(onFinished: () -> Unit) {
    val viewModel: WelcomeViewModel = hiltViewModel()
    CollectEffects(viewModel.effects) {
        when (it) {
            WelcomeEffect.OpenHome -> onFinished()
        }
    }
    WelcomeScreen(viewModel::onIntent)
}

/**
 * Connects each screen to its ViewModel: state goes down, intents go up, and effects
 * become navigation. Screens know nothing about ViewModels or keys.
 */
@Composable
private fun <State, Intent, Effect> Mvi(
    viewModel: MviViewModel<State, Intent, Effect>,
    onEffect: (Effect) -> Unit,
    content: @Composable (State, (Intent) -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects, onEffect)
    content(state, viewModel::onIntent)
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AppNavigation(
    requestedQuestion: String?,
    onQuestionOpened: () -> Unit,
    requestedDailyQuiz: Boolean,
    onDailyQuizOpened: () -> Unit,
) {
    val navigator = rememberNavigator()
    LaunchedEffect(requestedQuestion) {
        if (requestedQuestion != null) {
            navigator.openQuestion(QuestionKey(requestedQuestion, standalone = true))
            onQuestionOpened()
        }
    }
    LaunchedEffect(requestedDailyQuiz) {
        if (requestedDailyQuiz) {
            navigator.openDailyQuiz(QuizKey(visit = System.nanoTime()))
            onDailyQuizOpened()
        }
    }

    // A list and what is chosen from it sit side by side when there is room for both.
    // A phone on its side is wide enough but too short, so it keeps to one pane.
    val window = currentWindowAdaptiveInfoV2()
    val tallEnough = window.windowSizeClass.isHeightAtLeastBreakpoint(
        WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
    )
    val directive = calculatePaneScaffoldDirective(window).let {
        if (tallEnough) it else it.copy(maxHorizontalPartitions = 1)
    }
    val twoPanes = directive.maxHorizontalPartitions > 1
    val listDetail = rememberListDetailSceneStrategy<NavKey>(
        // Back removes one screen at a time, however many panes are showing.
        backNavigationBehavior = BackNavigationBehavior.PopLatest,
        directive = directive,
    )
    // The question showing beside a list, which moves on as questions are rated.
    var shownQuestion by rememberSaveable { mutableStateOf<String?>(null) }
    val current = navigator.current
    val chosenQuestion =
        shownQuestion.takeIf { twoPanes && current is QuestionKey && !current.standalone }
    // Navigation 3 keeps each screen's content, so a plain value passed to it would stay as
    // it was when the screen was added. Screens read these states as they draw.
    val screenValues = ScreenValues(
        twoPanes = rememberUpdatedState(twoPanes),
        chosenQuestion = rememberUpdatedState(chosenQuestion),
    )

    // Tabs show the navigation, and so does a list with room for its detail. A screen
    // that fills the window hides it.
    val showNavigation = current is TabKey || twoPanes &&
        (current is TopicKey || current is QuestionKey && !current.standalone)
    val navigationState = rememberNavigationSuiteScaffoldState(
        if (showNavigation) {
            NavigationSuiteScaffoldValue.Visible
        } else {
            NavigationSuiteScaffoldValue.Hidden
        }
    )
    LaunchedEffect(showNavigation) {
        if (showNavigation) navigationState.show() else navigationState.hide()
    }
    // A bottom bar in narrow or short windows, and a rail at the side in larger ones.
    val type = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfo())

    NavigationSuiteScaffold(
        navigationItems = {
            NavigationItems(type, navigator.tab) { tab ->
                val key = tab.key
                if (key == null) {
                    navigator.open(QuizKey(visit = System.nanoTime()))
                } else {
                    navigator.selectTab(key)
                }
            }
        },
        navigationSuiteType = type,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            shortNavigationBarContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            wideNavigationRailColors = WideNavigationRailDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ),
        state = navigationState,
        navigationItemVerticalArrangement = Arrangement.Center,
    ) {
        val openLink = rememberLinkOpener()
        val context = LocalContext.current
        val showReadAloudUnavailable = {
            Toast.makeText(context, R.string.read_aloud_unavailable, Toast.LENGTH_LONG).show()
        }
        // Each tab's history is decorated on its own, so it keeps its state while another
        // tab shows.
        val entries = navigator.stacks.mapValues { (tab, stack) ->
            key(tab) {
                rememberDecoratedNavEntries(
                    backStack = stack,
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                        rememberViewModelStoreNavEntryDecorator<NavKey>(),
                    ),
                    entryProvider = screens(
                        tab, navigator, screenValues,
                        onQuestionShown = { shownQuestion = it },
                        openLink = openLink,
                        readAloudUnavailable = showReadAloudUnavailable,
                    ),
                )
            }
        }
        NavDisplay(
            entries = navigator.tabsInUse.flatMap { entries.getValue(it) },
            onBack = navigator::back,
            sceneStrategies = listOf(listDetail),
            modifier = Modifier
                .fillMaxSize()
                // The navigation takes part of the window, so insets such as the keyboard's
                // are measured again from where the content really is.
                .recalculateWindowInsets()
                .imePadding(),
        )
    }
}

/** What screens need that can change while they are open. */
private class ScreenValues(
    val twoPanes: State<Boolean>,
    /** The question showing beside a list, if any. */
    val chosenQuestion: State<String?>,
)

/** Every screen, as it appears in the history of [tab]. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private fun screens(
    tab: TabKey,
    navigator: Navigator,
    values: ScreenValues,
    onQuestionShown: (String) -> Unit,
    openLink: (String) -> Unit,
    readAloudUnavailable: () -> Unit,
): (NavKey) -> NavEntry<NavKey> = entryProvider {
    // Two tabs can hold equal keys. Naming the tab keeps their state and ViewModels apart.
    val contentKey = { key: NavKey -> "$tab/$key" }

    entry<HomeKey>(clazzContentKey = contentKey) {
        Mvi(hiltViewModel<HomeViewModel>(), onEffect = {
            when (it) {
                is HomeEffect.OpenTopic -> navigator.open(TopicKey(it.id))
                is HomeEffect.OpenNotes -> navigator.open(ReaderKey(it.id))
                HomeEffect.OpenDailyQuiz -> navigator.open(QuizKey(visit = System.nanoTime()))
                HomeEffect.OpenTopics -> navigator.selectTab(TopicsKey)
                is HomeEffect.OpenQuestion ->
                    navigator.openQuestion(QuestionKey(it.id, standalone = true))
                HomeEffect.OpenProfile -> navigator.selectTab(ProfileKey)
            }
        }) { state, onIntent ->
            HomeScreen(state, onIntent, onReview = { navigator.selectTab(SavedKey) })
        }
    }

    entry<TopicsKey>(clazzContentKey = contentKey) {
        Mvi(hiltViewModel<TopicsViewModel>(), onEffect = {
            when (it) {
                is TopicsEffect.OpenTopic -> navigator.open(TopicKey(it.id, it.track))
                // A search result has no list to sit beside.
                is TopicsEffect.OpenQuestion ->
                    navigator.openQuestion(QuestionKey(it.id, standalone = true))
                is TopicsEffect.OpenNotes -> navigator.open(ReaderKey(it.topicId, it.blockIndex))
            }
        }) { state, onIntent -> TopicsScreen(state, onIntent) }
    }

    entry<SavedKey>(
        clazzContentKey = contentKey,
        metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { ChooseQuestion() }),
    ) {
        Mvi(hiltViewModel<SavedViewModel>(), onEffect = {
            when (it) {
                is SavedEffect.OpenQuestion -> navigator.openQuestion(QuestionKey(it.id))
                SavedEffect.OpenTopics -> navigator.selectTab(TopicsKey)
            }
        }) { state, onIntent -> SavedScreen(state, onIntent, values.chosenQuestion.value) }
    }

    entry<ProfileKey>(clazzContentKey = contentKey) {
        Mvi(hiltViewModel<ProfileViewModel>(), onEffect = {
            when (it) {
                ProfileEffect.OpenFeedback -> openLink(ProblemReport.NEW_ISSUE)
                ProfileEffect.ReadAloudUnavailable -> readAloudUnavailable()
            }
        }) { state, onIntent -> ProfileScreen(state, onIntent) }
    }

    entry<TopicKey>(
        clazzContentKey = contentKey,
        metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { ChooseQuestion() }),
    ) { key ->
        val viewModel = hiltViewModel<TopicViewModel, TopicViewModel.Factory>(
            creationCallback = { it.create(key) },
        )
        Mvi(viewModel, onEffect = {
            when (it) {
                is TopicEffect.OpenQuestion ->
                    navigator.openQuestion(
                        QuestionKey(it.id, it.level, it.track, levels = it.levels.sortedBy { l -> l.ordinal })
                    )
                is TopicEffect.OpenQuiz ->
                    navigator.open(QuizKey(it.topicId, it.track, System.nanoTime()))
                is TopicEffect.OpenNotes -> navigator.open(ReaderKey(it.topicId))
                TopicEffect.Close -> navigator.close(key)
            }
        }) { state, onIntent -> TopicScreen(state, onIntent, values.chosenQuestion.value) }
    }

    entry<QuestionKey>(
        clazzContentKey = contentKey,
        metadata = { key ->
            if (key.standalone) emptyMap() else ListDetailSceneStrategy.detailPane()
        },
    ) { key ->
        val viewModel = hiltViewModel<QuestionViewModel, QuestionViewModel.Factory>(
            creationCallback = { it.create(key) },
        )
        Mvi(viewModel, onEffect = {
            when (it) {
                QuestionEffect.Close -> navigator.close(key)
                is QuestionEffect.OpenLink -> openLink(it.url)
            }
        }) { state, onIntent ->
            val shown = state.question?.id
            if (!key.standalone) {
                LaunchedEffect(shown) { shown?.let(onQuestionShown) }
            }
            // Beside its list there is nothing to go back to: the list is already there.
            QuestionScreen(state, onIntent, showBack = key.standalone || !values.twoPanes.value)
        }
    }

    entry<QuizKey>(clazzContentKey = contentKey) { key ->
        val viewModel = hiltViewModel<QuizViewModel, QuizViewModel.Factory>(
            creationCallback = { it.create(key) },
        )
        Mvi(viewModel, onEffect = {
            when (it) {
                QuizEffect.Close -> navigator.close(key)
                is QuizEffect.OpenLink -> openLink(it.url)
            }
        }) { state, onIntent ->
            QuizScreen(state, onIntent, onPracticeTopic = { topicId ->
                navigator.open(QuizKey(topicId, visit = System.nanoTime()))
            })
        }
    }

    entry<ReaderKey>(clazzContentKey = contentKey) { key ->
        val viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory>(
            creationCallback = { it.create(key) },
        )
        Mvi(viewModel, onEffect = {
            when (it) {
                is ReaderEffect.OpenNotes -> navigator.openNextNotes(ReaderKey(it.topicId))
                ReaderEffect.ReadAloudUnavailable -> readAloudUnavailable()
                ReaderEffect.Close -> navigator.close(key)
            }
        }) { state, onIntent ->
            ReaderScreen(
                state,
                onIntent,
                onQuestionClick = { navigator.openQuestion(QuestionKey(it, standalone = true)) },
                onPractice = { navigator.open(QuizKey(key.topicId, visit = System.nanoTime())) },
            )
        }
    }
}

/** Fills the second pane until a question is chosen. */
@Composable
private fun ChooseQuestion() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.choose_question),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Opens a web page, saying so if nothing on the phone can. */
@Composable
private fun rememberLinkOpener(): (String) -> Unit {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    return { url ->
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.no_browser, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun NavigationItems(
    type: NavigationSuiteType,
    selectedTab: TabKey,
    onSelect: (Tab) -> Unit,
) {
    val selectedText = MaterialTheme.colorScheme.primary
    val rail = type == NavigationSuiteType.WideNavigationRailCollapsed ||
        type == NavigationSuiteType.WideNavigationRailExpanded
    val colors = if (rail) {
        WideNavigationRailItemDefaults.colors(
            selectedTextColorTopIconPosition = selectedText,
            selectedTextColorStartIconPosition = selectedText,
        )
    } else {
        ShortNavigationBarItemDefaults.colors(
            selectedTextColorTopIconPosition = selectedText,
            selectedTextColorStartIconPosition = selectedText,
        )
    }
    Tab.entries.forEach { tab ->
        NavigationSuiteItem(
            selected = selectedTab == tab.key,
            onClick = { onSelect(tab) },
            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
            label = {
                // Screen readers and the page itself still get the full text size.
                LimitedTextScale(1.3f) {
                    Text(stringResource(tab.label), maxLines = 1, softWrap = false)
                }
            },
            navigationSuiteType = type,
            colors = colors,
        )
    }
}
