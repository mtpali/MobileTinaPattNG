package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar

enum class MainDestination(@DrawableRes val iconRes: Int, @StringRes val labelRes: Int) {
    Subscriptions(R.drawable.ic_subscriptions_24dp, R.string.title_sub_setting),
    PerAppProxy(R.drawable.ic_per_apps_24dp, R.string.per_app_proxy_settings),
    Routing(R.drawable.ic_routing_24dp, R.string.routing_settings_title),
    UserAssets(R.drawable.ic_file_24dp, R.string.title_user_asset_setting),
    Settings(R.drawable.ic_settings_24dp, R.string.title_settings),
    // PattNG: the PattNG Telegram channel, moved here from About, takes the place of upstream's Promotion.
    TelegramChannel(R.drawable.ic_telegram_24dp, R.string.product_developer_contact),
    Logcat(R.drawable.ic_logcat_24dp, R.string.title_logcat),
    CheckUpdate(R.drawable.ic_check_update_24dp, R.string.update_check_for_update),
    BackupRestore(R.drawable.ic_restore_24dp, R.string.title_configuration_backup_restore),
    About(R.drawable.ic_about_24dp, R.string.product_about),
    ResetVpn(R.drawable.ic_delete_24dp, R.string.product_reset_vpn)
}

private val primaryDrawerItems = listOf(
    MainDestination.About,
    MainDestination.PerAppProxy,
    MainDestination.Settings,
    MainDestination.ResetVpn,
)

private val advancedDrawerItems = listOf(
    MainDestination.Subscriptions,
    MainDestination.Routing,
    MainDestination.UserAssets,
    MainDestination.Logcat,
    MainDestination.CheckUpdate,
    MainDestination.BackupRestore,
    MainDestination.TelegramChannel,
)

@Composable
fun MainDrawerContent(drawerState: DrawerState, onNavigate: (MainDestination) -> Unit) {
    val drawerScrollState = rememberScrollState()
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    ModalDrawerSheet(
        drawerState = drawerState,
        modifier = Modifier.width(288.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(drawerScrollState)
                .verticalScrollbar(drawerScrollState)
        ) {
            Image(
                painter = painterResource(R.drawable.nav),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.fillMaxWidth().height(168.dp).background(Color.Black).padding(start = 12.dp, top = 16.dp, end = 12.dp, bottom = 8.dp),
                alignment = Alignment.TopStart,
                contentScale = ContentScale.Fit,
            )
            primaryDrawerItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(stringResource(item.labelRes)) },
                    selected = false,
                    onClick = { onNavigate(item) },
                    icon = { Icon(painterResource(item.iconRes), contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
            AppDivider()
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.title_advanced)) },
                selected = advancedExpanded,
                onClick = { advancedExpanded = !advancedExpanded },
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
            )
            if (advancedExpanded) {
                advancedDrawerItems.forEach { item ->
                    NavigationDrawerItem(
                        label = { Text(stringResource(item.labelRes)) },
                        selected = false,
                        onClick = { onNavigate(item) },
                        icon = { Icon(painterResource(item.iconRes), contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            }
        }
    }
}
