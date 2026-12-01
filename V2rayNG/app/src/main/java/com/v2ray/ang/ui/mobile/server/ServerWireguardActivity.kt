package com.v2ray.ang.ui.mobile.server

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.compose.FormTextField
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem

class ServerWireguardActivity : BaseServerActivity() {

    override val serverConfigType: EConfigType = EConfigType.WIREGUARD

    @Composable
    override fun EditorContent() {
        val scope = rememberCoroutineScope()
        val uiState = rememberSaveable(saver = ServerUiState.Saver) {
            ServerUiState.from(
                initialConfig = initialConfig
            )
        }.apply {
            configType = EConfigType.WIREGUARD
        }

        ServerEditorScaffold(
            title = serverConfigType.toString(),
            onSaveClick = { saveServer(uiState) }
        ) {
            CommonBasicFields(uiState)
            WireguardProtocolFields(uiState)
            AmneziaFields(uiState)
            CommonDialModeField(uiState)
            CommonTargetStrategyField(uiState)

        }
    }

    @Composable
    private fun AmneziaFields(state: ServerUiState) {
        FormTextField("AllowedIPs", state.allowedIPs, { state.allowedIPs = it })
        FormTextField("PersistentKeepalive", state.keepAlive, { state.keepAlive = it }, keyboardType = KeyboardType.Number)
        SettingsSwitchItem(title = "AmneziaWG", checked = state.isAmneziaWG, onCheckedChange = { state.isAmneziaWG = it })
        if (state.isAmneziaWG) {
            FormTextField("Jc", state.awgJc, { state.awgJc = it }, keyboardType = KeyboardType.Number)
            FormTextField("Jmin", state.awgJmin, { state.awgJmin = it }, keyboardType = KeyboardType.Number)
            FormTextField("Jmax", state.awgJmax, { state.awgJmax = it }, keyboardType = KeyboardType.Number)
            FormTextField("S1", state.awgS1, { state.awgS1 = it }, keyboardType = KeyboardType.Number)
            FormTextField("S2", state.awgS2, { state.awgS2 = it }, keyboardType = KeyboardType.Number)
            FormTextField("S3", state.awgS3, { state.awgS3 = it }, keyboardType = KeyboardType.Number)
            FormTextField("S4", state.awgS4, { state.awgS4 = it }, keyboardType = KeyboardType.Number)
            FormTextField("H1", state.awgH1, { state.awgH1 = it })
            FormTextField("H2", state.awgH2, { state.awgH2 = it })
            FormTextField("H3", state.awgH3, { state.awgH3 = it })
            FormTextField("H4", state.awgH4, { state.awgH4 = it })
            FormTextField("I1", state.awgI1, { state.awgI1 = it })
            FormTextField("I2", state.awgI2, { state.awgI2 = it })
            FormTextField("I3", state.awgI3, { state.awgI3 = it })
            FormTextField("I4", state.awgI4, { state.awgI4 = it })
            FormTextField("I5", state.awgI5, { state.awgI5 = it })
            FormTextField("HeaderProtectionKey", state.awgHeaderProtectionKey, { state.awgHeaderProtectionKey = it })
            FormTextField("ContentPaddingAddition", state.awgContentPaddingAddition, { state.awgContentPaddingAddition = it })
            FormTextField("RekeyAfterTime", state.awgRekeyAfterTime, { state.awgRekeyAfterTime = it })
            FormTextField("RekeyTimeout", state.awgRekeyTimeout, { state.awgRekeyTimeout = it })
            FormTextField("RejectAfterTime", state.awgRejectAfterTime, { state.awgRejectAfterTime = it })
            FormTextField("KeepaliveTimeout", state.awgKeepaliveTimeout, { state.awgKeepaliveTimeout = it })
            FormTextField("MaxHandshakeAttempts", state.awgMaxHandshakeAttempts, { state.awgMaxHandshakeAttempts = it })
            SettingsSwitchItem(title = "RandomizePacketTrailers", checked = state.awgRandomizePacketTrailers, onCheckedChange = { state.awgRandomizePacketTrailers = it })
            SettingsSwitchItem(title = "DisableCookieReplies", checked = state.awgDisableCookieReplies, onCheckedChange = { state.awgDisableCookieReplies = it })
        }
    }

    @Composable
    private fun WireguardProtocolFields(state: ServerUiState) {
        FormTextField(
            stringResource(R.string.server_lab_secret_key),
            state.secretKey,
            { state.secretKey = it }
        )
        FormTextField(
            stringResource(R.string.server_lab_public_key),
            state.publicKey,
            { state.publicKey = it }
        )
        FormTextField(
            stringResource(R.string.server_lab_preshared_key),
            state.preSharedKey,
            { state.preSharedKey = it }
        )
        FormTextField(
            stringResource(R.string.server_lab_reserved),
            state.reserved,
            { state.reserved = it }
        )
        FormTextField(
            stringResource(R.string.server_lab_local_address),
            state.localAddress,
            { state.localAddress = it },
            supportingText = stringResource(
                R.string.server_lab_local_address_hint,
                "${AppConfig.WIREGUARD_LOCAL_ADDRESS_V4},${AppConfig.WIREGUARD_LOCAL_ADDRESS_V6}"
            )
        )
        FormTextField(
            stringResource(R.string.server_lab_local_mtu),
            state.mtu,
            { state.mtu = it },
            keyboardType = KeyboardType.Number
        )

        FinalMaskField(
            stringResource(R.string.server_lab_final_mask),
            state.finalMask,
            { state.finalMask = it }
        )

        FormTextField(
            stringResource(R.string.server_lab_remote_dns),
            state.remoteDNS,
            { state.remoteDNS = it },
            supportingText = stringResource(
                R.string.server_lab_remote_dns_hint,
                AppConfig.WIREGUARD_LOCAL_REMOTE_DNS
            )
        )
    }
}
