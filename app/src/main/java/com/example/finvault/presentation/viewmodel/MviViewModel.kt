package com.example.finvault.presentation.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

abstract class MviViewModel<Intent : Any, UiState : Any, Effect : Any>(
    initialState: UiState
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(initialState)
    val uiState: StateFlow<UiState> = mutableUiState.asStateFlow()

    private val effectChannel = Channel<Effect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    protected fun updateState(reducer: (UiState) -> UiState) {
        mutableUiState.value = reducer(mutableUiState.value)
    }

    protected fun sendEffect(effect: Effect) {
        check(effectChannel.trySend(effect).isSuccess) {
            "Unable to deliver a UI effect because its collector is unavailable."
        }
    }

    abstract fun onIntent(intent: Intent)
}
