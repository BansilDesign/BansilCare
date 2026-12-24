package `in`.bansil.care

import `in`.bansil.care.features.battery.BatteryTelemetryProvider
import `in`.bansil.care.features.internet.InternetSpeedMeter
import `in`.bansil.care.features.screentime.ScreenTimeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class Phase2TelemetryUnitTest {

    @Test
    fun batteryCurrentNormalizationHandlesMicroampsMilliampsAndSign() {
        // Microamp OEM reporting (e.g., Pixel)
        assertEquals(1850, BatteryTelemetryProvider.normalizeCurrentMilliamps(1_850_000, isCharging = true))
        assertEquals(-420, BatteryTelemetryProvider.normalizeCurrentMilliamps(420_000, isCharging = false))

        // Milliamp OEM reporting (e.g., Samsung/Xiaomi)
        assertEquals(2200, BatteryTelemetryProvider.normalizeCurrentMilliamps(-2200, isCharging = true))
        assertEquals(-350, BatteryTelemetryProvider.normalizeCurrentMilliamps(350, isCharging = false))

        // Voltage normalization (mV -> V)
        assertEquals(4.15f, BatteryTelemetryProvider.normalizeVoltageVolts(4150), 0.01f)
    }

    @Test
    fun internetSpeedCalculatesAccurateBytesPerSecondAndFormatting() {
        val (down, up) = InternetSpeedMeter.calculateThroughputBytesPerSec(
            prevRx = 1_000_000L,
            currRx = 3_097_152L, // +2 MB
            prevTx = 500_000L,
            currTx = 1_024_000L, // +512 KB
            elapsedMs = 1000L
        )
        assertEquals(2_097_152L, down)
        assertEquals(524_000L, up)
        assertEquals("2.00 MB/s", InternetSpeedMeter.formatSpeed(down))
        assertTrue(InternetSpeedMeter.formatSpeed(up).endsWith("KB/s"))
    }

    @Test
    fun screenTimeMidnightBoundaryResetsToLocalZeroHour() {
        val now = System.currentTimeMillis()
        val startOfDay = ScreenTimeEngine.computeWindowStartMillis(now, daysBack = 0)
        val cal = Calendar.getInstance().apply { timeInMillis = startOfDay }
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
    }
}
