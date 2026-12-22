package com.luxe.companion.scale

import com.luxe.companion.TimerPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * A pretend scale for the test build: it plays the part of someone weighing what each step asks for, at the
 * real one's pace, so the whole experience can be seen with no scale in the house.
 */
class ScaleDemo(private val hub: ScaleHub, private val scope: CoroutineScope, private val phase: () -> TimerPhase) {
    private var job: Job? = null
    private var gross = 0.0

    fun stop() { job?.cancel(); job = null }

    fun start() {
        if (job != null) return
        job = scope.launch {
            var done: WeighTask? = null
            while (true) {
                val task = hub.shown?.task
                when {
                    phase() == TimerPhase.RUNNING && gross > 100 -> { gross += .35 + .12 * sin(gross); say(false) }
                    task == null || task == done -> say(true)
                    else -> {
                        // Time to read the step, then the thing goes on.
                        if (rest(if (task is WeighTask.Dose) 22 else 14, task)) { play(task); done = task }
                    }
                }
            }
        }
    }

    private suspend fun play(task: WeighTask) {
        when (task) {
            WeighTask.EmptyPortafilter -> { ramp(512.4, 4); rest(14, task); ramp(0.0, 2) }
            is WeighTask.Dose -> { ramp((task.emptyG ?: 0.0) + (task.nominalG ?: 18.0) - .1, 5); rest(14, task); ramp(0.0, 2) }
            WeighTask.Cup -> ramp(214.0, 4) // stays there, under the spouts
            is WeighTask.Yield -> { ramp((task.cupG ?: 0.0) + 34.2, 4); rest(14, task) }
            is WeighTask.Fill -> {
                ramp(0.0, 1)
                ramp(280.0, 3); rest(5, task)
                ramp(280.0 + task.targetG, (task.targetG / 4).toInt().coerceIn(8, 40)); rest(12, task); ramp(0.0, 2)
            }
        }
    }

    private suspend fun ramp(to: Double, readings: Int) {
        val from = gross
        for (i in 1..readings) { gross = from + (to - from) * i / readings; say(false) }
    }

    /** False if the step changed meanwhile. */
    private suspend fun rest(readings: Int, task: WeighTask): Boolean {
        repeat(readings) { say(true); if (hub.shown?.task != task) return false }
        return true
    }

    private suspend fun say(still: Boolean) {
        delay(225)
        hub.read(Math.round(gross * 10) / 10.0, still)
    }
}
