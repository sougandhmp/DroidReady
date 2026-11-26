package com.smp.droidready.presentation.reader

import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.repository.Narrator
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import com.smp.droidready.presentation.navigation.ReaderKey
import com.smp.droidready.core.di.DefaultDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.SetChecklistItemUseCase
import com.smp.droidready.domain.usecase.SetTopicDoneUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReaderState(
    val status: ContentStatus = ContentStatus(),
    val topic: Topic? = null,
    val blocks: List<Block> = emptyList(),
    val nextTopic: Topic? = null,
    val done: Boolean = false,
    val checkedItems: Set<String> = emptySet(),
    val textSize: TextSize = TextSize.Default,
    val reading: Boolean = false,
    /** The reader item being read aloud, if it is known yet. */
    val readingItem: Int? = null,
    /** The block to open at, for a search result. */
    val startAt: Int = 0,
) {
    fun isChecked(text: String) =
        SetChecklistItemUseCase.key(topic?.id.orEmpty(), text) in checkedItems
}

sealed interface ReaderIntent {
    data class ItemChecked(val text: String, val checked: Boolean) : ReaderIntent
    data class DoneChanged(val done: Boolean) : ReaderIntent
    data class TextSizeChanged(val size: TextSize) : ReaderIntent
    /** Starts reading aloud at the item in view, or stops. */
    data class ReadAloudClicked(val fromItem: Int) : ReaderIntent
    data object StopReading : ReaderIntent
    data object NextClicked : ReaderIntent
    data object BackClicked : ReaderIntent
    data object Retry : ReaderIntent
}

sealed interface ReaderEffect {
    data class OpenNotes(val topicId: String) : ReaderEffect
    data object ReadAloudUnavailable : ReaderEffect
    data object Close : ReaderEffect
}

@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    @Assisted private val key: ReaderKey,
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSettings: ObserveSettingsUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    private val setChecklistItem: SetChecklistItemUseCase,
    private val setTopicDone: SetTopicDoneUseCase,
    private val updateTextSize: UpdateTextSizeUseCase,
    private val openTopic: OpenTopicUseCase,
    private val syncContent: SyncContentUseCase,
    private val narrator: Narrator,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : MviViewModel<ReaderState, ReaderIntent, ReaderEffect>(
    ReaderState(startAt = key.block)
) {
    private val topicId: String = key.topicId
    private var voice = SpeechSettings()

    init {
        viewModelScope.launch {
            var parsed: Pair<String, List<Block>>? = null
            combine(observeContent(), observeProgress(), observeSettings(), ::Triple)
                .collect { (content, progress, settings) ->
                    val topic = content.topic(topicId)
                    // Parsed again only when the notes change, not on every checkbox tap.
                    val notes = topic?.notes.orEmpty()
                    val blocks = parsed?.takeIf { it.first == notes }?.second
                        ?: withContext(dispatcher) { MarkdownParser.parseNotes(notes) }
                    parsed = notes to blocks
                    voice = settings.speech
                    // New notes move the items about, so a reading can't carry on.
                    if (current.blocks.isNotEmpty() && blocks != current.blocks) narrator.stop()
                    reduce {
                        copy(
                            status = status.copy(loaded = true),
                            topic = topic,
                            blocks = blocks,
                            nextTopic = topic?.let { content.topics.getOrNull(content.topics.indexOf(it) + 1) },
                            done = topicId in progress.doneTopics,
                            checkedItems = progress.checkedItems,
                            textSize = settings.textSize,
                        )
                    }
                }
        }
        viewModelScope.launch {
            narrator.narration.collect { narration ->
                reduce {
                    copy(
                        reading = narration is Narration.Reading,
                        readingItem = (narration as? Narration.Reading)?.passageId,
                    )
                }
                if (narration == Narration.Unavailable) send(ReaderEffect.ReadAloudUnavailable)
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: ReaderIntent) {
        when (intent) {
            is ReaderIntent.ItemChecked -> viewModelScope.launch {
                setChecklistItem(topicId, intent.text, intent.checked)
            }
            is ReaderIntent.DoneChanged -> viewModelScope.launch {
                setTopicDone(topicId, intent.done)
            }
            is ReaderIntent.TextSizeChanged -> viewModelScope.launch { updateTextSize(intent.size) }
            is ReaderIntent.ReadAloudClicked -> if (current.reading) {
                narrator.stop()
            } else {
                val items = buildReaderItems(current.blocks)
                narrator.read(passagesFrom(items, intent.fromItem, voice.announceCode), voice)
            }
            ReaderIntent.StopReading -> narrator.stop()
            ReaderIntent.NextClicked -> {
                val next = current.nextTopic ?: return
                viewModelScope.launch {
                    openTopic(next.id)
                    send(ReaderEffect.OpenNotes(next.id))
                }
            }
            ReaderIntent.BackClicked -> send(ReaderEffect.Close)
            ReaderIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    override fun onCleared() {
        narrator.release()
    }

    @AssistedFactory
    interface Factory {
        fun create(key: ReaderKey): ReaderViewModel
    }
}
