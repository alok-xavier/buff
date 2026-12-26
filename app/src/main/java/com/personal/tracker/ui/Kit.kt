package com.personal.tracker.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.tracker.Look
import com.personal.tracker.LocalLook
import com.personal.tracker.R

/** Left and right edge of cards and text. Only the 3D body runs past it. */
internal val Edge = 18.dp

internal val look: Look @Composable @ReadOnlyComposable get() = LocalLook.current

/** The surface everything but the body stands on. [lit] marks the chosen one of several. */
@Composable
internal fun Modifier.card(shape: Shape = MaterialTheme.shapes.large, lit: Boolean = false): Modifier =
    clip(shape).background(look.card).border(if (lit) 1.5.dp else 1.dp, if (lit) MaterialTheme.colorScheme.primary.copy(alpha = .75f) else look.edge, shape)

@Composable
internal fun Panel(modifier: Modifier = Modifier, lit: Boolean = false, padding: PaddingValues = PaddingValues(16.dp), gap: Dp = 0.dp, onClick: (() -> Unit)? = null, action: String? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = action, onClick = onClick)).card(lit = lit).padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content,
)

/** One line of a list on its own card: a picture, words, and something at the end. */
@Composable
internal fun CardRow(modifier: Modifier = Modifier, lit: Boolean = false, onClick: (() -> Unit)? = null, action: String? = null, content: @Composable RowScope.() -> Unit) = Row(
    modifier.padding(horizontal = Edge, vertical = 4.dp).fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = action, onClick = onClick)).card(lit = lit).padding(8.dp), verticalAlignment = Alignment.CenterVertically, content = content,
)

/** Lets a list melt into the page above the menu instead of being cut off. */
@Composable
internal fun Modifier.melt(height: Dp = 26.dp): Modifier {
    val ground = look.ground
    return drawWithContent {
        drawContent()
        val h = height.toPx()
        drawRect(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground), size.height - h, size.height), Offset(0f, size.height - h), Size(size.width, h))
    }
}

/** A few choices side by side with a knob on the current one. [position] lets the knob follow a finger that swipes between pages. */
@Composable
internal fun <T> Switcher(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, position: (() -> Float)? = null, onPick: (T) -> Unit) =
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val style = MaterialTheme.typography.labelLarge
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val inset = 4.dp
        // The choices share the width; with many of them, or very large text, the row scrolls instead.
        val words = options.map { with(density) { measurer.measure(label(it), style, maxLines = 1).size.width.toDp() } }
        val spare = (maxWidth - Edge * 2 - inset * 2 - words.fold(0.dp) { sum, w -> sum + w }) / options.size
        val widths = words.map { it + spare.coerceAtLeast(26.dp) }
        val scroll = rememberScrollState()
        val index = options.indexOf(selected).coerceAtLeast(0)
        val slide by animateFloatAsState(index.toFloat(), spring(dampingRatio = .8f, stiffness = 460f), label = "knob")
        val starts = widths.runningFold(0.dp) { at, w -> at + w }
        LaunchedEffect(index, spare) { if (spare < 26.dp) scroll.animateScrollTo(with(density) { (starts[index] - 60.dp).roundToPx() }.coerceAtLeast(0)) }
        val colors = look
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier.horizontalScroll(scroll, enabled = spare < 26.dp).padding(horizontal = Edge).clip(CircleShape).background(colors.groove).padding(inset).drawBehind {
                val at = (position?.invoke() ?: slide).coerceIn(0f, options.lastIndex.toFloat())
                val i = at.toInt().coerceAtMost(options.lastIndex)
                val part = at - i
                val next = (i + 1).coerceAtMost(options.lastIndex)
                val x = starts[i].toPx() + (starts[next] - starts[i]).toPx() * part
                val w = widths[i].toPx() + (widths[next] - widths[i]).toPx() * part
                drawRoundRect(colors.knob, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2))
            },
        ) {
            options.forEachIndexed { i, option ->
                Box(Modifier.width(widths[i]).height(40.dp).selectable(option == selected, role = Role.Tab, interactionSource = null, indication = null) { onPick(option) }, Alignment.Center) {
                    val ink by animateColorAsState(if (option == selected) colors.onKnob else quiet, label = "option")
                    Text(label(option), style = style, maxLines = 1, softWrap = false, color = ink)
                }
            }
        }
    }

/** A text action in the accent colour. */
@Composable
internal fun Link(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(12.dp, 8.dp), content: @Composable RowScope.() -> Unit,
) = TextButton(onClick, modifier, enabled, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.secondary), contentPadding = contentPadding, content = content)

/** The one thing to do next on this screen. */
@Composable
internal fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.height(56.dp).clickable(enabled, role = Role.Button, onClick = onClick).then(if (enabled) Modifier.background(look.action, CircleShape) else Modifier.background(look.raised, CircleShape)).padding(horizontal = 24.dp), Alignment.Center) {
        AnimatedContent(text, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) using SizeTransform(clip = false) }, label = "button") {
            Text(it, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (enabled) Color.White else MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
internal fun SideButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 48.dp).clickable(enabled, role = Role.Button, onClick = onClick).background(look.raised, CircleShape).padding(20.dp, 8.dp), Alignment.Center) { Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .4f)) }

/** The start of a workout: a bar with a round arrow, the largest thing to press in the app. */
@Composable
internal fun StartBar(title: String, detail: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val by = look
    val words = if (by.light) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        modifier.fillMaxWidth().height(72.dp).clickable(enabled, role = Role.Button, onClick = onClick).clip(CircleShape).then(if (by.light) Modifier.background(by.action) else Modifier.background(by.card).border(1.dp, by.edge, CircleShape)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).then(if (by.light) Modifier.background(Color.White, CircleShape) else Modifier.glow(by.glow).background(by.action, CircleShape)), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_go), null, Modifier.size(26.dp), tint = if (by.light) MaterialTheme.colorScheme.secondary else Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Fitted(title, MaterialTheme.typography.titleLarge, words)
            Fitted(detail, MaterialTheme.typography.bodyMedium, if (by.light) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_next), null, Modifier.padding(end = 14.dp).size(20.dp), tint = words.copy(alpha = .7f))
    }
}

/** Light falling from something round onto what's around it. Only for the dark look. */
internal fun Modifier.glow(color: Color, by: Float = 1.55f) = drawBehind {
    val r = size.minDimension / 2 * by
    drawCircle(Brush.radialGradient(0f to color.copy(alpha = .55f), .62f to color.copy(alpha = .28f), 1f to color.copy(alpha = 0f), radius = r), r)
}

/** A round button on the page. */
@Composable
internal fun RoundButton(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.size(46.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onClick).card(CircleShape), Alignment.Center) { Icon(painterResource(icon), label, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }

/** A small button with a word in it, on the page or on the body. */
@Composable
internal fun PillButton(text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, onClick: () -> Unit) =
    Row(modifier.height(46.dp).clickable(role = Role.Button, onClick = onClick).card(CircleShape).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.secondary)
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }

/** A small round button on a card. */
@Composable
internal fun IconAction(@DrawableRes icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) {
        Box(Modifier.size(38.dp).background(look.raised, CircleShape), Alignment.Center) { Icon(painterResource(icon), label, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .25f)) }
    }

/** One line that gets smaller rather than being cut off, for very large text settings. */
@Composable
internal fun Fitted(text: String, style: TextStyle, color: Color = Color.Unspecified) =
    Text(text, style = style, color = color, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(style.fontSize * .6f, style.fontSize))

/** Name of a tab's front page. */
@Composable
internal fun TabTitle(text: String) = Fitted(text, MaterialTheme.typography.displaySmall)

/** Top of a screen you came to from another one. [over] is a short line above the title, such as a date. */
@Composable
internal fun PageTitle(title: String, onBack: () -> Unit, over: String? = null) = Column(Modifier.padding(top = 4.dp)) {
    RoundButton(R.drawable.ic_back, "Back", onClick = onBack)
    if (over != null) Text(over, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
    Text(title, Modifier.padding(top = if (over == null) 14.dp else 0.dp, bottom = 6.dp), style = MaterialTheme.typography.headlineLarge)
}

/** Done or not: a round tick. Whatever holds it does the clicking. */
@Composable
internal fun Check(on: Boolean) = Box(Modifier.size(28.dp).border(1.5.dp, if (on) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape), Alignment.Center) {
    val full by animateFloatAsState(if (on) 1f else 0f, if (on) spring(dampingRatio = .5f, stiffness = 500f) else tween(120), label = "tick")
    Box(Modifier.graphicsLayer { scaleX = full; scaleY = full; alpha = full.coerceAtMost(1f) }.fillMaxSize().background(look.action, CircleShape), Alignment.Center) { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(17.dp), tint = Color.White) }
}

/** Names the cards that follow. */
@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.headlineSmall)

/** A number worth a glance, with what it counts. Stand a few beside each other. */
@Composable
internal fun RowScope.Stat(value: String, label: String, @DrawableRes icon: Int) = Column(Modifier.weight(1f).card().padding(8.dp, 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(34.dp).background(look.action, CircleShape), Alignment.Center) { Icon(painterResource(icon), null, Modifier.size(18.dp), tint = Color.White) }
    Text(value, Modifier.padding(top = 8.dp), style = com.personal.tracker.number(24), maxLines = 1)
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
internal fun Notice(text: String) =
    Text(text, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium).padding(16.dp, 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
