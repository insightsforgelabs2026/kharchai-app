package com.insightsforgelabs.kharchai.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class TaskState {
    data object Idle : TaskState()
    data class Running(
        val progress: Float = 0f,
        val counterText: String = "",
        val meaningText: String = ""
    ) : TaskState()
    data class Done(
        val summary: String,
        val affectedScreens: List<String> = emptyList(),
        val undoAction: (() -> Unit)? = null
    ) : TaskState()
}

object TaskRunner {
    private val _state = MutableStateFlow<TaskState>(TaskState.Idle)
    val state: StateFlow<TaskState> = _state.asStateFlow()

    fun start(meaning: String) {
        _state.value = TaskState.Running(meaningText = meaning)
    }

    fun update(progress: Float, counterText: String, meaningText: String) {
        _state.value = TaskState.Running(progress, counterText, meaningText)
    }

    fun done(summary: String, affectedScreens: List<String> = emptyList(), undoAction: (() -> Unit)? = null) {
        _state.value = TaskState.Done(summary, affectedScreens, undoAction)
    }

    fun idle() {
        _state.value = TaskState.Idle
    }
}
