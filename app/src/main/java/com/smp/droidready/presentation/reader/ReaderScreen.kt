package com.smp.droidready.presentation.reader

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.LevelPill
import com.smp.droidready.presentation.components.MarkdownText
import com.smp.droidready.presentation.theme.Mint
import com.smp.droidready.presentation.theme.NightMuted
import com.smp.droidready.presentation.theme.White
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleStartEffect
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.ReadingWidth
import com.smp.droidready.presentation.components.centered
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.MarkdownBlock
import com.smp.droidready.presentation.components.MissingContent
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.components.SecondaryButton
import com.smp.droidready.presentation.components.TextScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.components.label

/** Windows at least this wide show the topic's questions beside the notes. */
private val SidePaneMinWindow = 840.dp
private val SidePaneWidth = 360.dp

/**
 * The full study notes for one topic. On a wide window the topic's questions sit beside
 * them: [onQuestionClick] and [onPractice] open those, which needs no decision from the
 * ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: ReaderState,
    onIntent: (ReaderIntent) -> Unit,
    onQuestionClick: (String) -> Unit = {},
    onPractice: () -> Unit = {},
) {
    val topic = state.topic
    // Wait for the blocks, so the list can open at the requested one.
    if (topic == null || state.blocks.isEmpty()) {
        MissingContent(state.status, { onIntent(ReaderIntent.Retry) }) {
            onIntent(ReaderIntent.BackClicked)
        }
        return
    }
    val items = remember(state.blocks) { buildReaderItems(state.blocks) }
    val sections = remember(items) { sectionsOf(items) }
    val targetIndex = remember(state.startAt, items) { findTargetIndex(items, state.startAt) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = targetIndex)
    val scope = rememberCoroutineScope()
    var showSections by rememberSaveable { mutableStateOf(false) }
    ReadAloudEffects(state, listState, onIntent)
    SavePosition(listState, items, onIntent)
    val readingTint = DroidTheme.colors.goodContainer
    val progress by remember(items) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) 0f else {
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                ((last + 1).toFloat() / total).coerceIn(0f, 1f)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth >= SidePaneMinWindow
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxSize()) {
                Row(Modifier.centered().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(R.drawable.ic_back, stringResource(R.string.back), {
                        onIntent(ReaderIntent.BackClicked)
                    })
                    Text(
                        topic.title,
                        Modifier.weight(1f).padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (sections.isNotEmpty()) {
                        IconAction(R.drawable.ic_sections, stringResource(R.string.jump_to_section), {
                            showSections = true
                        })
                    }
                    IconAction(
                        if (state.playerShown) R.drawable.ic_stop else R.drawable.ic_read_aloud,
                        stringResource(if (state.playerShown) R.string.stop_reading else R.string.read_aloud),
                        onClick = {
                            onIntent(ReaderIntent.ReadAloudClicked(listState.firstVisibleItemIndex))
                        },
                    )
                    TextSizeMenu(state.textSize) { onIntent(ReaderIntent.TextSizeChanged(it)) }
                }
                val progressLabel = stringResource(R.string.reading_progress)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.centered().padding(horizontal = 16.dp).fillMaxWidth()
                        .semantics { contentDescription = progressLabel },
                    trackColor = DroidTheme.colors.track,
                    drawStopIndicator = {},
                )
                state.resumeBlock?.let { block ->
                    val title = sectionAt(sections, findTargetIndex(items, block))?.title
                    ResumeBanner(
                        title = title,
                        onResume = {
                            onIntent(ReaderIntent.ResumeDismissed)
                            scope.launch { listState.animateScrollToItem(findTargetIndex(items, block)) }
                        },
                        onDismiss = { onIntent(ReaderIntent.ResumeDismissed) },
                    )
                }
                Box(Modifier.weight(1f)) {
                    TextScale(state.textSize) { SideMargins(ReadingWidth) { side -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = side, end = side, top = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Keys keep each card's open or closed state with its own card.
                        itemsIndexed(items, key = { _, item -> item.rawIndices.first }) { index, item ->
                            // Marks what is being read. The tint reaches a little past the text.
                            Box(
                                if (index == (state.readingItem ?: state.pausedAt)) {
                                    Modifier.drawBehind {
                                        val extra = 8.dp.toPx()
                                        drawRoundRect(
                                            readingTint,
                                            topLeft = Offset(-extra, -extra / 2),
                                            size = Size(size.width + extra * 2, size.height + extra),
                                            cornerRadius = CornerRadius(extra),
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            ) {
                            when (item) {
                                is ReaderItem.Markdown -> MarkdownBlock(
                                    block = item.block,
                                    isChecked = state::isChecked,
                                    onCheckedChange = { text, checked ->
                                        onIntent(ReaderIntent.ItemChecked(text, checked))
                                    },
                                )
                                is ReaderItem.Mistake -> CommonMistakeCard(text = item.text)
                                is ReaderItem.FollowUp -> FollowUpCard(
                                    text = item.text,
                                    bullets = item.bullets,
                                )
                                is ReaderItem.MistakeAndFollowUp -> Column(
                                    Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CommonMistakeCard(text = item.mistakeText)
                                    FollowUpCard(
                                        text = item.followUpText,
                                        bullets = item.followUpBullets,
                                    )
                                }
                            }
                            }
                        }
                        item {
                            Column(
                                Modifier.padding(top = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PrimaryButton(
                                    stringResource(if (state.done) R.string.mark_not_done else R.string.mark_done),
                                    { onIntent(ReaderIntent.DoneChanged(!state.done)) },
                                    Modifier.fillMaxWidth(),
                                )
                                state.nextTopic?.let { next ->
                                    SecondaryButton(
                                        stringResource(R.string.next_topic, next.title),
                                        { onIntent(ReaderIntent.NextClicked) },
                                        Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } } }
                }
                AnimatedVisibility(state.playerShown) {
                    val at = state.readingItem ?: state.pausedAt
                    ReadAloudPlayer(
                        section = at?.let { sectionAt(sections, it)?.title },
                        paused = !state.reading,
                        speed = state.speed,
                        onIntent = onIntent,
                    )
                }
            }
            if (wide && state.questions.isNotEmpty()) {
                QuestionsPane(state, onQuestionClick, onPractice)
            }
        }
    }
    if (showSections) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val here = sectionAt(sections, listState.firstVisibleItemIndex)
        ModalBottomSheet(onDismissRequest = { showSections = false }, sheetState = sheetState) {
            Text(
                stringResource(R.string.jump_to_section),
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
                items(sections, key = { it.item }) { section ->
                    val current = section == here
                    val hereLabel = stringResource(R.string.you_are_here)
                    Surface(
                        onClick = {
                            showSections = false
                            scope.launch { listState.animateScrollToItem(section.item) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (current) DroidTheme.colors.goodContainer else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().semantics {
                            if (current) stateDescription = hereLabel
                        },
                    ) {
                        Text(
                            section.title,
                            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}

/** Tells the ViewModel which block is at the top once scrolling stops, so it can be resumed. */
@Composable
private fun SavePosition(listState: LazyListState, items: List<ReaderItem>, onIntent: (ReaderIntent) -> Unit) {
    val send by rememberUpdatedState(onIntent)
    LaunchedEffect(listState, items) {
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .filter { (scrolling, _) -> !scrolling }
            .map { (_, index) -> items.getOrNull(index)?.rawIndices?.first }
            .distinctUntilChanged()
            .collect { block -> block?.let { send(ReaderIntent.PositionChanged(it)) } }
    }
}

@Composable
private fun ResumeBanner(title: String?, onResume: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.centered().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(stringResource(R.string.resume_reading), style = MaterialTheme.typography.labelLarge)
                if (title != null) Text(title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onResume, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.resume_short)) }
            IconAction(R.drawable.ic_close, stringResource(R.string.dismiss), onDismiss)
        }
    }
}

/** Pause, skip a section and change the speed, at the bottom of the notes. */
@Composable
private fun ReadAloudPlayer(
    section: String?,
    paused: Boolean,
    speed: SpeechSpeed,
    onIntent: (ReaderIntent) -> Unit,
) {
    Surface(color = DroidTheme.colors.hero, contentColor = White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.centered().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)) {
            Text(
                if (section == null) stringResource(R.string.reading_aloud)
                else stringResource(R.string.reading_section, section),
                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                color = NightMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val speedLabel = stringResource(speed.shortLabel())
                val speedDescription = stringResource(R.string.reading_speed, speedLabel)
                TextButton(
                    onClick = { onIntent(ReaderIntent.SpeedClicked) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = speedDescription },
                ) { Text(speedLabel, color = White, style = MaterialTheme.typography.labelLarge) }
                Spacer(Modifier.weight(1f))
                PlayerButton(R.drawable.ic_skip_previous, stringResource(R.string.previous_section)) {
                    onIntent(ReaderIntent.SkipSection(forward = false))
                }
                Box(
                    Modifier.padding(horizontal = 8.dp).size(56.dp).background(Mint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = {
                        onIntent(if (paused) ReaderIntent.ResumeClicked else ReaderIntent.PauseClicked)
                    }, modifier = Modifier.size(56.dp)) {
                        Icon(
                            painterResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause),
                            stringResource(if (paused) R.string.resume_reading_aloud else R.string.pause),
                            tint = DroidTheme.colors.hero,
                        )
                    }
                }
                PlayerButton(R.drawable.ic_skip_next, stringResource(R.string.next_section)) {
                    onIntent(ReaderIntent.SkipSection(forward = true))
                }
                Spacer(Modifier.weight(1f))
                PlayerButton(R.drawable.ic_close, stringResource(R.string.stop_reading)) {
                    onIntent(ReaderIntent.StopReading)
                }
            }
        }
    }
}

@Composable
private fun PlayerButton(icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(icon), description, tint = White)
    }
}

private fun SpeechSpeed.shortLabel(): Int = when (this) {
    SpeechSpeed.PhoneDefault -> R.string.speech_phone_short
    SpeechSpeed.Slow -> R.string.speed_slow
    SpeechSpeed.Normal -> R.string.speed_normal
    SpeechSpeed.Fast -> R.string.speed_fast
    SpeechSpeed.Faster -> R.string.speed_faster
}

/** The topic's questions, beside the notes on a wide window. */
@Composable
private fun QuestionsPane(state: ReaderState, onQuestionClick: (String) -> Unit, onPractice: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.width(SidePaneWidth).fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.questions_on_topic),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.learned_of, state.questions.count { it.id in state.mastered }, state.questions.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (state.hasQuiz) {
                item {
                    PrimaryButton(
                        stringResource(R.string.practice_topic),
                        onPractice,
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        icon = R.drawable.ic_bolt,
                    )
                }
            }
            items(state.questions, key = { it.id }) { question ->
                PaneQuestion(question, question.id in state.mastered, question.id in state.learning) {
                    onQuestionClick(question.id)
                }
            }
        }
    }
}

@Composable
private fun PaneQuestion(question: Question, learned: Boolean, learning: Boolean, onClick: () -> Unit) {
    val learningLabel = stringResource(R.string.still_learning)
    DroidCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MarkdownText(question.text, style = MaterialTheme.typography.titleSmall)
                question.level?.let { LevelPill(it) }
            }
            when {
                learned -> Icon(
                    painterResource(R.drawable.ic_check), stringResource(R.string.learned),
                    Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary,
                )
                learning -> Box(
                    Modifier.size(12.dp).background(DroidTheme.colors.warn, CircleShape)
                        .semantics { contentDescription = learningLabel },
                )
            }
        }
    }
}

/** What reading aloud asks of the screen: follow the voice, stay on, and stop on leaving. */
@Composable
private fun ReadAloudEffects(
    state: ReaderState,
    listState: LazyListState,
    onIntent: (ReaderIntent) -> Unit,
) {
    LaunchedEffect(state.readingItem) {
        state.readingItem?.let { listState.animateScrollToItem(it) }
    }
    // The screen turning off would stop the reading part of the way through.
    val view = LocalView.current
    DisposableEffect(view, state.reading) {
        if (state.reading) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val activity = LocalActivity.current
    val send by rememberUpdatedState(onIntent)
    LifecycleStartEffect(Unit) {
        onStopOrDispose {
            // Turning the device recreates the screen, and reading carries on through that.
            if (activity?.isChangingConfigurations != true) send(ReaderIntent.StopReading)
        }
    }
}

@Composable
private fun TextSizeMenu(selected: TextSize, onSelect: (TextSize) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val description = stringResource(R.string.text_size)
        TextButton(
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            Text("Aa", style = MaterialTheme.typography.titleMedium)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TextSize.entries.forEach { size ->
                DropdownMenuItem(
                    text = { Text(stringResource(size.label())) },
                    onClick = {
                        onSelect(size)
                        open = false
                    },
                    trailingIcon = if (size == selected) {
                        { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.size_selected), Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
