package com.vaultos.app.util

import java.net.URI
import java.util.Locale

/** Validates and canonicalizes an explicitly saved web link without fetching it. */
object LinkCanonicalizer {
    fun canonicalize(raw: String): String {
        require(raw.length <= 8_192) { "Link is too long" }
        val parsed = try {
            URI(raw.trim()).normalize()
        } catch (_: Exception) {
            throw IllegalArgumentException("Enter a valid web link")
        }
        val scheme = parsed.scheme?.lowercase(Locale.ROOT)
        require(scheme == "http" || scheme == "https") { "Only HTTP and HTTPS links can be saved" }
        require(parsed.rawUserInfo == null) { "Links containing embedded credentials cannot be saved" }
        val host = parsed.host?.lowercase(Locale.ROOT)
            ?: throw IllegalArgumentException("The link must include a valid host")
        val port = when {
            scheme == "http" && parsed.port == 80 -> -1
            scheme == "https" && parsed.port == 443 -> -1
            else -> parsed.port
        }
        require(port == -1 || port in 1..65535) { "The link contains an invalid port" }
        val hostPart = if (host.contains(":") && !host.startsWith("[")) "[$host]" else host
        val path = parsed.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        return buildString {
            append(scheme).append("://").append(hostPart)
            if (port != -1) append(':').append(port)
            append(path)
            parsed.rawQuery?.let { append('?').append(it) }
            parsed.rawFragment?.let { append('#').append(it) }
        }
    }
}
