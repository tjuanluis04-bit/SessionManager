package com.sessionmanager.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

@Composable
fun BackupMenu(viewModel: SessionsViewModel, current: Int) {
    val resolver = LocalContext.current.contentResolver
    var open by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { if (it != null) viewModel.export(resolver, it) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) viewModel.readBackup(resolver, it)
    }
    Box {
        TextButton({ open = true }, colors = onOrange()) { Text("Datos ⋮") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Exportar datos") }, onClick = {
                open = false
                exporter.launch("claude-sesiones-${LocalDate.now()}.json")
            })
            DropdownMenuItem(text = { Text("Importar datos") }, onClick = {
                open = false
                importer.launch(arrayOf("*/*"))
            })
        }
    }
    viewModel.pending?.let { data ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelImport() },
            title = { Text("¿Reemplazar los datos?") },
            text = {
                Text("El archivo tiene ${data.size} sesiones y ${data.sumOf { it.projects.size }} " +
                    "proyectos. Sustituirán a las $current sesiones actuales y sus proyectos. " +
                    "Si quieres conservarlos, expórtalos antes.")
            },
            confirmButton = { TextButton({ viewModel.confirmImport() }) { Text("Reemplazar") } },
            dismissButton = { TextButton({ viewModel.cancelImport() }) { Text("Cancelar") } },
        )
    }
}
