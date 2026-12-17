package com.scrollsense.app.tracking.engine

data class AccessibilityEventSnapshot(
    val packageName: String,
    val windowClassName: String,
    val eventType: Int,
    val timestampMillis: Long,
    val fromIndex: Int,
    val toIndex: Int,
    val itemCount: Int,
    val scrollX: Int,
    val scrollY: Int,
    val viewIds: Set<String>,
    val classNames: Set<String>,
    val hasScrollablePager: Boolean,
    val hasEditText: Boolean = false,
    val recyclerViewCount: Int = 0,
    val matchedContentDescriptions: Set<String> = emptySet(),
    val structuralPageKey: String?,
)
