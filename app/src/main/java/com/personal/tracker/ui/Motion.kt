package com.personal.tracker.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// How things move. One rule: motion answers a tap or shows where something went. Android's "remove animations" setting turns it all off.

private val slide = spring(dampingRatio = .9f, stiffness = 420f, visibilityThreshold = IntOffset.VisibilityThreshold)

/** Between pages that lie side by side: tabs, or the two halves of a sheet. */
internal fun AnimatedContentTransitionScope<*>.sideways(forward: Boolean): ContentTransform {
    val way = if (forward) 1 else -1
    return (slideInHorizontally(slide) { it / 6 * way } + fadeIn(tween(210, 50))) togetherWith (slideOutHorizontally(slide) { -it / 9 * way } + fadeOut(tween(100))) using SizeTransform(clip = false)
}

/** Into a page opened from another one, or back out of it. */
private fun deeper(into: Boolean) = (fadeIn(tween(230, 60)) + scaleIn(spring(stiffness = 420f), if (into) .94f else 1.05f)) togetherWith (fadeOut(tween(130)) + scaleOut(tween(230), if (into) 1.05f else .94f))

@OptIn(ExperimentalSharedTransitionApi::class)
private class Flight(val shared: SharedTransitionScope, val page: AnimatedVisibilityScope)

private val LocalFlight = compositionLocalOf<Flight?> { null }

/** Shows [page]. When it changes to another [key], one gives way to the other, and pictures marked with [flies] travel between them. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun <T> Pages(page: T, key: (T) -> Any?, depth: (T) -> Int, content: @Composable (T) -> Unit) = SharedTransitionLayout {
    AnimatedContent(page, transitionSpec = { deeper(depth(targetState) >= depth(initialState)) }, contentKey = key, label = "pages") { shown ->
        CompositionLocalProvider(LocalFlight provides Flight(this@SharedTransitionLayout, this)) { content(shown) }
    }
}

/** A picture that is on both pages under the same [name] flies from one place to the other. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.flies(name: String?): Modifier {
    val flight = LocalFlight.current
    if (flight == null || name == null) return this
    return with(flight.shared) { this@flies.sharedBounds(rememberSharedContentState(name), flight.page, boundsTransform = { _, _ -> spring(dampingRatio = .88f, stiffness = 320f) }, resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Crop)) }
}

/** Whether pictures are flying right now. While they do, they are drawn above both pages, so what softens their edges has to travel with them. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun flying() = LocalFlight.current?.shared?.isTransitionActive == true

/** For words on a picture that [flies]: they come in above it as it lands, and do not hide under it. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.overFlight(): Modifier {
    val flight = LocalFlight.current ?: return this
    return with(flight.shared) { with(flight.page) { this@overFlight.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 1f).animateEnterExit(fadeIn(tween(200, 240)), fadeOut(tween(90))) } }
}

/** Fades and rises into place the first time it is shown. */
@Composable
internal fun Modifier.rises(by: Dp = 14.dp, after: Int = 0): Modifier {
    val at = remember { Animatable(0f) }
    LaunchedEffect(Unit) { at.animateTo(1f, tween(340, after, EaseOutCubic)) }
    return graphicsLayer { alpha = at.value; translationY = (1 - at.value) * by.toPx() }
}

/** Counts up from nothing, for numbers that were just earned. */
@Composable
internal fun countUp(to: Int, after: Int = 0): Int {
    val at = remember { Animatable(0f) }
    LaunchedEffect(to) { at.animateTo(to.toFloat(), tween(800, after, EaseOutCubic)) }
    return at.value.roundToInt()
}

/** A number whose digits roll: up for more, down for less. */
@Composable
internal fun Rolling(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val seen = remember { arrayOf(text, text) }
    if (seen[1] != text) { seen[0] = seen[1]; seen[1] = text }
    val way = if ((seen[1].toDoubleOrNull() ?: 0.0) >= (seen[0].toDoubleOrNull() ?: 0.0)) 1 else -1
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { i, digit ->
            key(text.length - i) {
                AnimatedContent(digit, transitionSpec = {
                    (slideInVertically(slide) { it * way / 2 } + fadeIn(tween(140))) togetherWith (slideOutVertically(slide) { -it * way / 2 } + fadeOut(tween(100))) using SizeTransform(clip = false)
                }, label = "digit") { Text("$it", style = style, color = color, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** What a tap looks like: the thing gives way under the finger and springs back. Put `clickable` before its background, so all of it moves. */
internal object Press : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 1
}

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val down = Animatable(0f)
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest { now ->
                when (now) {
                    is PressInteraction.Press -> down.animateTo(1f, spring(stiffness = 1400f))
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        if (now is PressInteraction.Release && down.value < .8f) down.animateTo(.9f, tween(50)) // a quick tap is seen too
                        down.animateTo(0f, spring(dampingRatio = .5f, stiffness = 520f))
                    }
                    is FocusInteraction.Focus, is FocusInteraction.Unfocus -> { focused = now is FocusInteraction.Focus; invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        // Everything shrinks by about the same distance, so a wide card doesn't move more than a small button.
        val by = 1 - down.value * (9.dp.toPx() / size.width).coerceIn(.02f, .10f)
        if (by == 1f) drawContent() else scale(by) { this@draw.drawContent() }
        if (focused) drawRoundRect(Color.Gray, cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}
