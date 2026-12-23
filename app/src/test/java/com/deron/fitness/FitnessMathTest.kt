package com.deron.fitness

import org.junit.Assert.assertEquals
import org.junit.Test

class FitnessMathTest {
    @Test fun weeklyGoalProgressIsBounded() {
        assertEquals(0f, FitnessMath.weeklyGoalProgress(0), 0.001f)
        assertEquals(0.6f, FitnessMath.weeklyGoalProgress(3), 0.001f)
        assertEquals(1f, FitnessMath.weeklyGoalProgress(8), 0.001f)
    }

    @Test fun invalidWeeklyGoalReturnsZero() {
        assertEquals(0f, FitnessMath.weeklyGoalProgress(4, 0), 0.001f)
    }

    @Test fun trainingVolumeMultipliesWeightRepsAndSets() {
        assertEquals(1200.0, FitnessMath.trainingVolume(40.0, 10, 3), 0.001)
    }

    @Test fun invalidTrainingVolumeReturnsZero() {
        assertEquals(0.0, FitnessMath.trainingVolume(-5.0, 10, 3), 0.001)
    }
}
