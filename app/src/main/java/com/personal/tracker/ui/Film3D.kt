package com.personal.tracker.ui

import androidx.annotation.RequiresApi
import android.os.Build
import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import com.personal.tracker.Look
import com.personal.tracker.R
import java.io.IOException
import kotlinx.coroutines.delay

private const val STARTING = "start-ex-"

/** Every exercise the app comes with exists in 3D, in assets/three/exercises. */
fun has3D(exerciseId: String) = exerciseId.startsWith(STARTING)

/** The name of an exercise's files: its guide, its pictures and its place in the 3D page. */
internal fun fileName(exerciseId: String) = exerciseId.removePrefix(STARTING)

/** Credit the model's licence (CC BY 4.0) asks for. */
const val BODY_CREDIT = "3D body: human-muscle-rig © 2026 Robin Neubauer, adapted from BodyParts3D © The Database Center for Life Science. Both CC BY 4.0. Skin and fibres added, recoloured and posed for this app."

private const val HOME = "https://film.invalid/"

/** Somewhere on screen that wants the 3D body. [shown] once the body stands in it, doing [exercise]. */
internal class Place {
    var box: FrameLayout? = null
    var exercise = ""
    var small = false
    var by: Look? = null
    var shown by mutableStateOf(false)
}

/**
 * The one 3D page of the app. It goes to whichever film opened last and back to the one before when that closes, so the body
 * is loaded once instead of for every film. The page and the model are files inside the app; nothing comes from the internet.
 */
internal class Stage(private val context: Context) {
    /** False when this phone can't show it. The pictures stay in its place then. */
    var works by mutableStateOf(true)
        private set
    private val places = ArrayList<Place>()
    private var web: WebView? = null
    private var loaded = false
    private var asked = 0
    private var lost = 0

    fun show(place: Place, exercise: String, small: Boolean, by: Look) {
        if (place in places && place.exercise == exercise && place.small == small && place.by == by) return
        place.exercise = exercise
        place.small = small
        place.by = by
        if (place !in places) places += place
        play()
    }

    fun leave(place: Place) {
        places -= place
        place.shown = false
        if (web?.parent === place.box) place.box?.removeAllViews()
        place.box = null
        play()
    }

    /** Turns the body by a finger that moved [x] dp. */
    fun turn(place: Place, x: Float) {
        if (place.shown) web?.evaluateJavascript("stage.turn($x)", null)
    }

    fun close() {
        web?.destroy()
        web = null
        loaded = false
    }

    private fun play() {
        val place = places.lastOrNull() ?: return web?.onPause() ?: Unit
        val box = place.box
        if (!works || box == null) return
        val page = web ?: page().also { web = it }
        page.onResume()
        val by = place.by ?: return
        page.setBackgroundColor(by.ground.toArgb())
        places.forEach { it.shown = false }
        if (page.parent !== box) {
            (page.parent as? ViewGroup)?.removeView(page)
            box.addView(page, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        // In a small film the app itself follows the finger, so the list around it can still scroll.
        page.importantForAccessibility = if (place.small) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        if (!loaded) return
        val turn = ++asked
        box.doOnLayout {
            val dp = it.resources.displayMetrics.density
            if (turn == asked) web?.evaluateJavascript("stage.show('${fileName(place.exercise)}', ${place.small}, ${it.width / dp}, ${it.height / dp}, $turn, ${by.light})", null)
        }
    }

    /** The page tells how far it is through its title. */
    private fun heard(title: String) {
        if (title == "loaded") { loaded = true; play() }
        if (title == "shown $asked") places.lastOrNull()?.shown = true
    }

    private fun fail(why: String) {
        Log.w("Film3D", why)
        works = false
        places.forEach { it.shown = false }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun page() = object : WebView(context) {
        /** Android 15 and newer. A web page asks for 60 pictures a second by itself. The phone's screen can show 120, and then a turning body looks much calmer. */
        @RequiresApi(35)
        override fun setRequestedFrameRate(frameRate: Float) = super.setRequestedFrameRate(REQUESTED_FRAME_RATE_CATEGORY_HIGH)
    }.apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true // remembers which look was chosen
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        if (Build.VERSION.SDK_INT >= 35) requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        // On the guide, turning the body must not scroll the page or close the sheet.
        setOnTouchListener { view, event -> if (event.actionMasked == MotionEvent.ACTION_DOWN) view.parent.requestDisallowInterceptTouchEvent(true); false }
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val path = request.url.path.orEmpty().trimStart('/')
                val type = when (path.substringAfterLast('.')) { "html" -> "text/html"; "js" -> "text/javascript"; "json" -> "application/json"; "ttf" -> "font/ttf"; else -> "application/octet-stream" }
                return try {
                    // The page uses the same font and guide files as the rest of the app.
                    WebResourceResponse(type, "utf-8", if (path == "archivo.ttf") context.resources.openRawResource(R.font.archivo) else context.assets.open(if (path.startsWith("guide/")) path else "three/$path"))
                } catch (_: IOException) {
                    WebResourceResponse("text/plain", "utf-8", 404, "Not found", emptyMap(), null)
                }
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            // The page runs in its own process, which Android may stop to save memory. Then a new one is started, a few times at most.
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                (view.parent as? ViewGroup)?.removeView(view)
                close()
                if (++lost > 3) fail("The 3D page keeps stopping") else play()
                return true
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView, title: String?) = heard(title.orEmpty())
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                Log.d("Film3D", "${message.message()} (${message.sourceId().substringAfterLast('/')}:${message.lineNumber()})")
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) fail(message.message())
                return true
            }
        }
        loadUrl("${HOME}index.html?app")
    }
}

internal val LocalStage = staticCompositionLocalOf<Stage> { error("No stage") }

@Composable
internal fun WithStage(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val stage = remember { Stage(context) }
    DisposableEffect(stage) { onDispose { stage.close() } }
    CompositionLocalProvider(LocalStage provides stage, content = content)
}

/** The exercise as a moving body over its picture, which shows until the body is ready and stays if it never is. [small] films turn sideways only and take a tap; large ones are handled by the page. */
@Composable
internal fun Film3D(exerciseId: String, small: Boolean, modifier: Modifier = Modifier, flies: String? = null, onTap: (() -> Unit)? = null) {
    val stage = LocalStage.current
    val place = remember { Place() }
    val seen by animateFloatAsState(if (place.shown) 1f else 0f, tween(if (place.shown) 320 else 160), label = "body")
    // The guide shows the whole machine, unlike the picture, so there the picture only comes if the body is slow to appear.
    var waited by remember { mutableStateOf(small || !stage.works) }
    LaunchedEffect(Unit) { delay(700); waited = true }
    val by = look
    Box(modifier.background(by.ground)) {
        if (waited) FilmPicture(exerciseId, Modifier.flies(flies).then(if (flies != null && flying()) Modifier.melts(by.ground) else Modifier).matchParentSize(), scale = if (small || !stage.works) ContentScale.Crop else ContentScale.Fit)
        if (stage.works) AndroidView(
            { FrameLayout(it).also { box -> place.box = box } }, Modifier.matchParentSize().graphicsLayer { alpha = seen },
            onRelease = { stage.leave(place) },
        ) { stage.show(place, exerciseId, small, by) }
        if (small) {
            val density = LocalDensity.current.density
            val drag = rememberDraggableState { stage.turn(place, it / density) }
            Box(Modifier.matchParentSize().draggable(drag, Orientation.Horizontal).then(if (onTap == null) Modifier else Modifier.clickable(null, null, onClickLabel = "How to do it", onClick = onTap)))
        }
    }
}
