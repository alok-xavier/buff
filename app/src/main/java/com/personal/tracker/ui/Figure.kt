package com.personal.tracker.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.tracker.data.Exercise
import com.personal.tracker.data.Trains
import com.personal.tracker.guide.Guide
import com.personal.tracker.guide.Guides
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every exercise by id, so films and thumbnails can show what an own exercise trains. */
internal val LocalExercises = compositionLocalOf<Map<String, Exercise>> { emptyMap() }

internal val Exercise.isOwn get() = !has3D(id)

@Composable
fun rememberGuide(exerciseId: String): Guide? {
    val context = LocalContext.current
    return produceState(Guides.cached(exerciseId), exerciseId) {
        value = Guides.cached(exerciseId) ?: withContext(Dispatchers.IO) { Guides.load(context, exerciseId) }
    }.value
}

private val large = LruCache<String, ImageBitmap>(4)
private val small = LruCache<String, ImageBitmap>(30)

/** Reads a picture made by design/three/pictures.js. */
private fun read(context: Context, light: Boolean, name: String) = try {
    context.assets.open("${if (light) "film-day" else "film"}/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
} catch (_: IOException) {
    null
}

/** The 3D body photographed at the end of the lift: at [inList] size for lists, or as large as a film. */
@Composable
internal fun FilmPicture(exerciseId: String, modifier: Modifier = Modifier, inList: Boolean = false, scale: ContentScale = ContentScale.Crop) {
    val context = LocalContext.current
    val cache = if (inList) small else large
    // The last picture stays until the next one is read, so there is no dark gap between them.
    val light = look.light
    val key = if (light) "day $exerciseId" else exerciseId
    var picture by remember(light) { mutableStateOf(cache[key]) }
    LaunchedEffect(key) {
        picture = cache[key] ?: withContext(Dispatchers.IO) { read(context, light, fileName(exerciseId) + if (inList) "-small" else "") }?.also { cache.put(key, it) }
    }
    if (inList) Box(modifier.background(look.ground)) { picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = scale) } }
    else Crossfade(picture, modifier.background(look.ground), tween(260), label = "film") { shown -> shown?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = scale) } }
}

/** The body doing the exercise, standing on the page itself: the film has no edges. A finger turns it, a tap opens the guide. */
@Composable
fun WideFilm(exerciseId: String, height: Dp, modifier: Modifier = Modifier, flies: String? = null, corner: @Composable BoxScope.() -> Unit = {}, onGuide: () -> Unit) {
    val guide = rememberGuide(exerciseId)
    val own = LocalExercises.current[exerciseId]?.takeIf { it.isOwn }
    val ground = look.ground
    Box(modifier.fillMaxWidth().height(height).clipToBounds().background(ground)) {
        if (own == null) Film3D(exerciseId, small = true, Modifier.matchParentSize(), flies, onGuide)
        else OwnFilm(own.trains, Modifier.flies(flies).matchParentSize().clickable(onClickLabel = "Its muscles", onClick = onGuide).padding(vertical = 8.dp))
        Box(Modifier.matchParentSize().melts(ground))
        val words = if (flies == null) Modifier else Modifier.overFlight()
        val muscles = guide?.primary ?: own?.trains?.main.orEmpty()
        if (muscles.isNotEmpty()) Column(words.align(Alignment.BottomStart).padding(Edge, 8.dp), Arrangement.spacedBy(3.dp)) {
            muscles.forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(look.working, CircleShape))
                    Text(it, Modifier.padding(start = 7.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (guide != null || own != null) PillButton(if (own == null) "How to" else if (muscles.isEmpty()) "Choose its muscles" else "Muscles", words.align(Alignment.BottomEnd).padding(Edge, 6.dp).height(38.dp), onClick = onGuide)
        corner()
    }
}

/** The floor and the top of a machine fade into the page. */
internal fun Modifier.melts(ground: Color) = drawWithContent {
    drawContent()
    val h = 34.dp.toPx()
    val clear = ground.copy(alpha = 0f)
    drawRect(Brush.verticalGradient(listOf(ground, clear), 0f, h), size = Size(size.width, h))
    drawRect(Brush.verticalGradient(listOf(clear, ground), size.height - h * 1.6f, size.height), Offset(0f, size.height - h * 1.6f), Size(size.width, h * 1.6f))
}

/** The body with an own exercise's muscles lit, standing where the others have their film. */
@Composable
internal fun OwnFilm(trains: Trains, modifier: Modifier) =
    Bodies(trains.main.associateWith { .9f }, modifier, helping = trains.helpers, description = "Works ${trains.main.joinToString()}")

/** Small still for lists. Own exercises show their muscles, or their first letter until those are chosen. */
@Composable
fun Thumbnail(exerciseId: String, name: String, modifier: Modifier = Modifier.size(78.dp, 65.dp)) {
    Box(modifier.clip(MaterialTheme.shapes.extraSmall).background(look.ground), Alignment.Center) {
        if (has3D(exerciseId)) FilmPicture(exerciseId, Modifier.fillMaxSize(), inList = true)
        else LocalExercises.current[exerciseId]?.trains?.takeIf { it.main.isNotEmpty() }?.let { OwnFilm(it, Modifier.fillMaxSize()) } ?: Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.outline)
    }
}
