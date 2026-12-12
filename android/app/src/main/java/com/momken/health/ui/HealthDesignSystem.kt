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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role

object HealthTokens {
    val Ink = Color(0xFF1C1C1E)
    val Rose = Color(0xFFFF2D55)
    val RoseDark = Color(0xFFD91F46)
    val RoseBright = Color(0xFFFF6B8A)
    val RoseSecondary = Color(0xFFFF6B81)
    val DarkCanvas = Color(0xFF000000)
    val DarkSurface = Color(0xFF1C1C1E)
    val DarkSurfaceElevated = Color(0xFF2C2C2E)
    val Canvas = Color(0xFFF2F2F7)
    val Surface = Color(0xFFFFFFFF)
    val Muted = Color(0xFF6C6C70)
    val Border = Color(0xFFE5E5EA)
    // Semantic accents only; cards always use the active theme's surface roles.
    val SoftRose = Color(0xFFFFEEF1)
    val SoftBlue = Color(0xFFF2F2F7)
    val SoftAmber = Color(0xFFFFF4E5)
    val Error = Color(0xFFFF3B30)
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

internal fun momkenHealthLightColorScheme(): ColorScheme = lightColorScheme(
    primary = HealthTokens.Rose,
    onPrimary = Color.White,
    secondary = HealthTokens.RoseSecondary,
    onSecondary = Color.White,
    background = HealthTokens.Canvas,
    onBackground = HealthTokens.Ink,
    surface = HealthTokens.Surface,
    onSurface = HealthTokens.Ink,
    surfaceVariant = HealthTokens.Surface,
    onSurfaceVariant = HealthTokens.Muted,
    outline = HealthTokens.Border,
    primaryContainer = HealthTokens.Surface,
    onPrimaryContainer = HealthTokens.Ink,
    secondaryContainer = HealthTokens.Surface,
    onSecondaryContainer = HealthTokens.Ink,
    tertiaryContainer = HealthTokens.Surface,
    onTertiaryContainer = HealthTokens.Ink,
    error = HealthTokens.Error,
    errorContainer = HealthTokens.Surface,
    onErrorContainer = HealthTokens.Ink
)

internal fun momkenHealthDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = HealthTokens.RoseBright,
    onPrimary = Color(0xFF3A0715),
    secondary = Color(0xFFFF9CAF),
    onSecondary = Color(0xFF3A0715),
    background = HealthTokens.DarkCanvas,
    onBackground = Color(0xFFF2F2F7),
    surface = HealthTokens.DarkSurface,
    onSurface = Color(0xFFF6EDEF),
    surfaceVariant = HealthTokens.DarkSurfaceElevated,
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF48484A),
    primaryContainer = HealthTokens.DarkSurfaceElevated,
    onPrimaryContainer = Color(0xFFF2F2F7),
    secondaryContainer = HealthTokens.DarkSurfaceElevated,
    onSecondaryContainer = Color(0xFFF2F2F7),
    tertiaryContainer = HealthTokens.DarkSurfaceElevated,
    onTertiaryContainer = Color(0xFFF2F2F7),
    error = Color(0xFFFFB4AB),
    errorContainer = HealthTokens.DarkSurfaceElevated,
    onErrorContainer = Color(0xFFF2F2F7)
)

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
            Box(
                Modifier.matchParentSize()
                    .semantics { contentDescription = label }
                    .clickable(onClickLabel = label, role = Role.Button) { expanded = true }
            )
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
