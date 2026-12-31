package com.v2ray.ang.ui.perappproxy

/** Initial selection only; this policy never enables per-app routing or bypass mode. */
internal object PerAppDefaults {
    val pinnedPackages = listOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "com.openai.chatgpt",
        "com.instagram.android",
        "com.whatsapp",
        "com.android.chrome",
        "com.google.android.googlequicksearchbox",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.music",
    )

    private val ranks = pinnedPackages.withIndex().associate { it.value to it.index }

    fun rank(name: String): Int = ranks[name] ?: Int.MAX_VALUE

    fun selectionFor(installedPackages: Collection<String>, saved: Set<String>?): Set<String> {
        if (saved != null) return saved.toSet()
        val installed = installedPackages.toHashSet()
        return pinnedPackages.filterTo(linkedSetOf()) { it in installed }
    }
}
