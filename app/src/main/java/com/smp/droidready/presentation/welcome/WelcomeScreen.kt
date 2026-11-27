package com.smp.droidready.presentation.welcome

import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import com.smp.droidready.presentation.components.centered
import com.smp.droidready.presentation.components.CodeSurface
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.Pill
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.theme.DarkDroidColors
import com.smp.droidready.presentation.theme.Ink
import com.smp.droidready.presentation.theme.Mint
import com.smp.droidready.presentation.theme.NightBorder
import com.smp.droidready.presentation.theme.NightMuted
import com.smp.droidready.presentation.theme.NightSurface
import com.smp.droidready.presentation.theme.White
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.smp.droidready.R

/** Shown on first launch. It is dark in both themes. */
@Composable
fun WelcomeScreen(onIntent: (WelcomeIntent) -> Unit) {
    val onStart = { onIntent(WelcomeIntent.Start) }
    LightSystemBarIcons()
    Surface(Modifier.fillMaxSize(), color = Ink, contentColor = White) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .centered(560.dp)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    Brand()
                    SampleCard()
                }
                Column(
                    Modifier.padding(top = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.welcome_title),
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Text(stringResource(R.string.welcome_body), color = NightMuted)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        stringResource(R.string.get_started),
                        onStart,
                        Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = Mint to Ink,
                    )
                    TextButton(onClick = onStart, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.used_before), color = White)
                    }
                }
            }
        }
    }
}

/** Keeps the system bar icons visible on this dark screen, restoring them on leaving. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val darkStatusIcons = controller.isAppearanceLightStatusBars
        val darkNavigationIcons = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = darkStatusIcons
            controller.isAppearanceLightNavigationBars = darkNavigationIcons
        }
    }
}

@Composable
private fun Brand() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The launcher icon's mark, so the first screen matches what's on the home screen.
        Box(
            Modifier
                .size(40.dp)
                .background(Ink, RoundedCornerShape(12.dp))
                .border(1.dp, NightBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_prompt), null, Modifier.size(30.dp))
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    }
}

/** A preview of what a question looks like. */
@Composable
private fun SampleCard() {
    Surface(
        shape = LargeCardShape,
        color = NightSurface,
        contentColor = White,
        border = BorderStroke(1.dp, NightBorder),
    ) {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    stringResource(R.string.sample_topic),
                    DarkDroidColors.neutralContainer,
                    DarkDroidColors.onGoodContainer,
                )
                Pill(
                    stringResource(R.string.hard),
                    DarkDroidColors.warnContainer,
                    DarkDroidColors.onWarnContainer,
                )
            }
            Text(
                stringResource(R.string.sample_question),
                style = MaterialTheme.typography.titleMedium,
            )
            CodeSurface(
                "val uiState = MutableStateFlow(UiState())\nval events = MutableSharedFlow<Event>()",
                showActions = false,
            )
        }
    }
}
