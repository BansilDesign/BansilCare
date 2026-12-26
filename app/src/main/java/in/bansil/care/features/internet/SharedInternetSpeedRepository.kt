package `in`.bansil.care.features.internet

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SharedInternetSpeedRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var samplingJob: Job? = null
    private var meter: InternetSpeedMeter? = null

    private val _latestSample = MutableStateFlow(NetworkSpeedSample(0L, 0L, "Monitoring OFF", false))
    val latestSample: StateFlow<NetworkSpeedSample> = _latestSample.asStateFlow()

    fun syncSampling(context: Context, enabled: Boolean, paused: Boolean, intervalMs: Long) {
        samplingJob?.cancel()
        if (!enabled) {
            _latestSample.value = NetworkSpeedSample(0L, 0L, "Monitoring OFF", false)
            return
        }
        if (paused) {
            _latestSample.value = _latestSample.value.copy(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L, networkType = "Paused")
            return
        }

        val activeMeter = meter ?: InternetSpeedMeter(context.applicationContext).also { meter = it }
        samplingJob = scope.launch {
            activeMeter.resetBaseline()
            delay(intervalMs)
            while (true) {
                _latestSample.value = activeMeter.sampleSpeed()
                delay(intervalMs)
            }
        }
    }
}
