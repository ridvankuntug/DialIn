package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.BrewShareLinkHelper
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.SharedBrew
import com.example.ui.components.RecipeShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BrewShareLinkHelperTest {

    @Test
    fun generateShareId_andValidation_enforceFormatAndBounds() {
        val id = BrewShareLinkHelper.generateShareId()
        assertEquals(10, id.length)
        assertTrue(BrewShareLinkHelper.isValidShareId(id))

        assertTrue(BrewShareLinkHelper.isValidShareId("K7M4P2Q8X3"))
        assertTrue(BrewShareLinkHelper.isValidShareId("abc_123-XYZ"))
        assertFalse(BrewShareLinkHelper.isValidShareId("short"))
        assertFalse(BrewShareLinkHelper.isValidShareId("has space 123"))
        assertFalse(BrewShareLinkHelper.isValidShareId("bad/slash/id"))
    }

    @Test
    fun buildShareUrl_usesClickableHttpsUrl() {
        assertEquals(
            "https://ridvankuntug.github.io/DialIn/brew?id=K7M4P2Q8X3",
            BrewShareLinkHelper.buildShareUrl(" K7M4P2Q8X3 ")
        )
    }

    @Test
    fun extractShareIdFromUri_parsesHttpsAndCustomSchemeAndRejectsOthers() {
        assertEquals(
            "K7M4P2Q8X3",
            BrewShareLinkHelper.extractShareIdFromUri(
                Uri.parse("https://ridvankuntug.github.io/DialIn/brew?id=K7M4P2Q8X3")
            )
        )
        assertEquals(
            "K7M4P2Q8X3",
            BrewShareLinkHelper.extractShareIdFromUri(
                Uri.parse("dialin://brew?id=K7M4P2Q8X3")
            )
        )
        assertNull(
            BrewShareLinkHelper.extractShareIdFromUri(
                Uri.parse("https://ridvankuntug.github.io/DialIn/join?code=K7M4P2")
            )
        )
        assertNull(
            BrewShareLinkHelper.extractShareIdFromUri(
                Uri.parse("https://ridvankuntug.github.io/DialIn/brew?id=bad")
            )
        )
    }

    @Test
    fun extractShareIdFromText_extractsIdFromFullWhatsappShareBody() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bean = Bean(id = "b1", name = "Etiyopya", roaster = "Kavurucu A", method = "FILTER")
        val station = BrewStation(
            id = "s1",
            name = "V60",
            method = "FILTER",
            machineName = "V60 Seramik",
            grinderName = "Comandante C40",
            grindUnit = "click"
        )
        val log = BrewLog(
            id = "l1",
            doseG = 15.0,
            yieldG = 240.0,
            timeSeconds = 165,
            grindSetting = 24.0,
            waterTempC = 93.0,
            rating = 5
        )
        val shareUrl = BrewShareLinkHelper.buildShareUrl("R9N3Q5B7W2")
        val body = RecipeShareHelper.buildShareBody(context, bean, station, log, shareUrl)

        assertTrue(body.contains(shareUrl))
        assertEquals("R9N3Q5B7W2", BrewShareLinkHelper.extractShareIdFromText(body))
        assertEquals(
            "R9N3Q5B7W2",
            BrewShareLinkHelper.extractShareIdFromText("Check this brew: dialin://brew?id=R9N3Q5B7W2&src=wa")
        )
        assertNull(BrewShareLinkHelper.extractShareIdFromText("Just plain text without any link"))
    }

    @Test
    fun sharedBrewModel_computesMethodGrindUnitRatioAndEy() {
        val shared = SharedBrew(
            shareId = "K7M4P2Q8X3",
            method = "FILTER",
            grindUnit = "click",
            doseG = 15.0,
            yieldG = 240.0,
            tdsPercent = 1.35
        )
        assertEquals(BrewMethod.FILTER, shared.methodEnum())
        assertEquals(GrindUnit.CLICK, shared.grindUnitEnum())
        assertEquals(16.0, shared.ratio(), 0.001)
        val ey = shared.extractionYieldPercent()
        assertNotNull(ey)
        assertEquals(21.6, ey!!, 0.05)
    }
}
