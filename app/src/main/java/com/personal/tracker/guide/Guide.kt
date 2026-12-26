package com.personal.tracker.guide

import android.content.Context
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/** The muscles the app knows, and which ones each starting exercise trains: main ones, then helpers. */
class BodyMap(val muscles: List<String>, val exercises: Map<String, Pair<List<String>, List<String>>>)

data class Elsewhere(val where: String, val fix: String)

class Guide(
    val name: String,
    val primary: List<String>,
    val secondary: List<String>,
    val setup: List<String>,
    val cues: List<String>,
    val avoid: List<String>,
    val stop: String,
    /** One picture to hold in your head while lifting. */
    val think: String,
    val feel: String,
    val breathe: String,
    /** Extra things to try. */
    val tips: List<String>,
    /** What to change when the wrong muscle does the work. Null where that seldom happens. */
    val elsewhere: Elsewhere?,
    /** Loaded with plates on both sides, rather than a stack or dumbbells. */
    val plates: Boolean,
)

/** Reads the files written by design/build-guides.js. */
object Guides {
    private const val STARTING = "start-ex-"
    private val loaded = ConcurrentHashMap<String, Guide>()

    @Volatile private var body: BodyMap? = null

    fun bodyMap(context: Context): BodyMap = body ?: run {
        val json = JSONObject(context.assets.open("body.json").use { it.readBytes().decodeToString() })
        val exercises = json.getJSONObject("exercises")
        BodyMap(
            json.getJSONArray("muscles").list { getString(it) },
            exercises.keys().asSequence().associateWith { id -> exercises.getJSONArray(id).let { e -> e.getJSONArray(0).list { getString(it) } to e.getJSONArray(1).list { getString(it) } } },
        ).also { body = it }
    }

    fun cached(exerciseId: String): Guide? = loaded[exerciseId]

    /** Null for exercises the user added themselves: those have no guide. */
    fun load(context: Context, exerciseId: String): Guide? {
        if (!exerciseId.startsWith(STARTING)) return null
        return loaded[exerciseId] ?: try {
            val text = context.assets.open("guide/${exerciseId.removePrefix(STARTING)}.json").use { it.readBytes().decodeToString() }
            parse(JSONObject(text)).also { loaded[exerciseId] = it }
        } catch (_: FileNotFoundException) {
            null
        }
    }

    private fun parse(json: JSONObject): Guide {
        fun words(key: String) = json.getJSONArray(key).list { getString(it) }
        return Guide(json.getString("name"), words("primary"), words("secondary"), words("setup"), words("cues"), words("avoid"), json.getString("stop"), json.getString("think"), json.getString("feel"), json.getString("breathe"), words("tips"), json.optJSONObject("elsewhere")?.run { Elsewhere(getString("where"), getString("fix")) }, json.optBoolean("plates"))
    }

    private fun <T> JSONArray.list(read: JSONArray.(Int) -> T): List<T> = List(length()) { read(it) }
}
