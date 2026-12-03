package com.v2ray.ang.service

/** A queued Android start command can consume the selected GUID once and only from its own attempt. */
internal class SmartConnectHandoff {
    var owner: String? = null
        private set
    private var selectedGuid: String? = null

    val isPending: Boolean get() = owner != null

    fun begin(token: String) {
        owner = token
        selectedGuid = null
    }

    fun offer(token: String, guid: String): Boolean {
        if (owner != token) return false
        selectedGuid = guid
        return true
    }

    fun take(token: String?): String? {
        if (token == null || owner != token) return null
        return selectedGuid.also { selectedGuid = null }
    }

    fun clear() {
        owner = null
        selectedGuid = null
    }
}
