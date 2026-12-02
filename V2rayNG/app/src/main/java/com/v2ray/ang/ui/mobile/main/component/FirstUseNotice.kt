package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import com.v2ray.ang.R

@Composable
internal fun FirstUseNotice(
    links: List<Pair<String, String>>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    onContactDeveloper: (() -> Unit)? = null,
) {
    val accent = Color(0xFFC13584)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.Black,
        shape = RoundedCornerShape(24.dp),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(
                    Modifier.fillMaxWidth().height(4.dp).background(accent, RoundedCornerShape(3.dp))
                )
                links.forEach { (label, url) ->
                    OutlinedButton(onClick = { onOpen(url) }, modifier = Modifier.fillMaxWidth()) {
                        Text(label, color = Color.White, textAlign = TextAlign.Center)
                    }
                }
                if (onContactDeveloper != null) {
                    OutlinedButton(onClick = onContactDeveloper, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.product_developer_contact), color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
    )
}
