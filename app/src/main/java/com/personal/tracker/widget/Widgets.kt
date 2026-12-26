package com.personal.tracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.personal.tracker.Appearance
import com.personal.tracker.MainActivity
import com.personal.tracker.TrackerApplication
import com.personal.tracker.data.Area
import com.personal.tracker.data.Slot
import com.personal.tracker.domain.minutes
import com.personal.tracker.guide.BodyPictures
import com.personal.tracker.guide.Guides
import com.personal.tracker.lookFor
import com.personal.tracker.ui.BODY_HEIGHT
import com.personal.tracker.ui.BODY_WIDTH
import com.personal.tracker.ui.heat
import com.personal.tracker.ui.label
import com.personal.tracker.ui.picture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app's two looks, for widgets. The body stands on the widget itself, so it has the colour of a page. */
private class Paint(light: Boolean) {
    private val text = ColorProvider(if (light) Color(0xFF141C26) else Color(0xFFF4F4F5))
    val ground = ColorProvider(lookFor(light).ground)
    val side = ColorProvider(lookFor(light).raised)
    val action = ColorProvider(if (light) Color(0xFF137DBB) else Color(0xFFE4520F))
    val title = TextStyle(color = text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    val strong = TextStyle(color = text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(color = ColorProvider(if (light) Color(0xFF5A6573) else Color(0xFFA3A6AD)), fontSize = 14.sp)
    val onSide = TextStyle(color = text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val onAction = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Medium)
}

private val day = Paint(true)
private val night = Paint(false)

/** Shared, because a widget that is already awake draws again without starting over. */
private val light = MutableStateFlow(false)

private fun app(context: Context) = context.applicationContext as TrackerApplication

/** Silent by design: it shows the next skincare slot and never notifies. */
class SkinWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = app(context).skin.state
        val first = states.first()
        light.value = Appearance.isLight(context)
        provideContent {
            val paint = if (light.collectAsState().value) day else night
            val state by states.collectAsState(first)
            val slot = state.next
            val names = state.plan(slot).filter { it.on }.map { if (it.step.area == Area.HANDS) "${it.step.name} (hands)" else it.step.name }
            val room = linesIn(LocalSize.current.height - 62.dp)
            Column(panel(paint).padding(18.dp, 14.dp, 14.dp, 14.dp)) {
                if (state.finished) {
                    Text("Skincare done", style = paint.title, maxLines = 1)
                    Text("Both slots are logged for today.", style = paint.body)
                    return@Column
                }
                Text(slot.label(), style = paint.title, maxLines = 1)
                // One product a line, in the order they go on, when they all fit.
                Text(names.joinToString(if (names.size <= room) "\n" else ", "), GlanceModifier.defaultWeight(), style = paint.body, maxLines = room)
                Row(GlanceModifier.fillMaxWidth().padding(end = 4.dp)) {
                    Tap("Skip", slot, true, GlanceModifier.width(84.dp), paint.side, paint.onSide)
                    Spacer(GlanceModifier.width(8.dp))
                    Tap("Done", slot, false, GlanceModifier.defaultWeight(), paint.action, paint.onAction)
                }
            }
        }
    }
}

/** The next workout, or what is left of the open one, with the muscles it trains lit on the body. */
class WorkoutWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = app(context).repository
        val firstHome = repository.home.first()
        val firstOpen = repository.openWorkout.first()
        val own = repository.exercises.first().associateBy { it.id }
        val map = withContext(Dispatchers.IO) { Guides.bodyMap(context) }
        light.value = Appearance.isLight(context)
        val firstBodies = withContext(Dispatchers.IO) { BodyPictures.load(context, small = true, light.value) }
        provideContent {
            val pale by light.collectAsState()
            val paint = if (pale) day else night
            val bodies by produceState(firstBodies, pale) { if (value.light != pale) value = withContext(Dispatchers.IO) { BodyPictures.load(context, small = true, pale) } }
            val home by repository.home.collectAsState(firstHome)
            val open by repository.openWorkout.collectAsState(firstOpen)
            val plan = home.days.find { it.day.id == home.suggestedDayId }
            val left = open?.exercises?.filter { !it.isDone }
            val work = left?.map { it.row.item.exerciseId to it.row.item.target.sets - it.workingSets.size } ?: plan?.exercises.orEmpty().map { it.item.exerciseId to it.item.target.sets }
            val size = LocalSize.current
            Row(panel(paint)) {
                Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(18.dp, 14.dp, 4.dp, 14.dp)) {
                    Text(if (open != null) "In progress" else "Next up", style = paint.body)
                    Text(open?.dayName ?: plan?.day?.name ?: "Workout", style = paint.title, maxLines = 2)
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        when {
                            left == null -> "${work.size} exercises\n${minutes(plan?.exercises.orEmpty().map { it.item.target })} min"
                            left.isEmpty() -> "All done,\nready to finish"
                            else -> "${left.size} of ${open?.exercises?.size} to go\n${left[0].row.name}"
                        }, style = paint.strong, maxLines = 3,
                    )
                }
                if (size.width >= 230.dp) {
                    val picture = remember(work, bodies) { bodies.picture(map.heat(work, own), 600).asAndroidBitmap() }
                    Box(GlanceModifier.fillMaxHeight().width(minOf(size.height * (BODY_WIDTH / BODY_HEIGHT), size.width * .6f)), Alignment.Center) {
                        Image(ImageProvider(picture), "The muscles it trains, lit on a body", GlanceModifier.fillMaxSize().padding(8.dp), ContentScale.Fit)
                    }
                }
            }
        }
    }
}

/** Whole lines of small text that fit in [height] below a heading. */
private fun linesIn(height: Dp) = ((height - 36.dp) / 20.dp).toInt().coerceAtLeast(1)

private fun panel(paint: Paint) = GlanceModifier.fillMaxSize().background(paint.ground).cornerRadius(26.dp).clickable(actionStartActivity<MainActivity>())

/** Not a Glance button, which the phone's theme would put in capitals. */
@Composable
private fun Tap(text: String, slot: Slot, skip: Boolean, modifier: GlanceModifier, back: ColorProvider, words: TextStyle) =
    Box(modifier.height(44.dp).background(back).cornerRadius(22.dp).clickable(actionRunCallback<LogSkin>(actionParametersOf(slotKey to slot.name, skipKey to skip))), Alignment.Center) {
        Text(text, style = words)
    }

private val slotKey = ActionParameters.Key<String>("slot")
private val skipKey = ActionParameters.Key<Boolean>("skip")

class LogSkin : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val slot = parameters[slotKey]?.let(Slot::valueOf) ?: return
        app(context).skin.logFromWidget(slot, parameters[skipKey] == true)
        SkinWidget().updateAll(context)
    }
}

class SkinWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = SkinWidget() }
class WorkoutWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = WorkoutWidget() }

/** Draws the widgets again when light has become dark, or the other way round. */
suspend fun widgetsFollowLook(context: Context) {
    val now = Appearance.isLight(context)
    if (light.value == now) return
    light.value = now
    SkinWidget().updateAll(context)
    WorkoutWidget().updateAll(context)
}

/** Redraws the widgets whenever what they show changes in the app. */
suspend fun keepWidgetsFresh(context: Context) = coroutineScope {
    val app = app(context)
    launch { app.skin.state.map { s -> Triple(s.next, s.finished, s.plan(s.next).filter { it.on }.map { it.step.name }) }.distinctUntilChanged().collect { SkinWidget().updateAll(context) } }
    launch { app.repository.home.map { h -> h.suggestedDayId to h.days }.distinctUntilChanged().collect { WorkoutWidget().updateAll(context) } }
    launch { app.repository.openWorkout.map { w -> w?.exercises?.filter { !it.isDone }?.map { it.row.name } }.distinctUntilChanged().collect { WorkoutWidget().updateAll(context) } }
}
