package com.smp.droidready

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import dagger.hilt.android.AndroidEntryPoint
import android.app.UiModeManager
import android.graphics.Color
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.presentation.app.AppViewModel
import com.smp.droidready.presentation.navigation.DroidReadyRoot
import com.smp.droidready.presentation.theme.DroidReadyTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    /** A question the widget asked to open, until navigation has handled it. */
    private val requestedQuestion = MutableStateFlow<String?>(null)

    /** The streak widget asked for Daily 5. */
    private val requestedDailyQuiz = MutableStateFlow(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedQuestion.value = intent.questionId()
        requestedDailyQuiz.value = intent.getBooleanExtra(EXTRA_OPEN_DAILY_QUIZ, false)
    }

    // The activity is exported, so the value is checked before it becomes part of a route.
    private fun Intent.questionId(): String? =
        getStringExtra(EXTRA_QUESTION_ID)?.takeIf { QUESTION_ID.matches(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must come before super.onCreate.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hold the splash until saved settings say which screen to open. It never waits
        // for the network.
        // After recreation the saved navigation stack already holds the question.
        if (savedInstanceState == null) {
            requestedQuestion.value = intent.questionId()
            requestedDailyQuiz.value = intent.getBooleanExtra(EXTRA_OPEN_DAILY_QUIZ, false)
        }
        splashScreen.setKeepOnScreenCondition { viewModel.state.value.settings == null }
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val mode = state.settings?.themeMode
            val darkTheme = when (mode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.System, null -> isSystemInDarkTheme()
            }
            LaunchedEffect(mode) { mode?.let(::applyNightMode) }
            // System bar icons must follow the app's theme, which may differ from the phone's.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }
            DroidReadyTheme(darkTheme = darkTheme) {
                val question by requestedQuestion.collectAsStateWithLifecycle()
                val dailyQuiz by requestedDailyQuiz.collectAsStateWithLifecycle()
                DroidReadyRoot(
                    state.settings,
                    darkTheme,
                    question,
                    onQuestionOpened = { requestedQuestion.value = null },
                    requestedDailyQuiz = dailyQuiz,
                    onDailyQuizOpened = { requestedDailyQuiz.value = false },
                )
            }
        }
    }

    /**
     * Tells Android the app's theme so that the window background matches it from the
     * first frame. Only Android 12 and later can set this per app.
     */
    private fun applyNightMode(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (mode) {
                ThemeMode.System -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.Light -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.Dark -> UiModeManager.MODE_NIGHT_YES
            }
        )
    }

    companion object {
        const val EXTRA_QUESTION_ID = "questionId"
        const val EXTRA_OPEN_DAILY_QUIZ = "openDailyQuiz"
        private val QUESTION_ID = Regex("[A-Za-z0-9-]{1,100}")

        // The same translucent colours enableEdgeToEdge uses by default.
        private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
