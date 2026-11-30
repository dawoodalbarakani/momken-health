package com.momken.health.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object HealthTokens {
    val Ink = Color(0xFF183331)
    val Teal = Color(0xFF087E80)
    val TealDark = Color(0xFF075D60)
    val Canvas = Color(0xFFF4F7F6)
    val Surface = Color(0xFFFFFFFF)
    val Muted = Color(0xFF607471)
    val Border = Color(0xFFDCE6E3)
    val SoftTeal = Color(0xFFE8F3F1)
    val SoftBlue = Color(0xFFEEF3F8)
    val SoftAmber = Color(0xFFFAF3E8)
    val Error = Color(0xFFB42318)
    val RadiusLarge = 24.dp
    val RadiusMedium = 18.dp
    val RadiusSmall = 14.dp
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 24.dp
    val Space6 = 32.dp
}

@Composable
fun HealthSectionTitle(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        trailing?.invoke()
    }
}

@Composable
fun HealthTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    isError: Boolean = false
) {
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            minLines = minLines,
            placeholder = placeholder?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .8f)) } },
            supportingText = supportingText?.let { { Text(it, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) } },
            isError = isError,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(HealthTokens.RadiusSmall),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

private fun healthGlyphIcon(glyph: String): ImageVector = when (glyph) {
    "♥", "heart" -> Icons.Filled.Favorite
    "O₂", "oxygen" -> Icons.Filled.Air
    "↕", "height" -> Icons.Filled.Straighten
    "⚖", "scale" -> Icons.Filled.Scale
    "◌", "glucose" -> Icons.Filled.WaterDrop
    "盾", "privacy" -> Icons.Filled.HealthAndSafety
    "▤", "records" -> Icons.Filled.FolderOpen
    "◉", "profile" -> Icons.Filled.AccountCircle
    "⌕", "search" -> Icons.Filled.Search
    "↗", "open" -> Icons.Filled.ArrowOutward
    "⌂", "home" -> Icons.Filled.Home
    "!", "allergy" -> Icons.Filled.WarningAmber
    "+", "conditions" -> Icons.Filled.MedicalInformation
    "visit" -> Icons.Filled.EventNote
    "lab" -> Icons.Filled.Science
    "imaging" -> Icons.Filled.Image
    "prescription" -> Icons.Filled.Medication
    "vaccination" -> Icons.Filled.Vaccines
    "discharge" -> Icons.Filled.Description
    "date" -> Icons.Filled.CalendarMonth
    "phone" -> Icons.Filled.Call
    "blood" -> Icons.Filled.Bloodtype
    "person" -> Icons.Filled.Person
    "edit" -> Icons.Filled.Edit
    "language" -> Icons.Filled.Language
    "info" -> Icons.Filled.Info
    "back" -> Icons.Filled.ArrowBack
    "next" -> Icons.Filled.ChevronRight
    else -> Icons.Filled.HealthAndSafety
}

@Composable
fun HealthIconTile(glyph: String, tint: Color, background: Color, modifier: Modifier = Modifier) {
    Surface(modifier.size(44.dp), color = background, shape = RoundedCornerShape(14.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = healthGlyphIcon(glyph),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun HealthChoiceField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null
) {
    var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Box {
            OutlinedTextField(
                value = options.firstOrNull { it.first == value }?.second.orEmpty(),
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                placeholder = placeholder?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .8f)) } },
                trailingIcon = { Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp)) },
                shape = RoundedCornerShape(HealthTokens.RadiusSmall),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            Box(Modifier.matchParentSize().clickable(onClickLabel = label) { expanded = true })
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (key, title) ->
                    DropdownMenuItem(
                        text = { Text(title, color = MaterialTheme.colorScheme.onSurface) },
                        onClick = { onValueChange(key); expanded = false }
                    )
                }
            }
        }
    }
}
