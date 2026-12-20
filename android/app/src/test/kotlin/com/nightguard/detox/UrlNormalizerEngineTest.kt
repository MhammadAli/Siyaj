package com.nightguard.detox

import com.nightguard.detox.domain.engine.UrlNormalizerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNormalizerEngineTest {

    @Test
    fun testDecodeUrl() {
        assertEquals("hello world", UrlNormalizerEngine.decodeUrl("hello%20world"))
        assertEquals(
            "https://example.com/test?q=a/b",
            UrlNormalizerEngine.decodeUrl("https%3A%2F%2Fexample.com%2Ftest%3Fq%3Da%2Fb")
        )
        assertEquals("مرحبا", UrlNormalizerEngine.decodeUrl("%D9%85%D8%B1%D8%AD%D8%A8%D8%A7"))
        assertEquals("test%zz", UrlNormalizerEngine.decodeUrl("test%zz"))
    }

    @Test
    fun testNormalizeWebsiteDomain() {
        assertEquals(
            "example.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("https://www.example.com/path?arg=1#hash")
        )
        assertEquals(
            "example.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("http://example.com:8080/")
        )
        assertEquals(
            "sub.domain.org",
            UrlNormalizerEngine.normalizeWebsiteDomain("SUB.DOMAIN.ORG")
        )
        assertEquals(
            "github.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("https://github.com/flutter/flutter")
        )
        assertEquals(
            "example.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("user:pass@www.example.com")
        )
        assertEquals(
            "tiktok.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("https://www.tiktok.com/@u/video/1")
        )
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain(""))
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain("   "))
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain(null))
        assertNull(
            UrlNormalizerEngine.normalizeWebsiteDomain(
                "history clear browsing data... today - nov 30, 2026 www.google.com"
            )
        )
        assertEquals(
            "google.com",
            UrlNormalizerEngine.normalizeWebsiteDomain("https://www.google.com/search?q=hello world")
        )
    }

    @Test
    fun testNormalizeDomainStripped() {
        assertEquals(
            "pornhubcom",
            UrlNormalizerEngine.normalizeDomainStripped("https://www.pornhub.com/video/123")
        )
        assertEquals(
            "0qtumblrcom",
            UrlNormalizerEngine.normalizeDomainStripped("http://0q.tumblr.com/post/456")
        )
        assertEquals(
            "xhamstercom",
            UrlNormalizerEngine.normalizeDomainStripped("https://xhamster.com/")
        )
        assertEquals(
            "googlecom",
            UrlNormalizerEngine.normalizeDomainStripped("https://www.google.com/search?q=flutter")
        )
    }

    @Test
    fun testExtractCandidateStrippedHierarchy() {
        assertEquals(
            listOf("m.cdn.0bet.com", "mcdn0betcom", "cdn.0bet.com", "cdn0betcom", "0bet.com", "0betcom"),
            UrlNormalizerEngine.extractCandidateStrippedHierarchy("https://m.cdn.0bet.com/play")
        )
        assertEquals(
            listOf("00.asia", "00asia"),
            UrlNormalizerEngine.extractCandidateStrippedHierarchy("https://00.asia")
        )
        assertTrue(
            UrlNormalizerEngine.extractCandidateStrippedHierarchy("https://m.g-oogle.com/v")
                .contains("g-oogle.com")
        )
        assertTrue(UrlNormalizerEngine.extractCandidateStrippedHierarchy("").isEmpty())
    }

    @Test
    fun testSafeSearchDetection() {
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.google.com/search?q=cars&safe=active"))
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://google.fr/search?safe=active&q=cars"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.google.com/search?q=cars"))

        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://safe.duckduckgo.com/?q=cars"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://duckduckgo.com/?q=cars"))

        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=cars&adlt=strict"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=cars"))

        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.yahoo.com/search?p=cars&vm=r"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.yahoo.com/search?p=cars"))

        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://yandex.com/search/?text=cars&family=yes"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://yandex.com/search/?text=cars"))

        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.brave.com/search?q=cars&safesearch=strict"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.brave.com/search?q=cars"))
    }

    @Test
    fun testSearchEngineHostAndEmbeddedDomainExtraction() {
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("google.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("search.yahoo.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("safe.duckduckgo.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("search.brave.com"))
        assertFalse(UrlNormalizerEngine.isSearchEngineHost("hardx.com"))

        val ampDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://www.google.com/amp/s/www.hardx.com/video")
        assertTrue(ampDomains.contains("hardx.com"))

        val yahooDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://r.search.yahoo.com/_ylt=123/RU=https%3A%2F%2Fwww.hardx.com%2F/RK=2")
        assertTrue(yahooDomains.contains("hardx.com"))

        val queryDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://www.bing.com/search?q=www.hardx.com&adlt=strict")
        assertTrue(queryDomains.contains("hardx.com"))
    }
}
