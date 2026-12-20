package com.nightguard.detox.domain.engine

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * High-performance URL and Domain Normalization Engine.
 * Pure Kotlin/JVM implementation with zero Android framework dependencies.
 */
object UrlNormalizerEngine {

    private val NON_ALPHANUMERIC_REGEX = Regex("[^a-zA-Z0-9]")

    private val WEB_URL_REGEX = Regex(
        "^(https?://)?([a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}(:\\d+)?([/?#].*)?$",
        RegexOption.IGNORE_CASE
    )

    private val SEARCH_ENGINE_DOMAIN_REGEX = Regex(
        "^(?:[a-z0-9-]+\\.)*(?:google\\.[a-z.]{2,}|bing\\.com|duckduckgo\\.com|yahoo\\.com|yandex\\.[a-z.]{2,}|search\\.brave\\.com|ecosia\\.org|startpage\\.com|qwant\\.com)$",
        RegexOption.IGNORE_CASE
    )

    private val AMP_TURBO_PATH_REGEX = Regex(
        "/(?:amp|turbo)/(?:s/)?([a-z0-9.-]+\\.[a-z]{2,})",
        RegexOption.IGNORE_CASE
    )

    private val YAHOO_RU_REGEX = Regex(
        "/RU=(?:https?://)?([^/\\s]+)",
        RegexOption.IGNORE_CASE
    )

    private val QUERY_PARAM_EXTRACT_REGEX = Regex(
        "(?:[?&]|^)(?:q|p|text|u|url|target|to|imgurl|imgrefurl)=([^&#]+)",
        RegexOption.IGNORE_CASE
    )

    private val DOMAIN_TOKEN_REGEX = Regex(
        "(?:https?://)?(?:www\\.)?([a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*\\.[a-z]{2,})",
        RegexOption.IGNORE_CASE
    )

    fun decodeUrl(rawInput: String): String {
        return try {
            URLDecoder.decode(rawInput, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            rawInput
        }
    }

    fun stripNonAlphanumeric(input: String): String =
        input.replace(NON_ALPHANUMERIC_REGEX, "")

    fun normalizeWebsiteDomain(rawInput: CharSequence?): String? {
        if (rawInput == null) return null

        var domain = rawInput.toString().trim()
        if (domain.isEmpty()) return null

        domain = domain.lowercase(Locale.ENGLISH)
            .removePrefix("http://")
            .removePrefix("https://")

        if (domain.contains("/")) {
            domain = domain.substringBefore("/")
        }
        if (domain.contains("?")) {
            domain = domain.substringBefore("?")
        }
        if (domain.contains("#")) {
            domain = domain.substringBefore("#")
        }
        if (domain.contains("@")) {
            domain = domain.substringAfterLast("@")
        }
        if (domain.contains(":")) {
            domain = domain.substringBefore(":")
        }
        domain = domain.removePrefix("www.")

        if (domain.isEmpty() || domain.any { it.isWhitespace() } || !domain.contains('.')) {
            return null
        }

        return domain
    }

    fun normalizeDomainStripped(rawInput: CharSequence?): String? {
        val domain = normalizeWebsiteDomain(rawInput) ?: return null
        val stripped = stripNonAlphanumeric(domain)
        return stripped.ifEmpty { null }
    }

    fun extractCandidateStrippedHierarchy(rawUrlOrDomain: String?): List<String> {
        val domain = normalizeWebsiteDomain(rawUrlOrDomain) ?: return emptyList()
        val candidates = LinkedHashSet<String>()

        candidates.add(domain)
        val fullStripped = stripNonAlphanumeric(domain)
        if (fullStripped.isNotEmpty()) {
            candidates.add(fullStripped)
        }

        var sub = domain
        while (sub.contains('.')) {
            sub = sub.substringAfter('.')
            if (!sub.contains('.')) break
            candidates.add(sub)
            val strippedSub = stripNonAlphanumeric(sub)
            if (strippedSub.isNotEmpty()) {
                candidates.add(strippedSub)
            }
        }

        return candidates.toList()
    }

    fun isValidWebUrl(candidate: String?): Boolean {
        if (candidate.isNullOrBlank() || candidate.contains(' ')) return false
        return WEB_URL_REGEX.matches(candidate.trim())
    }

    fun isSearchEngineHost(domain: String?): Boolean {
        if (domain.isNullOrBlank()) return false
        return SEARCH_ENGINE_DOMAIN_REGEX.matches(domain.trim().lowercase(Locale.ENGLISH))
    }

    fun hasSearchOrViewerPayload(decodedText: String): Boolean {
        val lower = decodedText.lowercase(Locale.ENGLISH)
        return lower.contains("?") ||
            lower.contains("/search") ||
            lower.contains("/amp/") ||
            lower.contains("/turbo/") ||
            lower.contains("/ru=") ||
            lower.contains("/translate")
    }

    fun extractEmbeddedDomains(decodedText: String): List<String> {
        if (decodedText.isBlank()) return emptyList()
        val found = LinkedHashSet<String>()

        fun addCandidate(raw: String) {
            val decoded = decodeUrl(raw)
            for (match in DOMAIN_TOKEN_REGEX.findAll(decoded)) {
                val candidate = normalizeWebsiteDomain(match.groupValues[1]) ?: continue
                if (!isSearchEngineHost(candidate)) {
                    found.add(candidate)
                }
            }
        }

        for (match in AMP_TURBO_PATH_REGEX.findAll(decodedText)) {
            addCandidate(match.groupValues[1])
        }
        for (match in YAHOO_RU_REGEX.findAll(decodedText)) {
            addCandidate(match.groupValues[1])
        }
        for (match in QUERY_PARAM_EXTRACT_REGEX.findAll(decodedText)) {
            addCandidate(match.groupValues[1])
        }

        return found.toList()
    }

    fun isUrlIsSafeUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ENGLISH)

        if (lower.contains("google.") && lower.contains("search") &&
            (lower.contains("&safe=active") || lower.contains("?safe=active"))
        ) {
            return true
        }
        if (lower.contains("safe.duckduckgo.com")) {
            return true
        }
        if (lower.contains("bing.com") && lower.contains("search") &&
            (lower.contains("&adlt=strict") || lower.contains("?adlt=strict"))
        ) {
            return true
        }
        if (lower.contains("yahoo.com") && lower.contains("search") &&
            (lower.contains("&vm=r") || lower.contains("?vm=r"))
        ) {
            return true
        }
        if (lower.contains("yandex.") && lower.contains("search") &&
            (lower.contains("&family=yes") || lower.contains("?family=yes"))
        ) {
            return true
        }
        if (lower.contains("search.brave.com") &&
            (lower.contains("&safesearch=strict") || lower.contains("?safesearch=strict"))
        ) {
            return true
        }

        return false
    }
}
