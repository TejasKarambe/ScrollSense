package com.scrollsense.app.tracking.engine

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.security.MessageDigest
import javax.inject.Inject

class AccessibilityEventProcessor @Inject constructor() {

    fun process(
        event: AccessibilityEvent,
        rootNodeProvider: () -> AccessibilityNodeInfo?,
        timestampMillis: Long,
        pageContainerViewId: String? = null,
        pageContainerContentDescription: String? = null,
        markerContentDescriptions: Set<String> = emptySet(),
        stopCaptureBeforeViewId: String? = null,
        captureTextInPageContainer: Boolean = false,
    ): AccessibilityEventSnapshot? {
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return null
        val windowClassName = event.className?.toString().orEmpty()

        val root = rootNodeProvider()
        val viewIds = LinkedHashSet<String>()
        val classNames = LinkedHashSet<String>()
        val matchedMarkers = LinkedHashSet<String>()
        val containers = mutableListOf<CapturedContainer>()
        var hasScrollablePager = false
        var hasEditText = false
        var recyclerViewCount = 0

        if (root != null) {
            val visited = HashSet<AccessibilityNodeInfo>()
            var nodeCount = 0
            try {
                fun walk(
                    node: AccessibilityNodeInfo,
                    depth: Int,
                    activeBucket: CapturedContainer?,
                ) {
                    if (depth > MAX_DEPTH || nodeCount >= MAX_NODES) return
                    if (!visited.add(node)) return
                    nodeCount++

                    val viewId = node.viewIdResourceName?.takeIf { it.isNotBlank() }
                    if (viewId != null) {
                        viewIds.add(viewId)
                    }
                    val cls = node.className?.toString()?.takeIf { it.isNotBlank() }
                    if (cls != null) {
                        classNames.add(cls)
                        if (cls == EDIT_TEXT_CLASS) {
                            hasEditText = true
                        }
                        if (cls.endsWith("RecyclerView")) {
                            recyclerViewCount++
                        }
                    }
                    if (node.isScrollable) {
                        hasScrollablePager = true
                    }

                    val rawDesc = node.contentDescription?.toString()?.trim()
                    if (!rawDesc.isNullOrEmpty() && rawDesc in markerContentDescriptions) {
                        matchedMarkers.add(rawDesc)
                    }

                    var nextBucket = activeBucket
                    if (nextBucket != null && stopCaptureBeforeViewId != null && viewId == stopCaptureBeforeViewId) {
                        nextBucket.stoppedByDelimiter = true
                    }

                    val matchesViewIdContainer = pageContainerViewId != null && viewId == pageContainerViewId
                    val matchesDescContainer = pageContainerContentDescription != null &&
                        rawDesc == pageContainerContentDescription

                    if (nextBucket == null && (matchesViewIdContainer || matchesDescContainer)) {
                        val rect = Rect()
                        @Suppress("DEPRECATION")
                        node.getBoundsInScreen(rect)
                        if (node.isVisibleToUser || rect.isEmpty) {
                            val area = rect.width().coerceAtLeast(0).toLong() *
                                rect.height().coerceAtLeast(0).toLong()
                            val bucket = CapturedContainer(area = area)
                            containers.add(bucket)
                            nextBucket = bucket
                        }
                    } else if (nextBucket != null &&
                        !nextBucket.stoppedByDelimiter &&
                        !node.isPassword &&
                        cls != RADIO_BUTTON_CLASS
                    ) {
                        if (!rawDesc.isNullOrEmpty() && isStableIdentityLabel(rawDesc)) {
                            nextBucket.labels.add(rawDesc)
                        }
                        if (captureTextInPageContainer && cls == TEXT_VIEW_CLASS) {
                            val txt = node.text?.toString()?.trim()
                            if (!txt.isNullOrEmpty()) {
                                nextBucket.labels.add("txt:$txt")
                            }
                        }
                    }

                    if (depth < MAX_DEPTH && nodeCount < MAX_NODES) {
                        val childCount = node.childCount.coerceAtLeast(0)
                        for (i in 0 until childCount) {
                            if (nodeCount >= MAX_NODES) break
                            val child = try {
                                node.getChild(i)
                            } catch (_: IllegalStateException) {
                                null
                            } ?: continue
                            try {
                                walk(child, depth + 1, nextBucket)
                            } finally {
                                if (child !== node) {
                                    recycleSafely(child)
                                }
                            }
                        }
                    }
                }
                walk(root, 0, activeBucket = null)
            } finally {
                recycleSafely(root)
            }
        }

        val primaryContainerSignals = containers
            .filter { it.labels.isNotEmpty() }
            .maxByOrNull { it.area }
            ?.labels
            .orEmpty()

        val pageKey = buildStructuralPageKey(
            packageName = packageName,
            windowClassName = windowClassName,
            containerSignals = primaryContainerSignals,
            toIndex = event.toIndex,
            fromIndex = event.fromIndex,
            itemCount = event.itemCount,
        )

        return AccessibilityEventSnapshot(
            packageName = packageName,
            windowClassName = windowClassName,
            eventType = event.eventType,
            timestampMillis = timestampMillis,
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            itemCount = event.itemCount,
            scrollX = event.scrollX,
            scrollY = event.scrollY,
            viewIds = viewIds,
            classNames = classNames,
            hasScrollablePager = hasScrollablePager,
            hasEditText = hasEditText,
            recyclerViewCount = recyclerViewCount,
            matchedContentDescriptions = matchedMarkers,
            structuralPageKey = pageKey,
        )
    }

    private fun isStableIdentityLabel(label: String): Boolean {
        val lower = label.lowercase()
        if (lower == "share this video" || lower == "subscribe" || lower == "subscribed") {
            return false
        }
        if (lower.startsWith("view ") && lower.contains("comment")) {
            return false
        }
        if (lower.startsWith("remix this short")) {
            return false
        }
        if (lower.startsWith("like this video") || lower.startsWith("dislike this video")) {
            return false
        }
        return true
    }

    private fun buildStructuralPageKey(
        packageName: String,
        windowClassName: String,
        containerSignals: List<String>,
        toIndex: Int,
        fromIndex: Int,
        itemCount: Int,
    ): String? {
        if (containerSignals.isNotEmpty()) {
            val digest = sha256Short(containerSignals.joinToString("\u0000"))
            return "$packageName|container:$digest"
        }
        val index = toIndex.takeIf { it >= 0 } ?: fromIndex.takeIf { it >= 0 } ?: return null
        return "$packageName|$windowClassName|$index|$itemCount"
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                @Suppress("DEPRECATION")
                node.recycle()
            } catch (_: IllegalStateException) {
                // Already recycled.
            }
        }
    }

    private class CapturedContainer(
        val area: Long,
        val labels: MutableList<String> = mutableListOf(),
        var stoppedByDelimiter: Boolean = false,
    )

    private companion object {
        const val MAX_DEPTH = 14
        const val MAX_NODES = 140
        const val RADIO_BUTTON_CLASS = "android.widget.RadioButton"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_VIEW_CLASS = "android.widget.TextView"
    }
}
