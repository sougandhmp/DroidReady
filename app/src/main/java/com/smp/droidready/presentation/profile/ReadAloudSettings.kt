package com.smp.droidready.presentation.profile

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.smp.droidready.R
import com.smp.droidready.domain.model.SpeechAccent
import com.smp.droidready.domain.model.SpeechPitch
import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.presentation.components.ChoiceChip
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.SecondaryButton

/** How study notes sound when read aloud, with a sample to try each change. */
@Composable
fun ReadAloudSection(state: ProfileState, onIntent: (ProfileIntent) -> Unit) {
    val speech = state.speech
    val change = { changed: SpeechSettings ->
        onIntent(ProfileIntent.SpeechChanged(changed))
    }
    StopSampleOnLeaving(onIntent)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(stringResource(R.string.read_aloud), Modifier.semantics { heading() })
        DroidCard(
            Modifier.fillMaxWidth(),
            shape = LargeCardShape,
            padding = PaddingValues(16.dp),
            spacing = 8.dp,
        ) {
            Choice(
                R.string.speech_speed, SpeechSpeed.entries, speech.speed,
                label = { stringResource(it.label()) },
            ) { change(speech.copy(speed = it)) }
            Choice(
                R.string.speech_pitch, SpeechPitch.entries, speech.pitch,
                label = { stringResource(it.label()) },
            ) { change(speech.copy(pitch = it)) }
            Choice(
                R.string.speech_accent, SpeechAccent.entries, speech.accent,
                label = { stringResource(it.label()) },
            ) { change(speech.copy(accent = it)) }
            Text(
                stringResource(R.string.speech_accent_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        DroidCard(
            Modifier.fillMaxWidth(),
            shape = LargeCardShape,
            padding = PaddingValues(0.dp),
            spacing = 0.dp,
        ) {
            SwitchRow(
                stringResource(R.string.speech_announce_code),
                stringResource(R.string.speech_announce_code_hint),
                speech.announceCode,
            ) { change(speech.copy(announceCode = it)) }
        }
        val sample = stringResource(R.string.speech_sample)
        SecondaryButton(
            stringResource(
                if (state.samplePlaying) R.string.speech_stop_sample else R.string.speech_play_sample
            ),
            { onIntent(ProfileIntent.SampleClicked(sample)) },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun <T> Choice(
    title: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val name = stringResource(title)
    Text(name, style = MaterialTheme.typography.bodyMedium)
    // Wraps onto more lines, so that no choice is hidden off the side.
    FlowRow(
        Modifier.fillMaxWidth().semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            ChoiceChip(label(option), option == selected) { onSelect(option) }
        }
    }
}

@Composable
private fun StopSampleOnLeaving(onIntent: (ProfileIntent) -> Unit) {
    val activity = LocalActivity.current
    val send by rememberUpdatedState(onIntent)
    LifecycleStartEffect(Unit) {
        onStopOrDispose {
            if (activity?.isChangingConfigurations != true) send(ProfileIntent.StopSample)
        }
    }
}

private fun SpeechSpeed.label(): Int = when (this) {
    SpeechSpeed.PhoneDefault -> R.string.speech_phone_default
    SpeechSpeed.Slow -> R.string.speed_slow
    SpeechSpeed.Normal -> R.string.speed_normal
    SpeechSpeed.Fast -> R.string.speed_fast
    SpeechSpeed.Faster -> R.string.speed_faster
}

private fun SpeechPitch.label(): Int = when (this) {
    SpeechPitch.PhoneDefault -> R.string.speech_phone_default
    SpeechPitch.Lower -> R.string.pitch_lower
    SpeechPitch.Higher -> R.string.pitch_higher
}

private fun SpeechAccent.label(): Int = when (this) {
    SpeechAccent.American -> R.string.accent_american
    SpeechAccent.British -> R.string.accent_british
    SpeechAccent.Indian -> R.string.accent_indian
    SpeechAccent.Australian -> R.string.accent_australian
}
