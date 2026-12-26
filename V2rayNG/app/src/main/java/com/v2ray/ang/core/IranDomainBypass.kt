package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.v2ray.ang.dto.ConfigResult
import com.v2ray.ang.AppConfig

/** Apply the Iran preset's exact suffix rule without replacing a user's other rules. */
internal object IranDomainBypass {
    const val DOMAIN_RULE = "domain:ir"
    private const val DIRECT_TAG = "mobiletina-ir-direct"

    fun applyToRuntimeConfig(result: ConfigResult, enabled: Boolean, allowDestinationOverride: Boolean): ConfigResult {
        if (!enabled || !result.status) return result
        val config = JsonParser.parseString(result.content).takeIf { it.isJsonObject }?.asJsonObject ?: return result
        apply(config, allowDestinationOverride)
        return result.copy(content = config.toString())
    }

    fun apply(config: JsonObject, allowDestinationOverride: Boolean) {
        val outbounds = config.array("outbounds")
        val direct = outbounds.firstOrNull { element ->
            if (!element.isJsonObject) return@firstOrNull false
            val outbound = element.asJsonObject
            // P86 also uses freedom for its blocking outbound. Never reuse a filtered exit.
            val settings = outbound.child("settings")
            outbound.string("protocol") == "freedom" && !outbound.string("tag").isNullOrBlank() &&
                outbound.string("tag") != AppConfig.TAG_EXIT_NODE &&
                outbound.string("tag") != AppConfig.TAG_BLOCKED &&
                settings?.has("firewall") != true && settings?.has("finalRules") != true &&
                settings?.string("redirect").isNullOrBlank() &&
                outbound.get("proxySettings").let { it == null || it.isJsonNull } &&
                outbound.child("streamSettings")?.child("sockopt")?.string("dialerProxy").isNullOrBlank()
        }?.asJsonObject
        val directTag = direct?.string("tag") ?: run {
            val used = outbounds.filter { it.isJsonObject }.mapNotNull { it.asJsonObject.string("tag") }.toSet()
            var tag = DIRECT_TAG
            while (tag in used) tag += "-direct"
            outbounds.add(JsonObject().apply {
                addProperty("tag", tag)
                addProperty("protocol", "freedom")
                add("settings", JsonObject())
            })
            tag
        }
        val routing = config.obj("routing")
        val originalRules = routing.array("rules")
        val rule = JsonObject().apply {
            addProperty("type", "field")
            addProperty("outboundTag", directTag)
            add("domain", JsonArray().apply { add(DOMAIN_RULE) })
        }
        // Keep PattNG's dedicated Aether exit and DNS-module routes ahead of user traffic.
        // The suffix rule is first among ordinary traffic rules, before any catch-all.
        val existing = originalRules.filter { it != rule }
        val infrastructure = existing.takeWhile { element ->
            val candidate = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@takeWhile false
            val tags = candidate.get("inboundTag")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { tag -> tag.isJsonPrimitive }?.asString }.orEmpty()
            tags.isNotEmpty() && tags.all {
                it in setOf(AppConfig.TAG_SECONDARY_SOCKS, AppConfig.TAG_DNS, AppConfig.TAG_DOMESTIC_DNS)
            } && candidate.keySet().all { it in setOf("type", "inboundTag", "outboundTag", "balancerTag") }
        }
        routing.add("rules", JsonArray().apply {
            infrastructure.forEach { add(it) }
            add(rule)
            existing.drop(infrastructure.size).forEach { add(it) }
        })
        config.get("inbounds")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
            if (!element.isJsonObject) return@forEach
            val inbound = element.asJsonObject
            if (inbound.string("tag") == AppConfig.TAG_SECONDARY_SOCKS) return@forEach
            if (inbound.string("protocol") !in setOf("socks", "http", "mixed", "tun", "dokodemo-door")) return@forEach
            if (inbound.string("port") == "53") return@forEach
            val sniffing = inbound.obj("sniffing")
            sniffing.addProperty("enabled", true)
            sniffing.addProperty("metadataOnly", false)
            // General destination rewriting stays off unless the user explicitly enabled it.
            if (!allowDestinationOverride) sniffing.addProperty("routeOnly", true)
            val protocols = sniffing.array("destOverride")
            for (protocol in listOf("http", "tls", "quic")) {
                if (protocols.none { it.isJsonPrimitive && it.asString == protocol }) protocols.add(protocol)
            }
        }
    }

    private fun JsonObject.string(name: String): String? = get(name)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonObject.child(name: String): JsonObject? = get(name)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.obj(name: String): JsonObject = child(name) ?: JsonObject().also { add(name, it) }
    private fun JsonObject.array(name: String): JsonArray = get(name)?.takeIf { it.isJsonArray }?.asJsonArray
        ?: JsonArray().also { add(name, it) }
}
