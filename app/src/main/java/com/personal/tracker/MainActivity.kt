package com.personal.tracker

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.personal.tracker.ui.HistoryScreen
import com.personal.tracker.ui.SkinScreen
import com.personal.tracker.ui.SplitScreen
import com.personal.tracker.ui.WithExercises
import com.personal.tracker.ui.WithStage
import com.personal.tracker.ui.WorkoutScreen
import com.personal.tracker.ui.card
import com.personal.tracker.ui.sideways

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Changing between light and dark doesn't restart the app, so the icons in the phone's own bars are set here again.
            val dark = isSystemInDarkTheme()
            LaunchedEffect(dark) {
                SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { dark }.let { enableEdgeToEdge(it, it) }
                window.isNavigationBarContrastEnforced = false // no grey strip behind the phone's own buttons
            }
            TrackerTheme { WithExercises { WithStage { TrackerApp() } } }
        }
    }
}

private enum class Tab(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    // The three for the gym stand together, skincare at the end.
    Workout(R.string.tab_workout, R.drawable.ic_workout),
    History(R.string.tab_history, R.drawable.ic_history),
    Split(R.string.tab_split, R.drawable.ic_split),
    Skin(R.string.tab_skin, R.drawable.ic_skin),
}

@Composable
private fun TrackerApp() {
    var current by rememberSaveable { mutableStateOf(Tab.Workout) }
    // Pages inside a tab handle Back first; from a tab's own front page it leads to Workout before it leaves the app.
    BackHandler(current != Tab.Workout) { current = Tab.Workout }
    Scaffold(bottomBar = { Menu(current) { current = it } }) { insets ->
        val modifier = Modifier.padding(insets).consumeWindowInsets(insets)
        AnimatedContent(current, transitionSpec = { sideways(targetState > initialState) }, label = "tab") { tab ->
            when (tab) {
                Tab.Workout -> WorkoutScreen(modifier)
                Tab.Skin -> SkinScreen(modifier)
                Tab.History -> HistoryScreen(modifier)
                Tab.Split -> SplitScreen(modifier)
            }
        }
    }
}

/** Floats above the page. The open tab is lit and says its name; the others are only their icon. The light slides from one to the next. */
@Composable
private fun Menu(current: Tab, onPick: (Tab) -> Unit) {
    val places = remember { mutableStateMapOf<Tab, Rect>() }
    val at by animateFloatAsState(current.ordinal.toFloat(), spring(dampingRatio = .78f, stiffness = 420f), label = "light")
    val lit = LocalLook.current.action
    Row(
        Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp).fillMaxWidth().height(62.dp).card(CircleShape).padding(6.dp).selectableGroup().drawBehind {
            val i = at.toInt().coerceIn(0, Tab.entries.lastIndex)
            val from = places[Tab.entries[i]] ?: return@drawBehind
            val to = places[Tab.entries[(i + 1).coerceAtMost(Tab.entries.lastIndex)]] ?: from
            val part = at - i
            val left = lerp(from.left, to.left, part)
            translate(left) { drawRoundRect(lit, size = Size(lerp(from.width, to.width, part), size.height), cornerRadius = CornerRadius(size.height / 2)) }
        },
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { tab ->
            val on = tab == current
            val name = stringResource(tab.label)
            val tint by animateColorAsState(if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "icon")
            Row(
                (if (on) Modifier else Modifier.weight(1f)).fillMaxHeight().onPlaced { places[tab] = it.boundsInParent() }.selectable(on, interactionSource = null, indication = null, role = Role.Tab) { onPick(tab) }.semantics { contentDescription = name }.padding(horizontal = if (on) 18.dp else 0.dp), Arrangement.Center, Alignment.CenterVertically,
            ) {
                Icon(painterResource(tab.icon), null, Modifier.size(24.dp), tint = tint)
                AnimatedVisibility(on, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                    Text(name, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
