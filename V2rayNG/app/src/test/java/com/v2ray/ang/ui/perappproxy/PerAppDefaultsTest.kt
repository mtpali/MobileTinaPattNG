package com.v2ray.ang.ui.perappproxy

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PerAppDefaultsTest {
    @Test fun firstLoadChecksAllInstalledPinnedAppsOnly() {
        val pinned = setOf(
            "org.telegram.messenger", "org.telegram.messenger.web", "com.openai.chatgpt",
            "com.instagram.android", "com.whatsapp", "com.android.chrome",
            "com.google.android.googlequicksearchbox", "com.google.android.youtube", "com.google.android.apps.youtube.music",
        )
        assertEquals(pinned, PerAppDefaults.selectionFor(pinned + "com.example.notes", null))
    }

    @Test fun absentPinnedAppsAreNotAddedToInitialSelection() {
        assertEquals(setOf("org.telegram.messenger", "com.android.chrome"), PerAppDefaults.selectionFor(listOf("com.example.notes", "org.telegram.messenger", "com.android.chrome"), null))
    }

    @Test fun savedEmptySelectionStaysEmptyAfterReopening() {
        assertEquals(emptySet<String>(), PerAppDefaults.selectionFor(listOf("org.telegram.messenger", "com.whatsapp"), emptySet()))
    }

    @Test fun existingCustomSelectionIsPreserved() {
        assertEquals(setOf("com.example.notes"), PerAppDefaults.selectionFor(listOf("com.example.notes", "org.telegram.messenger"), setOf("com.example.notes")))
    }
}
