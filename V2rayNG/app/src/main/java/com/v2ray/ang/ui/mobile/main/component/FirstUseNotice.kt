package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.R

@Composable
internal fun FirstUseNotice(onDismiss: () -> Unit, onContactDeveloper: () -> Unit) {
    val accent = Color(0xFF245CC7)
    val lightBlue = Color(0xFFC6DCFF)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(0.88f),
            color = Color(0xFF101D33),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFF415D89)),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.product_imported_profiles),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(
                    onClick = onContactDeveloper,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_telegram_24dp), contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.product_developer_contact))
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = lightBlue),
                    border = BorderStroke(1.dp, Color(0xFF59769F)),
                ) {
                    Text(stringResource(R.string.product_notice_close))
                }
            }
        }
    }
}
