package com.carcore.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A launchable app on the head unit. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val component: ComponentName,
    val icon: ImageBitmap?,
)

/**
 * Reads the launchable apps once and caches them. Icons are converted to small
 * ImageBitmaps on a background thread; this keeps the home screen redraws cheap.
 */
class AppRepository(private val context: Context) {

    @Volatile
    private var cache: List<AppEntry>? = null

    @Volatile
    private var byPackage: Map<String, AppEntry> = emptyMap()

    suspend fun load(): List<AppEntry> = withContext(Dispatchers.IO) {
        cache?.let { return@withContext it }
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val entries = resolved.mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            if (activity.packageName == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.take(28) ?: activity.packageName
            val icon = try {
                info.loadIcon(pm)?.toBitmap(72, 72)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
            AppEntry(
                label = label,
                packageName = activity.packageName,
                component = ComponentName(activity.packageName, activity.name),
                icon = icon,
            )
        }.sortedBy { it.label.lowercase() }
        cache = entries
        byPackage = entries.associateBy { it.packageName }
        entries
    }

    fun find(packageName: String): AppEntry? = byPackage[packageName]

    fun launch(entry: AppEntry): Boolean = try {
        val intent = Intent.makeMainActivity(entry.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        EventLog.add("Launch failed: ${entry.packageName}")
        false
    }

    fun launchPackage(packageName: String): Boolean {
        val entry = byPackage[packageName] ?: return false
        return launch(entry)
    }
}
