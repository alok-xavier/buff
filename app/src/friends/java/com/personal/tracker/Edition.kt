package com.personal.tracker

import com.personal.tracker.data.PastSession
import com.personal.tracker.domain.HowTo

/** The version to install: it starts without a log and without limits. See src/debug for what each of these can hold. */
object Edition {
    const val ABOUT = "My goal is to build muscle."
    val offLimits: Regex? = null
    const val OFF_LIMITS = ""
    const val NO_SUNSCREEN = "No sunscreen selected. Wear it if you'll be in daylight."
    const val OLDER_COPIES = ""
    val hair: HowTo? = null
    val log = emptyList<PastSession>()
}
