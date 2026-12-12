package com.appbike.painel.ftms

import java.util.UUID

data class WorkoutStep(
    val id: String,
    val name: String,
    val durationSec: Int,
    val level: Int,
)

data class Workout(
    val id: String,
    val name: String,
    val steps: List<WorkoutStep>,
    val importance: String = "",
    val basis: String = "",
) {
    val totalSec: Int get() = steps.sumOf { it.durationSec.coerceAtLeast(0) }
}

class WorkoutEngine(val workout: Workout) {
    var stepIndex: Int = 0
        private set
    var elapsedInStepMs: Long = 0
        private set
    var running: Boolean = false
        private set
    var finished: Boolean = false
        private set

    val currentStep: WorkoutStep? get() = workout.steps.getOrNull(stepIndex)

    fun start() {
        if (workout.steps.isEmpty()) return
        stepIndex = 0
        elapsedInStepMs = 0
        running = true
        finished = false
    }

    fun pause() {
        if (!finished) running = false
    }

    fun resume() {
        if (!finished && currentStep != null) running = true
    }

    fun tick(deltaMs: Long): Boolean {
        if (!running || finished || deltaMs <= 0) return false
        var changed = false
        var left = deltaMs
        while (running && left > 0) {
            val step = currentStep ?: break
            val durationMs = step.durationSec.coerceAtLeast(1) * 1000L
            val room = durationMs - elapsedInStepMs
            if (left < room) {
                elapsedInStepMs += left
                left = 0
            } else {
                left -= room
                changed = true
                if (stepIndex >= workout.steps.lastIndex) {
                    running = false
                    finished = true
                    elapsedInStepMs = durationMs
                } else {
                    stepIndex += 1
                    elapsedInStepMs = 0
                }
            }
        }
        return changed
    }

    fun remainingInStepMs(): Long {
        val step = currentStep ?: return 0
        return (step.durationSec * 1000L - elapsedInStepMs).coerceAtLeast(0)
    }

    fun elapsedTotalMs(): Long {
        val done = workout.steps.take(stepIndex).sumOf { it.durationSec.coerceAtLeast(0) } * 1000L
        return done + elapsedInStepMs
    }
}

fun newId(): String = UUID.randomUUID().toString()
