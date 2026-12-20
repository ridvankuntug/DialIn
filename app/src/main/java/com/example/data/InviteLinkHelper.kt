package com.example.data

import android.net.Uri

object InviteLinkHelper {

    const val INVITE_WEB_HOST = "ridvankuntug.github.io"
    const val INVITE_WEB_PATH = "/DialIn/join"
    const val INVITE_WEB_BASE_URL = "https://$INVITE_WEB_HOST$INVITE_WEB_PATH"

    private val CODE_REGEX = Regex("^[A-Z0-9]{6}$")
    private val CODE_PARAM_REGEX = Regex("""(?:^|[?&\s])code=([A-Za-z0-9]{6})(?:$|[&#\s])""")
    private val STANDALONE_TOKEN_REGEX = Regex("""\b([A-Z0-9]{6})\b""")

    fun buildShareUrl(inviteCode: String): String {
        val clean = inviteCode.trim().uppercase()
        return "$INVITE_WEB_BASE_URL?code=$clean"
    }

    fun extractCodeFromUri(uri: Uri?): String? {
        uri ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()

        val isCustomScheme = scheme == "dialin" && host == "join"
        val isHttpsLink = (scheme == "https" || scheme == "http") &&
            host == INVITE_WEB_HOST.lowercase() &&
            path.startsWith(INVITE_WEB_PATH, ignoreCase = true)

        if (!isCustomScheme && !isHttpsLink) return null
        val code = uri.getQueryParameter("code")?.trim()?.uppercase() ?: return null
        return code.takeIf { CODE_REGEX.matches(it) }
    }

    fun extractCodeFromText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        CODE_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.uppercase()?.let { param ->
            if (CODE_REGEX.matches(param)) return param
        }

        val upper = trimmed.uppercase()
        if (CODE_REGEX.matches(upper)) return upper

        // When user pastes a full share message, pick a standalone 6-char alphanumeric token (not "DIALIN")
        STANDALONE_TOKEN_REGEX.findAll(upper)
            .map { it.groupValues[1] }
            .firstOrNull { token -> token != "DIALIN" && CODE_REGEX.matches(token) }
            ?.let { return it }

        return null
    }

    fun sanitizeInviteInput(raw: String): String {
        if (raw.length > 6) {
            extractCodeFromText(raw)?.let { return it }
        }
        return raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
    }
}
