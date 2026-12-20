package com.nightguard.detox.domain.engine

import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Locale

interface InspectableNode {
    val text: String?
    val contentDescription: String?
    val viewIdResourceName: String?
    val className: String?
    val isVisibleToUser: Boolean
    val isSelected: Boolean
    val childCount: Int
    fun getChild(index: Int): InspectableNode?
    fun findByViewId(viewId: String): List<InspectableNode>
    fun focusSearch(direction: Int): InspectableNode?
}

data class SocialFeedEvent(
    val eventType: Int,
    val contentChangeTypes: Int = 0,
    val packageName: String = "",
    val className: String = "",
    val text: String = "",
    val contentDescription: String = ""
)

data class SocialFeedBlockMatch(
    val featureKey: String,
    val title: String,
    val message: String
)

/**
 * Pure Kotlin accessibility surface and browser URL evaluator for short-form
 * video & social media blocking features.
 */
object SocialFeedBlockerEngine {

    const val EVENT_VIEW_CLICKED = 1
    const val EVENT_VIEW_SELECTED = 4
    const val EVENT_VIEW_FOCUSED = 8
    const val EVENT_WINDOW_STATE_CHANGED = 32
    const val EVENT_WINDOW_CONTENT_CHANGED = 2048

    const val CONTENT_CHANGE_TYPE_UNDEFINED = 0
    const val CONTENT_CHANGE_TYPE_SUBTREE = 1
    const val CONTENT_CHANGE_TYPE_SUBTREE_AND_TEXT = 5

    const val FOCUS_BACKWARD = 1
    const val FOCUS_FORWARD = 2

    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_FACEBOOK = "com.facebook.katana"
    const val PKG_MESSENGER = "com.facebook.orca"
    const val PKG_YOUTUBE = "com.google.android.youtube"
    const val PKG_YOUTUBE_REVANCED = "app.revanced.android.youtube"
    const val PKG_YOUTUBE_GO = "com.google.android.apps.youtube.mango"
    const val PKG_YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
    const val PKG_SNAPCHAT = "com.snapchat.android"
    const val PKG_TIKTOK = "com.zhiliaoapp.musically"
    const val PKG_TIKTOK_LITE = "com.zhiliaoapp.musically.go"
    const val PKG_TIKTOK_TRILL = "com.ss.android.ugc.trill"
    const val PKG_TIKTOK_AWEME = "com.ss.android.ugc.aweme"

    const val KEY_BLOCK_INSTA_REELS = "block_insta_reels"
    const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
    const val KEY_BLOCK_INSTA_SEARCH = "block_insta_search"
    const val KEY_BLOCK_SNAPCHAT_STORIES = "block_snapchat_stories"
    const val KEY_BLOCK_SNAPCHAT_WEBVIEW = "block_snapchat_webview"
    const val KEY_BLOCK_TIKTOK = "block_tiktok"

    private val ACTIVE_NAVIGATION_EVENTS = setOf(
        EVENT_WINDOW_STATE_CHANGED,
        EVENT_VIEW_CLICKED,
        EVENT_VIEW_FOCUSED,
        EVENT_VIEW_SELECTED
    )

    private val NAV_OR_CLICK_EVENTS = setOf(
        EVENT_WINDOW_STATE_CHANGED,
        EVENT_VIEW_CLICKED,
        EVENT_VIEW_SELECTED
    )

    private val TIKTOK_PACKAGES = setOf(
        PKG_TIKTOK,
        PKG_TIKTOK_LITE,
        PKG_TIKTOK_TRILL,
        PKG_TIKTOK_AWEME
    )

    private val TARGET_SOCIAL_PACKAGES = setOf(
        PKG_INSTAGRAM,
        PKG_FACEBOOK,
        PKG_MESSENGER,
        PKG_YOUTUBE,
        PKG_YOUTUBE_REVANCED,
        PKG_YOUTUBE_GO,
        PKG_YOUTUBE_MUSIC,
        PKG_SNAPCHAT,
        PKG_TIKTOK,
        PKG_TIKTOK_LITE,
        PKG_TIKTOK_TRILL,
        PKG_TIKTOK_AWEME
    )

    private val YOUTUBE_SHORTS_PACKAGES = setOf(
        PKG_YOUTUBE,
        PKG_YOUTUBE_REVANCED,
        PKG_YOUTUBE_GO
    )

    private val INSTAGRAM_REELS_IDS = listOf(
        "clips_viewer",
        "clips_viewer_container",
        "clips_viewer_fragment",
        "clips_viewer_root",
        "clips_viewer_view_pager",
        "clips_viewer_viewpager",
        "clips_media",
        "clips_player",
        "clips_swipe",
        "clips_video",
        "reel_viewer",
        "reel_viewer_container",
        "reel_viewer_root",
        "reel_viewer_view_pager",
        "reel_viewer_viewpager",
        "reel_player",
        "reels_viewer"
    )

    private val INSTAGRAM_REELS_EXPANDED_IDS = INSTAGRAM_REELS_IDS + listOf(
        "clips_container",
        "clips_tab",
        "reels_tray",
        "reels_tab"
    )

    private val INSTAGRAM_REELS_KEYWORDS = listOf("reel", "clips")

    private val INSTAGRAM_SEARCH_IDS = listOf(
        "com.instagram.android:id/action_bar_search_edit_text",
        "com.instagram.android:id/search_bar_real_field",
        "com.instagram.android:id/search_bar_underline"
    )

    private val COMMENT_MARKERS = listOf(
        "comment_edit_text",
        "comment_composer",
        "composer_edit_text",
        "comment_thread",
        "comment_list",
        "comment_row",
        "comment_text",
        "comment_textview",
        "comments_disabled",
        "comments_fragment",
        "comments_header",
        "layout_comment_thread",
        "row_comment",
        "ufi_comment",
        "add a comment",
        "write a comment",
        "post a comment"
    )

    private val YOUTUBE_SHORTS_KEYWORD = listOf("shorts")
    private val YOUTUBE_CLASS_KEYWORDS = listOf("shorts", "reel")
    private val YOUTUBE_SOURCE_ID_NEEDLES = listOf("reel_recycler", "reel_player", "shorts_player")
    private val YOUTUBE_ROOT_ID_NEEDLES = listOf(
        "reel_recycler",
        "reel_player",
        "shorts_player",
        "shorts_video"
    )

    private const val SNAPCHAT_SPOTLIGHT_ID = "com.snapchat.android:id/ngs_spotlight_icon_container"
    private const val SNAPCHAT_COMMUNITY_ID = "com.snapchat.android:id/ngs_community_icon_container"
    private const val SNAPCHAT_LARGE_STORY_ID = "com.snapchat.android:id/df_large_story"
    private const val SNAPCHAT_RECYCLER_VIEW_ID = "com.snapchat.android:id/recycler_view"
    private const val YOUTUBE_MUSIC_SECTION_LIST_ID = "com.google.android.apps.youtube.music:id/section_list_content"

    fun stripBrackets(raw: String): String {
        return raw.removePrefix("[").removeSuffix("]")
    }

    fun isTargetSocialPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim()?.lowercase(Locale.ENGLISH) ?: return false
        return pkg in TARGET_SOCIAL_PACKAGES
    }

    fun hasAnyNativeBlockerEnabled(settings: DetoxSettingsRepository): Boolean {
        return settings.isBlockInstaReelsEnabled ||
            settings.isBlockYtShortsEnabled ||
            settings.isBlockInstaSearchEnabled ||
            settings.isBlockSnapchatStoriesEnabled ||
            settings.isBlockSnapchatWebViewEnabled ||
            settings.isBlockTikTokEnabled
    }

    fun isTikTokPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim()?.lowercase(Locale.ENGLISH) ?: return false
        return pkg in TIKTOK_PACKAGES
    }

    fun isTikTokUrl(rawUrl: String): Boolean {
        val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawUrl)
        if (normalized != null && (normalized == "tiktok.com" || normalized.endsWith(".tiktok.com"))) {
            return true
        }
        val lower = rawUrl.lowercase(Locale.ENGLISH)
        return lower.contains("://tiktok.com") ||
            lower.contains("://www.tiktok.com") ||
            lower.contains("://m.tiktok.com") ||
            lower.contains("://vm.tiktok.com") ||
            lower.contains("://vt.tiktok.com") ||
            lower.contains("tiktok.com/")
    }

    fun shouldProcessContentChange(
        eventType: Int,
        contentChangeTypes: Int,
        packageName: String?
    ): Boolean {
        if (eventType == EVENT_WINDOW_CONTENT_CHANGED &&
            contentChangeTypes == CONTENT_CHANGE_TYPE_UNDEFINED
        ) {
            return false
        }
        if (contentChangeTypes == CONTENT_CHANGE_TYPE_SUBTREE_AND_TEXT) {
            return false
        }
        if (contentChangeTypes == CONTENT_CHANGE_TYPE_SUBTREE &&
            !isTargetSocialPackage(packageName)
        ) {
            return false
        }
        return true
    }

    fun isPassiveMetaContentUpdate(
        pkg: String,
        eventType: Int,
        className: String
    ): Boolean {
        if (eventType != EVENT_WINDOW_CONTENT_CHANGED) return false
        if (pkg != PKG_FACEBOOK && pkg != PKG_INSTAGRAM && pkg != PKG_MESSENGER) return false
        val cls = className.lowercase(Locale.ENGLISH)
        return !(cls.contains("browse") || cls.contains("webview"))
    }

    fun isActiveNavigationEvent(eventType: Int): Boolean {
        return eventType in ACTIVE_NAVIGATION_EVENTS
    }

    fun isYouTubeShortsPackage(pkg: String): Boolean {
        return pkg in YOUTUBE_SHORTS_PACKAGES
    }

    fun isYouTubeShortsUrl(rawUrl: String): Boolean {
        val s = rawUrl.lowercase(Locale.ENGLISH)
        return s.contains("youtube.com/shorts") ||
            s.contains("m.youtube.com/shorts") ||
            s.contains("www.youtube.com/shorts") ||
            s.contains("youtu.be/shorts")
    }

    fun textContainsAny(value: String?, needles: Collection<String>): Boolean {
        if (value.isNullOrEmpty()) return false
        val lower = value.lowercase(Locale.ENGLISH)
        return needles.any { lower.contains(it.lowercase(Locale.ENGLISH)) }
    }

    fun hasVisibleNodeWithAnyId(
        root: InspectableNode?,
        needles: Collection<String>,
        maxDepth: Int,
        maxNodes: Int
    ): Boolean {
        return bfs(root, maxDepth, maxNodes) { node ->
            node.isVisibleToUser && textContainsAny(node.viewIdResourceName, needles)
        }
    }

    fun visibleNodeContainsAny(
        root: InspectableNode?,
        needles: Collection<String>,
        maxDepth: Int,
        maxNodes: Int
    ): Boolean {
        return bfs(root, maxDepth, maxNodes) { node ->
            node.isVisibleToUser && (
                textContainsAny(node.text, needles) ||
                    textContainsAny(node.contentDescription, needles) ||
                    textContainsAny(node.viewIdResourceName, needles) ||
                    textContainsAny(node.className, needles)
                )
        }
    }

    fun selectedNodeContainsAny(
        root: InspectableNode?,
        needles: Collection<String>,
        maxDepth: Int = 7,
        maxNodes: Int = 120
    ): Boolean {
        return bfs(root, maxDepth, maxNodes) { node ->
            node.isSelected && (
                textContainsAny(node.text, needles) ||
                    textContainsAny(node.contentDescription, needles) ||
                    textContainsAny(node.viewIdResourceName, needles)
                )
        }
    }

    fun nodeContainsAny(
        root: InspectableNode?,
        needles: Collection<String>,
        maxDepth: Int = 7,
        maxNodes: Int = 120
    ): Boolean {
        return bfs(root, maxDepth, maxNodes) { node ->
            textContainsAny(node.text, needles) ||
                textContainsAny(node.contentDescription, needles) ||
                textContainsAny(node.viewIdResourceName, needles) ||
                textContainsAny(node.className, needles)
        }
    }

    private fun bfs(
        root: InspectableNode?,
        maxDepth: Int,
        maxNodes: Int,
        predicate: (InspectableNode) -> Boolean
    ): Boolean {
        if (root == null || maxNodes <= 0) return false
        val queue = ArrayDeque<Pair<InspectableNode, Int>>()
        queue.add(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val (node, depth) = queue.removeFirst()
            visited++
            val matched = runCatching { predicate(node) }.getOrDefault(false)
            if (matched) return true

            if (depth >= maxDepth) continue
            val count = runCatching { node.childCount }.getOrDefault(0)
            for (i in 0 until count) {
                if (visited + queue.size >= maxNodes) break
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                queue.add(child to (depth + 1))
            }
        }
        return false
    }

    fun isFacebookOrInstagramCommentSurface(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?
    ): Boolean {
        if (pkg != PKG_INSTAGRAM && pkg != PKG_FACEBOOK) return false
        return textContainsAny(event.text, COMMENT_MARKERS) ||
            textContainsAny(event.contentDescription, COMMENT_MARKERS) ||
            textContainsAny(event.className, COMMENT_MARKERS) ||
            textContainsAny(source?.viewIdResourceName, COMMENT_MARKERS) ||
            nodeContainsAny(source, COMMENT_MARKERS, maxDepth = 4, maxNodes = 40) ||
            nodeContainsAny(root, COMMENT_MARKERS, maxDepth = 5, maxNodes = 80)
    }

    fun isInstagramReelsSurface(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?
    ): Boolean {
        if (pkg != PKG_INSTAGRAM) return false
        if (isFacebookOrInstagramCommentSurface(pkg, event, source, root)) return false

        // Pass 1: Visible node viewId BFS (runs even on TYPE_WINDOW_CONTENT_CHANGED).
        if (hasVisibleNodeWithAnyId(source, INSTAGRAM_REELS_IDS, maxDepth = 5, maxNodes = 60)) return true
        if (hasVisibleNodeWithAnyId(root, INSTAGRAM_REELS_IDS, maxDepth = 8, maxNodes = 160)) return true

        // Pass 2: Fallback heuristics only on active navigation events.
        if (!isActiveNavigationEvent(event.eventType)) return false

        if (event.eventType in NAV_OR_CLICK_EVENTS &&
            (textContainsAny(event.text, INSTAGRAM_REELS_KEYWORDS) ||
                textContainsAny(event.contentDescription, INSTAGRAM_REELS_KEYWORDS))
        ) {
            return true
        }
        if (textContainsAny(event.className, INSTAGRAM_REELS_KEYWORDS)) return true
        if (nodeContainsAny(source, INSTAGRAM_REELS_KEYWORDS, maxDepth = 4, maxNodes = 40)) return true
        if (selectedNodeContainsAny(root, INSTAGRAM_REELS_KEYWORDS, maxDepth = 7, maxNodes = 120)) return true
        if (nodeContainsAny(root, INSTAGRAM_REELS_EXPANDED_IDS, maxDepth = 7, maxNodes = 120)) return true

        return false
    }

    fun isInstagramSearchSurface(
        pkg: String,
        event: SocialFeedEvent,
        root: InspectableNode?
    ): Boolean {
        if (pkg != PKG_INSTAGRAM && event.packageName != PKG_INSTAGRAM) return false
        val targetRoot = root ?: return false
        for (viewId in INSTAGRAM_SEARCH_IDS) {
            if (safeFindByViewId(targetRoot, viewId).isNotEmpty()) {
                return true
            }
        }
        return false
    }

    fun isYouTubeMusicShortsSurface(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?
    ): Boolean {
        if (pkg != PKG_YOUTUBE_MUSIC && event.packageName != PKG_YOUTUBE_MUSIC) return false
        val targetNode = root ?: source ?: return false
        return safeFindByViewId(targetNode, YOUTUBE_MUSIC_SECTION_LIST_ID).isNotEmpty()
    }

    fun isYouTubeShortsSurface(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?
    ): Boolean {
        if (!isYouTubeShortsPackage(pkg)) return false
        if (!isActiveNavigationEvent(event.eventType)) return false

        val targetNode = root ?: source
        if (targetNode != null) {
            val exactIds = listOf(
                "$pkg:id/reel_recycler",
                "$pkg:id/reel_player_page_container",
                "$pkg:id/reel_watch_fragment_root",
                "$pkg:id/shorts_player_page_container",
                "$pkg:id/shorts_video_container"
            )
            for (id in exactIds) {
                if (safeFindByViewId(targetNode, id).isNotEmpty()) {
                    return true
                }
            }
        }

        if (event.eventType in NAV_OR_CLICK_EVENTS) {
            if (textContainsAny(event.text, YOUTUBE_SHORTS_KEYWORD)) return true
            if (textContainsAny(event.contentDescription, YOUTUBE_SHORTS_KEYWORD)) return true
        }
        if (textContainsAny(event.className, YOUTUBE_CLASS_KEYWORDS)) return true
        if (selectedNodeContainsAny(root, YOUTUBE_SHORTS_KEYWORD, maxDepth = 7, maxNodes = 120)) return true
        if (visibleNodeContainsAny(source, YOUTUBE_SOURCE_ID_NEEDLES, maxDepth = 4, maxNodes = 50)) return true
        if (visibleNodeContainsAny(root, YOUTUBE_ROOT_ID_NEEDLES, maxDepth = 7, maxNodes = 120)) return true

        return false
    }

    fun isSnapchatStoriesSurface(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?
    ): Boolean {
        if (pkg != PKG_SNAPCHAT && event.packageName != PKG_SNAPCHAT) return false

        if (event.eventType == EVENT_VIEW_CLICKED &&
            safeFindByViewId(source, SNAPCHAT_SPOTLIGHT_ID).isNotEmpty()
        ) {
            return true
        }
        if (event.eventType == EVENT_VIEW_CLICKED &&
            safeFindByViewId(source, SNAPCHAT_COMMUNITY_ID).isNotEmpty()
        ) {
            return true
        }

        val prevFromRoot = runCatching { root?.focusSearch(FOCUS_BACKWARD) }.getOrNull()
        if (safeFindByViewId(prevFromRoot, SNAPCHAT_LARGE_STORY_ID).isNotEmpty()) {
            return true
        }

        val nextFromRoot = runCatching { root?.focusSearch(FOCUS_FORWARD) }.getOrNull()
        if (safeFindByViewId(nextFromRoot, SNAPCHAT_LARGE_STORY_ID).isNotEmpty()) {
            return true
        }

        val prevFromSource = runCatching { source?.focusSearch(FOCUS_BACKWARD) }.getOrNull()
        if (runCatching { prevFromSource?.viewIdResourceName }.getOrNull() == SNAPCHAT_RECYCLER_VIEW_ID) {
            return true
        }

        return false
    }

    fun isSnapchatWebViewSurface(pkg: String, event: SocialFeedEvent): Boolean {
        if (pkg != PKG_SNAPCHAT && event.packageName != PKG_SNAPCHAT) return false
        return event.className.contains("android.webkit.WebView")
    }

    fun evaluateNativeEvent(
        pkg: String,
        event: SocialFeedEvent,
        source: InspectableNode?,
        root: InspectableNode?,
        settings: DetoxSettingsRepository
    ): SocialFeedBlockMatch? {
        if (settings.isBlockTikTokEnabled &&
            (isTikTokPackage(pkg) || isTikTokPackage(event.packageName))
        ) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_TIKTOK,
                title = "TikTok Blocked",
                message = "TikTok is blocked by Night Guard."
            )
        }
        if (settings.isBlockSnapchatWebViewEnabled && isSnapchatWebViewSurface(pkg, event)) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_SNAPCHAT_WEBVIEW,
                title = "Snapchat Browser Blocked",
                message = "Snapchat in-app browser is blocked by Night Guard."
            )
        }
        if (settings.isBlockYtShortsEnabled &&
            (isYouTubeMusicShortsSurface(pkg, event, source, root) ||
                isYouTubeShortsSurface(pkg, event, source, root))
        ) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_YT_SHORTS,
                title = "YouTube Shorts Blocked",
                message = "YouTube Shorts is blocked by Night Guard."
            )
        }
        if (settings.isBlockInstaReelsEnabled && isInstagramReelsSurface(pkg, event, source, root)) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_INSTA_REELS,
                title = "Instagram Reels Blocked",
                message = "Instagram Reels is blocked by Night Guard."
            )
        }
        if (settings.isBlockInstaSearchEnabled && isInstagramSearchSurface(pkg, event, root)) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_INSTA_SEARCH,
                title = "Instagram Explore Blocked",
                message = "Instagram Search & Explore is blocked by Night Guard."
            )
        }
        if (settings.isBlockSnapchatStoriesEnabled &&
            isSnapchatStoriesSurface(pkg, event, source, root)
        ) {
            return SocialFeedBlockMatch(
                featureKey = KEY_BLOCK_SNAPCHAT_STORIES,
                title = "Snapchat Feeds Blocked",
                message = "Snapchat Stories & Spotlight are blocked by Night Guard."
            )
        }
        return null
    }

    fun evaluateBrowserUrl(
        rawUrl: String,
        packageName: String,
        settings: DetoxSettingsRepository?
    ): ContentMatchResult? {
        if (settings == null) return null
        if (packageName == PKG_MESSENGER) return null
        if (!settings.isBlockInstaSearchEnabled &&
            !settings.isBlockYtShortsEnabled &&
            !settings.isBlockTikTokEnabled
        ) {
            return null
        }

        val url = rawUrl.lowercase(Locale.ENGLISH)
        return when {
            settings.isBlockTikTokEnabled && isTikTokUrl(rawUrl) ->
                ContentMatchResult(
                    shouldBlock = true,
                    title = "TikTok Blocked",
                    message = "TikTok is blocked by Night Guard.",
                    category = "BLOCK_TIKTOK",
                    matchedTerm = "tiktok.com"
                )

            settings.isBlockInstaSearchEnabled && url.contains("instagram.com/explore") ->
                ContentMatchResult(
                    shouldBlock = true,
                    title = "Instagram Explore Blocked",
                    message = "Instagram Search & Explore is blocked by Night Guard.",
                    category = "BLOCK_INSTA_SEARCH",
                    matchedTerm = "instagram.com/explore"
                )

            settings.isBlockYtShortsEnabled && isYouTubeShortsUrl(url) ->
                ContentMatchResult(
                    shouldBlock = true,
                    title = "YouTube Shorts Blocked",
                    message = "YouTube Shorts is blocked by Night Guard.",
                    category = "BLOCK_YT_SHORTS",
                    matchedTerm = "youtube.com/shorts"
                )

            else -> null
        }
    }

    private fun safeFindByViewId(
        node: InspectableNode?,
        viewId: String
    ): List<InspectableNode> {
        if (node == null) return emptyList()
        return runCatching { node.findByViewId(viewId) }.getOrDefault(emptyList())
    }
}
