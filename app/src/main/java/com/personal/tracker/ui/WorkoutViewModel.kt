package com.personal.tracker.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.tracker.TrackerApplication
import com.personal.tracker.data.Exercise
import com.personal.tracker.data.ExerciseInWorkout
import com.personal.tracker.data.Home
import com.personal.tracker.data.OpenWorkout
import com.personal.tracker.data.SetType
import com.personal.tracker.data.TrackerRepository
import com.personal.tracker.domain.SetDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WorkoutUi {
    data object Loading : WorkoutUi
    data class Choose(val home: Home) : WorkoutUi
    data class Active(val workout: OpenWorkout) : WorkoutUi
}

class WorkoutViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as TrackerApplication).repository
    val timer = (app as TrackerApplication).restTimer

    val ui: StateFlow<WorkoutUi> = combine(repository.home, repository.openWorkout) { home, open ->
        when {
            open != null -> WorkoutUi.Active(open)
            home.days.isEmpty() -> WorkoutUi.Loading
            else -> WorkoutUi.Choose(home)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUi.Loading)

    val exercises: StateFlow<List<Exercise>> =
        repository.exercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val drafts = (app as TrackerApplication).drafts
    private var lastLogAt = 0L

    fun edit(block: suspend TrackerRepository.() -> Unit) {
        viewModelScope.launch { repository.block() }
    }

    fun setDraft(id: String, draft: SetDraft) = drafts.update { it + (id to draft) }

    fun log(exercise: ExerciseInWorkout, draft: SetDraft, type: SetType) {
        // Ignore an accidental double tap, which would log the set twice.
        val now = SystemClock.elapsedRealtime()
        if (now - lastLogAt < 600) return
        lastLogAt = now
        viewModelScope.launch {
            repository.logSet(exercise.id, draft, type)
            // Numbers typed for the working set outlast a warm-up.
            if (type == SetType.WORKING) drafts.update { it - exercise.id }
            // A light set needs only a short breather.
            timer.start(exercise.row.item.target.restSeconds.let { if (type == SetType.WARM_UP) minOf(it, 60) else it })
        }
    }

    val history = repository.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val readings = repository.readings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val food = repository.food.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The workout whose finish page is open. */
    val finished = MutableStateFlow<String?>(null)

    fun finish(workoutId: String) {
        finished.value = workoutId
        timer.cancel()
        drafts.value = emptyMap()
        edit { finishWorkout(workoutId) }
    }
}
