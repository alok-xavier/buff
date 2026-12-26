package com.personal.tracker

import android.app.Application
import android.content.res.Configuration
import com.personal.tracker.backup.AutoCopy
import com.personal.tracker.data.SetType
import com.personal.tracker.data.SkinRepository
import com.personal.tracker.data.TrackerDatabase
import com.personal.tracker.data.TrackerRepository
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.timer.NextUp
import com.personal.tracker.timer.RestTimer
import com.personal.tracker.timer.nextUp
import com.personal.tracker.widget.keepWidgetsFresh
import com.personal.tracker.widget.widgetsFollowLook
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TrackerApplication : Application() {
    lateinit var database: TrackerDatabase
        private set
    lateinit var repository: TrackerRepository
        private set
    lateinit var skin: SkinRepository
        private set
    lateinit var restTimer: RestTimer
        private set

    lateinit var copies: AutoCopy
        private set

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Numbers changed on screen but not logged yet, by workout exercise id. */
    val drafts = MutableStateFlow<Map<String, SetDraft>>(emptyMap())
    private val logging = Mutex()

    override fun onCreate() {
        super.onCreate()
        database = TrackerDatabase.open(this)
        repository = TrackerRepository(database)
        skin = SkinRepository(database)
        restTimer = RestTimer(this)
        copies = AutoCopy(this, database)
        scope.launch {
            repository.loadStartingData()
            skin.loadStartingData()
            launch { keepCopies() }
            launch { combine(repository.openWorkout, drafts) { open, typed -> open?.nextUp(typed) }.distinctUntilChanged().collect(restTimer::showNext) }
            keepWidgetsFresh(this@TrackerApplication)
        }
    }

    /** Light and dark can change while the app is running, from its settings or the phone's. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { widgetsFollowLook(this@TrackerApplication) }
    }

    /** Logs a set from its notification, exactly as shown there. A second tap finds that set already logged and does nothing. */
    suspend fun log(next: NextUp) = logging.withLock {
        val exercise = repository.openWorkout.first()?.exercises?.find { it.id == next.id } ?: return@withLock
        if (exercise.workingSets.size + 1 != next.number) return@withLock
        repository.logSet(next.id, next.draft, SetType.WORKING)
        drafts.update { it - next.id }
        restTimer.start(exercise.row.item.target.restSeconds)
    }

    /** One copy on the first start of a day, which also covers skincare, and one after each finished workout. */
    private suspend fun keepCopies() {
        var first = true
        repository.history.map { past -> past.maxOfOrNull { it.workout.finishedAt ?: 0 } }.distinctUntilChanged().collect {
            if (!first || !copies.madeOn(LocalDate.now())) copies.write()
            first = false
        }
    }
}
