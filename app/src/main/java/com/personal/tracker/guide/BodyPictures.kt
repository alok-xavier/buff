package com.personal.tracker.guide

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.hypot
import org.json.JSONObject

/** One muscle lit, cut out of the picture at [x], [y]. */
class Patch(val image: ImageBitmap, val x: Int, val y: Int)

/** The 3D body from the front and the back, with a lit cut-out for each muscle. Made by design/three/pictures.js. */
class BodyPictures private constructor(private val context: Context, val light: Boolean, val width: Int, val height: Int, /** How much smaller than that the pictures were read. */ val by: Int, private val muscles: List<String>, val base: ImageBitmap, val lit: Map<String, List<Patch>>) {
    /** For every point the number of the muscle there, or 0. */
    private val zones: ByteArray by lazy {
        val picture = context.assets.open("${folder(light)}/zones.png").use { BitmapFactory.decodeStream(it) }
        val row = IntArray(width)
        ByteArray(width * height).also { all -> for (y in 0 until height) { picture.getPixels(row, 0, width, 0, y, width, 1); for (x in 0 until width) all[y * width + x] = ((row[x] and 0xFF) / 16).toByte() } }
    }

    /** The muscle under a finger, or the nearest one within a fingertip. Counted in points of the picture. */
    fun muscleAt(x: Float, y: Float): String? {
        var best = 0
        var nearest = FINGERTIP + 1f
        for (j in (y.toInt() - FINGERTIP).coerceAtLeast(0)..(y.toInt() + FINGERTIP).coerceAtMost(height - 1)) for (i in (x.toInt() - FINGERTIP).coerceAtLeast(0)..(x.toInt() + FINGERTIP).coerceAtMost(width - 1)) {
            val zone = zones[j * width + i].toInt()
            if (zone == 0) continue
            val away = hypot(i - x, j - y)
            if (away < nearest) { nearest = away; best = zone }
        }
        return if (best == 0) null else muscles[best - 1]
    }

    /** A line around a muscle, to show which one was chosen. */
    fun outline(muscle: String, color: Int): ImageBitmap {
        val zone = (muscles.indexOf(muscle) + 1).toByte()
        val line = IntArray(width * height)
        for (y in LINE until height - LINE) for (x in LINE until width - LINE) {
            val at = y * width + x
            if (zones[at] != zone || (zones[at - 1] == zone && zones[at + 1] == zone && zones[at - width] == zone && zones[at + width] == zone)) continue
            for (j in -LINE..LINE) for (i in -LINE..LINE) {
                val strength = ((LINE + .4f - hypot(i.toFloat(), j.toFloat())).coerceIn(0f, 1f) * 255).toInt()
                val to = at + j * width + i
                if (strength > line[to] ushr 24) line[to] = (strength shl 24) or (color and 0xFFFFFF)
            }
        }
        return Bitmap.createBitmap(line, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    companion object {
        private const val FINGERTIP = 28
        private const val LINE = 2
        private val read = arrayOfNulls<BodyPictures>(2)

        private fun folder(light: Boolean) = if (light) "body-day" else "body"

        /** Only one of the light and the dark set is kept, because only one is in use at a time. */
        fun cached(small: Boolean, light: Boolean) = read[if (small) 1 else 0]?.takeIf { it.light == light }

        /** [small] ones are half as wide, for lists and widgets. */
        @Synchronized
        fun load(context: Context, small: Boolean, light: Boolean): BodyPictures = cached(small, light) ?: run {
            val index = JSONObject(context.assets.open("${folder(light)}/index.json").use { it.readBytes().decodeToString() })
            val by = if (small) 2 else 1
            fun picture(name: String) = context.assets.open("${folder(light)}/$name.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = by }) }!!.asImageBitmap()
            val names = index.getJSONArray("muscles").let { all -> List(all.length()) { all.getString(it) } }
            val layers = index.getJSONObject("layers")
            BodyPictures(
                context.applicationContext, light, index.getInt("width"), index.getInt("height"), by, names, picture("base"),
                names.associateWith { name -> layers.getJSONArray(name).let { all -> List(all.length()) { all.getJSONArray(it) } }.map { Patch(picture(it.getString(0)), it.getInt(1), it.getInt(2)) } },
            ).also { read[if (small) 1 else 0] = it }
        }
    }
}
