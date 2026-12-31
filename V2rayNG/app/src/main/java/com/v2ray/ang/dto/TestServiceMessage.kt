package com.v2ray.ang.dto

import java.io.Serializable

data class TestServiceMessage(
    val key: Int,
    val subscriptionId: String = "",
    val serverGuids: List<String> = emptyList(),
    val onlyTcp: Boolean = false,
    val smartBatchId: Long? = null,
    val smartRetry: Boolean = false,
) : Serializable {
    companion object { const val SMART_BATCH_STARTED_PREFIX = "smart-batch-started:" }
}

