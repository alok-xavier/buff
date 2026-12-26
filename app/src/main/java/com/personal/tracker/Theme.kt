package com.personal.tracker

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.personal.tracker.ui.Press

/**
 * Two rooms for the same 3D body. At night it glows orange on
 * near-black; by day it stands in full light with its muscles in blue. The body stands on the page itself, everything else is
 * on rounded cards. The accent marks what works or what to press: working muscles, the main button, the open tab, links.
 */
class Look(
    val light: Boolean,
    /** The page, and the ground the 3D body was photographed on. They have to stay the same colour. */
    val ground: Color,
    val card: Color,
    /** A hairline around cards. */
    val edge: Color,
    /** Something standing out on a card: a round button, the row to do now. */
    val raised: Color,
    /** The groove a switch slides in, and its knob. */
    val groove: Color,
    val knob: Color,
    val onKnob: Color,
    val working: Color,
    val helping: Color,
    /** Fills the main button and the open tab, left to right. */
    val action: Brush,
    val glow: Color,
)

private val Night = Look(
    light = false, ground = Color(0xFF0E0F11), card = Color(0xFF18191C), edge = Color(0x12FFFFFF), raised = Color(0xFF26282C),
    groove = Color(0xFF18191C), knob = Color(0xFF303237), onKnob = Color(0xFFF4F4F5), working = Color(0xFFFF7A3D), helping = Color(0xFFB0714E),
    action = Brush.horizontalGradient(listOf(Color(0xFFDF4C0B), Color(0xFFE85C1C))), glow = Color(0xFFE65618),
)

private val Day = Look(
    light = true, ground = Color(0xFFF3F3FB), card = Color.White, edge = Color(0x0F1B3A5C), raised = Color(0xFFEAF0F8),
    groove = Color(0xFFE4E8F3), knob = Color.White, onKnob = Color(0xFF0F6CA8), working = Color(0xFF1585C8), helping = Color(0xFF8DBDDF),
    action = Brush.horizontalGradient(listOf(Color(0xFF0F74B5), Color(0xFF2590CF))), glow = Color(0xFF55B1E4),
)

val LocalLook = staticCompositionLocalOf { Night }

fun lookFor(light: Boolean) = if (light) Day else Night

private val NightColors = darkColorScheme(
    primary = Color(0xFFE4520F), onPrimary = Color.White, primaryContainer = Color(0xFF3A2013), onPrimaryContainer = Color(0xFFFFB693),
    secondary = Color(0xFFFF7A3D), onSecondary = Color(0xFF2A0F03), secondaryContainer = Color(0xFF3A2013), onSecondaryContainer = Color(0xFFFFB693),
    tertiary = Night.working, background = Night.ground, onBackground = Color(0xFFF4F4F5), surface = Night.ground, onSurface = Color(0xFFF4F4F5),
    surfaceContainerLowest = Color(0xFF0A0B0C), surfaceContainerLow = Color(0xFF131416), surfaceContainer = Night.card, surfaceContainerHigh = Color(0xFF1E2023), surfaceContainerHighest = Night.raised,
    onSurfaceVariant = Color(0xFFA3A6AD), outline = Color(0xFF7E828A), outlineVariant = Color(0xFF2B2D31),
    error = Color(0xFFFF9AA2), errorContainer = Color(0xFF3B1D22), onErrorContainer = Color(0xFFFFD9DC),
)

private val DayColors = lightColorScheme(
    primary = Color(0xFF137DBB), onPrimary = Color.White, primaryContainer = Color(0xFFDCEEFA), onPrimaryContainer = Color(0xFF0B4F7D),
    secondary = Color(0xFF0F6CA8), onSecondary = Color.White, secondaryContainer = Color(0xFFDCEEFA), onSecondaryContainer = Color(0xFF0B4F7D),
    tertiary = Day.working, background = Day.ground, onBackground = Color(0xFF141C26), surface = Day.ground, onSurface = Color(0xFF141C26),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F9FD), surfaceContainer = Day.card, surfaceContainerHigh = Color.White, surfaceContainerHighest = Day.raised,
    onSurfaceVariant = Color(0xFF5A6573), outline = Color(0xFF74808F), outlineVariant = Color(0xFFD6DEEA),
    error = Color(0xFFB3261E), errorContainer = Color(0xFFFBE4E2), onErrorContainer = Color(0xFF6B1511),
)

/** One family; its width axis does the work of a second. Normal for words, a little narrower for numbers. Licence: design/Archivo-OFL.txt */
@OptIn(ExperimentalTextApi::class)
private fun archivo(width: Float, vararg weights: Int) = FontFamily(
    weights.map { Font(R.font.archivo, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it), FontVariation.width(width))) },
)

private val Text = archivo(100f, 400, 500, 600, 700)
private val Narrow = archivo(92f, 600)

private fun name(size: Int, line: Int) =
    TextStyle(fontFamily = Text, fontWeight = FontWeight(600), fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.025).em)

private fun text(size: Float, line: Int, weight: Int = 400) =
    TextStyle(fontFamily = Text, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

/** Digits share one width, so columns line up and a changing number doesn't jump. */
fun number(size: Int) =
    TextStyle(fontFamily = Narrow, fontWeight = FontWeight(600), fontSize = size.sp, lineHeight = (size * 1.1f).sp, letterSpacing = (-0.015).em, fontFeatureSettings = "tnum")

private val Type = Typography(
    displayLarge = name(42, 46),
    displayMedium = name(36, 40),
    displaySmall = name(32, 36),
    headlineLarge = name(29, 34),
    headlineMedium = name(25, 30),
    headlineSmall = name(20, 25),
    titleLarge = text(17.5f, 23, 600),
    titleMedium = text(16f, 21, 600),
    titleSmall = text(14.5f, 19, 600),
    bodyLarge = text(16f, 23),
    bodyMedium = text(14f, 19),
    bodySmall = text(13f, 18),
    labelLarge = text(15f, 20, 600),
    labelMedium = text(13f, 17, 500),
    labelSmall = text(12f, 16, 500),
)

private val Corners = Shapes(extraSmall = RoundedCornerShape(14.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp))

@Composable
fun TrackerTheme(light: Boolean = !isSystemInDarkTheme(), content: @Composable () -> Unit) = CompositionLocalProvider(LocalLook provides lookFor(light)) {
    MaterialTheme(colorScheme = if (light) DayColors else NightColors, typography = Type, shapes = Corners) { CompositionLocalProvider(LocalIndication provides Press, content = content) }
}

/** Light or dark. Android keeps the choice for this app alone, so the start-up screen and the widgets follow it too. */
enum class Appearance(val label: String, private val mode: Int) {
    Phone("Like phone", UiModeManager.MODE_NIGHT_AUTO), Light("Light", UiModeManager.MODE_NIGHT_NO), Dark("Dark", UiModeManager.MODE_NIGHT_YES);

    fun use(context: Context) {
        prefs(context).edit().putString("appearance", name).apply()
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
    }

    companion object {
        private fun prefs(context: Context) = context.getSharedPreferences("look", Context.MODE_PRIVATE)
        fun chosen(context: Context) = prefs(context).getString("appearance", null)?.let { name -> entries.find { it.name == name } } ?: Phone
        fun isLight(context: Context) = when (chosen(context)) {
            Light -> true
            Dark -> false
            Phone -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        }
    }
}
