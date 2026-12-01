package com.v2ray.ang.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MobileTinaImportNormalizerTest {
    @Test
    fun removesClipboardFormattingCharactersBeforeRawIni() {
        val raw = "\uFEFF\u200B  [Interface]\nAddress = 10.187.192.50/30\n\n[Peer]"
        assertEquals("[Interface]\nAddress = 10.187.192.50/30\n\n[Peer]", MobileTinaImportNormalizer.normalize(raw))
    }

    @Test
    fun unwrapsHashPrefixedBase64Payload() {
        assertEquals("W3BlZXJd", MobileTinaImportNormalizer.normalize("#W3BlZXJd"))
    }

    @Test
    fun leavesOrdinaryCommentsAndInvalidHashPayloadsUntouched() {
        assertEquals("# comment\n[Interface]", MobileTinaImportNormalizer.normalize("# comment\n[Interface]"))
        assertEquals("#bad!", MobileTinaImportNormalizer.normalize("#bad!"))
    }
}
