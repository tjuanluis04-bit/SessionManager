package com.sessionmanager.app.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sessionmanager.app.data.Backup
import com.sessionmanager.app.data.Project
import com.sessionmanager.app.data.Session
import com.sessionmanager.app.data.SessionRepository
import com.sessionmanager.app.data.SessionWithProjects
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    init { viewModelScope.launch { runCatching { repository.restoreAlarms() } } }

    // Estado de Compose: el campo de texto se actualiza sin retardo.
    var filters by mutableStateOf(Filters())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    fun save(session: Session) = write("No se pudo guardar la sesión.") { repository.save(session) }
    fun delete(session: Session) = write("No se pudo eliminar la sesión.") { repository.delete(session) }

    fun applyDue() = write("No se pudo actualizar la sesión.") { repository.applyDueResets() }
    fun saveProject(project: Project) = write("No se pudo guardar el proyecto.") { repository.saveProject(project) }
    fun deleteProject(project: Project) = write("No se pudo eliminar el proyecto.") { repository.deleteProject(project) }

    var pending by mutableStateOf<List<SessionWithProjects>?>(null)
        private set
    fun cancelImport() { pending = null }

    fun export(resolver: ContentResolver, uri: Uri) = write("No se pudo exportar.") {
        val json = Backup.encode(repository.sessions.first())
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(json) }
        }
        _message.value = "Copia exportada."
    }

    fun readBackup(resolver: ContentResolver, uri: Uri) = write("Archivo no válido. No se cambió nada.") {
        val text = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        }
        pending = Backup.decode(text)
    }

    fun confirmImport() {
        val data = pending ?: return
        pending = null
        write("No se pudo importar.") {
            repository.replaceAll(data)
            _message.value = "Datos importados."
        }
    }

    private fun write(failure: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _message.value = failure }
        }
    }

    companion object {
        fun factory(repository: SessionRepository) =
            viewModelFactory { initializer { SessionsViewModel(repository) } }
    }
}
