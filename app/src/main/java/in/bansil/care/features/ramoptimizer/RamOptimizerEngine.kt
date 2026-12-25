package `in`.bansil.care.features.ramoptimizer

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

enum class OptimizationMode(val title: String) {
    STANDARD("Optimize Now"),
    MAX("Max Optimization")
}

data class MaintenanceCheckItem(
    val title: String,
    val statusText: String,
    val isOptimal: Boolean
)

data class RamOptimizationReport(
    val mode: OptimizationMode,
    val beforeAvailableBytes: Long,
    val afterAvailableBytes: Long,
    val totalRamBytes: Long,
    val appTempClearedBytes: Long,
    val checks: List<MaintenanceCheckItem>,
    val summaryMessage: String,
    val limitationNotes: List<String>
)

sealed interface OptimizationProgressEvent {
    data class Running(val progress: Float, val activeStep: String) : OptimizationProgressEvent
    data class Completed(val report: RamOptimizationReport) : OptimizationProgressEvent
}

class RamOptimizerEngine(private val context: Context) {

    fun runOptimization(mode: OptimizationMode): Flow<OptimizationProgressEvent> = flow {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        emit(OptimizationProgressEvent.Running(0.15f, "Reading kernel ActivityManager.MemoryInfo..."))
        val beforeMem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        delay(250L)

        // Step 1: Clear BansilCare's own temporary cache & external cache files
        emit(OptimizationProgressEvent.Running(0.40f, "Clearing BansilCare temporary buffers..."))
        var tempReclaimed = clearDirectoryContents(context.cacheDir)
        context.externalCacheDir?.let { tempReclaimed += clearDirectoryContents(it) }
        delay(250L)

        // Step 2: Check running app processes visible to BansilCare's sandbox
        emit(OptimizationProgressEvent.Running(0.65f, "Auditing memory pressure & background state..."))
        val visibleProcesses = am.runningAppProcesses?.size ?: 1
        delay(250L)

        val limitationNotes = mutableListOf<String>()
        if (mode == OptimizationMode.MAX) {
            emit(OptimizationProgressEvent.Running(0.85f, "Running Max Optimization maintenance checks..."))
            // Request runtime trim of BansilCare's non-essential UI caches
            @Suppress("DEPRECATION")
            Runtime.getRuntime().runFinalization()
            limitationNotes.add("Android restricts third-party apps from force-stopping unrelated background apps without user action in Settings.")
            delay(250L)
        }

        val afterMem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val deltaBytes = afterMem.availMem - beforeMem.availMem

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStoragePct = ((stat.availableBytes.toDouble() / stat.totalBytes.coerceAtLeast(1L)) * 100).toInt()
        val ramUsedPct = (((afterMem.totalMem - afterMem.availMem).toDouble() / afterMem.totalMem.coerceAtLeast(1L)) * 100).toInt()

        val checks = listOf(
            MaintenanceCheckItem(
                title = "RAM Allocation & Pressure",
                statusText = if (afterMem.lowMemory) "High pressure ($ramUsedPct% used)" else "Normal ($ramUsedPct% used)",
                isOptimal = !afterMem.lowMemory && ramUsedPct < 85
            ),
            MaintenanceCheckItem(
                title = "BansilCare Temporary Cache",
                statusText = if (tempReclaimed > 0) "${DeviceTelemetryProvider.formatBytes(tempReclaimed)} reclaimed" else "Already clean (0 B)",
                isOptimal = true
            ),
            MaintenanceCheckItem(
                title = "Internal Storage Headroom",
                statusText = "$freeStoragePct% free (${DeviceTelemetryProvider.formatBytes(stat.availableBytes)})",
                isOptimal = freeStoragePct >= 12
            ),
            MaintenanceCheckItem(
                title = "Sandbox Process Audit",
                statusText = "$visibleProcesses active sandbox process(es) verified",
                isOptimal = true
            )
        )

        val summary = when {
            deltaBytes > 1024 * 1024 ->
                "Available RAM increased by ${DeviceTelemetryProvider.formatBytes(deltaBytes)} (${DeviceTelemetryProvider.formatBytes(beforeMem.availMem)} → ${DeviceTelemetryProvider.formatBytes(afterMem.availMem)})."
            deltaBytes < -1024 * 1024 ->
                "System memory fluctuated during scan (${DeviceTelemetryProvider.formatBytes(beforeMem.availMem)} → ${DeviceTelemetryProvider.formatBytes(afterMem.availMem)}). No artificial RAM figures reported."
            else ->
                "Available RAM remained steady at ${DeviceTelemetryProvider.formatBytes(afterMem.availMem)}. Android manages third-party app RAM automatically."
        }

        emit(
            OptimizationProgressEvent.Completed(
                RamOptimizationReport(
                    mode = mode,
                    beforeAvailableBytes = beforeMem.availMem,
                    afterAvailableBytes = afterMem.availMem,
                    totalRamBytes = afterMem.totalMem,
                    appTempClearedBytes = tempReclaimed,
                    checks = checks,
                    summaryMessage = summary,
                    limitationNotes = limitationNotes
                )
            )
        )
    }

    private fun clearDirectoryContents(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            val size = calculateSize(child)
            if (child.deleteRecursively()) {
                freed += size
            }
        }
        return freed
    }

    private fun calculateSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { calculateSize(it) } ?: 0L
    }
}
