package com.v2ray.ang.handler

import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.MobileTinaImportNormalizer
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Base64

/** Resolves at most one body link. Only the caller owns the stored subscription and its original URL. */
internal object NestedSubscription {
    data class Response(val body: String, val headers: Headers)

    fun resolve(
        primary: UrlContentRequest,
        permitted: (String) -> Boolean,
        fetch: (UrlContentRequest) -> Response?,
    ): Response? {
        val original = primary.url?.toHttpUrlOrNull() ?: return null
        val first = fetch(primary) ?: return null
        val text = unpack(first.body)
        val link = singleLink(text) ?: return first.copy(body = text)
        val target = link.toHttpUrlOrNull() ?: return null
        if (original.newBuilder().fragment(null).build() == target.newBuilder().fragment(null).build()) return null
        if (!permitted(target.toString())) return null

        val sameOrigin = original.scheme == target.scheme && original.host == target.host && original.port == target.port
        val next = primary.copy(
            url = target.toString(),
            requestHeaders = primary.requestHeaders.takeIf { sameOrigin },
            userAgent = primary.userAgent.takeIf { sameOrigin },
        )
        val second = fetch(next) ?: return null
        val configs = unpack(second.body)
        if (configs.isBlank() || singleLink(configs) != null) return null
        // Some panels return quota on the wrapper and profile metadata on the final endpoint.
        val headers = second.headers.newBuilder()
        for (key in listOf("Subscription-Userinfo", "Profile-Title", "Support-Url", "Profile-Web-Page-Url")) {
            if (second.headers[key].isNullOrBlank()) first.headers[key]?.let { headers.set(key, it) }
        }
        return Response(configs, headers.build())
    }

    private fun singleLink(text: String): String? {
        if (!text.startsWith("https://", true) && !text.startsWith("http://", true)) return null
        if (text.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        return text
    }

    private fun unpack(body: String): String {
        val raw = MobileTinaImportNormalizer.normalize(body).orEmpty()
        if (raw.isEmpty() || ':' in raw || raw.startsWith('{') || raw.startsWith('[')) return raw
        val encoded = raw.filterNot { it.isWhitespace() }
        val decoder = if ('-' in encoded || '_' in encoded) Base64.getUrlDecoder() else Base64.getDecoder()
        return try {
            MobileTinaImportNormalizer.normalize(decoder.decode(encoded).toString(Charsets.UTF_8)).orEmpty()
        } catch (_: IllegalArgumentException) {
            raw
        }
    }
}
