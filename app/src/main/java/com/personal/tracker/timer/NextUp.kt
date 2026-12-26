package com.personal.tracker.timer

import com.personal.tracker.data.OpenWorkout
import com.personal.tracker.data.SetType
import com.personal.tracker.data.WeightMeaning
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.ui.text
import org.json.JSONObject

/**
 * The set after the one just logged, with the numbers the Log button on screen would use.
 */
data class NextUp(val id: String, val name: String, val number: Int, val of: Int, val draft: SetDraft, val meaning: WeightMeaning, val afterWarmUp: Boolean) {
    /** A first set needs the app: that's where the warm-ups, plates and seat height are. */
    val canLog get() = number > 1 && !afterWarmUp
    val text get() = if (afterWarmUp) "Warm-up done" else "Set $number of $of, ${draft.text(meaning)}"

    fun toJson(): String = JSONObject().put("id", id).put("name", name).put("number", number).put("of", of).put("kg", draft.weightKg ?: JSONObject.NULL)
        .put("reps", draft.reps).put("meaning", meaning.name).put("afterWarmUp", afterWarmUp).toString()

    companion object {
        fun fromJson(json: String) = JSONObject(json).run {
            NextUp(
                getString("id"), getString("name"), getInt("number"), getInt("of"), SetDraft(if (isNull("kg")) null else getDouble("kg"), getInt("reps")),
                WeightMeaning.valueOf(getString("meaning")), getBoolean("afterWarmUp"),
            )
        }
    }
}

/** Null once every exercise is done, or when nothing has been logged yet. [typed] holds numbers changed on screen but not logged. */
fun OpenWorkout.nextUp(typed: Map<String, SetDraft>): NextUp? {
    val latest = exercises.flatMap { it.sets }.maxByOrNull { it.stamps.createdAt } ?: return null
    val at = exercises.indexOfFirst { latest in it.sets }
    val next = exercises[at].takeIf { !it.isDone } ?: exercises.drop(at + 1).firstOrNull { !it.isDone } ?: exercises.firstOrNull { !it.isDone } ?: return null
    return NextUp(
        next.id, next.row.name, next.workingSets.size + 1, next.row.item.target.sets, typed[next.id] ?: next.draft, next.row.item.weightMeaning,
        afterWarmUp = latest.type == SetType.WARM_UP && next === exercises[at],
    )
}
