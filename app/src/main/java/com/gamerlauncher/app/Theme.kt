package com.gamerlauncher.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0A0B14)
val Panel = Color(0xFF12142A)
val Cyan = Color(0xFF00E5FF)
val Magenta = Color(0xFFFF2BD6)
val Purple = Color(0xFF7C4DFF)
val Lime = Color(0xFF7CFF6B)
val Dim = Color(0xFF8A90B8)

@Composable
fun GamerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Cyan, secondary = Magenta, background = Bg, surface = Panel),
        content = content
    )
}
