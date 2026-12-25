package com.sessionmanager.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sessionmanager.app.data.Priority
import com.sessionmanager.app.data.Provider
import com.sessionmanager.app.data.providerOf
import androidx.compose.ui.graphics.Color
import com.sessionmanager.app.data.ProjectStatus
import com.sessionmanager.app.data.SessionWithProjects
import java.text.Normalizer

data class Filters(
    val query: String = "",
    val available: Boolean? = null,
    val status: ProjectStatus? = null,
    val priority: Priority? = null,
    val provider: Provider? = null,
) {
    val searchingProjects get() = query.isNotBlank() || status != null || priority != null
}

private val accents = Regex("\\p{Mn}+")
private fun String.searchable() =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(accents, "").lowercase().trim()

/** Si coincide la sesión se ven sus proyectos; si no, solo los que coinciden. */
fun applyFilters(sessions: List<SessionWithProjects>, filters: Filters): List<SessionWithProjects> {
    val query = filters.query.searchable()
    val byProject = filters.status != null || filters.priority != null
    return sessions.mapNotNull { item ->
        val session = item.session
        if (filters.available != null && session.available != filters.available) return@mapNotNull null
        if (filters.provider != null && providerOf(session.email) != filters.provider) return@mapNotNull null
        val sessionMatches = query in "${session.name} ${session.email}".searchable()
        val projects = item.projects.filter {
            (filters.status == null || it.status == filters.status) &&
                (filters.priority == null || it.priority == filters.priority) &&
                (sessionMatches || query in "${it.name} ${it.description} ${it.notes}".searchable())
        }
        if (projects.isNotEmpty() || (!byProject && sessionMatches)) item.copy(projects = projects) else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBar(filters: Filters, onChange: (Filters) -> Unit) {
    OutlinedTextField(
        filters.query, { onChange(filters.copy(query = it)) },
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text("Buscar sesiones y proyectos") },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.Black, unfocusedContainerColor = Color.Black),
        trailingIcon = if (filters.query.isEmpty()) null else {
            { TextButton({ onChange(filters.copy(query = "")) }) { Text("✕") } }
        },
    )
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Provider.entries.forEach { provider ->
            val selected = filters.provider == provider
            FilterChip(selected, { onChange(filters.copy(provider = provider.takeUnless { selected })) },
                label = { Text(if (provider == Provider.GOOGLE) "Google" else "Proton") },
                leadingIcon = { ProviderIcon(provider, 18.dp) }, colors = chipColors())
        }
        Chips(availabilityOptions, filters.available) { onChange(filters.copy(available = it)) }
        Chips(statusOptions, filters.status) { onChange(filters.copy(status = it)) }
        Priority.entries.reversed().forEach { priority ->
            val selected = filters.priority == priority
            FilterChip(selected, { onChange(filters.copy(priority = priority.takeUnless { selected })) },
                label = { Text("Prioridad ${priority.label.lowercase()}") }, colors = chipColors())
        }
    }
}

/** Tocar el filtro activo lo quita. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Chips(options: List<IndicatorOption<T>>, current: T?, onSelect: (T?) -> Unit) {
    options.forEach { option ->
        val selected = current == option.value
        FilterChip(selected, { onSelect(if (selected) null else option.value) },
            label = { Text(option.label) }, leadingIcon = { Dot(option.orb, 18.dp) }, colors = chipColors())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(containerColor = Color.Black, labelColor = Color.White)
