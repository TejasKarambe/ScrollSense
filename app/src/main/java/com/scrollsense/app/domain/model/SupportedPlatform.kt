package com.scrollsense.app.domain.model

enum class SupportedPlatform(
    val appName: String,
    val shortVideoLabel: String,
    val packageName: String,
) {
    INSTAGRAM(
        appName = "Instagram",
        shortVideoLabel = "Reels",
        packageName = "com.instagram.android",
    ),
    YOUTUBE(
        appName = "YouTube",
        shortVideoLabel = "Shorts",
        packageName = "com.google.android.youtube",
    ),
    FACEBOOK(
        appName = "Facebook",
        shortVideoLabel = "Reels",
        packageName = "com.facebook.katana",
    ),
    SNAPCHAT(
        appName = "Snapchat",
        shortVideoLabel = "Spotlight",
        packageName = "com.snapchat.android",
    ),
}
