package com.personal.tracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Test builds only: starts a rest timer from the PC, to check it fires with the screen locked. */
class TestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        (context.applicationContext as TrackerApplication).restTimer.start(intent.getIntExtra("seconds", 10))
}
