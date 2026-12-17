package com.scrollsense.app.tracking.inspector

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

data class TraversalResult(
    val root: InspectedNodeSnapshot?,
    val totalNodesCaptured: Int,
    val truncatedByLimits: Boolean,
    val resourceIds: List<String>,
    val classNames: List<String>,
    val scrollableNodesCount: Int,
    val contentDescriptions: List<String>,
)

class AccessibilityNodeTraverser(
    private val maxDepth: Int = DEFAULT_MAX_DEPTH,
    private val maxNodes: Int = DEFAULT_MAX_NODES,
) {

    fun traverseAndRecycleRoot(
        rootNode: AccessibilityNodeInfo?,
        allowDeveloperText: Boolean,
    ): TraversalResult {
        if (rootNode == null) {
            return TraversalResult(
                root = null,
                totalNodesCaptured = 0,
                truncatedByLimits = false,
                resourceIds = emptyList(),
                classNames = emptyList(),
                scrollableNodesCount = 0,
                contentDescriptions = emptyList(),
            )
        }

        val state = TraversalState()
        return try {
            val rootSnapshot = traverseNode(
                node = rootNode,
                depth = 0,
                allowDeveloperText = allowDeveloperText,
                state = state,
            )
            TraversalResult(
                root = rootSnapshot,
                totalNodesCaptured = state.nodeCount,
                truncatedByLimits = state.truncated,
                resourceIds = state.resourceIds.toList(),
                classNames = state.classNames.toList(),
                scrollableNodesCount = state.scrollableCount,
                contentDescriptions = state.contentDescriptions.toList(),
            )
        } finally {
            recycleSafely(rootNode)
        }
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo,
        depth: Int,
        allowDeveloperText: Boolean,
        state: TraversalState,
    ): InspectedNodeSnapshot? {
        if (depth > maxDepth || state.nodeCount >= maxNodes) {
            state.truncated = true
            return null
        }

        if (!state.visited.add(node)) {
            return null
        }

        state.nodeCount++

        val className = node.className?.toString()?.takeIf { it.isNotBlank() } ?: UNKNOWN_CLASS
        state.classNames.add(className)

        val viewId = node.viewIdResourceName?.takeIf { it.isNotBlank() }
        if (viewId != null) {
            state.resourceIds.add(viewId)
        }

        val isScrollable = node.isScrollable
        if (isScrollable) {
            state.scrollableCount++
        }

        val isPassword = node.isPassword
        val contentDesc = sanitizeContentDescription(node.contentDescription, isPassword)
        if (contentDesc != null) {
            state.contentDescriptions.add(contentDesc)
        }

        val rawText = node.text?.toString()?.takeIf { it.isNotBlank() }
        val textSummary = redactText(rawText, isPassword)
        val developerText = if (allowDeveloperText && !isPassword) rawText else null

        val childCount = node.childCount.coerceAtLeast(0)
        val childSnapshots = mutableListOf<InspectedNodeSnapshot>()

        if (depth < maxDepth && state.nodeCount < maxNodes) {
            for (index in 0 until childCount) {
                if (state.nodeCount >= maxNodes) {
                    state.truncated = true
                    break
                }
                val childNode = try {
                    node.getChild(index)
                } catch (_: IllegalStateException) {
                    null
                } ?: continue

                try {
                    val snapshot = traverseNode(
                        node = childNode,
                        depth = depth + 1,
                        allowDeveloperText = allowDeveloperText,
                        state = state,
                    )
                    if (snapshot != null) {
                        childSnapshots.add(snapshot)
                    }
                } finally {
                    if (childNode !== node) {
                        recycleSafely(childNode)
                    }
                }
            }
        } else if (childCount > 0) {
            state.truncated = true
        }

        return InspectedNodeSnapshot(
            depth = depth,
            className = className,
            viewIdResourceName = viewId,
            isScrollable = isScrollable,
            isPassword = isPassword,
            textSummary = textSummary,
            developerText = developerText,
            contentDescription = contentDesc,
            reportedChildCount = childCount,
            children = childSnapshots,
        )
    }

    private fun sanitizeContentDescription(
        raw: CharSequence?,
        isPassword: Boolean,
    ): String? {
        if (isPassword) return REDACTED_PASSWORD
        val value = raw?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (value.length > MAX_CONTENT_DESC_LENGTH) {
            value.take(MAX_CONTENT_DESC_LENGTH) + "…"
        } else {
            value
        }
    }

    private fun redactText(rawText: String?, isPassword: Boolean): String? {
        if (isPassword) return REDACTED_PASSWORD
        if (rawText == null) return null
        return "[REDACTED (${rawText.length} chars)]"
    }

    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                @Suppress("DEPRECATION")
                node.recycle()
            } catch (_: IllegalStateException) {
                // Node already recycled or detached.
            }
        }
    }

    private class TraversalState {
        var nodeCount: Int = 0
        var scrollableCount: Int = 0
        var truncated: Boolean = false
        val visited = HashSet<AccessibilityNodeInfo>()
        val resourceIds = LinkedHashSet<String>()
        val classNames = LinkedHashSet<String>()
        val contentDescriptions = LinkedHashSet<String>()
    }

    companion object {
        const val DEFAULT_MAX_DEPTH = 12
        const val DEFAULT_MAX_NODES = 120
        const val MAX_CONTENT_DESC_LENGTH = 80
        const val UNKNOWN_CLASS = "(unknown)"
        const val REDACTED_PASSWORD = "[REDACTED password]"
    }
}
