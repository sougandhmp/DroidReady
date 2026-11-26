package com.smp.droidready.presentation.navigation

import com.smp.droidready.presentation.components.LimitedTextScale
import androidx.compose.runtime.LaunchedEffect
import android.net.Uri
import com.smp.droidready.presentation.ProblemReport
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smp.droidready.R
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Settings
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
import com.smp.droidready.presentation.topics.TopicsEffect
import com.smp.droidready.presentation.topics.TopicsScreen
import com.smp.droidready.presentation.topics.TopicsViewModel
import com.smp.droidready.presentation.topic.TopicEffect
import com.smp.droidready.presentation.topic.TopicScreen
import com.smp.droidready.presentation.topic.TopicViewModel
import com.smp.droidready.presentation.welcome.WelcomeEffect
import com.smp.droidready.presentation.welcome.WelcomeScreen
import com.smp.droidready.presentation.welcome.WelcomeViewModel

private enum class Tab(val route: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Home("home", R.string.home, R.drawable.ic_home),
    Topics("topics", R.string.topics, R.drawable.ic_topics),
    Practice("quiz", R.string.practice, R.drawable.ic_practice),
    Saved("saved", R.string.saved, R.drawable.ic_bookmark),
    Profile("profile", R.string.profile, R.drawable.ic_person),
}

private object Routes {
    const val WELCOME = "welcome"
    const val QUIZ = "quiz?topic={topic}&track={track}"
    const val TOPIC = "topic/{topicId}?track={track}"
    const val READER = "reader/{topicId}?block={block}"
    const val QUESTION = "question/{questionId}?level={level}&track={track}"

    fun quiz(topicId: String? = null, track: String? = null): String {
        val query = listOfNotNull(
            topicId?.let { "topic=$it" },
            track?.let { "track=${Uri.encode(it)}" },
        ).joinToString("&")
        return "quiz" + if (query.isEmpty()) "" else "?$query"
    }
    fun topic(topicId: String, track: String? = null) =
        "topic/$topicId" + if (track == null) "" else "?track=${Uri.encode(track)}"
    fun reader(topicId: String, block: Int = 0) = "reader/$topicId?block=$block"
    fun question(id: String, level: Level? = null, track: String? = null): String {
        val query = listOfNotNull(
            level?.let { "level=${it.name}" },
            track?.let { "track=${Uri.encode(it)}" },
        ).joinToString("&")
        return "question/$id" + if (query.isEmpty()) "" else "?$query"
    }
}

/** [settings] is null until read, so a returning user never sees the welcome screen flash. */
@Composable
fun DroidReadyRoot(
    settings: Settings?,
    darkTheme: Boolean,
    requestedQuestion: String? = null,
    onQuestionOpened: () -> Unit = {},
    requestedDailyQuiz: Boolean = false,
    onDailyQuizOpened: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        settings?.let {
            AppNavigation(
                it.onboarded, darkTheme, requestedQuestion, onQuestionOpened,
                requestedDailyQuiz, onDailyQuizOpened,
            )
        }
    }
}

/**
 * Connects each screen to its ViewModel: state goes down, intents go up, and effects
 * become navigation. Screens know nothing about ViewModels or routes.
 */
@Composable
private inline fun <State, Intent, Effect, reified VM : MviViewModel<State, Intent, Effect>> Mvi(
    noinline onEffect: (Effect) -> Unit,
    content: @Composable (State, (Intent) -> Unit) -> Unit,
) {
    val viewModel: VM = hiltViewModel<VM>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects, onEffect)
    content(state, viewModel::onIntent)
}

@Composable
private fun AppNavigation(
    onboarded: Boolean,
    darkTheme: Boolean,
    requestedQuestion: String?,
    onQuestionOpened: () -> Unit,
    requestedDailyQuiz: Boolean,
    onDailyQuizOpened: () -> Unit,
) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // Fixed for the life of the graph, even after onboarding is saved.
    val start = rememberSaveable { if (onboarded) Tab.Home.route else Routes.WELCOME }
    // Waits for the graph, and for the welcome screen to be dealt with.
    LaunchedEffect(requestedQuestion, currentRoute) {
        if (requestedQuestion != null && currentRoute != null && currentRoute != Routes.WELCOME) {
            navController.navigate(Routes.question(requestedQuestion)) { launchSingleTop = true }
            onQuestionOpened()
        }
    }
    LaunchedEffect(requestedDailyQuiz, currentRoute) {
        if (requestedDailyQuiz && currentRoute != null && currentRoute != Routes.WELCOME) {
            // Replaces a quiz already open, so tapping the widget always shows Daily 5.
            navController.navigate(Routes.quiz()) {
                popUpTo(Routes.QUIZ) { inclusive = true }
            }
            onDailyQuizOpened()
        }
    }
    // Practice is a full-screen quiz, so it hides the bar.
    val barTabs = Tab.entries.filter { it != Tab.Practice }.map { it.route }

    Scaffold(
        bottomBar = {
            if (currentRoute in barTabs) BottomBar(currentRoute) { navController.openTab(it) }
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = start,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            tabs(navController, darkTheme)
            details(navController)
        }
    }
}

private fun NavGraphBuilder.tabs(navController: NavHostController, darkTheme: Boolean) {
    composable(Routes.WELCOME) {
        val viewModel: WelcomeViewModel = hiltViewModel()
        CollectEffects(viewModel.effects) {
            when (it) {
                WelcomeEffect.OpenHome -> navController.navigate(Tab.Home.route) {
                    popUpTo(Routes.WELCOME) { inclusive = true }
                }
            }
        }
        WelcomeScreen(viewModel::onIntent)
    }
    composable(Tab.Home.route) {
        Mvi<_, _, HomeEffect, HomeViewModel>(
            onEffect = {
                when (it) {
                    is HomeEffect.OpenTopic -> navController.navigate(Routes.topic(it.id))
                    is HomeEffect.OpenNotes -> navController.navigate(Routes.reader(it.id))
                    HomeEffect.OpenDailyQuiz -> navController.navigate(Routes.quiz())
                    HomeEffect.OpenTopics -> navController.openTab(Tab.Topics)
                    is HomeEffect.OpenQuestion -> navController.navigate(Routes.question(it.id))
                    HomeEffect.OpenProfile -> navController.openTab(Tab.Profile)
                }
            },
        ) { state, onIntent -> HomeScreen(state, onIntent) }
    }
    composable(Tab.Topics.route) {
        Mvi<_, _, TopicsEffect, TopicsViewModel>(
            onEffect = {
                navController.navigate(
                    when (it) {
                        is TopicsEffect.OpenTopic -> Routes.topic(it.id, it.track)
                        is TopicsEffect.OpenQuestion -> Routes.question(it.id)
                        is TopicsEffect.OpenNotes -> Routes.reader(it.topicId, it.blockIndex)
                    }
                )
            },
        ) { state, onIntent -> TopicsScreen(state, onIntent) }
    }
    composable(Tab.Profile.route) {
        val openLink = rememberLinkOpener()
        Mvi<_, _, ProfileEffect, ProfileViewModel>(
            onEffect = {
                when (it) {
                    ProfileEffect.OpenFeedback -> openLink(ProblemReport.NEW_ISSUE)
                }
            },
        ) { state, onIntent -> ProfileScreen(state, darkTheme, onIntent) }
    }
    composable(Tab.Saved.route) {
        Mvi<_, _, SavedEffect, SavedViewModel>(
            onEffect = {
                when (it) {
                    is SavedEffect.OpenQuestion -> navController.navigate(Routes.question(it.id))
                    SavedEffect.OpenTopics -> navController.openTab(Tab.Topics)
                }
            },
        ) { state, onIntent -> SavedScreen(state, onIntent) }
    }
}

private fun NavGraphBuilder.details(navController: NavHostController) {
    val close = { navController.popBackStack(); Unit }

    composable(
        Routes.QUIZ,
        arguments = listOf(optionalString("topic"), optionalString("track")),
    ) {
        val openLink = rememberLinkOpener()
        Mvi<_, _, QuizEffect, QuizViewModel>(
            onEffect = {
                when (it) {
                    QuizEffect.Close -> close()
                    is QuizEffect.OpenLink -> openLink(it.url)
                }
            },
        ) { state, onIntent -> QuizScreen(state, onIntent) }
    }
    composable(Routes.TOPIC, arguments = listOf(optionalString("track"))) {
        Mvi<_, _, TopicEffect, TopicViewModel>(
            onEffect = {
                when (it) {
                    is TopicEffect.OpenQuestion ->
                        navController.navigate(Routes.question(it.id, it.level, it.track))
                    is TopicEffect.OpenQuiz -> navController.navigate(Routes.quiz(it.topicId, it.track))
                    is TopicEffect.OpenNotes -> navController.navigate(Routes.reader(it.topicId))
                    TopicEffect.Close -> close()
                }
            },
        ) { state, onIntent -> TopicScreen(state, onIntent) }
    }
    composable(
        Routes.QUESTION,
        arguments = listOf(optionalString("level"), optionalString("track")),
    ) {
        val openLink = rememberLinkOpener()
        Mvi<_, _, QuestionEffect, QuestionViewModel>(
            onEffect = {
                when (it) {
                    QuestionEffect.Close -> close()
                    is QuestionEffect.OpenLink -> openLink(it.url)
                }
            },
        ) { state, onIntent -> QuestionScreen(state, onIntent) }
    }
    composable(
        Routes.READER,
        arguments = listOf(
            navArgument("block") {
                type = NavType.IntType
                defaultValue = 0
            }
        ),
    ) {
        Mvi<_, _, ReaderEffect, ReaderViewModel>(
            onEffect = {
                when (it) {
                    is ReaderEffect.OpenNotes -> navController.navigate(Routes.reader(it.topicId)) {
                        popUpTo(Routes.READER) { inclusive = true }
                    }
                    ReaderEffect.Close -> close()
                }
            },
        ) { state, onIntent -> ReaderScreen(state, onIntent) }
    }
}

private fun optionalString(name: String) = navArgument(name) {
    type = NavType.StringType
    nullable = true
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
private fun BottomBar(currentRoute: String?, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = currentRoute == tab.route,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = {
                        // Screen readers and the page itself still get the full text size.
                        LimitedTextScale(1.3f) {
                            Text(stringResource(tab.label), maxLines = 1, softWrap = false)
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }
    }
}

private fun NavHostController.openTab(tab: Tab) {
    // Practice is a full-screen quiz that closes back to the current tab.
    if (tab == Tab.Practice) {
        navigate(Routes.quiz())
        return
    }
    navigate(tab.route) {
        popUpTo(Tab.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
