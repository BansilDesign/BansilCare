package `in`.bansil.care.features.cachecleaner

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

enum class CacheClearCapability(val label: String) {
    DIRECT_CLEARABLE("Direct Clear (BansilCare)"),
    USER_CONFIRMATION_REQUIRED("System Storage Action Required"),
    RESTRICTED_SYSTEM("Protected System App")
}

data class AppCacheItem(
    val packageName: String,
    val appName: String,
    val cacheBytes: Long,
    val capability: CacheClearCapability
)

sealed interface CacheScanEvent {
    data class Scanning(
        val currentAppName: String,
        val currentPackage: String,
        val scannedCount: Int,
        val totalCount: Int,
        val runningTotalCacheBytes: Long
    ) : CacheScanEvent

    data class Completed(
        val items: List<AppCacheItem>,
        val totalCacheBytes: Long
    ) : CacheScanEvent
}

data class CacheCleanSummary(
    val totalIdentifiedBytes: Long,
    val actualReleasedBytes: Long,
    val processedCount: Int,
    val manualActionRequiredCount: Int,
    val percentageReleased: Int
)

class AppCacheEngine(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun scanInstalledAppCaches(): Flow<CacheScanEvent> = flow {
        val pm = context.packageManager
        val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val userHandle = Process.myUserHandle()

        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || it.packageName == context.packageName }

        val discovered = mutableListOf<AppCacheItem>()
        var totalCache = 0L

        apps.forEachIndexed { index, appInfo ->
            currentCoroutineContext().ensureActive()
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(appInfo.packageName)

            val cacheBytes = runCatching {
                val stats = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, appInfo.packageName, userHandle)
                stats.cacheBytes
            }.getOrDefault(0L)

            if (cacheBytes > 0L) {
                val capability = if (appInfo.packageName == context.packageName) {
                    CacheClearCapability.DIRECT_CLEARABLE
                } else {
                    CacheClearCapability.USER_CONFIRMATION_REQUIRED
                }
                discovered.add(
                    AppCacheItem(
                        packageName = appInfo.packageName,
                        appName = label,
                        cacheBytes = cacheBytes,
                        capability = capability
                    )
                )
                totalCache += cacheBytes
            }

            emit(
                CacheScanEvent.Scanning(
                    currentAppName = label,
                    currentPackage = appInfo.packageName,
                    scannedCount = index + 1,
                    totalCount = apps.size,
                    runningTotalCacheBytes = totalCache
                )
            )
        }

        val sorted = discovered.sortedByDescending { it.cacheBytes }
        emit(CacheScanEvent.Completed(sorted, totalCache))
    }

    /**
     * Clears BansilCare's own accessible cache directly and reports exact released bytes.
     * For third-party apps on Android 9+, Android blocks silent third-party cache deletion;
     * those items are honestly counted under manualActionRequiredCount.
     */
    fun clearAccessibleSelectedCaches(selected: List<AppCacheItem>): CacheCleanSummary {
        val totalSelectedBytes = selected.sumOf { it.cacheBytes }
        var actualReleased = 0L
        var manualRequired = 0

        for (item in selected) {
            if (item.packageName == context.packageName) {
                actualReleased += clearDir(context.cacheDir)
                context.externalCacheDir?.let { actualReleased += clearDir(it) }
            } else {
                manualRequired++
            }
        }

        val pct = if (totalSelectedBytes > 0L) {
            ((actualReleased.toDouble() / totalSelectedBytes.toDouble()) * 100).toInt().coerceIn(0, 100)
        } else 0

        return CacheCleanSummary(
            totalIdentifiedBytes = totalSelectedBytes,
            actualReleasedBytes = actualReleased,
            processedCount = selected.size,
            manualActionRequiredCount = manualRequired,
            percentageReleased = pct
        )
    }

    private fun clearDir(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            val len = if (file.isFile) file.length() else file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            if (file.deleteRecursively()) freed += len
        }
        return freed
    }
}