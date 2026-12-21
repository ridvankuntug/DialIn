package com.example

import com.example.data.HouseholdStatsCalculator
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class DialInExtrasUnitTest {

    @Test
    fun calculate_computesWeeklyMonthlyTotalsLeaderboardAndTopBean() {
        val now = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L

        val beanA = Bean(id = "b1", name = "Ethiopia", initialWeightG = 250.0, remainingWeightG = 180.0)
        val beanB = Bean(id = "b2", name = "Colombia", initialWeightG = 250.0, remainingWeightG = 0.0)

        val logs = listOf(
            BrewLog(
                id = "l1",
                userId = "u1",
                brewerName = "Ali",
                beanId = "b1",
                doseG = 18.0,
                rating = 5,
                createdAt = Timestamp(Date(now - 2 * dayMs))
            ),
            BrewLog(
                id = "l2",
                userId = "u1",
                brewerName = "Ali",
                beanId = "b1",
                doseG = 18.0,
                rating = 5,
                createdAt = Timestamp(Date(now - 10 * dayMs))
            ),
            BrewLog(
                id = "l3",
                userId = "u2",
                brewerName = "Ayse",
                beanId = "b2",
                doseG = 20.0,
                rating = 3,
                createdAt = Timestamp(Date(now - 45 * dayMs))
            )
        )

        val stats = HouseholdStatsCalculator.calculate(logs, listOf(beanA, beanB), now)

        assertEquals(3, stats.totalBrews)
        assertEquals(56.0, stats.totalDoseG, 0.01)
        assertEquals(1, stats.weeklyBrews)
        assertEquals(18.0, stats.weeklyDoseG, 0.01)
        assertEquals(2, stats.monthlyBrews)
        assertEquals(36.0, stats.monthlyDoseG, 0.01)
        assertEquals("Ethiopia", stats.topBeanName)
        assertEquals(5.0, stats.topBeanAvgRating, 0.01)

        assertEquals(2, stats.memberStats.size)
        assertEquals("Ali", stats.memberStats.first().displayName)
        assertEquals(2, stats.memberStats.first().brewCount)

        // Only non-empty beanA should appear in beanRunouts
        assertEquals(1, stats.beanRunouts.size)
        val runout = stats.beanRunouts.first()
        assertEquals("b1", runout.beanId)
        assertNotNull(runout.estimatedDaysLeft)
        assertTrue(runout.estimatedDaysLeft!! > 0)
    }

    @Test
    fun estimateDaysLeft_returnsZeroForEmptyAndNullWithoutLogs() {
        val now = 1_750_000_000_000L
        val emptyBean = Bean(id = "empty", name = "Done", remainingWeightG = 0.0)
        val freshBean = Bean(id = "fresh", name = "Fresh", remainingWeightG = 250.0)

        assertEquals(0, HouseholdStatsCalculator.estimateDaysLeftForBean(emptyBean, emptyList(), now))
        assertNull(HouseholdStatsCalculator.estimateDaysLeftForBean(freshBean, emptyList(), now))
    }

    @Test
    fun brewStation_zeroThresholdDisablesMaintenanceAlert() {
        val v60AllOff = BrewStation(
            id = "s1",
            name = "V60",
            shotCount = 500,
            maintenanceThreshold = 0,
            descalingCount = 500,
            descalingThreshold = 0,
            grinderCleanCount = 500,
            grinderCleanThreshold = 0
        )
        assertFalse(v60AllOff.needsGroupClean())
        assertFalse(v60AllOff.needsDescaling())
        assertFalse(v60AllOff.needsGrinderClean())
        assertFalse(v60AllOff.needsMaintenance())

        val v60GrinderOnly = v60AllOff.copy(grinderCleanCount = 100, grinderCleanThreshold = 100)
        assertFalse(v60GrinderOnly.needsGroupClean())
        assertFalse(v60GrinderOnly.needsDescaling())
        assertTrue(v60GrinderOnly.needsGrinderClean())
        assertTrue(v60GrinderOnly.needsMaintenance())
    }
}
