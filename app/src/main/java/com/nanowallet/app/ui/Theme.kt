package com.nanowallet.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFF22C55E)
val Income = Color(0xFF4ADE80)
val Expense = Color(0xFFF87171)
val NanoColor = Color(0xFF22C55E)
val CloudColor = Color(0xFF60A5FA)
val RulesColor = Color(0xFFFBBF24)

@Composable
fun NanoWalletTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color(0xFF04210F),
            background = Color(0xFF0B1110),
            surface = Color(0xFF121A18),
            secondaryContainer = Color(0xFF1F4D33),
            onSecondaryContainer = Color(0xFFDCFCE7),
            surfaceVariant = Color(0xFF1A2421),
            onSurface = Color(0xFFE7EEEA),
            onSurfaceVariant = Color(0xFF9FB0A8),
        ),
        content = content,
    )
}
