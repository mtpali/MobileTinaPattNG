package com.v2ray.ang.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.LruCache
import com.v2ray.ang.dto.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object AppManagerUtil {
    // Keep only strings, never package objects, icons or Activity contexts.
    private data class LabelKey(val name: String, val updated: Long, val locales: String)
    private val labels = LruCache<LabelKey, String>(768)

    suspend fun loadNetworkAppList(
        context: Context,
        priority: List<String> = emptyList(),
        onPriorityReady: suspend (List<AppInfo>) -> Unit = {},
    ): ArrayList<AppInfo> = withContext(Dispatchers.IO) {
        val manager = context.packageManager
        val packages = manager.getInstalledPackages(0).associateByTo(linkedMapOf()) { it.packageName }
        val locales = context.resources.configuration.locales.toLanguageTags()
        val apps = ArrayList<AppInfo>(packages.size)
        suspend fun addPackage(pkg: android.content.pm.PackageInfo) {
            currentCoroutineContext().ensureActive()
            val info = pkg.applicationInfo ?: return
            val key = LabelKey(pkg.packageName, pkg.lastUpdateTime, locales)
            val name = labels.get(key) ?: try {
                info.loadLabel(manager).toString().also { labels.put(key, it) }
            } catch (e: RuntimeException) {
                LogUtil.e("AppManagerUtil", "Could not load app label for ${pkg.packageName}", e)
                pkg.packageName
            }
            apps.add(AppInfo(name, pkg.packageName, info.flags and ApplicationInfo.FLAG_SYSTEM != 0, 0, pkg.lastUpdateTime))
        }
        for (name in priority) packages.remove(name)?.let { addPackage(it) }
        if (priority.isNotEmpty()) onPriorityReady(apps.toList())
        for (pkg in packages.values) addPackage(pkg)
        apps
    }

    fun getLastUpdateTime(context: Context): Long =
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime

}
