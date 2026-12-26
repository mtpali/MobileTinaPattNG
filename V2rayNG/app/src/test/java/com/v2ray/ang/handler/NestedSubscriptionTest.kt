package com.v2ray.ang.handler

import com.v2ray.ang.dto.UrlContentRequest
import okhttp3.Headers
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.Base64

class NestedSubscriptionTest {
    private val primary = UrlContentRequest("https://panel.example/a#name", userAgent = "custom", requestHeaders = "private")
    private val target = "https://other.example/b?token=x%2By"
    private val config = "vless://example@host.example:443#test"
    private fun encoded(text: String) = Base64.getEncoder().encodeToString(text.toByteArray()).chunked(12).joinToString("\n")
    private fun reply(text: String) = NestedSubscription.Response(text, Headers.Builder().build())

    @Test fun directAndMixedPayloadsNeverStartAnotherRequest() {
        for (text in listOf(config, "$target\n$config", "$target\n$target", "$target trailing", "ftp://other.example/a")) {
            for (body in listOf(text, encoded(text))) {
                var count = 0
                val response = NestedSubscription.resolve(primary, { true }) { count++; reply(body) }
                assertEquals(text, response?.body)
                assertEquals(1, count)
            }
        }
    }

    @Test fun bothHopsAcceptPlainAndBase64WithoutReplacingPrimaryOrLeakingHeaders() {
        for (wrapper in listOf("\uFEFF $target\n", encoded(target))) {
            for (body in listOf(config, encoded(config))) {
                val requests = mutableListOf<UrlContentRequest>()
                val response = NestedSubscription.resolve(primary, { true }) { request ->
                    requests += request
                    if (requests.size == 1) NestedSubscription.Response(wrapper,
                        Headers.Builder().add("Subscription-Userinfo", "total=100").build()) else reply(body)
                }
                assertEquals(config, response?.body)
                assertEquals("total=100", response?.headers?.get("Subscription-Userinfo"))
                assertEquals(listOf("https://panel.example/a#name", target), requests.map { it.url })
                assertNull(requests.last().requestHeaders)
                assertNull(requests.last().userAgent)
                assertEquals("https://panel.example/a#name", primary.url)
            }
        }
    }

    @Test fun noisyBase64UsesPattDecoderOncePerResponseAndPreservesPrimaryUrl() {
        val requests = mutableListOf<String?>()
        val response = NestedSubscription.resolve(primary, { true }) {
            requests.add(it.url)
            val payload = if (requests.size == 1) target else config
            reply(encoded(payload).trimEnd('=') + "🌐")
        }
        assertEquals(listOf(primary.url, target), requests)
        assertEquals(config, response?.body)
        assertEquals("https://panel.example/a#name", primary.url)
    }

    @Test fun respectsOriginAndHttpPolicy() {
        for (url in listOf("https://panel.example/b", "http://panel.example/b", "https://panel.example:8443/b")) {
            var calls = 0
            val response = NestedSubscription.resolve(primary, { true }) {
                if (++calls == 1) reply(url) else {
                    assertEquals(if (url == "https://panel.example/b") "private" else null, it.requestHeaders)
                    reply(config)
                }
            }
            assertEquals(config, response?.body)
        }
        var attempts = 0
        assertNull(NestedSubscription.resolve(primary, { false }) { attempts++; reply("http://panel.example/b") })
        assertEquals(1, attempts)
    }

    @Test fun rejectsLoopsThirdHopsAndMissingResponses() {
        var calls = 0
        assertNull(NestedSubscription.resolve(primary, { true }) { calls++; reply("https://panel.example/a#new") })
        assertEquals(1, calls)
        for (last in listOf(null, reply(""), reply(encoded(target)), reply("https://third.example/"))) {
            calls = 0
            assertNull(NestedSubscription.resolve(primary, { true }) { if (++calls == 1) reply(target) else last })
            assertEquals(2, calls)
        }
    }
}
