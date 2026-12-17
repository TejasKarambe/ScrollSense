package com.scrollsense.app.tracking.inspector

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InspectedNodeSnapshot(
    val depth: Int,
    val className: String,
    val viewIdResourceName: String?,
    val isScrollable: Boolean,
    val isPassword: Boolean,
    val textSummary: String?,
    val developerText: String?,
    val contentDescription: String?,
    val reportedChildCount: Int,
    val children: List<InspectedNodeSnapshot>,
)

data class InspectedEventRecord(
    val sequenceNumber: Long,
    val timestampMillis: Long,
    val packageName: String,
    val windowClassName: String,
    val eventTypeCode: Int,
    val eventTypeName: String,
    val fromIndex: Int,
    val toIndex: Int,
    val itemCount: Int,
    val scrollX: Int,
    val scrollY: Int,
    val rootAvailable: Boolean,
    val totalNodesCaptured: Int,
    val truncatedByLimits: Boolean,
    val resourceIds: List<String>,
    val classNames: List<String>,
    val scrollableNodesCount: Int,
    val contentDescriptions: List<String>,
    val rootNode: InspectedNodeSnapshot?,
)

object DiagnosticReportFormatter {

    fun formatTimestamp(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return formatter.format(Date(timestampMillis))
    }

    fun formatEventReport(
        record: InspectedEventRecord,
        includeDeveloperText: Boolean = false,
    ): String = buildString {
        appendLine("Event #${record.sequenceNumber} [${formatTimestamp(record.timestampMillis)}]")
        appendLine("Package: ${record.packageName}")
        appendLine("Window Class: ${record.windowClassName}")
        appendLine("Event Type: ${record.eventTypeName} (${record.eventTypeCode})")
        appendLine("Root Node: ${if (record.rootAvailable) "Available" else "Unavailable"}")
        appendLine(
            "Indices: from=${record.fromIndex}, to=${record.toIndex}, count=${record.itemCount}, scroll=(${record.scrollX}, ${record.scrollY})"
        )
        appendLine(
            "Nodes Captured: ${record.totalNodesCaptured}${if (record.truncatedByLimits) " (truncated)" else ""}"
        )
        appendLine("Resource IDs (${record.resourceIds.size}):")
        if (record.resourceIds.isEmpty()) {
            appendLine("  (none)")
        } else {
            record.resourceIds.forEach { appendLine("  - $it") }
        }
        appendLine("View Classes (${record.classNames.size}):")
        record.classNames.forEach { appendLine("  - $it") }
        if (record.contentDescriptions.isNotEmpty()) {
            appendLine("Content Descriptions (${record.contentDescriptions.size}):")
            record.contentDescriptions.forEach { appendLine("  - $it") }
        }
        record.rootNode?.let { root ->
            appendLine("Hierarchy:")
            appendNodeTree(this, root, includeDeveloperText)
        }
    }

    private fun appendNodeTree(
        builder: StringBuilder,
        node: InspectedNodeSnapshot,
        includeDeveloperText: Boolean,
    ) {
        val indent = "  ".repeat(node.depth + 1)
        val idPart = node.viewIdResourceName?.let { " id=$it" }.orEmpty()
        val scrollPart = if (node.isScrollable) " [scrollable]" else ""
        val descPart = node.contentDescription?.let { " desc=\"$it\"" }.orEmpty()
        val textValue = if (includeDeveloperText && !node.isPassword) {
            node.developerText ?: node.textSummary
        } else {
            node.textSummary
        }
        val textPart = textValue?.let { " text=\"$it\"" }.orEmpty()

        builder.appendLine("$indent${node.className}$idPart$scrollPart$descPart$textPart")
        node.children.forEach { child ->
            appendNodeTree(builder, child, includeDeveloperText)
        }
    }
}
