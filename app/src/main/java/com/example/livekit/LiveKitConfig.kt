package com.example.livekit

import com.example.BuildConfig
import java.net.URI

enum class LiveKitAuthMode {
    TOKEN_SERVER,
    DIRECT_PROTOTYPE,
    MISSING_SECRET,
    MISSING_URL,
    MISSING_CREDENTIALS,
    NOT_CONFIGURED,
    ;

    val isReady: Boolean
        get() = this == TOKEN_SERVER || this == DIRECT_PROTOTYPE
}

object LiveKitConfig {
    private val placeholderHosts = setOf(
        "your-project.livekit.cloud",
        "your-token-server.example.com",
        "your-join-domain.example.com",
        "example.com",
    )

    private val placeholderTokens = setOf(
        "your_livekit_api_key",
        "your_livekit_api_secret",
        "my_livekit_api_key",
        "my_livekit_api_secret",
        "your-api-key",
        "your-api-secret",
    )

    val liveKitUrl: String
        get() {
            val raw = firstConfigured(
                primary = BuildConfig.LIVEKIT_URL,
                validator = ::isValidLiveKitUrl,
                alternateFieldNames = listOf("Livekit_url", "livekit_url", "LiveKit_URL"),
            )
            return normalizeWsUrl(raw)
        }

    val apiKey: String
        get() = firstConfigured(
            primary = BuildConfig.LIVEKIT_API_KEY,
            validator = ::isValidCredential,
            alternateFieldNames = listOf("Livekit_api_key", "livekit_api_key", "LiveKit_API_Key"),
        )

    val apiSecret: String
        get() = firstConfigured(
            primary = BuildConfig.LIVEKIT_API_SECRET,
            validator = ::isValidCredential,
            alternateFieldNames = listOf("Livekit_api_secret", "livekit_api_secret", "LiveKit_API_Secret"),
        )

    val tokenEndpoint: String
        get() = firstConfigured(
            primary = BuildConfig.LIVEKIT_TOKEN_ENDPOINT,
            validator = ::isValidHttpUrl,
            alternateFieldNames = listOf("Livekit_token_endpoint", "livekit_token_endpoint"),
        )

    val joinBaseUrl: String
        get() = firstConfigured(
            primary = BuildConfig.SEEME_JOIN_BASE_URL,
            validator = ::isValidHttpUrl,
            alternateFieldNames = listOf("seeme_join_base_url", "Seeme_Join_Base_Url"),
        ).takeIf { isValidHttpUrl(it) }.orEmpty()

    val hasValidUrl: Boolean
        get() = isValidLiveKitUrl(liveKitUrl)

    val hasApiKey: Boolean
        get() = isValidCredential(apiKey)

    val hasApiSecret: Boolean
        get() = isValidCredential(apiSecret)

    val hasTokenEndpoint: Boolean
        get() = isValidHttpUrl(tokenEndpoint)

    val authMode: LiveKitAuthMode
        get() = when {
            hasValidUrl && hasTokenEndpoint -> LiveKitAuthMode.TOKEN_SERVER
            hasValidUrl && hasApiKey && hasApiSecret -> LiveKitAuthMode.DIRECT_PROTOTYPE
            hasValidUrl && hasApiKey -> LiveKitAuthMode.MISSING_SECRET
            hasValidUrl -> LiveKitAuthMode.MISSING_CREDENTIALS
            hasApiKey || hasApiSecret || hasTokenEndpoint -> LiveKitAuthMode.MISSING_URL
            else -> LiveKitAuthMode.NOT_CONFIGURED
        }

    val isConfigured: Boolean
        get() = authMode.isReady

    val displayHost: String?
        get() = if (hasValidUrl) {
            runCatching { URI(liveKitUrl).host }.getOrNull()?.takeIf { it.isNotBlank() }
        } else {
            null
        }

    val httpBaseUrl: String?
        get() {
            if (!hasValidUrl) return null
            val ws = liveKitUrl.trimEnd('/')
            return when {
                ws.startsWith("wss://", ignoreCase = true) -> "https://${ws.substring(6)}"
                ws.startsWith("ws://", ignoreCase = true) -> "http://${ws.substring(5)}"
                ws.startsWith("https://", ignoreCase = true) || ws.startsWith("http://", ignoreCase = true) -> ws
                else -> null
            }
        }

    val tokenServerHost: String?
        get() = if (hasTokenEndpoint) {
            runCatching { URI(tokenEndpoint).host }.getOrNull()?.takeIf { it.isNotBlank() }
        } else {
            null
        }

    val healthEndpoint: String?
        get() {
            if (!hasTokenEndpoint) return null
            val uri = runCatching { URI(tokenEndpoint) }.getOrNull() ?: return null
            val scheme = uri.scheme ?: return null
            val host = uri.host ?: return null
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val path = uri.path.orEmpty().trimEnd('/')
            val basePath = when {
                path.endsWith("/api/token") -> path.removeSuffix("/api/token")
                path.endsWith("/token") -> path.removeSuffix("/token")
                else -> path
            }
            return "$scheme://$host$portPart$basePath/health"
        }

    fun adminEndpoint(action: String): String? {
        if (!hasTokenEndpoint) return null
        val normalized = tokenEndpoint.trimEnd('/')
        return if (normalized.endsWith("/token")) {
            "${normalized.removeSuffix("/token")}/room/$action"
        } else {
            "$normalized/room/$action"
        }
    }

    fun statusTitle(): String = when (authMode) {
        LiveKitAuthMode.TOKEN_SERVER -> "Connected via token server"
        LiveKitAuthMode.DIRECT_PROTOTYPE -> "Configured (direct prototype)"
        LiveKitAuthMode.MISSING_SECRET -> "API secret or token server needed"
        LiveKitAuthMode.MISSING_URL -> "LiveKit URL missing"
        LiveKitAuthMode.MISSING_CREDENTIALS -> "LiveKit credentials needed"
        LiveKitAuthMode.NOT_CONFIGURED -> "LiveKit server not configured"
    }

    fun statusSummary(): String {
        val hostSuffix = displayHost?.let { " ($it)" }.orEmpty()
        return when (authMode) {
            LiveKitAuthMode.TOKEN_SERVER ->
                "Ready · ${displayHost ?: liveKitUrl}. Tokens are signed by your backend endpoint."
            LiveKitAuthMode.DIRECT_PROTOTYPE ->
                "Ready · ${displayHost ?: liveKitUrl}. Prototype mode signs tokens on-device using LIVEKIT_API_KEY and LIVEKIT_API_SECRET."
            LiveKitAuthMode.MISSING_SECRET ->
                "LIVEKIT_URL$hostSuffix and LIVEKIT_API_KEY are set. LiveKit also requires LIVEKIT_API_SECRET (for prototype testing) or LIVEKIT_TOKEN_ENDPOINT (recommended for production) in your app build secrets."
            LiveKitAuthMode.MISSING_URL ->
                "LiveKit credentials were found, but LIVEKIT_URL is missing. Add LIVEKIT_URL (for example wss://your-project.livekit.cloud) in your app build secrets."
            LiveKitAuthMode.MISSING_CREDENTIALS ->
                "LIVEKIT_URL$hostSuffix is set. Add LIVEKIT_API_KEY and LIVEKIT_API_SECRET (for prototype testing), or LIVEKIT_TOKEN_ENDPOINT (recommended for production), in your app build secrets."
            LiveKitAuthMode.NOT_CONFIGURED ->
                "Add LIVEKIT_URL with LIVEKIT_API_KEY and LIVEKIT_API_SECRET (prototype), or LIVEKIT_TOKEN_ENDPOINT (recommended), in your app build secrets."
        }
    }

    internal fun normalizeWsUrl(raw: String): String {
        val cleaned = clean(raw).trimEnd('/')
        return when {
            cleaned.startsWith("https://", ignoreCase = true) -> "wss://${cleaned.substring(8)}"
            cleaned.startsWith("http://", ignoreCase = true) -> "ws://${cleaned.substring(7)}"
            else -> cleaned
        }
    }

    internal fun isValidLiveKitUrl(url: String): Boolean {
        val cleaned = clean(url)
        val uri = runCatching { URI(cleaned) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return scheme in setOf("wss", "ws", "https", "http") &&
            host.isNotBlank() &&
            host !in placeholderHosts
    }

    internal fun isValidHttpUrl(url: String): Boolean {
        val cleaned = clean(url)
        val uri = runCatching { URI(cleaned) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return (scheme == "https" || scheme == "http") &&
            host.isNotBlank() &&
            host !in placeholderHosts
    }

    internal fun isValidCredential(value: String): Boolean {
        val cleaned = clean(value)
        if (cleaned.length < 6) return false
        val lower = cleaned.lowercase()
        if (lower in placeholderTokens) return false
        if (lower.startsWith("your_") || lower.startsWith("replace_with_") || lower.startsWith("<")) return false
        if (lower.contains("placeholder")) return false
        return true
    }

    private fun firstConfigured(
        primary: String,
        validator: (String) -> Boolean,
        alternateFieldNames: List<String>,
    ): String {
        val cleanedPrimary = clean(primary)
        if (validator(cleanedPrimary)) return cleanedPrimary
        for (name in alternateFieldNames) {
            val candidate = runCatching {
                BuildConfig::class.java.getField(name).get(null) as? String
            }.getOrNull()?.let(::clean)
            if (candidate != null && validator(candidate)) return candidate
        }
        return cleanedPrimary
    }

    private fun clean(value: String): String =
        value.trim().trim('"').trim('\'').trim()
}
