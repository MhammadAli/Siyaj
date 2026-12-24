package com.nightguard.detox.domain.engine

/**
 * Built-in safe domains and restricted keyword catalogs.
 */
internal object DomainBlocklistCatalog {

    val DEFAULT_SYSTEM_SAFE_DOMAINS = hashSetOf(
        "google.com", "google.co", "google.org",
        "duckduckgo.com", "bing.com", "yahoo.com", "yandex.com", "yandex.ru",
        "wikipedia.org", "wikimedia.org", "wiktionary.org",
        "github.com", "github.io", "gitlab.com", "bitbucket.org",
        "stackoverflow.com", "stackexchange.com",
        "android.com", "flutter.dev", "dart.dev", "kotlinlang.org",
        "microsoft.com", "apple.com", "support.google.com",
        "siyaj.app"
    )

    val DEFAULT_RESTRICTED_KEYWORDS = listOf(
        "porn", "pornhub", "xxx", "hentai", "nsfw", "nude",
        "erotic", "fetish", "masturbate", "masturbation", "boobs",
        "incest", "onlyfans", "xhamster", "redtube", "youporn",
        "brazzers", "chaturbate", "livejasmin", "xvideos", "xnxx",
        "sex video", "sex tape", "strip club"
    )

    // Words matched strictly on Unicode word boundaries only (never as substrings).
    val DEFAULT_EXACT_RESTRICTED_KEYWORDS = listOf(
        "سكس"
    )
}
