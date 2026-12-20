package com.nightguard.detox

import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.InspectableNode
import com.nightguard.detox.domain.engine.SocialFeedBlockerEngine
import com.nightguard.detox.domain.engine.SocialFeedEvent
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialFeedBlockerEngineTest {

    private class FakeNode(
        override val text: String? = null,
        override val contentDescription: String? = null,
        override val viewIdResourceName: String? = null,
        override val className: String? = null,
        override val isVisibleToUser: Boolean = true,
        override val isSelected: Boolean = false,
        private val children: List<FakeNode> = emptyList(),
        private val focusBackward: FakeNode? = null,
        private val focusForward: FakeNode? = null
    ) : InspectableNode {
        override val childCount: Int get() = children.size
        override fun getChild(index: Int): InspectableNode? = children.getOrNull(index)

        override fun findByViewId(viewId: String): List<InspectableNode> {
            val out = mutableListOf<InspectableNode>()
            fun walk(n: FakeNode) {
                if (n.viewIdResourceName == viewId) out.add(n)
                for (c in n.children) walk(c)
            }
            walk(this)
            return out
        }

        override fun focusSearch(direction: Int): InspectableNode? = when (direction) {
            SocialFeedBlockerEngine.FOCUS_BACKWARD -> focusBackward
            SocialFeedBlockerEngine.FOCUS_FORWARD -> focusForward
            else -> null
        }
    }

    private class FakeSettings(
        override var isBlockInstaReelsEnabled: Boolean = false,
        override var isBlockYtShortsEnabled: Boolean = false,
        override var isBlockInstaSearchEnabled: Boolean = false,
        override var isBlockSnapchatStoriesEnabled: Boolean = false,
        override var isBlockSnapchatWebViewEnabled: Boolean = false,
        override var isBlockTikTokEnabled: Boolean = false,
        override var userWebsiteWhitelist: Set<String> = emptySet()
    ) : DetoxSettingsRepository {
        override var startHour: Int = 0
        override var startMinute: Int = 0
        override var endHour: Int = 0
        override var endMinute: Int = 0
        override var isScheduled: Boolean = false
        override var isActive: Boolean = false
        override var isDatingBlockingEnabled: Boolean = false
        override var isAdultBlockingEnabled: Boolean = true
        override var isDrugsBlockingEnabled: Boolean = false
        override var isGamblingBlockingEnabled: Boolean = false
        override var isWhiteSpaceAllow: Boolean = true
        override var isNoVpnSafeSearchOn: Boolean = true
        override var isScreenGuardEnabled: Boolean = false
        override var isScreenGuardStrictMode: Boolean = false
        override var userWhitelistWithoutExtension: Set<String> = emptySet()
        override var customUserBlockedWebsites: Set<String> = emptySet()
        override var customBlockedKeywords: Set<String> = emptySet()

        override fun getScheduleConfig(): DetoxScheduleConfig = DetoxScheduleConfig(
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            isScheduled = isScheduled,
            isActive = isActive
        )

        override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {}
        override fun clearSchedule() {}
    }

    @After
    fun tearDown() {
        ContentMatchingEngine.resetOverrides()
    }

    @Test
    fun `content change filtering and passive Meta gating match specification`() {
        // Drops 2048 + 0 and contentChangeTypes == 5.
        assertFalse(
            SocialFeedBlockerEngine.shouldProcessContentChange(
                eventType = 2048,
                contentChangeTypes = 0,
                packageName = "com.instagram.android"
            )
        )
        assertFalse(
            SocialFeedBlockerEngine.shouldProcessContentChange(
                eventType = 2048,
                contentChangeTypes = 5,
                packageName = "com.instagram.android"
            )
        )
        // Allows SUBTREE (1) only for target social packages.
        assertTrue(
            SocialFeedBlockerEngine.shouldProcessContentChange(
                eventType = 2048,
                contentChangeTypes = 1,
                packageName = "com.instagram.android"
            )
        )
        assertFalse(
            SocialFeedBlockerEngine.shouldProcessContentChange(
                eventType = 2048,
                contentChangeTypes = 1,
                packageName = "com.example.other"
            )
        )

        assertTrue(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.instagram.android",
                2048,
                "android.widget.FrameLayout"
            )
        )
        assertTrue(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.facebook.katana",
                2048,
                "android.view.ViewGroup"
            )
        )
        assertTrue(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.facebook.orca",
                2048,
                "androidx.recyclerview.widget.RecyclerView"
            )
        )
        assertFalse(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.instagram.android",
                2048,
                "android.webkit.WebView"
            )
        )
        assertFalse(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.facebook.katana",
                2048,
                "com.facebook.browser.lite.BrowserActivity"
            )
        )
        assertFalse(
            SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                "com.instagram.android",
                32,
                "android.widget.FrameLayout"
            )
        )
    }

    @Test
    fun `instagram reels blocks viewer and selected tab while exempting comment surface`() {
        val settings = FakeSettings(isBlockInstaReelsEnabled = true)
        val reelsRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "com.instagram.android:id/clips_viewer_container")
            )
        )
        val contentEvent = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_WINDOW_CONTENT_CHANGED,
            packageName = SocialFeedBlockerEngine.PKG_INSTAGRAM
        )

        val viewerMatch = SocialFeedBlockerEngine.evaluateNativeEvent(
            pkg = SocialFeedBlockerEngine.PKG_INSTAGRAM,
            event = contentEvent,
            source = null,
            root = reelsRoot,
            settings = settings
        )
        assertNotNull(viewerMatch)
        assertEquals(SocialFeedBlockerEngine.KEY_BLOCK_INSTA_REELS, viewerMatch?.featureKey)

        val selectedTabRoot = FakeNode(
            children = listOf(
                FakeNode(contentDescription = "Reels", isSelected = true)
            )
        )
        val clickEvent = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_VIEW_CLICKED,
            packageName = SocialFeedBlockerEngine.PKG_INSTAGRAM
        )
        assertNotNull(
            SocialFeedBlockerEngine.evaluateNativeEvent(
                pkg = SocialFeedBlockerEngine.PKG_INSTAGRAM,
                event = clickEvent,
                source = null,
                root = selectedTabRoot,
                settings = settings
            )
        )

        // Comment surface must NOT be blocked even inside clips_viewer_container.
        val commentRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "com.instagram.android:id/clips_viewer_container"),
                FakeNode(viewIdResourceName = "com.instagram.android:id/comment_edit_text", text = "Add a comment")
            )
        )
        assertNull(
            SocialFeedBlockerEngine.evaluateNativeEvent(
                pkg = SocialFeedBlockerEngine.PKG_INSTAGRAM,
                event = clickEvent,
                source = null,
                root = commentRoot,
                settings = settings
            )
        )
    }

    @Test
    fun `youtube shorts blocks native youtube, revanced, go, and youtube music`() {
        val settings = FakeSettings(isBlockYtShortsEnabled = true)
        val navEvent = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_WINDOW_STATE_CHANGED,
            packageName = SocialFeedBlockerEngine.PKG_YOUTUBE
        )

        // Standard YouTube exact ID.
        val ytRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "com.google.android.youtube:id/reel_recycler")
            )
        )
        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_YT_SHORTS,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_YOUTUBE, navEvent, null, ytRoot, settings
            )?.featureKey
        )

        // ReVanced exact ID.
        val revancedRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "app.revanced.android.youtube:id/shorts_video_container")
            )
        )
        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_YT_SHORTS,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_YOUTUBE_REVANCED,
                navEvent.copy(packageName = SocialFeedBlockerEngine.PKG_YOUTUBE_REVANCED),
                null,
                revancedRoot,
                settings
            )?.featureKey
        )

        // YouTube Go text heuristic.
        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_YT_SHORTS,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_YOUTUBE_GO,
                navEvent.copy(
                    packageName = SocialFeedBlockerEngine.PKG_YOUTUBE_GO,
                    text = "Shorts"
                ),
                null,
                null,
                settings
            )?.featureKey
        )

        // YouTube Music section_list_content.
        val musicRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "com.google.android.apps.youtube.music:id/section_list_content")
            )
        )
        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_YT_SHORTS,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_YOUTUBE_MUSIC,
                SocialFeedEvent(
                    eventType = SocialFeedBlockerEngine.EVENT_WINDOW_CONTENT_CHANGED,
                    packageName = SocialFeedBlockerEngine.PKG_YOUTUBE_MUSIC
                ),
                null,
                musicRoot,
                settings
            )?.featureKey
        )

        // Normal YouTube watch page is allowed.
        val normalRoot = FakeNode(
            children = listOf(
                FakeNode(viewIdResourceName = "com.google.android.youtube:id/watch_player")
            )
        )
        assertNull(
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_YOUTUBE, navEvent, null, normalRoot, settings
            )
        )
    }

    @Test
    fun `instagram search blocks all search bar view IDs`() {
        val settings = FakeSettings(isBlockInstaSearchEnabled = true)
        val searchIds = listOf(
            "com.instagram.android:id/action_bar_search_edit_text",
            "com.instagram.android:id/search_bar_real_field",
            "com.instagram.android:id/search_bar_underline"
        )
        val event = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_WINDOW_CONTENT_CHANGED,
            packageName = SocialFeedBlockerEngine.PKG_INSTAGRAM
        )

        for (id in searchIds) {
            val root = FakeNode(children = listOf(FakeNode(viewIdResourceName = id)))
            assertEquals(
                SocialFeedBlockerEngine.KEY_BLOCK_INSTA_SEARCH,
                SocialFeedBlockerEngine.evaluateNativeEvent(
                    SocialFeedBlockerEngine.PKG_INSTAGRAM, event, null, root, settings
                )?.featureKey
            )
        }
    }

    @Test
    fun `snapchat blocks stories, spotlight, discover focusSearch, recycler_view, and WebView`() {
        val storySettings = FakeSettings(isBlockSnapchatStoriesEnabled = true)
        val clickEvent = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_VIEW_CLICKED,
            packageName = SocialFeedBlockerEngine.PKG_SNAPCHAT
        )

        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_STORIES,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                clickEvent,
                FakeNode(viewIdResourceName = "com.snapchat.android:id/ngs_spotlight_icon_container"),
                null,
                storySettings
            )?.featureKey
        )

        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_STORIES,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                clickEvent,
                FakeNode(viewIdResourceName = "com.snapchat.android:id/ngs_community_icon_container"),
                null,
                storySettings
            )?.featureKey
        )

        val largeStory = FakeNode(viewIdResourceName = "com.snapchat.android:id/df_large_story")
        val contentEvent = SocialFeedEvent(
            eventType = SocialFeedBlockerEngine.EVENT_WINDOW_CONTENT_CHANGED,
            packageName = SocialFeedBlockerEngine.PKG_SNAPCHAT
        )

        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_STORIES,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                contentEvent,
                null,
                FakeNode(focusBackward = largeStory),
                storySettings
            )?.featureKey
        )

        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_STORIES,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                contentEvent,
                null,
                FakeNode(focusForward = largeStory),
                storySettings
            )?.featureKey
        )

        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_STORIES,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                contentEvent,
                FakeNode(focusBackward = FakeNode(viewIdResourceName = "com.snapchat.android:id/recycler_view")),
                null,
                storySettings
            )?.featureKey
        )

        val webViewSettings = FakeSettings(isBlockSnapchatWebViewEnabled = true)
        assertEquals(
            SocialFeedBlockerEngine.KEY_BLOCK_SNAPCHAT_WEBVIEW,
            SocialFeedBlockerEngine.evaluateNativeEvent(
                SocialFeedBlockerEngine.PKG_SNAPCHAT,
                SocialFeedEvent(
                    eventType = SocialFeedBlockerEngine.EVENT_WINDOW_STATE_CHANGED,
                    packageName = SocialFeedBlockerEngine.PKG_SNAPCHAT,
                    className = "android.webkit.WebView"
                ),
                null,
                null,
                webViewSettings
            )?.featureKey
        )
    }

    @Test
    fun `browser URL evaluation blocks shorts and instagram explore while honoring messenger skip and whitelist`() {
        val settings = FakeSettings(
            isBlockYtShortsEnabled = true,
            isBlockInstaSearchEnabled = true
        )

        assertEquals(
            "BLOCK_YT_SHORTS",
            ContentMatchingEngine.evaluateContent(
                "https://www.youtube.com/shorts/abc123",
                "com.android.chrome",
                settings
            ).category
        )
        assertEquals(
            "BLOCK_YT_SHORTS",
            ContentMatchingEngine.evaluateContent(
                "https://m.youtube.com/shorts/xyz",
                "com.android.chrome",
                settings
            ).category
        )
        assertEquals(
            "BLOCK_YT_SHORTS",
            ContentMatchingEngine.evaluateContent(
                "https://youtu.be/shorts/xyz",
                "com.android.chrome",
                settings
            ).category
        )
        assertEquals(
            "BLOCK_INSTA_SEARCH",
            ContentMatchingEngine.evaluateContent(
                "https://www.instagram.com/explore/",
                "com.android.chrome",
                settings
            ).category
        )

        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.youtube.com/watch?v=abc123",
                "com.android.chrome",
                settings
            ).shouldBlock
        )
        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.instagram.com/explore/",
                "com.facebook.orca",
                settings
            ).shouldBlock
        )

        val whitelistedSettings = FakeSettings(
            isBlockYtShortsEnabled = true,
            isBlockInstaSearchEnabled = true,
            userWebsiteWhitelist = setOf("youtube.com", "instagram.com")
        )
        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.youtube.com/shorts/abc123",
                "com.android.chrome",
                whitelistedSettings
            ).shouldBlock
        )
        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.instagram.com/explore/",
                "com.android.chrome",
                whitelistedSettings
            ).shouldBlock
        )
    }

    @Test
    fun `tiktok blocks native app, lite, regional variants, and tiktok URLs while honoring messenger skip and whitelist`() {
        val settings = FakeSettings(isBlockTikTokEnabled = true)
        val packages = listOf(
            "com.zhiliaoapp.musically",
            "com.zhiliaoapp.musically.go",
            "com.ss.android.ugc.trill",
            "com.ss.android.ugc.aweme"
        )
        for (pkg in packages) {
            val event = SocialFeedEvent(
                eventType = SocialFeedBlockerEngine.EVENT_WINDOW_STATE_CHANGED,
                packageName = pkg
            )
            val match = SocialFeedBlockerEngine.evaluateNativeEvent(pkg, event, null, null, settings)
            assertNotNull("Expected $pkg to be blocked", match)
            assertEquals(SocialFeedBlockerEngine.KEY_BLOCK_TIKTOK, match?.featureKey)
        }

        val blockedUrls = listOf(
            "tiktok.com",
            "https://www.tiktok.com/@u/video/1",
            "https://m.tiktok.com/v/1",
            "https://vm.tiktok.com/ZM1/",
            "https://vt.tiktok.com/ZS1/"
        )
        for (url in blockedUrls) {
            assertEquals(
                "BLOCK_TIKTOK",
                ContentMatchingEngine.evaluateContent(url, "com.android.chrome", settings).category
            )
        }

        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.google.com/search?q=quit+tiktok",
                "com.android.chrome",
                settings
            ).shouldBlock
        )
        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://vm.tiktok.com/ZM1/",
                "com.facebook.orca",
                settings
            ).shouldBlock
        )

        val whitelistedSettings = FakeSettings(
            isBlockTikTokEnabled = true,
            userWebsiteWhitelist = setOf("tiktok.com")
        )
        assertFalse(
            ContentMatchingEngine.evaluateContent(
                "https://www.tiktok.com/@u/video/1",
                "com.android.chrome",
                whitelistedSettings
            ).shouldBlock
        )
    }
}
