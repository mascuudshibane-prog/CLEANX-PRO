package com.deron.fitness

import org.junit.Assert.assertEquals
import org.junit.Test

class FitnessLogicTest {
    @Test fun totalsAddAllMealMacros() {
        val result = totalMacros(listOf(Meal("Oats", 300, 12, 45, 8), Meal("Eggs", 150, 13, 1, 10)))
        assertEquals(450, result.calories)
        assertEquals(25, result.protein)
        assertEquals(46, result.carbs)
        assertEquals(18, result.fat)
    }

    @Test fun elapsedMinutesRoundsUpAndNeverReturnsZero() {
        assertEquals(1, elapsedMinutes(0))
        assertEquals(1, elapsedMinutes(1))
        assertEquals(2, elapsedMinutes(61))
        assertEquals(3, elapsedMinutes(180))
    }

    @Test fun timerFormatsHoursAndMinutes() {
        assertEquals("00:09", formatClock(9))
        assertEquals("01:05", formatClock(65))
        assertEquals("1:01:01", formatClock(3661))
    }
}
