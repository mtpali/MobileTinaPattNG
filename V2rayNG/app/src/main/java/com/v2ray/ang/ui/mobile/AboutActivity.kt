package com.v2ray.ang.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.q
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AboutActivity : BaseComponentActivity() {

    @Composable
    override fun ScreenContent() {
        val brand by produceState<List<String>>(emptyList()) {
            value = withContext(Dispatchers.IO) { (0..8).map(q::a) }
        }
        val background = colorResource(R.color.mobiletina_about_background)
        val foreground = colorResource(R.color.mobiletina_about_text)
        val cardColor = colorResource(R.color.mobiletina_about_card)
        val border = BorderStroke(1.dp, colorResource(R.color.mobiletina_about_stroke))
        val cardShape = RoundedCornerShape(16.dp)

        Column(Modifier.fillMaxSize().background(background).statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::finish) {
                    Icon(painterResource(R.drawable.ic_mobiletina_back_24dp), stringResource(R.string.action_back), tint = foreground)
                }
                Text(stringResource(R.string.product_about), Modifier.padding(start = 8.dp), color = foreground, fontSize = 20.sp)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            ) {
                Text(
                    stringResource(R.string.mobiletina_store_page_title),
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = foreground,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    brand.getOrElse(8) { "" },
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 22.dp),
                    color = colorResource(R.color.mobiletina_about_muted),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
                brand.take(4).forEachIndexed { index, url ->
                    val telegram = index == 3
                    Surface(
                        onClick = {
                            if (telegram) Utils.openTelegram(this@AboutActivity, url)
                            else Utils.openUri(this@AboutActivity, url)
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = if (telegram) 24.dp else 12.dp).height(70.dp),
                        shape = cardShape,
                        color = cardColor,
                        border = border,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                brand[index + 4],
                                Modifier.weight(1f).padding(start = 16.dp, end = 18.dp),
                                color = foreground,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Right,
                            )
                            Box(
                                Modifier.width(5.dp).fillMaxHeight()
                                    .background(if (telegram) Color(0xFF229ED9) else Color(0xFFE4405F)),
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.mobiletina_store_address_section),
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    color = foreground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                listOf(R.string.mobiletina_store_address_branch_1, R.string.mobiletina_store_address_branch_2)
                    .forEachIndexed { index, address ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(bottom = if (index == 0) 12.dp else 0.dp),
                            shape = cardShape,
                            color = cardColor,
                            border = border,
                        ) {
                            Text(
                                stringResource(address),
                                Modifier.fillMaxWidth().padding(18.dp),
                                color = colorResource(R.color.mobiletina_about_body),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Right,
                            )
                        }
                    }
            }
        }
    }
}
