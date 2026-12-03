package com.v2ray.ang.handler

import com.google.gson.JsonParser
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** A valid full custom config may explicitly renew the subscription by omitting the comment. */
internal data class CustomSubscriptionExpiry(val epochSeconds: Long?) {
    companion object {
        private val defaultZone = ZoneId.of("Asia/Tehran")

        fun parse(payload: String?): CustomSubscriptionExpiry? {
            val text = payload?.trim().orEmpty()
            if (!text.startsWith('{')) return null
            val config = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: return null
            if (config.get("inbounds")?.isJsonArray != true || config.get("outbounds")?.isJsonArray != true ||
                config.get("routing")?.isJsonObject != true
            ) return null
            val comment = config.get("_comment") ?: return CustomSubscriptionExpiry(null)
            if (!comment.isJsonPrimitive || !comment.asJsonPrimitive.isString) return null

            val value = comment.asString.trim()
            val seconds = runCatching { Instant.parse(value).epochSecond }.getOrNull()
                ?: runCatching { OffsetDateTime.parse(value).toEpochSecond() }.getOrNull()
                ?: runCatching { ZonedDateTime.parse(value).toEpochSecond() }.getOrNull()
                ?: runCatching { LocalDateTime.parse(value).atZone(defaultZone).toEpochSecond() }.getOrNull()
            return seconds?.takeIf { it > 0L }?.let(::CustomSubscriptionExpiry)
        }
    }
}
