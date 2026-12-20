package com.nightguard.detox.platform.accessibility

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.nightguard.detox.domain.engine.InspectableNode
import com.nightguard.detox.domain.engine.SocialFeedBlockMatch
import com.nightguard.detox.domain.engine.SocialFeedBlockerEngine
import com.nightguard.detox.domain.engine.SocialFeedEvent
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.concurrent.ConcurrentHashMap

class AndroidInspectableNode(
    private val node: AccessibilityNodeInfo
) : InspectableNode {
    override val text: String?
        get() = runCatching { node.text?.toString() }.getOrNull()

    override val contentDescription: String?
        get() = runCatching { node.contentDescription?.toString() }.getOrNull()

    override val viewIdResourceName: String?
        get() = runCatching { node.viewIdResourceName }.getOrNull()

    override val className: String?
        get() = runCatching { node.className?.toString() }.getOrNull()

    override val isVisibleToUser: Boolean
        get() = runCatching { node.isVisibleToUser }.getOrDefault(false)

    override val isSelected: Boolean
        get() = runCatching { node.isSelected }.getOrDefault(false)

    override val childCount: Int
        get() = runCatching { node.childCount }.getOrDefault(0)

    override fun getChild(index: Int): InspectableNode? {
        return runCatching { node.getChild(index) }.getOrNull()?.let(::AndroidInspectableNode)
    }

    override fun findByViewId(viewId: String): List<InspectableNode> {
        return runCatching { node.findAccessibilityNodeInfosByViewId(viewId) }
            .getOrNull()
            ?.map(::AndroidInspectableNode)
            ?: emptyList()
    }

    override fun focusSearch(direction: Int): InspectableNode? {
        return runCatching { node.focusSearch(direction) }.getOrNull()?.let(::AndroidInspectableNode)
    }
}

class SocialFeedInspector {

    companion object {
        private const val CONTENT_CHANGED_THROTTLE_MS = 250L
    }

    private val lastContentCheckByPackage = ConcurrentHashMap<String, Long>()

    fun shouldInspectEvent(
        eventType: Int,
        contentChangeTypes: Int,
        packageName: String?,
        settings: DetoxSettingsRepository,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val pkg = packageName?.trim()
        if (pkg.isNullOrEmpty()) return false
        if (!SocialFeedBlockerEngine.hasAnyNativeBlockerEnabled(settings)) return false
        if (!SocialFeedBlockerEngine.isTargetSocialPackage(pkg)) return false
        val isWholeAppTikTok = settings.isBlockTikTokEnabled &&
            SocialFeedBlockerEngine.isTikTokPackage(pkg)
        if (!isWholeAppTikTok &&
            !SocialFeedBlockerEngine.shouldProcessContentChange(eventType, contentChangeTypes, pkg)
        ) {
            return false
        }

        if (eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            lastContentCheckByPackage[pkg] = nowMs
            return true
        }

        val last = lastContentCheckByPackage[pkg] ?: 0L
        if (nowMs - last < CONTENT_CHANGED_THROTTLE_MS) {
            return false
        }
        lastContentCheckByPackage[pkg] = nowMs
        return true
    }

    fun inspect(
        event: AccessibilityEvent,
        effectivePkg: String,
        sourceNode: AccessibilityNodeInfo?,
        rootNode: AccessibilityNodeInfo?,
        settings: DetoxSettingsRepository
    ): SocialFeedBlockMatch? {
        val rawText = event.text.joinToString(", ") { it?.toString() ?: "" }
        val socialEvent = SocialFeedEvent(
            eventType = event.eventType,
            contentChangeTypes = event.contentChangeTypes,
            packageName = event.packageName?.toString() ?: effectivePkg,
            className = event.className?.toString() ?: "",
            text = SocialFeedBlockerEngine.stripBrackets(rawText),
            contentDescription = SocialFeedBlockerEngine.stripBrackets(
                event.contentDescription?.toString() ?: ""
            )
        )
        return SocialFeedBlockerEngine.evaluateNativeEvent(
            pkg = effectivePkg,
            event = socialEvent,
            source = sourceNode?.let(::AndroidInspectableNode),
            root = rootNode?.let(::AndroidInspectableNode),
            settings = settings
        )
    }
}
