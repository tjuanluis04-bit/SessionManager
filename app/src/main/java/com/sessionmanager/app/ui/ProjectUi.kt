package com.sessionmanager.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import com.sessionmanager.app.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.sessionmanager.app.data.Priority
import com.sessionmanager.app.data.Project
import com.sessionmanager.app.data.ProjectStatus
import java.text.DateFormat
import java.util.Date

private val ProjectStatus.label get() = when (this) {
    ProjectStatus.UPDATE_WRITTEN -> "Actualización escrita"
    ProjectStatus.WORKING -> "Trabajando"
    ProjectStatus.NO_IDEAS -> "Sin ideas por el momento"
}
private val ProjectStatus.color get() = when (this) {
    ProjectStatus.UPDATE_WRITTEN -> Color(0xFF34D399)
    ProjectStatus.WORKING -> Color(0xFFFB923C)
    ProjectStatus.NO_IDEAS -> Color(0xFFF8FAFC)
}
internal val Priority.label get() = when (this) {
    Priority.LOW -> "Baja"
    Priority.MEDIUM -> "Media"
    Priority.HIGH -> "Alta"
}

internal val statusOptions = ProjectStatus.entries.map { IndicatorOption(it, it.label, it.color, it.orb) }
private val ProjectStatus.orb get() = when (this) {
    ProjectStatus.UPDATE_WRITTEN -> R.drawable.orb_green
    ProjectStatus.WORKING -> R.drawable.orb_orange
    ProjectStatus.NO_IDEAS -> R.drawable.orb_white
}

@Composable
fun ProjectRow(
    project: Project, onEdit: () -> Unit, onDelete: () -> Unit, onChange: (Project) -> Unit,
) {
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Editar proyecto", onClick = onEdit)
        .padding(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Indicator(project.status, statusOptions, "Estado de ${project.name}", 36.dp) { onChange(project.copy(status = it)) }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(project.name, style = MaterialTheme.typography.titleSmall)
            Text("${project.status.label}, prioridad ${project.priority.label.lowercase()}",
                style = MaterialTheme.typography.bodySmall)
            if (project.description.isNotBlank())
                Text(project.description, style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (project.status == ProjectStatus.UPDATE_WRITTEN) StarButton(project, onChange)
        IconButton(onDelete) { Icon(Icons.Default.Delete, "Eliminar proyecto") }
    }
    if (project.status == ProjectStatus.UPDATE_WRITTEN)
        ReadyPicker(project.readyWith, Modifier.padding(start = 64.dp)) {
            onChange(project.copy(readyWith = it))
        }
    if (project.status == ProjectStatus.WORKING)
        WorkCounter(project.workSessions, Modifier.padding(start = 72.dp, end = 8.dp)) {
            onChange(project.copy(workSessions = it))
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditor(project: Project, onDismiss: () -> Unit, onSave: (Project) -> Unit) {
    var name by rememberSaveable(project.id) { mutableStateOf(project.name) }
    var description by rememberSaveable(project.id) { mutableStateOf(project.description) }
    var notes by rememberSaveable(project.id) { mutableStateOf(project.notes) }
    var status by rememberSaveable(project.id) { mutableStateOf(project.status) }
    var priority by rememberSaveable(project.id) { mutableStateOf(project.priority) }
    var worked by rememberSaveable(project.id) { mutableStateOf(project.workSessions) }
    var isNew by rememberSaveable(project.id) { mutableStateOf(project.isNew) }
    var ready by rememberSaveable(project.id) { mutableStateOf(project.readyWith) }
    var tried by rememberSaveable(project.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (project.id == 0L) "Nuevo proyecto" else "Editar proyecto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true,
                    label = { Text(if (tried && name.isBlank()) "Escribe un nombre" else "Nombre") },
                    isError = tried && name.isBlank())
                OutlinedTextField(description, { description = it },
                    label = { Text("Descripción") }, minLines = 2)
                Text("Estado", style = MaterialTheme.typography.labelLarge)
                ProjectStatus.entries.forEach { option ->
                    Row(Modifier.fillMaxWidth()
                        .selectable(status == option, role = Role.RadioButton) { status = option }
                        .padding(vertical = 8.dp),
                        Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        RadioButton(status == option, onClick = null)
                        Dot(option.orb)
                        Text(option.label)
                    }
                }
                if (status == ProjectStatus.UPDATE_WRITTEN) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(isNew, { isNew = it })
                        Text("★ Proyecto nuevo")
                    }
                    ReadyPicker(ready) { ready = it }
                }
                if (status == ProjectStatus.WORKING) WorkCounter(worked) { worked = it }
                Text("Prioridad", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Priority.entries.forEach {
                        FilterChip(priority == it, { priority = it }, label = { Text(it.label) })
                    }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, minLines = 3)
                if (project.id != 0L)
                    Text("Creado: ${date(project.createdAt)}\nModificado: ${date(project.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton({
                tried = true
                if (name.isNotBlank()) {
                    val edited = project.copy(name = name.trim(), description = description.trim(),
                        notes = notes, status = status, priority = priority,
                        workSessions = worked, isNew = isNew, readyWith = ready)
                    // Sin cambios no se toca la fecha de modificación.
                    if (edited == project) onDismiss() else onSave(edited)
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
internal fun WorkCounter(count: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (count == 1) "1 sesión de trabajo" else "$count sesiones de trabajo",
            Modifier.weight(1f), color = ProjectStatus.WORKING.color)
        IconButton({ onChange(count - 1) }, enabled = count > 0) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        IconButton({ onChange(count + 1) }) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

private val dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)

internal fun date(millis: Long): String = dateFormat.format(Date(millis))
