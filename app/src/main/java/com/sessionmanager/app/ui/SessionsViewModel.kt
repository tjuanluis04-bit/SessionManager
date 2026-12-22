package com.sessionmanager.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sessionmanager.app.data.Project
import com.sessionmanager.app.data.Session
import com.sessionmanager.app.data.SessionRepository
import com.sessionmanager.app.data.SessionWithProjects
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    data object Error : UiState
    data class Ready(val sessions: List<SessionWithProjects>) : UiState
}

class SessionsViewModel(private val repository: SessionRepository) : ViewModel() {
    val state: StateFlow<UiState> = repository.sessions
        .map<List<SessionWithProjects>, UiState> { UiState.Ready(it) }
        .catch { emit(UiState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Recupera las alarmas si el sistema las eliminó (p. ej., tras forzar detención).
    init { viewModelScope.launch { runCatching { repository.restoreAlarms(notifyMissed = false) } } }

    // Estado de Compose: el campo de texto se actualiza sin retardo.
    var filters by mutableStateOf(Filters())

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    fun errorShown() { _error.value = null }

    fun save(session: Session) = write("No se pudo guardar la sesión.") { repository.save(session) }
    fun delete(session: Session) = write("No se pudo eliminar la sesión.") { repository.delete(session) }

    fun saveProject(project: Project) = write("No se pudo guardar el proyecto.") { repository.saveProject(project) }
    fun deleteProject(project: Project) = write("No se pudo eliminar el proyecto.") { repository.deleteProject(project) }

    private fun write(failure: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _error.value = failure }
        }
    }

    companion object {
        fun factory(repository: SessionRepository) =
            viewModelFactory { initializer { SessionsViewModel(repository) } }
    }
}
