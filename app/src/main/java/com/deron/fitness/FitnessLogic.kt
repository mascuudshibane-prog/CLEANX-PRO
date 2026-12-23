package com.deron.fitness

data class MacroTotals(val calories: Int, val protein: Int, val carbs: Int, val fat: Int)

fun totalMacros(meals: List<Meal>): MacroTotals = MacroTotals(
    calories = meals.sumOf { it.calories.coerceAtLeast(0) },
    protein = meals.sumOf { it.protein.coerceAtLeast(0) },
    carbs = meals.sumOf { it.carbs.coerceAtLeast(0) },
    fat = meals.sumOf { it.fat.coerceAtLeast(0) }
)

fun elapsedMinutes(seconds: Int): Int = ((seconds.coerceAtLeast(0) + 59) / 60).coerceAtLeast(1)

fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs)
    else "%02d:%02d".format(minutes, secs)
}
