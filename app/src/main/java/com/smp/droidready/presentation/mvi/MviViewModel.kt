package com.smp.droidready.presentation.mvi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Model-View-Intent in one direction:
 *
 * the screen sends an [Intent] -> the ViewModel runs use cases and reduces a new
 * [State] -> the screen draws that state.
 *
 * One-off events that aren't state, such as navigation, are sent as [Effect]s.
 */
abstract class MviViewModel<State, Intent, Effect>(initialState: State) : ViewModel() {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _effects = Channel<Effect>(Channel.BUFFERED)
    val effects: Flow<Effect> = _effects.receiveAsFlow()

    protected val current: State get() = _state.value

    /** The only way screens talk to the ViewModel. */
    abstract fun onIntent(intent: Intent)

    protected fun reduce(reducer: State.() -> State) = _state.update { it.reducer() }

    protected fun send(effect: Effect) {
        _effects.trySend(effect)
    }
}

/** Handles effects while the screen is visible. Effects sent while it isn't are kept. */
@Composable
fun <Effect> CollectEffects(effects: Flow<Effect>, onEffect: (Effect) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val handler by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) { effects.collect { handler(it) } }
        }
    }
}
