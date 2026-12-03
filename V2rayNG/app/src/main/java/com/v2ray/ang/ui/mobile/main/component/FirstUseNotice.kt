package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.R

@Composable
internal fun FirstUseNotice(
    links: List<Pair<String, String>>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    onContactDeveloper: (() -> Unit)? = null,
) {
    val accent = Color(0xFFC13584)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth(0.88f),
            color = Color.Black,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color.White),
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.fillMaxWidth().height(5.dp).background(accent, RoundedCornerShape(3.dp)))
                Spacer(Modifier.height(2.dp))
                links.forEach { (label, url) ->
                    OutlinedButton(
                        onClick = { onOpen(url) },
                        modifier = Modifier.fillMaxWidth().height(49.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF141416)),
                        border = BorderStroke(1.dp, Color.White),
                    ) {
                        Text(label, color = Color.White, textAlign = TextAlign.Center)
                    }
                }
                if (onContactDeveloper != null) {
                    OutlinedButton(onClick = onContactDeveloper, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.product_developer_contact), color = Color.White)
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                ) {
                    Text(stringResource(R.string.product_notice_close))
                }
            }
        }
    }
}
