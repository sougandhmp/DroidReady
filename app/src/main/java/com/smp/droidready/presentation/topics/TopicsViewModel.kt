package com.smp.droidready.presentation.topics

import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.model.Tracks
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.core.di.DefaultDispatcher
import com.smp.droidready.domain.usecase.NoteMatch
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.SearchContentUseCase
import com.smp.droidready.domain.usecase.SearchIndex
import com.smp.droidready.domain.usecase.SearchResults
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TopicsState(
    val status: ContentStatus = ContentStatus(),
    val topics: List<TopicProgress> = emptyList(),
    val query: String = "",
    val results: SearchResults = SearchResults(),
    val topicTitles: Map<String, String> = emptyMap(),
    val bookmarks: Set<String> = emptySet(),
    val tracks: List<String> = emptyList(),
    /** Null shows every topic and question. */
    val track: String? = null,
) {
    val matchingQuestions get() = results.questions.filter { Tracks.matches(it, track) }

    /** While true, search results replace the list of topics. */
    val searching: Boolean get() = query.trim().length >= SearchIndex.MIN_QUERY
}

sealed interface TopicsIntent {
    data class QueryChanged(val query: String) : TopicsIntent
    data class TrackSelected(val track: String?) : TopicsIntent
    data class TopicClicked(val id: String) : TopicsIntent
    data class QuestionClicked(val id: String) : TopicsIntent
    data class BookmarkChanged(val id: String, val bookmarked: Boolean) : TopicsIntent
    data class NoteClicked(val note: NoteMatch) : TopicsIntent
    data object Retry : TopicsIntent
}

sealed interface TopicsEffect {
    data class OpenTopic(val id: String, val track: String?) : TopicsEffect
    data class OpenQuestion(val id: String) : TopicsEffect
    data class OpenNotes(val topicId: String, val blockIndex: Int) : TopicsEffect
}

/** Every topic, with a search across questions and study notes. */
@HiltViewModel
class TopicsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    buildIndex: SearchContentUseCase,
    private val openTopic: OpenTopicUseCase,
    private val syncContent: SyncContentUseCase,
    private val setBookmark: SetBookmarkUseCase,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) : MviViewModel<TopicsState, TopicsIntent, TopicsEffect>(
    TopicsState(query = savedState[QUERY] ?: "", track = savedState[TRACK])
) {
    private val query = MutableStateFlow(current.query)
    private val track = MutableStateFlow(current.track)

    init {
        val index = MutableStateFlow<SearchIndex?>(null)
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), track, ::Triple)
                .collect { (content, progress, selected) ->
                val tracks = Tracks.of(content.questions)
                // An update can remove the selected track.
                val active = selected?.takeIf { it in tracks || content.isEmpty }
                val topics = content.topics.map { TopicProgress.of(it, content, progress, active) }
                reduce {
                    copy(
                        status = status.copy(loaded = true),
                        tracks = tracks,
                        track = active,
                        // With a track chosen, topics that have none of its questions are hidden.
                        topics = topics.filter { active == null || it.questionCount > 0 },
                        topicTitles = content.topics.associate { it.id to it.title },
                        bookmarks = progress.bookmarks,
                    )
                }
            }
        }
        viewModelScope.launch {
            var indexed: Any? = null
            observeContent().collect { content ->
                if (content != indexed) {
                    indexed = content
                    index.value = withContext(dispatcher) { buildIndex(content) }
                }
            }
        }
        viewModelScope.launch {
            // collectLatest drops the search for a query the user has already changed.
            combine(index.filterNotNull(), query, ::Pair).collectLatest { (idx, text) ->
                val results = withContext(dispatcher) { idx.search(text) }
                reduce { copy(results = results) }
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: TopicsIntent) {
        when (intent) {
            is TopicsIntent.QueryChanged -> {
                savedState[QUERY] = intent.query
                reduce { copy(query = intent.query) }
                query.value = intent.query
            }
            is TopicsIntent.TrackSelected -> {
                savedState[TRACK] = intent.track
                track.value = intent.track
            }
            is TopicsIntent.TopicClicked -> {
                val topic = current.topics.firstOrNull { it.id == intent.id } ?: return
                viewModelScope.launch { openTopic(topic.id) }
                // Topics without questions go straight to their notes.
                send(
                    if (topic.questionCount == 0) TopicsEffect.OpenNotes(topic.id, 0)
                    else TopicsEffect.OpenTopic(topic.id, current.track)
                )
            }
            is TopicsIntent.QuestionClicked -> send(TopicsEffect.OpenQuestion(intent.id))
            is TopicsIntent.BookmarkChanged -> viewModelScope.launch {
                setBookmark(intent.id, intent.bookmarked)
            }
            is TopicsIntent.NoteClicked ->
                send(TopicsEffect.OpenNotes(intent.note.topicId, intent.note.blockIndex))
            TopicsIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    private companion object {
        const val QUERY = "query"
        const val TRACK = "track"
    }
}
