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

    @Test
    fun ratioLock_calculatesBidirectionalDoseAndYieldWithBounds() {
        // Filter 1:16 -> increasing water to 320g updates dose to 20g
        assertEquals(20.0, com.example.data.DialInEngine.calculateLockedDose(320.0, 16.0), 0.001)
        assertEquals(14.38, com.example.data.DialInEngine.calculateLockedDose(230.0, 16.0), 0.001)
        // Espresso 1:2 -> updating yield to 39g updates dose to 19.5g
        assertEquals(19.5, com.example.data.DialInEngine.calculateLockedDose(39.0, 2.0), 0.001)
        // Dose -> Yield direction
        assertEquals(320.0, com.example.data.DialInEngine.calculateLockedYield(20.0, 16.0), 0.001)
        // Clamping & zero-ratio guard
        assertEquals(0.5, com.example.data.DialInEngine.calculateLockedDose(1.0, 16.0), 0.001)
        assertEquals(200.0, com.example.data.DialInEngine.calculateLockedDose(3000.0, 2.0), 0.001)
        assertEquals(18.0, com.example.data.DialInEngine.calculateLockedDose(40.0, 0.0, fallbackDoseG = 18.0), 0.001)
    }

    @Test
    fun calculateExtractionYield_handlesValidAndEdgeInputs() {
        val eyFilter = com.example.data.DialInEngine.calculateExtractionYield(15.0, 240.0, 1.35)
        assertNotNull(eyFilter)
        assertEquals(21.6, eyFilter!!, 0.05)

        val eyEspresso = com.example.data.DialInEngine.calculateExtractionYield(18.0, 36.0, 9.8)
        assertNotNull(eyEspresso)
        assertEquals(19.6, eyEspresso!!, 0.05)

        assertNull(com.example.data.DialInEngine.calculateExtractionYield(15.0, 240.0, null))
        assertNull(com.example.data.DialInEngine.calculateExtractionYield(0.0, 240.0, 1.35))
        assertNull(com.example.data.DialInEngine.calculateExtractionYield(15.0, 0.0, 1.35))
        assertNull(com.example.data.DialInEngine.calculateExtractionYield(15.0, 240.0, -1.0))
        assertNull(com.example.data.DialInEngine.calculateExtractionYield(15.0, 240.0, 26.0))
    }

    @Test
    fun extractSuggestedGrindSetting_parsesRangesDecimalsAndRejectsInvalidText() {
        assertEquals(34.0, com.example.data.DialInEngine.extractSuggestedGrindSetting("31-37 click")!!, 0.01)
        assertEquals(34.0, com.example.data.DialInEngine.extractSuggestedGrindSetting("around 31–37 clicks")!!, 0.01)
        assertEquals(2.5, com.example.data.DialInEngine.extractSuggestedGrindSetting("2,5 step")!!, 0.01)
        assertEquals(650.0, com.example.data.DialInEngine.extractSuggestedGrindSetting("650 micron")!!, 0.01)
        assertEquals(5000.0, com.example.data.DialInEngine.extractSuggestedGrindSetting("9999 micron")!!, 0.01)
        assertNull(com.example.data.DialInEngine.extractSuggestedGrindSetting("medium-fine like table salt"))
        assertNull(com.example.data.DialInEngine.extractSuggestedGrindSetting(""))
    }

    @Test
    fun resolveStationIdForBean_prefersLinkedStationThenMethodMatch() {
        val espresso1 = BrewStation(id = "s_esp_1", name = "Espresso 1", method = "ESPRESSO")
        val espresso2 = BrewStation(id = "s_esp_2", name = "Espresso 2", method = "ESPRESSO")
        val filter1 = BrewStation(id = "s_flt_1", name = "V60", method = "FILTER")
        val stations = listOf(espresso1, espresso2, filter1)

        // Linked station takes priority even if another station is active
        val linkedBean = Bean(id = "b1", name = "House Esp", method = "ESPRESSO", stationId = "s_esp_2")
        assertEquals(
            "s_esp_2",
            com.example.ui.viewmodel.DialInViewModel.resolveStationIdForBean(linkedBean, "s_esp_1", stations)
        )

        // Unlinked bean keeps active station when methods match
        val unlinkedEspresso = Bean(id = "b2", name = "Guest Esp", method = "ESPRESSO", stationId = null)
        assertEquals(
            "s_esp_2",
            com.example.ui.viewmodel.DialInViewModel.resolveStationIdForBean(unlinkedEspresso, "s_esp_2", stations)
        )

        // Unlinked filter bean switches away from espresso station to matching filter station
        val filterBean = Bean(id = "b3", name = "Kenya", method = "FILTER", stationId = null)
        assertEquals(
            "s_flt_1",
            com.example.ui.viewmodel.DialInViewModel.resolveStationIdForBean(filterBean, "s_esp_1", stations)
        )

        // Falls back to current active station if no station matches the bean's method
        assertEquals(
            "s_esp_1",
            com.example.ui.viewmodel.DialInViewModel.resolveStationIdForBean(filterBean, "s_esp_1", listOf(espresso1))
        )
    }

    @Test
    fun coreTastingNotes_completeOrderedListAndNormalizesBodyAndExtractionTerms() {
        val entries = com.example.data.model.TastingNote.entries
        val ordered = com.example.data.model.TastingNote.orderedList()
        assertEquals(entries.toSet(), ordered.toSet())
        assertEquals(entries.size, ordered.size)
        assertEquals(entries.size, entries.map { it.key }.distinct().size)

        val normalizedTr = com.example.ai.AiJsonParsers.normalizeTastingNotes(
            listOf(
                "Gövdeli",
                "Kremamsı",
                "İpeksi",
                "Şurupsu",
                "Canlı Asidite",
                "Temiz Bitiş",
                "Uzun Bitiş",
                "Buruk",
                "Tuzlu",
                "Keskin",
                "Bulanık",
                "Sönük"
            )
        )
        assertEquals(
            listOf(
                "full_bodied",
                "creamy",
                "silky",
                "syrupy",
                "bright",
                "clean",
                "lingering",
                "astringent",
                "salty",
                "sharp",
                "muddy",
                "flat"
            ),
            normalizedTr
        )

        val normalizedEn = com.example.ai.AiJsonParsers.normalizeTastingNotes(
            listOf("Full-Bodied", "Bright Acidity", "Clean Finish", "Astringent", "Flat")
        )
        assertEquals(
            listOf("full_bodied", "bright", "clean", "astringent", "flat"),
            normalizedEn
        )
    }

    @Test
    fun latestLogForStation_andGrinderDialFraction_selectNewestPerStationAndClampRanges() {
        val now = 1_750_000_000_000L
        val older = BrewLog(id = "l1", stationId = "st_a", grindSetting = 11.5, createdAt = Timestamp(Date(now - 10_000L)))
        val newest = BrewLog(id = "l2", stationId = "st_a", grindSetting = 12.0, createdAt = Timestamp(Date(now)))
        val otherStation = BrewLog(id = "l3", stationId = "st_b", grindSetting = 28.0, createdAt = Timestamp(Date(now + 5_000L)))
        val noTimestamp = BrewLog(id = "l4", stationId = "st_a", grindSetting = 9.0, createdAt = null)

        val picked = com.example.data.DialInEngine.latestLogForStation("st_a", listOf(older, otherStation, noTimestamp, newest))
        assertEquals("l2", picked?.id)
        assertEquals(12.0, picked?.grindSetting ?: -1.0, 0.001)
        assertNull(com.example.data.DialInEngine.latestLogForStation("st_missing", listOf(older, otherStation)))
        assertNull(com.example.data.DialInEngine.latestLogForStation("", listOf(older)))

        // Dial fractions across units and bounds
        assertEquals(0.5f, com.example.data.DialInEngine.grinderDialFraction(30.0, com.example.data.model.GrindUnit.CLICK), 0.001f)
        assertEquals(0.5f, com.example.data.DialInEngine.grinderDialFraction(20.0, com.example.data.model.GrindUnit.STEP), 0.001f)
        assertEquals(0.5f, com.example.data.DialInEngine.grinderDialFraction(10.0, com.example.data.model.GrindUnit.NUMBER), 0.001f)
        assertEquals(0.5f, com.example.data.DialInEngine.grinderDialFraction(800.0, com.example.data.model.GrindUnit.MICRON), 0.001f)
        assertEquals(0f, com.example.data.DialInEngine.grinderDialFraction(0.0, com.example.data.model.GrindUnit.CLICK), 0.001f)
        assertEquals(1f, com.example.data.DialInEngine.grinderDialFraction(5000.0, com.example.data.model.GrindUnit.MICRON), 0.001f)
    }

    @Test
    fun latestLogForGrinder_andResolvedWith_syncAcrossStationsAndSupportLegacyLogs() {
        val now = 1_750_000_000_000L
        val sharedGrinder = com.example.data.model.Grinder(
            id = "gr_c40",
            name = "Comandante C40",
            grindUnit = "click",
            cleanCount = 42,
            cleanThreshold = 100,
            calibrationNote = "Red Clix off"
        )
        val v60Raw = BrewStation(id = "st_v60", name = "V60", method = "FILTER", grinderId = "gr_c40", grinderName = "Old Name", grinderCleanCount = 3)
        val chemexRaw = BrewStation(id = "st_chemex", name = "Chemex", method = "FILTER", grinderId = "gr_c40", grinderName = "Old Name", grinderCleanCount = 5)
        val legacyUnlinked = BrewStation(id = "st_esp", name = "Espresso", method = "ESPRESSO", grinderId = "", grinderName = "Niche", grindUnit = "number")

        val v60 = v60Raw.resolvedWith(sharedGrinder)
        val chemex = chemexRaw.resolvedWith(sharedGrinder)
        assertEquals("Comandante C40", v60.grinderName)
        assertEquals(42, v60.grinderCleanCount)
        assertEquals(42, chemex.grinderCleanCount)
        assertEquals("Red Clix off", chemex.grinderCalibrationNote)
        assertEquals("Niche", legacyUnlinked.resolvedWith(null).grinderName)

        val stations = listOf(v60, chemex, legacyUnlinked)
        val v60Old = BrewLog(id = "l_v60", stationId = "st_v60", grinderId = "gr_c40", grindSetting = 22.0, createdAt = Timestamp(Date(now - 20_000L)))
        val chemexLegacyLog = BrewLog(id = "l_chemex_legacy", stationId = "st_chemex", grinderId = "", grindSetting = 28.0, createdAt = Timestamp(Date(now)))
        val espLog = BrewLog(id = "l_esp", stationId = "st_esp", grinderId = "", grindSetting = 11.0, createdAt = Timestamp(Date(now + 10_000L)))
        val allLogs = listOf(v60Old, chemexLegacyLog, espLog)

        // Opening V60 reflects Chemex's newer brew (even when log.grinderId is blank legacy)
        val onV60 = com.example.data.DialInEngine.latestLogForStationOrGrinder(v60, stations, allLogs)
        assertEquals("l_chemex_legacy", onV60?.id)
        assertEquals(28.0, onV60?.grindSetting ?: -1.0, 0.001)

        // Unlinked legacy station ignores other stations' brews
        val onEsp = com.example.data.DialInEngine.latestLogForStationOrGrinder(legacyUnlinked, stations, allLogs)
        assertEquals("l_esp", onEsp?.id)
        assertEquals(11.0, onEsp?.grindSetting ?: -1.0, 0.001)

        // Grinder lookup matches strictly linked stations + explicit grinderId
        val onGrinder = com.example.data.DialInEngine.latestLogForGrinder("gr_c40", stations, allLogs)
        assertEquals("l_chemex_legacy", onGrinder?.id)
        assertNull(com.example.data.DialInEngine.latestLogForGrinder("gr_unknown", stations, allLogs))
    }
}


