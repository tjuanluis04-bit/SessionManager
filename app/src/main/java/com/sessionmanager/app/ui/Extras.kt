package com.sessionmanager.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sessionmanager.app.R
import com.sessionmanager.app.data.Project
import com.sessionmanager.app.data.ProjectStatus
import com.sessionmanager.app.data.Provider
import com.sessionmanager.app.data.ReadyWith

/** Texto blanco para los botones que van sobre el fondo naranja. */
@Composable
fun onOrange() = ButtonDefaults.textButtonColors(contentColor = Color.White)

@Composable
fun ProviderIcon(provider: Provider, size: Dp, modifier: Modifier = Modifier) {
    val google = provider == Provider.GOOGLE
    Image(painterResource(if (google) R.drawable.ic_mail_g else R.drawable.ic_mail_p),
        if (google) "Cuenta de Google" else "Cuenta de Proton", modifier.size(size))
}

@Composable
fun ViewMenu(columns: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }, colors = onOrange()) {
            Text(if (columns == 1) "Lista" else "$columns col.")
        }
        DropdownMenu(open, { open = false }) {
            listOf("Lista", "2 columnas", "3 columnas").forEachIndexed { index, label ->
                DropdownMenuItem({ Text(label) }, { open = false; onSelect(index + 1) })
            }
        }
    }
}

@Composable
fun StarButton(project: Project, onChange: (Project) -> Unit) {
    IconButton({ onChange(project.copy(isNew = !project.isNew)) }) {
        Icon(Icons.Default.Star, if (project.isNew) "Quitar marca de nuevo" else "Marcar como nuevo",
            tint = if (project.isNew) Color(0xFFFFD60A) else Color(0xFF55555A))
    }
}

@Composable
fun ReadyPicker(value: ReadyWith?, modifier: Modifier = Modifier, onChange: (ReadyWith?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton({ open = true }) { Text(value?.label ?: "¿Listo con?", textAlign = TextAlign.Center) }
        DropdownMenu(open, { open = false }) {
            listOf(ReadyWith.BOTH, ReadyWith.TEXT, ReadyWith.IMAGE, null).forEach { option ->
                DropdownMenuItem({ Text(option?.label ?: "Sin marcar") }, { open = false; onChange(option) })
            }
        }
    }
}

@Composable
fun ProjectTile(project: Project, onEdit: () -> Unit, onDelete: () -> Unit, onChange: (Project) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Editar proyecto", onClick = onEdit).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Indicator(project.status, statusOptions, "Estado de ${project.name}", 44.dp) {
            onChange(project.copy(status = it))
        }
        Text(project.name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (project.status == ProjectStatus.UPDATE_WRITTEN)
            ReadyPicker(project.readyWith) { onChange(project.copy(readyWith = it)) }
        if (project.status == ProjectStatus.WORKING) Row(verticalAlignment = Alignment.CenterVertically) {
            val count = project.workSessions
            IconButton({ onChange(project.copy(workSessions = count - 1)) }, Modifier.size(32.dp),
                enabled = count > 0) { Text("−") }
            Text("$count ses.", style = MaterialTheme.typography.labelMedium)
            IconButton({ onChange(project.copy(workSessions = count + 1)) }, Modifier.size(32.dp)) { Text("+") }
        }
        Row {
            if (project.status == ProjectStatus.UPDATE_WRITTEN) StarButton(project, onChange)
            IconButton(onDelete) { Icon(Icons.Default.Delete, "Eliminar proyecto") }
        }
    }
}
