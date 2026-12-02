package com.v2ray.ang.ui

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.v2ray.ang.core.LauncherManager

/** The VPN widget shows only the system's VPN consent dialog when necessary. */
class WidgetPermissionActivity : ComponentActivity() {
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (!isFinishing && result.resultCode == RESULT_OK && VpnService.prepare(this) == null) {
            LauncherManager.startServiceFromToggle(this)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val permission = VpnService.prepare(this)
        if (permission == null) {
            LauncherManager.startServiceFromToggle(this)
            finish()
        } else {
            consent.launch(permission)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        finish()
    }
}
