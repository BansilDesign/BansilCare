package `in`.bansil.care

import `in`.bansil.care.features.battery.BatteryTelemetrySnapshot
import `in`.bansil.care.features.internet.NetworkSpeedSample
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveIndicatorFormatter
import `in`.bansil.care.features.livemonitor.SpeedDisplayFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveIndicatorsUnitTest {

    @Test
    fun speedFormatterHonorsDisplayFormatAndOfflineState() {
        val online = NetworkSpeedSample(
            downloadBytesPerSec = 2_516_582L, // ~2.40 MB/s
            uploadBytesPerSec = 870_400L,     // ~850.0 KB/s
            networkType = "Wi-Fi Connected",
            isConnected = true
        )
        assertEquals("↓ 2.40 MB/s | ↑ 850.0 KB/s", LiveIndicatorFormatter.formatSpeedLine(online, SpeedDisplayFormat.DOWN_AND_UP))
        assertEquals("↓ 2.40 MB/s", LiveIndicatorFormatter.formatSpeedLine(online, SpeedDisplayFormat.DOWN_ONLY))
        assertEquals("↑ 850.0 KB/s", LiveIndicatorFormatter.formatSpeedLine(online, SpeedDisplayFormat.UP_ONLY))

        val offline = online.copy(isConnected = false)
        assertTrue(LiveIndicatorFormatter.formatSpeedLine(offline, SpeedDisplayFormat.DOWN_AND_UP).startsWith("Offline"))
    }

    @Test
    fun chargingFormatterDisplaysUnavailableWhenSensorMissingAndRespectsToggles() {
        val unsupportedSensorSnapshot = BatteryTelemetrySnapshot(
            percentage = 78,
            isCharging = true,
            statusLabel = "Charging",
            pluggedSource = "AC Wall Charger",
            temperatureCelsius = 0f,
            voltageVolts = 0f,
            currentMilliamps = 0,
            powerWatts = 0f,
            healthLabel = "Good",
            technology = "Li-ion",
            estimatedMinutesToFull = null
        )

        val config = LiveIndicatorConfig(
            chargingMonitorEnabled = true,
            showBatteryPercentage = true,
            showChargingPower = true,
            showVoltageAndCurrent = true,
            showTemperature = true,
            showEstimatedTimeToFull = true
        )

        val formatted = LiveIndicatorFormatter.formatChargingLine(unsupportedSensorSnapshot, config)
        assertTrue(formatted.contains("78%"))
        assertTrue(formatted.contains("Power Unavailable"))
        assertTrue(formatted.contains("V N/A / mA N/A"))
        assertTrue(formatted.contains("Temp N/A"))
        assertFalse(formatted.contains("ETA"))
    }

    @Test
    fun serviceActivationFlagRequiresAtLeastOneMonitorEnabled() {
        val allOff = LiveIndicatorConfig(internetSpeedEnabled = false, chargingMonitorEnabled = false)
        assertFalse(allOff.hasAnyActiveMonitor)

        val speedOnly = allOff.copy(internetSpeedEnabled = true)
        assertTrue(speedOnly.hasAnyActiveMonitor)
    }
}