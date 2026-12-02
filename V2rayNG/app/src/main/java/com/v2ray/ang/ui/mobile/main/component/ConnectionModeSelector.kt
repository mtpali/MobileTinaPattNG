package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R

@Composable
internal fun ConnectionModeSelector(manualMode: Boolean, onModeSelected: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp),
        shape = RoundedCornerShape(26.dp),
        color = colorResource(R.color.mobiletina_mode_surface),
        border = BorderStroke(1.dp, colorResource(R.color.mobiletina_mode_stroke)),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (manual in listOf(true, false)) {
                    val selected = manualMode == manual
                    val shape = RoundedCornerShape(21.dp)
                    Row(
                        modifier = Modifier.weight(1f).height(48.dp).clip(shape)
                            .background(colorResource(
                                if (selected) R.color.mobiletina_mode_selected else R.color.mobiletina_mode_surface
                            ))
                            .selectable(selected, role = Role.Tab) { onModeSelected(manual) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(if (manual) R.string.product_manual_mode else R.string.product_auto_mode),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(
                                if (selected) R.color.mobiletina_mode_text_selected else R.color.mobiletina_mode_text_unselected
                            ),
                        )
                    }
                }
            }
        }
    }
}
