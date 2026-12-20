package com.example

import com.example.data.InviteLinkHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteLinkHelperTest {

    @Test
    fun buildShareUrl_usesClickableHttpsUrl() {
        assertEquals(
            "https://ridvankuntug.github.io/DialIn/join?code=K7M4P2",
            InviteLinkHelper.buildShareUrl("k7m4p2")
        )
    }

    @Test
    fun extractCodeFromText_parsesHttpsCustomSchemeAndShareMessage() {
        assertEquals(
            "K7M4P2",
            InviteLinkHelper.extractCodeFromText("https://ridvankuntug.github.io/DialIn/join?code=K7M4P2")
        )
        assertEquals(
            "K7M4P2",
            InviteLinkHelper.extractCodeFromText("dialin://join?code=k7m4p2")
        )
        assertEquals(
            "K7M4P2",
            InviteLinkHelper.extractCodeFromText(
                "DialIn ortak kahve evimize katıl!\nDavet kodu: K7M4P2\nKatılım linki: https://ridvankuntug.github.io/DialIn/join?code=K7M4P2"
            )
        )
        assertNull(InviteLinkHelper.extractCodeFromText("Merhaba dünya"))
    }

    @Test
    fun sanitizeInviteInput_extractsCodeWhenLinkPasted() {
        assertEquals(
            "A9B3C4",
            InviteLinkHelper.sanitizeInviteInput("https://ridvankuntug.github.io/DialIn/join?code=a9b3c4")
        )
        assertEquals("ABC", InviteLinkHelper.sanitizeInviteInput("a-b c"))
    }
}
