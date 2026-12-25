package com.sessionmanager.app.ui

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.sessionmanager.app.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class IndicatorOption<T>(val value: T, val label: String, val color: Color, val orb: Int)

val availabilityOptions = listOf(
    IndicatorOption(true, "Disponible", Color(0xFF34D399), R.drawable.orb_green),
    IndicatorOption(false, "No disponible", Color(0xFFF87171), R.drawable.orb_red),
)

@Composable
fun Dot(orb: Int, size: Dp = 24.dp) = Image(painterResource(orb), null, Modifier.size(size))

/** Círculo grande que abre un menú: el estado solo cambia al elegir una opción. */
@Composable
fun <T> Indicator(
    selected: T, options: List<IndicatorOption<T>>, description: String, size: Dp, onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val current = options.first { it.value == selected }
    Box {
        Box(
            Modifier.size(56.dp).clip(CircleShape)
                .clickable(onClickLabel = "Cambiar estado", role = Role.Button) { open = true }
                .semantics { contentDescription = "$description: ${current.label}" },
            Alignment.Center,
        ) { Dot(current.orb, size) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = { Dot(option.orb) },
                    trailingIcon = if (option.value == selected) { { Text("✓") } } else null,
                    onClick = {
                        open = false
                        if (option.value != selected) onSelect(option.value)
                    },
                )
            }
        }
    }
}
