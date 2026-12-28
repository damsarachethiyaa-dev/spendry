package dev.chethiya.spendry.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.chethiya.spendry.R

val Quiet = Color(0xFF9E9E9E)
val Raised = Color(0xFF1C1C1C)
val Edge = Color(0xFF2E2E2E)
val Over = Color(0xFFFF6B5E)
val Good = Color(0xFF8ED16F)

private val RedHat = FontFamily(
    Font(R.font.redhat_regular, FontWeight.Normal), Font(R.font.redhat_semibold, FontWeight.SemiBold),
    Font(R.font.redhat_bold, FontWeight.Bold), Font(R.font.redhat_heavy, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Float = 0f) =
    TextStyle(fontFamily = RedHat, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, fontFeatureSettings = "tnum")

private val Type = Typography(
    displayLarge = style(52, FontWeight.ExtraBold, 56, -1.6f),
    headlineLarge = style(30, FontWeight.ExtraBold, 36, -0.6f),
    titleLarge = style(21, FontWeight.Bold, 27, -0.2f),
    titleMedium = style(17, FontWeight.SemiBold, 23),
    titleSmall = style(15, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Normal, 23),
    bodyMedium = style(15, FontWeight.Normal, 21),
    bodySmall = style(13, FontWeight.Normal, 18),
    labelLarge = style(16, FontWeight.SemiBold, 20),
    labelMedium = style(13, FontWeight.SemiBold, 17),
    labelSmall = style(12, FontWeight.Normal, 16),
)

@Composable
fun SpendryTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Color.White, onPrimary = Color.Black, secondary = Color.White, onSecondary = Color.Black, background = Color.Black, onBackground = Color.White,
        surface = Color.Black, onSurface = Color.White, surfaceVariant = Raised, onSurfaceVariant = Quiet, surfaceContainerHigh = Raised, surfaceContainerHighest = Raised, surfaceContainer = Raised,
        secondaryContainer = Color.White, onSecondaryContainer = Color.Black, primaryContainer = Color.White, onPrimaryContainer = Color.Black,
        inverseSurface = Color.White, inverseOnSurface = Color.Black, inversePrimary = Color.Black, outline = Edge, outlineVariant = Edge, error = Over, surfaceTint = Color.Black,
    ),
    typography = Type,
) { CompositionLocalProvider(LocalTextStyle provides Type.bodyLarge, LocalContentColor provides Color.White, content = content) }
