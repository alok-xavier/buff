package com.personal.tracker

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.data.TrackerDatabase
import com.personal.tracker.data.TrackerRepository
import com.personal.tracker.data.Trains
import com.personal.tracker.guide.BodyPictures
import com.personal.tracker.guide.Guides
import com.personal.tracker.ui.BODY_HEIGHT
import com.personal.tracker.ui.BODY_WIDTH
import com.personal.tracker.ui.fileName
import com.personal.tracker.ui.has3D
import com.personal.tracker.ui.trains
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everyStartingExerciseHasAGuideAndPictures() = runBlocking {
        val db = TrackerDatabase.inMemory(context)
        val repo = TrackerRepository(db)
        repo.loadStartingData()
        val exercises = repo.exercises.first()
        assertEquals(22, exercises.size)
        for (exercise in exercises) {
            val guide = Guides.load(context, exercise.id)
            assertNotNull(exercise.name, guide)
            assertEquals(exercise.name, guide!!.name)
            assertTrue(exercise.name, guide.primary.isNotEmpty() && guide.setup.size >= 2 && guide.cues.size in 3..5 && guide.avoid.isNotEmpty() && guide.stop.isNotEmpty())
            assertTrue("${exercise.name} has a short cue", guide.think.length in 10..62 && guide.feel.isNotEmpty() && guide.breathe.isNotEmpty())
            assertTrue("${exercise.name} has something extra", (guide.tips.isNotEmpty() || guide.elsewhere != null) && guide.tips.all { it.isNotEmpty() })
            assertFalse("${exercise.name} names no forum", context.assets.open("guide/${fileName(exercise.id)}.json").bufferedReader().readText().contains("reddit", ignoreCase = true))
            for (light in listOf(false, true)) for ((end, width, height) in listOf(Triple("", 1920, 960), Triple("-small", 660, 550))) {
                val name = "${if (light) "film-day" else "film"}/${fileName(exercise.id)}$end"
                val picture = context.assets.open("$name.webp").use { BitmapFactory.decodeStream(it) }
                assertEquals(name, width to height, picture.width to picture.height)
                // The working muscles are coloured, so an empty picture or one from the other look can't slip in.
                val lit = IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
                    .count { if (light) Color.blue(it) > 140 && Color.blue(it) > Color.red(it) + 70 else Color.red(it) > 170 && Color.red(it) > Color.blue(it) + 60 }
                assertTrue("$name shows working muscles: $lit", lit > width * height / 4000)
            }
        }
        val own = repo.createExercise("My own")
        assertNull(Guides.load(context, own))
        db.close()
    }

    @Test fun everyStartingExerciseIsIn3D() = runBlocking {
        val db = TrackerDatabase.inMemory(context)
        val repo = TrackerRepository(db).apply { loadStartingData() }
        val drawn = context.assets.list("three/exercises")!!.flatMap { file -> Regex("^ {2}'([a-z-]+)': \\{", RegexOption.MULTILINE).findAll(context.assets.open("three/exercises/$file").bufferedReader().readText()).map { it.groupValues[1] } }
        assertEquals(repo.exercises.first().map { it.id.removePrefix("start-ex-") }.sorted(), drawn.sorted())
        assertFalse(has3D(repo.createExercise("My own")))
        db.close()
    }

    @Test fun bodyMapKnowsEveryStartingExerciseAndAnswersTaps() = runBlocking {
        val db = TrackerDatabase.inMemory(context)
        val repo = TrackerRepository(db).apply { loadStartingData() }
        val body = Guides.bodyMap(context)
        for (exercise in repo.exercises.first()) {
            val guide = Guides.load(context, exercise.id)!!
            assertEquals(exercise.name, guide.primary to guide.secondary, body.exercises[exercise.id])
            assertTrue(exercise.name, body.muscles.containsAll(guide.primary + guide.secondary))
        }
        val own = repo.exercises.first().first().copy(id = "mine", trains = Trains(listOf("Chest"), listOf("Triceps")))
        assertEquals(listOf("Chest") to listOf("Triceps"), body.trains("mine", mapOf("mine" to own)))
        assertNull(body.trains("mine", mapOf("mine" to own.copy(trains = Trains()))))
        db.close()
    }

    @Test fun bodyPicturesLightEveryMuscleWhereItIsTapped() = listOf(false, true).forEach { light ->
        val body = BodyPictures.load(context, small = false, light)
        val small = BodyPictures.load(context, small = true, light)
        assertEquals(light to light, body.light to small.light)
        // The body stands on the page without an edge around it.
        val corner = body.base.asAndroidBitmap().getPixel(3, 3)
        val page = lookFor(light).ground.toArgb()
        assertTrue("the picture has the colour of the page", listOf(Color.red(corner) - Color.red(page), Color.green(corner) - Color.green(page), Color.blue(corner) - Color.blue(page)).all { it in -3..3 })
        assertEquals(BODY_WIDTH.toInt() to BODY_HEIGHT.toInt(), body.width to body.height)
        assertEquals(body.width to body.height, body.base.width to body.base.height)
        assertEquals(body.width / 2, small.base.width)
        for (muscle in Guides.bodyMap(context).muscles) {
            val patch = body.lit.getValue(muscle).maxBy { it.image.width * it.image.height }
            assertTrue(muscle, patch.x + patch.image.width <= body.width && patch.y + patch.image.height <= body.height)
            val line = body.outline(muscle, Color.WHITE).asAndroidBitmap()
            val row = IntArray(body.width)
            val drawn = (0 until body.height).sumOf { y -> line.getPixels(row, 0, body.width, 0, y, body.width, 1); row.count { it ushr 24 > 128 } }
            assertTrue("$muscle has an outline: $drawn", drawn > 200)
        }
        assertEquals("Chest", body.muscleAt(210f, 240f))
        assertEquals("Glutes", body.muscleAt(780f, 450f))
        assertNull(body.muscleAt(544f, 20f))
    }
}
