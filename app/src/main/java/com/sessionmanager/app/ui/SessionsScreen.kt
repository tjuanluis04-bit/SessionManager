package com.sessionmanager.app.ui

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sessionmanager.app.data.Project
import com.sessionmanager.app.data.ProjectStatus
import com.sessionmanager.app.data.Session
import com.sessionmanager.app.data.SessionWithProjects
import com.sessionmanager.app.data.naturalKey
import com.sessionmanager.app.data.providerOf
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.platform.LocalContext

// Tarjetas negras sobre fondo naranja para que resalten los colores de estado.
private val Colors = darkColorScheme(
    primary = Color(0xFF9DB4FF),
    background = Color(0xFFB9540C), surface = Color(0xFFB9540C),
    surfaceContainerHighest = Color.Black, // tarjetas
    surfaceContainerHigh = Color(0xFF141416), surfaceContainer = Color(0xFF141416), // diálogos y menús
    primaryContainer = Color.Black, onPrimaryContainer = Color.White,
    secondaryContainer = Color.White, onSecondaryContainer = Color.Black,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(viewModel: SessionsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    // null = cerrado, 0 = sesión nueva, otro = id en edición
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val list = (state as? UiState.Ready)?.sessions.orEmpty()
    val sessions = list.map { it.session }
    val projects = list.flatMap { it.projects }
    // Editor de proyectos: sesión de destino y proyecto (0 = nuevo)
    var projectSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var projectId by rememberSaveable { mutableStateOf(0L) }
    var deletingProjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val clock = rememberClock()
    val askPermission = rememberNotificationAsker()
    val blocked = rememberNotificationsBlocked()
    val prefs = LocalContext.current.getSharedPreferences("ui", 0)
    var columns by remember { mutableStateOf(prefs.getInt("columns", 1)) }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Sesiones") }, actions = {
            ViewMenu(columns) { columns = it; prefs.edit().putInt("columns", it).apply() }
            BackupMenu(viewModel, sessions.size)
        }) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (state is UiState.Ready)
                ExtendedFloatingActionButton(onClick = { editingId = 0L }) { Text("Nueva sesión") }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when (state) {
            UiState.Loading -> Box(modifier, Alignment.Center) { CircularProgressIndicator() }
            UiState.Error -> Message("No se pudieron leer los datos. Cierra y abre la app.", modifier)
            is UiState.Ready ->
                if (sessions.isEmpty())
                    Message("Aún no hay sesiones.\nToca «Nueva sesión» para crear la primera.", modifier)
                else Column(modifier) {
                    val filters = viewModel.filters
                    val visible = remember(list, filters) { applyFilters(list, filters) }
                    FilterBar(filters) { viewModel.filters = it }
                    if (visible.isEmpty())
                        TextButton({ viewModel.filters = Filters() }, Modifier.padding(horizontal = 16.dp),
                            colors = onOrange()) {
                            Text("Sin resultados. Quitar filtros")
                        }
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(visible, key = { it.session.id }) { item ->
                        val id = item.session.id
                        val total = list.first { it.session.id == id }.projects.size
                        SessionCard(item, total, filters.searchingProjects, onEdit = { editingId = id }, onDelete = { deletingId = id },
                            onProject = { projectSessionId = id; projectId = it },
                            onDeleteProject = { deletingProjectId = it.id },
                            onChange = viewModel::save,
                            onProjectChange = viewModel::saveProject,
                            columns = columns, clock = clock, blocked = blocked, onAskPermission = askPermission,
                            onDue = { viewModel.applyDue() })
                    }
                }
                }
        }
    }

    val editing = if (editingId == 0L) Session(name = "", email = "")
        else sessions.find { it.id == editingId }
    if (editing != null) SessionEditor(editing, onDismiss = { editingId = null }) {
        viewModel.save(it)
        if (it.id == 0L) viewModel.filters = Filters()
        editingId = null
    }

    projectSessionId?.let { sessionId ->
        val project = if (projectId == 0L)
            Project(sessionId = sessionId, name = "", createdAt = 0, updatedAt = 0)
        else projects.find { it.id == projectId }
        if (project != null) ProjectEditor(project, onDismiss = { projectSessionId = null }) {
            viewModel.saveProject(it)
            if (it.id == 0L) viewModel.filters = Filters()
            projectSessionId = null
        }
    }

    projects.find { it.id == deletingProjectId }?.let { project ->
        AlertDialog(
            onDismissRequest = { deletingProjectId = null },
            title = { Text("¿Eliminar «${project.name}»?") },
            text = { Text("No se puede deshacer.") },
            confirmButton = {
                TextButton({ viewModel.deleteProject(project); deletingProjectId = null }) { Text("Eliminar") }
            },
            dismissButton = { TextButton({ deletingProjectId = null }) { Text("Cancelar") } },
        )
    }

    sessions.find { it.id == deletingId }?.let { session ->
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text("¿Eliminar «${session.name}»?") },
            text = { Text("También se borrarán sus proyectos. No se puede deshacer.") },
            confirmButton = {
                TextButton({ viewModel.delete(session); deletingId = null }) { Text("Eliminar") }
            },
            dismissButton = { TextButton({ deletingId = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SessionEditor(session: Session, onDismiss: () -> Unit, onSave: (Session) -> Unit) {
    var name by rememberSaveable(session.id) { mutableStateOf(session.name) }
    var email by rememberSaveable(session.id) { mutableStateOf(session.email) }
    var available by rememberSaveable(session.id) { mutableStateOf(session.available) }
    var tried by rememberSaveable(session.id) { mutableStateOf(false) }
    val emailOk = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    AlertDialog(
        onDismissRequest = onDismiss,
        // Un toque fuera no debe descartar lo escrito.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (session.id == 0L) "Nueva sesión" else "Editar sesión") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true,
                    isError = tried && name.isBlank(),
                    supportingText = if (tried && name.isBlank()) { { Text("Escribe un nombre.") } } else null)
                OutlinedTextField(email, { email = it }, label = { Text("Correo") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    isError = tried && !emailOk,
                    supportingText = if (tried && !emailOk) { { Text("Escribe un correo válido.") } } else null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Disponible", Modifier.weight(1f))
                    Switch(available, { available = it })
                }
            }
        },
        confirmButton = {
            TextButton({
                tried = true
                if (name.isNotBlank() && emailOk)
                    onSave(session.copy(name = name.trim(), email = email.trim(), available = available))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun Message(text: String, modifier: Modifier) =
    Box(modifier.padding(32.dp), Alignment.Center) { Text(text, textAlign = TextAlign.Center) }

@Composable
private fun SessionCard(
    item: SessionWithProjects, total: Int, searching: Boolean, onEdit: () -> Unit, onDelete: () -> Unit,
    onProject: (Long) -> Unit, onDeleteProject: (Project) -> Unit,
    onChange: (Session) -> Unit, onProjectChange: (Project) -> Unit,
    columns: Int, clock: State<Long>, blocked: Boolean, onAskPermission: () -> Unit, onDue: () -> Unit,
) = Card(Modifier.fillMaxWidth()) {
    val session = item.session
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Al buscar, los proyectos se muestran desplegados salvo que se contraigan.
    var hidden by rememberSaveable { mutableStateOf(false) }
    val open = if (searching) !hidden else expanded
    fun toggle() { if (searching) hidden = !hidden else expanded = !expanded }
    Row(Modifier.fillMaxWidth().clickable { toggle() }.padding(12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Indicator(session.available, availabilityOptions, "Disponibilidad de ${session.name}", 48.dp) {
            onChange(session.copy(available = it))
        }
        Column(Modifier.weight(1f)) {
            Text(session.name, style = MaterialTheme.typography.titleMedium)
            Email(session.email)
            val availability = availabilityOptions.first { it.value == session.available }
            Text(availability.label, color = availability.color, style = MaterialTheme.typography.labelLarge)
        }
        providerOf(session.email)?.let { ProviderIcon(it, 32.dp, Modifier.align(Alignment.Top)) }
    }
    ResetSection(session, clock, blocked, onChange, onAskPermission, onDue)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        TextButton({ toggle() }) {
            val count = if (searching) "${item.projects.size} de $total" else "$total"
            Text("Proyectos ($count) ${if (open) "▴" else "▾"}")
        }
        Spacer(Modifier.weight(1f))
        IconButton(onDelete) { Icon(Icons.Default.Delete, "Eliminar cuenta") }
        IconButton(onEdit) { Icon(Icons.Default.Edit, "Editar cuenta") }
    }
    if (open) {
        val sorted = remember(item.projects) {
            item.projects.sortedWith(compareByDescending<Project> { it.priority }.thenBy { naturalKey(it.name) })
        }
        sorted.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { project ->
                    key(project.id) {
                        Column(Modifier.weight(1f)) {
                            val edit = { onProject(project.id) }
                            val delete = { onDeleteProject(project) }
                            if (columns == 1) ProjectRow(project, edit, delete, onProjectChange)
                            else ProjectTile(project, edit, delete, onProjectChange)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        TextButton({ onProject(0L) }, Modifier.padding(horizontal = 8.dp)) { Text("+ Añadir proyecto") }
    }
}

/** Correo en amarillo; el proveedor se indica con el icono de la esquina. */
@Composable
private fun Email(email: String) {
    Text(email, color = Color(0xFFFDE047), style = MaterialTheme.typography.bodyMedium)
}
