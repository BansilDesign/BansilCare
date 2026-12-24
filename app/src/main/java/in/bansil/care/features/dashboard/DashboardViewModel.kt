package `in`.bansil.care.features.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.common.DeviceTelemetrySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DiagnosticAuditResult(
    val beforeRamAvailable: Long,
    val afterRamAvailable: Long,
    val storageFreeBytes: Long,
    val timestampMillis: Long
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val telemetryProvider = DeviceTelemetryProvider(application)

    private val _telemetry = MutableStateFlow(telemetryProvider.captureSnapshot())
    val telemetry: StateFlow<DeviceTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _lastAudit = MutableStateFlow<DiagnosticAuditResult?>(null)
    val lastAudit: StateFlow<DiagnosticAuditResult?> = _lastAudit.asStateFlow()

    fun refreshTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            val fresh = telemetryProvider.captureSnapshot()
            _telemetry.value = fresh
        }
    }

    /**
     * Performs a genuine telemetry check & app-own cache trim.
     * Reports exact before/after OS measurements without fabricating numbers.
     */
    fun runQuickDiagnosticCheck() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val before = withContext(Dispatchers.IO) { telemetryProvider.captureSnapshot() }

            // Clear BansilCare's own temporary cache files safely
            withContext(Dispatchers.IO) {
                getApplication<Application>().cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            }
            delay(450L)

            val after = withContext(Dispatchers.IO) { telemetryProvider.captureSnapshot() }
            _telemetry.value = after
            _lastAudit.value = DiagnosticAuditResult(
                beforeRamAvailable = before.ram.availableBytes,
                afterRamAvailable = after.ram.availableBytes,
                storageFreeBytes = after.storage.freeBytes,
                timestampMillis = System.currentTimeMillis()
            )
            _isScanning.value = false
        }
    }

    fun dismissAuditBanner() {
        _lastAudit.value = null
    }
}
