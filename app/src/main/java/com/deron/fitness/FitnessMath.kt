package com.deron.fitness

object FitnessMath {
    fun weeklyGoalProgress(completedSessions: Int, goal: Int = 5): Float {
        if (goal <= 0) return 0f
        return (completedSessions.coerceAtLeast(0).toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }

    fun trainingVolume(weightKg: Double, reps: Int, sets: Int): Double {
        if (weightKg <= 0.0 || reps <= 0 || sets <= 0) return 0.0
        return weightKg * reps.toDouble() * sets.toDouble()
    }
}
