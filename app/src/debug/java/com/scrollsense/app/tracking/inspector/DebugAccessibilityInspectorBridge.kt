package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugAccessibilityInspectorBridge @Inject constructor() : AccessibilityInspectorBridge {

    private val traverser = AccessibilityNodeTraverser()
    private val sequenceGenerator = AtomicLong(0L)

    private val _events = MutableStateFlow<List<InspectedEventRecord>>(emptyList())
    val events: StateFlow<List<InspectedEventRecord>> = _events.asStateFlow()

    private val _developerTextModeEnabled = MutableStateFlow(false)
    val developerTextModeEnabled: StateFlow<Boolean> = _developerTextModeEnabled.asStateFlow()

    override fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNodeProvider: () -> AccessibilityNodeInfo?,
    ) {
        val allowText = _developerTextModeEnabled.value
        val rootNode = rootNodeProvider()
        val traversal = traverser.traverseAndRecycleRoot(
            rootNode = rootNode,
            allowDeveloperText = allowText,
        )

        val record = InspectedEventRecord(
            sequenceNumber = sequenceGenerator.incrementAndGet(),
            timestampMillis = event.eventTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            packageName = event.packageName?.toString().orEmpty(),
            windowClassName = event.className?.toString()?.takeIf { it.isNotBlank() } ?: "(none)",
            eventTypeCode = event.eventType,
            eventTypeName = eventTypeLabel(event.eventType),
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            itemCount = event.itemCount,
            scrollX = event.scrollX,
            scrollY = event.scrollY,
            rootAvailable = rootNode != null,
            totalNodesCaptured = traversal.totalNodesCaptured,
            truncatedByLimits = traversal.truncatedByLimits,
            resourceIds = traversal.resourceIds,
            classNames = traversal.classNames,
            scrollableNodesCount = traversal.scrollableNodesCount,
            contentDescriptions = traversal.contentDescriptions,
            rootNode = traversal.root,
        )

        recordSnapshot(record)
    }

    internal fun recordSnapshot(record: InspectedEventRecord) {
        _events.update { current ->
            val updated = current + record
            if (updated.size > MAX_BUFFERED_EVENTS) {
                updated.takeLast(MAX_BUFFERED_EVENTS)
            } else {
                updated
            }
        }
    }

    fun setDeveloperTextModeEnabled(enabled: Boolean) {
        _developerTextModeEnabled.value = enabled
        if (!enabled) {
            // Immediately scrub any temporarily captured developer text from RAM.
            _events.update { list ->
                list.map { record ->
                    record.copy(rootNode = record.rootNode?.let(::scrubDeveloperText))
                }
            }
        }
    }

    fun clearEvents() {
        _events.value = emptyList()
    }

    private fun scrubDeveloperText(node: InspectedNodeSnapshot): InspectedNodeSnapshot {
        return node.copy(
            developerText = null,
            children = node.children.map(::scrubDeveloperText),
        )
    }

    companion object {
        const val MAX_BUFFERED_EVENTS = 100

        fun eventTypeLabel(eventType: Int): String = when (eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "TYPE_WINDOW_STATE_CHANGED"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "TYPE_WINDOW_CONTENT_CHANGED"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "TYPE_VIEW_SCROLLED"
            else -> "EVENT_$eventType"
        }
    }
}
