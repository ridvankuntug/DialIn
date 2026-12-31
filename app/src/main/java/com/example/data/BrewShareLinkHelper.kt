package com.example.data

import android.net.Uri
import java.security.SecureRandom

object BrewShareLinkHelper {

    const val BREW_WEB_HOST = "ridvankuntug.github.io"
    const val BREW_WEB_PATH = "/DialIn/brew"
    const val BREW_WEB_BASE_URL = "https://$BREW_WEB_HOST$BREW_WEB_PATH"

    private const val SHARE_ID_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val SHARE_ID_LENGTH = 10
    private val SHARE_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,32}$")
    private val URL_WITH_ID_REGEX = Regex(
        """(?:https?://ridvankuntug\.github\.io/DialIn/brew|dialin://brew)\?[^\s]*\bid=([A-Za-z0-9_-]{6,32})(?:[&#\s]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val random = SecureRandom()

    fun generateShareId(): String = buildString(SHARE_ID_LENGTH) {
        repeat(SHARE_ID_LENGTH) {
            append(SHARE_ID_ALPHABET[random.nextInt(SHARE_ID_ALPHABET.length)])
        }
    }

    fun isValidShareId(raw: String): Boolean =
        SHARE_ID_REGEX.matches(raw.trim())

    fun buildShareUrl(shareId: String): String {
        val clean = shareId.trim()
        return "$BREW_WEB_BASE_URL?id=$clean"
    }

    fun extractShareIdFromUri(uri: Uri?): String? {
        uri ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()

        val isCustomScheme = scheme == "dialin" && host == "brew"
        val isHttpsLink = (scheme == "https" || scheme == "http") &&
            host == BREW_WEB_HOST.lowercase() &&
            path.startsWith(BREW_WEB_PATH, ignoreCase = true)

        if (!isCustomScheme && !isHttpsLink) return null
        val rawId = uri.getQueryParameter("id")?.trim() ?: return null
        return rawId.takeIf { isValidShareId(it) }
    }

    fun extractShareIdFromText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        URL_WITH_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim()?.let { id ->
            if (isValidShareId(id)) return id
        }
        return null
    }
}
