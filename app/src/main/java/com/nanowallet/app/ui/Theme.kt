package com.nanowallet.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Fresh green brand colour (header, primary actions). */
val Brand = Color(0xFF21A65B)
val BrandDark = Color(0xFF17804A)
val Accent = Brand
val Income = Color(0xFF22A45D)
val Expense = Color(0xFFE5484D)

// Provenance badge colours.
val NanoColor = Color(0xFF16A34A)
val CloudColor = Color(0xFF2563EB)
val RulesColor = Color(0xFFD97706)
val ManualColor = Color(0xFF64748B)

private val Light = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7F5E3),
    onPrimaryContainer = Color(0xFF0B3D22),
    secondaryContainer = Color(0xFFE3F4EA),
    onSecondaryContainer = Color(0xFF0B3D22),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF16201B),
    surface = Color.White,
    onSurface = Color(0xFF16201B),
    surfaceVariant = Color(0xFFEDF1EF),
    onSurfaceVariant = Color(0xFF65736C),
    outlineVariant = Color(0xFFE1E7E4),
    error = Expense,
)

private val Dark = darkColorScheme(
    primary = Color(0xFF34C274),
    onPrimary = Color(0xFF04210F),
    primaryContainer = Color(0xFF1F4D33),
    onPrimaryContainer = Color(0xFFDCFCE7),
    secondaryContainer = Color(0xFF1F4D33),
    onSecondaryContainer = Color(0xFFDCFCE7),
    background = Color(0xFF0B1110),
    onBackground = Color(0xFFE7EEEA),
    surface = Color(0xFF131B19),
    onSurface = Color(0xFFE7EEEA),
    surfaceVariant = Color(0xFF1C2623),
    onSurfaceVariant = Color(0xFF9FB0A8),
    outlineVariant = Color(0xFF26322E),
    error = Color(0xFFF87171),
)

@Composable
fun headerColor(): Color = if (isSystemInDarkTheme()) Color(0xFF123B26) else Brand

@Composable
fun NanoWalletTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
