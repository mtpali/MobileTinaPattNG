package com.v2ray.ang.handler

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocaleManager {
    private val defaultLocales = LocaleList(Locale.ENGLISH)

    fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = context.getSystemService(LocaleManager::class.java)
            if (manager != null && manager.applicationLocales != defaultLocales) {
                manager.applicationLocales = defaultLocales
            }
        }
    }

    fun localizedContext(context: Context): Context =
        context.createConfigurationContext(Configuration().apply {
            setLocales(defaultLocales)
            fontScale = 1f
        })
}
