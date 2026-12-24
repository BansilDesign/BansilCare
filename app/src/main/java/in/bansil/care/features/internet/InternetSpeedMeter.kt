package `in`.bansil.care.features.internet

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import java.util.Locale

data class NetworkSpeedSample(
    val downloadBytesPerSec: Long,
    val uploadBytesPerSec: Long,
    val networkType: String,
    val isConnected: Boolean
)

class InternetSpeedMeter(private val context: Context) {
    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes()
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes()
    private var lastTimestampMs: Long = System.currentTimeMillis()

    fun resetBaseline() {
        lastRxBytes = TrafficStats.getTotalRxBytes()
        lastTxBytes = TrafficStats.getTotalTxBytes()
        lastTimestampMs = System.currentTimeMillis()
    }

    fun sampleSpeed(): NetworkSpeedSample {
        val nowMs = System.currentTimeMillis()
        val currentRx = TrafficStats.getTotalRxBytes()
        val currentTx = TrafficStats.getTotalTxBytes()

        val (downBps, upBps) = calculateThroughputBytesPerSec(
            prevRx = lastRxBytes,
            currRx = currentRx,
            prevTx = lastTxBytes,
            currTx = currentTx,
            elapsedMs = nowMs - lastTimestampMs
        )

        lastRxBytes = currentRx
        lastTxBytes = currentTx
        lastTimestampMs = nowMs

        val (connected, netLabel) = resolveActiveNetwork()
        return NetworkSpeedSample(
            downloadBytesPerSec = downBps,
            uploadBytesPerSec = upBps,
            networkType = netLabel,
            isConnected = connected
        )
    }

    private fun resolveActiveNetwork(): Pair<Boolean, String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false to "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return false to "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true to "Wi-Fi Connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true to "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true to "Ethernet"
            else -> true to "Active Network"
        }
    }

    companion object {
        fun calculateThroughputBytesPerSec(
            prevRx: Long,
            currRx: Long,
            prevTx: Long,
            currTx: Long,
            elapsedMs: Long
        ): Pair<Long, Long> {
            if (elapsedMs <= 0L || prevRx < 0L || currRx < 0L || prevTx < 0L || currTx < 0L) {
                return 0L to 0L
            }
            val deltaRx = (currRx - prevRx).coerceAtLeast(0L)
            val deltaTx = (currTx - prevTx).coerceAtLeast(0L)
            val downPerSec = (deltaRx * 1000L) / elapsedMs
            val upPerSec = (deltaTx * 1000L) / elapsedMs
            return downPerSec to upPerSec
        }

        fun formatSpeed(bytesPerSec: Long): String {
            val kbPerSec = bytesPerSec / 1024.0
            return if (kbPerSec >= 1024.0) {
                String.format(Locale.US, "%.2f MB/s", kbPerSec / 1024.0)
            } else {
                String.format(Locale.US, "%.1f KB/s", kbPerSec)
            }
        }
    }
}
