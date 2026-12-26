package com.personal.tracker

import com.personal.tracker.data.PastEntry
import com.personal.tracker.data.PastSession
import com.personal.tracker.data.WeightMeaning.BODYWEIGHT
import com.personal.tracker.data.WeightMeaning.PER_SIDE
import com.personal.tracker.data.WeightMeaning.STACK
import com.personal.tracker.data.WeightMeaning.TOTAL
import com.personal.tracker.domain.HowTo

/**
 * What the debug build starts with: an invented training log and one example of every setting, so that each screen has something
 * to show and the tests have something to count. The build to install, in src/friends, starts empty.
 */
object Edition {
    /** Told to the AI app with every plan request, until it is changed on the Plan page. */
    const val ABOUT = "My goal is to build muscle. I train push, pull and legs."

    /** Exercises a plan may never contain. */
    val offLimits: Regex? = Regex("behind.the.neck", RegexOption.IGNORE_CASE)
    const val OFF_LIMITS = "Behind-the-neck lifts are off limits in this sample."

    const val NO_SUNSCREEN = "No sunscreen selected. Wear it if you'll be in daylight."

    /** Added to the note about automatic copies, for an app that once saved them somewhere else. */
    const val OLDER_COPIES = ""

    /** How to use a hair solution. With a text here, the Skin tab gets a separate Hair done button. */
    val hair: HowTo? = null

    /** Sessions from before the app. All numbers are made up. */
    val log = listOf(
        PastSession("2026-12-14", "Pull", "A session without exercises"),
        PastSession(
            "2026-12-17", "Push", "",
            PastEntry("Incline bench press", TOTAL, "", 50.0 to 10, 50.0 to 9),
            PastEntry("Cable fly", PER_SIDE, "", 15.0 to 12, 15.0 to 10, 15.0 to 10),
            PastEntry("Seated chest press machine", PER_SIDE, "", 20.0 to 10, 20.0 to 8),
            PastEntry("Triceps pushdown", STACK, "Rope", 30.0 to 12, 30.0 to 10, 35.0 to 8, 35.0 to 8),
            PastEntry("Cable crunch", BODYWEIGHT, "", null to 15),
        ),
        PastSession(
            "2026-12-20", "Legs", "",
            PastEntry("Smith machine squat", PER_SIDE, "", 30.0 to 8, 30.0 to 8),
            PastEntry("Quad extension", STACK, "", 45.0 to 12, 50.0 to 10, 55.0 to 8),
            PastEntry("Seated hamstring curl", STACK, "", 30.0 to 12),
            PastEntry("Face pull", STACK, "", 25.0 to 15, 25.0 to 12, 30.0 to 10),
            PastEntry("Dumbbell Romanian deadlift", PER_SIDE, "", 15.0 to 10, 15.0 to 10),
            PastEntry("Lateral raise machine", STACK, "", 10.0 to 12, 10.0 to 10, 10.0 to 10),
            PastEntry("Cable crunch", STACK, "", 40.0 to 12),
        ),
        PastSession(
            "2026-12-22", "Pull", "",
            PastEntry("Smith machine deadlift", TOTAL, "", 60.0 to 8, 60.0 to 8, 60.0 to 8),
            PastEntry("Seated cable row", STACK, "", 40.0 to 10, 40.0 to 10, 45.0 to 8),
            PastEntry("Cable pulldown", STACK, "", 30.0 to 12, 30.0 to 12),
            PastEntry("Lat pulldown machine", STACK, "", 40.0 to 10, 40.0 to 9),
            PastEntry("Hammer curl", STACK, "Rope", 20.0 to 12, 20.0 to 10),
            PastEntry("Dumbbell curl", PER_SIDE, "", 10.0 to 10, 10.0 to 9, 10.0 to 8),
        ),
    )
}
