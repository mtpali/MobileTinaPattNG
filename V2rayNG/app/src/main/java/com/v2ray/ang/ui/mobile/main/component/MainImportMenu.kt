package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.isSubscriptionRetirementMarker
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.main.MainAction

internal enum class ImportMenuAction(@StringRes val labelRes: Int, val action: MainAction) {
    QRCode(R.string.menu_item_import_config_qrcode, MainAction.ImportQRcode),
    Clipboard(R.string.product_import_clipboard, MainAction.ImportClipboard),
    LocalFile(R.string.product_import_local, MainAction.ImportConfigLocal),
    PolicyGroup(R.string.menu_item_import_config_policy_group, MainAction.ImportManually(EConfigType.POLICYGROUP.value)),
    ProxyChain(R.string.menu_item_import_config_proxy_chain, MainAction.ImportManually(EConfigType.PROXYCHAIN.value)),
    Vmess(R.string.menu_item_import_config_manually_vmess, MainAction.ImportManually(EConfigType.VMESS.value)),
    Vless(R.string.menu_item_import_config_manually_vless, MainAction.ImportManually(EConfigType.VLESS.value)),
    Shadowsocks(R.string.menu_item_import_config_manually_ss, MainAction.ImportManually(EConfigType.SHADOWSOCKS.value)),
    Socks(R.string.menu_item_import_config_manually_socks, MainAction.ImportManually(EConfigType.SOCKS.value)),
    Http(R.string.menu_item_import_config_manually_http, MainAction.ImportManually(EConfigType.HTTP.value)),
    Trojan(R.string.menu_item_import_config_manually_trojan, MainAction.ImportManually(EConfigType.TROJAN.value)),
    WireGuard(R.string.menu_item_import_config_manually_wireguard, MainAction.ImportManually(EConfigType.WIREGUARD.value)),
    Hysteria2(R.string.menu_item_import_config_manually_hysteria2, MainAction.ImportManually(EConfigType.HYSTERIA2.value)),
    Masque(R.string.menu_item_import_config_manually_masque, MainAction.ImportManually(EConfigType.MASQUE.value)),
    Aether(R.string.menu_item_import_config_manually_aether, MainAction.ImportManually(EConfigType.AETHER.value))
}

enum class MainMoreMenuAction(@StringRes val labelRes: Int) {
    RestartService(R.string.title_service_restart),
    DeleteAll(R.string.title_del_all_config),
    DeleteDuplicate(R.string.title_del_duplicate_config),
    DeleteInvalid(R.string.title_del_invalid_config),
    ExportAll(R.string.title_export_all),
    LocateSelected(R.string.title_locate_selected_config),
    SortByTestResults(R.string.title_sort_by_test_results),
    TestAll(R.string.title_ping_all_server),
    TestAllRealPing(R.string.title_real_ping_all_server),
    UpdateSubscriptions(R.string.title_sub_update),
    UpdateSubscriptionsMore(R.string.title_sub_update_more)
}

internal enum class ServerMenuAction(@StringRes val labelRes: Int) {
    ShareQRCode(R.string.share_method_qrcode),
    ShareClipboard(R.string.share_method_clipboard),
    ShareFullContent(R.string.share_method_full_content),
    Edit(R.string.product_edit_profile),
    Share(R.string.product_share_profile),
    Delete(R.string.product_delete_profile),
}

internal fun serverMenuActions(
    isComplexProfile: Boolean,
    includeManagementActions: Boolean,
): List<ServerMenuAction> = when {
    includeManagementActions -> listOf(ServerMenuAction.Edit, ServerMenuAction.Share, ServerMenuAction.Delete)
    isComplexProfile -> listOf(ServerMenuAction.ShareFullContent)
    else -> listOf(
        ServerMenuAction.ShareQRCode,
        ServerMenuAction.ShareClipboard,
        ServerMenuAction.ShareFullContent,
    )
}

@Composable
fun ImportMenuContent(onAction: (MainAction) -> Unit) = AppDropdownMenuItems(
    items = ImportMenuAction.entries.filterNot {
        it in setOf(ImportMenuAction.QRCode, ImportMenuAction.ProxyChain, ImportMenuAction.Masque, ImportMenuAction.Aether)
    },
    labelRes = { it.labelRes },
    onSelected = { onAction(it.action) }
)

@Composable
fun MoreMenuContent(onSelected: (MainMoreMenuAction) -> Unit) {
    val menu = listOf(
        MainMoreMenuAction.TestAllRealPing to R.string.product_menu_test_speed,
        MainMoreMenuAction.SortByTestResults to R.string.product_menu_sort,
        MainMoreMenuAction.UpdateSubscriptions to R.string.product_menu_update,
        MainMoreMenuAction.UpdateSubscriptionsMore to R.string.title_sub_update_more,
        MainMoreMenuAction.DeleteDuplicate to R.string.product_menu_delete_duplicates,
        MainMoreMenuAction.DeleteInvalid to R.string.product_menu_delete_invalid,
        MainMoreMenuAction.DeleteAll to R.string.product_menu_delete_all,
    )
    menu.forEach { (action, label) ->
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(label), Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.End,
                )
            },
            onClick = { onSelected(action) },
        )
    }
}

@Composable
fun ShareMethodDialog(
    guid: String,
    profile: ProfileItem,
    more: Boolean,
    onDismiss: () -> Unit,
    onAction: (MainAction) -> Unit,
    onRemove: (String, String) -> Unit,
    onOpenShareOptions: () -> Unit,
) {
    val menuActions = if (profile.isSubscriptionRetirementMarker()) {
        listOf(ServerMenuAction.Delete)
    } else {
        serverMenuActions(
            isComplexProfile = profile.configType.isComplexType(),
            includeManagementActions = more,
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        SelectListDialog(
            options = menuActions,
            optionText = { stringResource(it.labelRes) },
            onSelected = { action ->
                onDismiss()
                if (action == ServerMenuAction.Share) {
                    onOpenShareOptions()
                } else {
                    action.dispatch(guid, profile, onAction, onRemove)
                }
            },
            onDismiss = onDismiss
        )
    }
}

internal fun ServerMenuAction.dispatch(guid: String, profile: ProfileItem, onAction: (MainAction) -> Unit, onRemove: (String, String) -> Unit) {
    when (this) {
        ServerMenuAction.ShareQRCode -> onAction(MainAction.ShareQRCode(guid))
        ServerMenuAction.ShareClipboard -> onAction(MainAction.ShareClipboard(guid))
        ServerMenuAction.Share -> Unit
        ServerMenuAction.ShareFullContent -> onAction(MainAction.ShareFullContent(guid))
        ServerMenuAction.Edit -> onAction(MainAction.EditServer(guid, profile))
        ServerMenuAction.Delete -> onRemove(guid, profile.remarks)
    }
}
