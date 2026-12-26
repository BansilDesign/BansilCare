package `in`.bansil.care.features.checkup

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.storage.StorageManager
import android.telephony.TelephonyManager
import androidx.biometric.BiometricManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class CheckCategory { AUTOMATIC, INTERACTIVE }

enum class CheckStatus(val label: String) {
    NORMAL("Normal"),
    ISSUE_DETECTED("Issue Detected"),
    NOT_TESTED("Not Tested"),
    NOT_SUPPORTED("Not Supported"),
    PERMISSION_REQUIRED("Permission Required"),
    IN_PROGRESS("Test In Progress")
}

data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val category: CheckCategory,
    val icon: ImageVector,
    val status: CheckStatus,
    val detail: String,
    val troubleshootingTip: String
)

data class CheckupScoreSummary(
    val completedCount: Int,
    val totalCount: Int,
    val normalCount: Int,
    val issueCount: Int,
    val notTestedCount: Int,
    val unsupportedCount: Int
)

data class CheckupFaqItem(
    val question: String,
    val answer: String
)

class PhoneCheckupEngine(private val context: Context) {

    fun initialChecks(): List<DiagnosticCheckItem> = listOf(
        // 10 Automatic Checks
        DiagnosticCheckItem("auto_os", "System Software", CheckCategory.AUTOMATIC, Icons.Outlined.SystemUpdate, CheckStatus.NOT_TESTED, "Pending check", "Ensure Android OS and Google Play system updates are current in Settings."),
        DiagnosticCheckItem("auto_battery", "Battery Status", CheckCategory.AUTOMATIC, Icons.Outlined.BatteryChargingFull, CheckStatus.NOT_TESTED, "Pending check", "Avoid extreme heat (>42°C) and deep 0% discharges to preserve cell health."),
        DiagnosticCheckItem("auto_nfc", "NFC Availability", CheckCategory.AUTOMATIC, Icons.Outlined.Nfc, CheckStatus.NOT_TESTED, "Pending check", "Enable NFC in Connected Devices settings if supported by your hardware."),
        DiagnosticCheckItem("auto_sim", "SIM Status", CheckCategory.AUTOMATIC, Icons.Outlined.SimCard, CheckStatus.NOT_TESTED, "Pending check", "Re-seat the SIM tray or check carrier activation if SIM state is absent."),
        DiagnosticCheckItem("auto_sdcard", "SD Card", CheckCategory.AUTOMATIC, Icons.Outlined.SdCard, CheckStatus.NOT_TESTED, "Pending check", "Inspect SD card mount state in Storage settings if an external card is inserted."),
        DiagnosticCheckItem("auto_mobile_net", "Mobile Network", CheckCategory.AUTOMATIC, Icons.Outlined.SignalCellularAlt, CheckStatus.NOT_TESTED, "Pending check", "Toggle Airplane Mode briefly or verify mobile data & APN settings."),
        DiagnosticCheckItem("auto_sensors", "Sensors", CheckCategory.AUTOMATIC, Icons.Outlined.Sensors, CheckStatus.NOT_TESTED, "Pending check", "Place phone flat on a level surface and restart if motion sensors stall."),
        DiagnosticCheckItem("auto_location", "Location Accuracy", CheckCategory.AUTOMATIC, Icons.Outlined.LocationOn, CheckStatus.NOT_TESTED, "Pending check", "Enable Location Services and Google Location Accuracy for GPS + Wi-Fi fix."),
        DiagnosticCheckItem("auto_wifi", "Wi-Fi", CheckCategory.AUTOMATIC, Icons.Outlined.Wifi, CheckStatus.NOT_TESTED, "Pending check", "Forget and reconnect to the Wi-Fi network or reboot your router."),
        DiagnosticCheckItem("auto_bluetooth", "Bluetooth", CheckCategory.AUTOMATIC, Icons.Outlined.Bluetooth, CheckStatus.NOT_TESTED, "Pending check", "Toggle Bluetooth OFF/ON in Quick Settings if pairing fails."),

        // 10 Interactive Checks
        DiagnosticCheckItem("int_buttons", "Physical Buttons", CheckCategory.INTERACTIVE, Icons.Outlined.VolumeUp, CheckStatus.NOT_TESTED, "Tap to test Volume Up/Down keys", "Clean debris around side keys and verify tactile click response."),
        DiagnosticCheckItem("int_vibration", "Vibration", CheckCategory.INTERACTIVE, Icons.Outlined.Vibration, CheckStatus.NOT_TESTED, "Tap to trigger vibration pulse", "Check Do Not Disturb and Vibration & Haptics intensity in Sound settings."),
        DiagnosticCheckItem("int_speaker", "Speaker", CheckCategory.INTERACTIVE, Icons.Outlined.Speaker, CheckStatus.NOT_TESTED, "Tap to play audio test tone", "Increase media volume and clean speaker grille openings gently."),
        DiagnosticCheckItem("int_mic", "Microphone", CheckCategory.INTERACTIVE, Icons.Outlined.Mic, CheckStatus.NOT_TESTED, "Tap to record 1.5s audio level check", "Grant Microphone permission and ensure case cutouts do not block the mic pinhole."),
        DiagnosticCheckItem("int_camera", "Camera", CheckCategory.INTERACTIVE, Icons.Outlined.PhotoCamera, CheckStatus.NOT_TESTED, "Tap to verify camera sensors", "Close other camera apps and clean the rear/front lens glass."),
        DiagnosticCheckItem("int_fingerprint", "Fingerprint", CheckCategory.INTERACTIVE, Icons.Outlined.Fingerprint, CheckStatus.NOT_TESTED, "Tap to verify biometric scanner", "Re-register fingerprints with clean, dry fingers in Security settings."),
        DiagnosticCheckItem("int_face", "Face Recognition", CheckCategory.INTERACTIVE, Icons.Outlined.Face, CheckStatus.NOT_TESTED, "Tap to check face unlock hardware", "Ensure front sensor area is clean and well-lit when enrolling Face Unlock."),
        DiagnosticCheckItem("int_touch", "Touch Screen", CheckCategory.INTERACTIVE, Icons.Outlined.TouchApp, CheckStatus.NOT_TESTED, "Tap to test touch responsiveness", "Remove damaged screen protectors and wipe moisture from the display."),
        DiagnosticCheckItem("int_charging", "Cable Charging", CheckCategory.INTERACTIVE, Icons.Outlined.ElectricalServices, CheckStatus.NOT_TESTED, "Tap with charger connected", "Inspect USB-C port for lint and test with an original certified cable/adapter."),
        DiagnosticCheckItem("int_headphones", "Wired Headphones", CheckCategory.INTERACTIVE, Icons.Outlined.Headphones, CheckStatus.NOT_TESTED, "Tap with wired headset plugged in", "Ensure 3.5mm or USB-C audio adapter is firmly seated.")
    )

    fun runAllAutomaticChecks(): List<DiagnosticCheckItem> {
        return initialChecks().filter { it.category == CheckCategory.AUTOMATIC }.map { item ->
            when (item.id) {
                "auto_os" -> checkSystemSoftware(item)
                "auto_battery" -> checkBattery(item)
                "auto_nfc" -> checkNfc(item)
                "auto_sim" -> checkSim(item)
                "auto_sdcard" -> checkSdCard(item)
                "auto_mobile_net" -> checkMobileNetwork(item)
                "auto_sensors" -> checkSensors(item)
                "auto_location" -> checkLocation(item)
                "auto_wifi" -> checkWifi(item)
                "auto_bluetooth" -> checkBluetooth(item)
                else -> item
            }
        }
    }

    private fun checkSystemSoftware(item: DiagnosticCheckItem): DiagnosticCheckItem {
        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "Unknown"
        return item.copy(
            status = CheckStatus.NORMAL,
            detail = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • Patch $patch"
        )
    }

    private fun checkBattery(item: DiagnosticCheckItem): DiagnosticCheckItem {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val isHealthy = health == BatteryManager.BATTERY_HEALTH_GOOD && tempC < 45f
        return item.copy(
            status = if (isHealthy) CheckStatus.NORMAL else CheckStatus.ISSUE_DETECTED,
            detail = String.format(Locale.US, "Health code %d • Temp %.1f°C", health, tempC)
        )
    }

    private fun checkNfc(item: DiagnosticCheckItem): DiagnosticCheckItem {
        val adapter = NfcAdapter.getDefaultAdapter(context) ?: return item.copy(
            status = CheckStatus.NOT_SUPPORTED,
            detail = "NFC hardware not present on this device"
        )
        return item.copy(
            status = CheckStatus.NORMAL,
            detail = if (adapter.isEnabled) "NFC supported & enabled" else "NFC supported (currently switched OFF)"
        )
    }

    private fun checkSim(item: DiagnosticCheckItem): DiagnosticCheckItem {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return item.copy(status = CheckStatus.NOT_SUPPORTED, detail = "Telephony service unavailable")
        return when (tm.simState) {
            TelephonyManager.SIM_STATE_READY ->
item.copy(status = CheckStatus.NORMAL, detail = "SIM ready (${tm.simOperatorName.ifBlank { "Carrier active" }})")
TelephonyManager.SIM_STATE_ABSENT ->
item.copy(status = CheckStatus.NOT_SUPPORTED, detail = "No SIM card inserted")
else ->
item.copy(status = CheckStatus.ISSUE_DETECTED, detail = "SIM state code: ${tm.simState}")
}
}
private fun checkSdCard(item: DiagnosticCheckItem): DiagnosticCheckItem {
val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
val sdVol = sm.storageVolumes.firstOrNull { it.isRemovable && it.state == Environment.MEDIA_MOUNTED }
return if (sdVol != null) {
item.copy(status = CheckStatus.NORMAL, detail = "Mounted: ${sdVol.getDescription(context)}")
} else {
item.copy(status = CheckStatus.NOT_SUPPORTED, detail = "No external SD card mounted")
}
}
private fun checkMobileNetwork(item: DiagnosticCheckItem): DiagnosticCheckItem {
val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
val caps = cm.getNetworkCapabilities(cm.activeNetwork)
val hasCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
return if (hasCell) {
item.copy(status = CheckStatus.NORMAL, detail = "Mobile data transport active")
} else {
item.copy(status = CheckStatus.NORMAL, detail = "Standby (Wi-Fi active or mobile data idle)")
}
}
private fun checkSensors(item: DiagnosticCheckItem): DiagnosticCheckItem {
val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
val prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
val light = sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null
return if (accel && prox) {
item.copy(status = CheckStatus.NORMAL, detail = "Accelerometer, Proximity & Light (${if (light) "OK" else "N/A"}) verified")
} else {
item.copy(status = CheckStatus.ISSUE_DETECTED, detail = "Core motion/proximity sensor missing")
}
}
private fun checkLocation(item: DiagnosticCheckItem): DiagnosticCheckItem {
val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
val gpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
return if (gpsEnabled) {
item.copy(status = CheckStatus.NORMAL, detail = "GPS location provider enabled")
} else {
item.copy(status = CheckStatus.ISSUE_DETECTED, detail = "Location / GPS is turned OFF in system settings")
}
}
    private fun checkWifi(item: DiagnosticCheckItem): DiagnosticCheckItem {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        ?: return item.copy(status = CheckStatus.NOT_SUPPORTED, detail = "Wi-Fi hardware unavailable")
        return if (wm.isWifiEnabled) {
        item.copy(status = CheckStatus.NORMAL, detail = "Wi-Fi radio active")
    } else {
    item.copy(status = CheckStatus.ISSUE_DETECTED, detail = "Wi-Fi is currently turned OFF")
    }
}
    private fun checkBluetooth(item: DiagnosticCheckItem): DiagnosticCheckItem {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return item.copy(
                status = CheckStatus.PERMISSION_REQUIRED,
                detail = "Nearby Devices permission required to inspect Bluetooth state"
            )
        }
        return runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter ?: return item.copy(
                status = CheckStatus.NOT_SUPPORTED,
                detail = "Bluetooth hardware unavailable"
            )
            if (adapter.isEnabled) {
                item.copy(status = CheckStatus.NORMAL, detail = "Bluetooth radio enabled")
            } else {
                item.copy(status = CheckStatus.NOT_TESTED, detail = "Bluetooth radio supported (currently OFF)")
            }
        }.getOrElse {
            item.copy(status = CheckStatus.PERMISSION_REQUIRED, detail = "Bluetooth state restricted by OS")
        }
    }

// Hardware helpers for interactive tests
fun triggerTestVibration(): Boolean {
return runCatching {
val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
(context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
} else {
@Suppress("DEPRECATION")
context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
}
if (!vibrator.hasVibrator()) return false
vibrator.vibrate(VibrationEffect.createOneShot(300L, VibrationEffect.DEFAULT_AMPLITUDE))
true
}.getOrDefault(false)
}
suspend fun playSpeakerTestTone() = withContext(Dispatchers.IO) {
runCatching {
val sampleRate = 22050
val samples = sampleRate / 2 // 0.5 second 440Hz A4 tone
val buffer = ShortArray(samples) { i ->
(sin(2.0 * PI * 440.0 * i / sampleRate) * Short.MAX_VALUE * 0.5).toInt().toShort()
}
val track = AudioTrack.Builder()
.setAudioAttributes(
AudioAttributes.Builder()
.setUsage(AudioAttributes.USAGE_MEDIA)
.setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
.build()
)
.setAudioFormat(
AudioFormat.Builder()
.setEncoding(AudioFormat.ENCODING_PCM_16BIT)
.setSampleRate(sampleRate)
.setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
.build()
)
.setBufferSizeInBytes(buffer.size * 2)
.setTransferMode(AudioTrack.MODE_STATIC)
.build()
track.write(buffer, 0, buffer.size)
track.play()
Thread.sleep(550L)
track.stop()
track.release()
}
}
@SuppressLint("MissingPermission")
suspend fun measureMicrophonePeakAmplitude(): Int? = withContext(Dispatchers.IO) {
if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
return@withContext null
}
runCatching {
val sampleRate = 16000
val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
val recorder = AudioRecord(
MediaRecorder.AudioSource.MIC,
sampleRate,
AudioFormat.CHANNEL_IN_MONO,
AudioFormat.ENCODING_PCM_16BIT,
minBuf.coerceAtLeast(2048)
)
val data = ShortArray(1024)
recorder.startRecording()
var maxAmp = 0
repeat(12) {
val read = recorder.read(data, 0, data.size)
for (i in 0 until read) {
val amp = abs(data[i].toInt())
if (amp > maxAmp) maxAmp = amp
}
}
recorder.stop()
recorder.release()
maxAmp
}.getOrNull()
}
fun checkCameraHardwareCount(): Int {
return runCatching {
val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
cm.cameraIdList.size
}.getOrDefault(0)
}
fun checkBiometricAvailability(strongOnly: Boolean): CheckStatus {
val bm = BiometricManager.from(context)
val auth = if (strongOnly) BiometricManager.Authenticators.BIOMETRIC_STRONG else BiometricManager.Authenticators.BIOMETRIC_WEAK
return when (bm.canAuthenticate(auth)) {
BiometricManager.BIOMETRIC_SUCCESS -> CheckStatus.NORMAL
BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> CheckStatus.ISSUE_DETECTED
else -> CheckStatus.NOT_SUPPORTED
}
}
fun isCableChargingConnected(): Boolean {
val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
return plugged != 0
}
fun isWiredHeadsetConnected(): Boolean {
val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
return devices.any {
it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
it.type == AudioDeviceInfo.TYPE_USB_HEADSET
}
}
fun buildShareableReportText(checks: List<DiagnosticCheckItem>, summary: CheckupScoreSummary): String {
val timestamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
return buildString {
appendLine("BansilCare Phone Checkup Report")
appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
appendLine("Date: $timestamp")
appendLine("Score: ${summary.normalCount}/${summary.totalCount} Normal • ${summary.issueCount} Issue(s) • ${summary.notTestedCount} Not Tested")
appendLine("----------------------------------------")
checks.forEach { c ->
appendLine("[${c.status.label}] ${c.title}: ${c.detail}")
}
}
}
companion object {
fun calculateSummary(checks: List<DiagnosticCheckItem>): CheckupScoreSummary {
val normal = checks.count { it.status == CheckStatus.NORMAL }
val issues = checks.count { it.status == CheckStatus.ISSUE_DETECTED }
val notTested = checks.count { it.status == CheckStatus.NOT_TESTED || it.status == CheckStatus.PERMISSION_REQUIRED || it.status == CheckStatus.IN_PROGRESS }
val unsupported = checks.count { it.status == CheckStatus.NOT_SUPPORTED }
val completed = checks.size - notTested
return CheckupScoreSummary(
completedCount = completed,
totalCount = checks.size,
normalCount = normal,
issueCount = issues,
notTestedCount = notTested,
unsupportedCount = unsupported
)
}
val defaultFaqs: List<CheckupFaqItem> = listOf(
CheckupFaqItem("Why is my battery draining quickly?", "High screen brightness, weak cellular signal, 5G scanning, and background location apps are top causes. Check Battery Usage in Settings and enable Battery Saver when needed."),
CheckupFaqItem("Why is my phone heating?", "Heavy gaming, fast charging, direct sunlight, or sustained camera/5G use raise battery temperature. Pause charging during intensive tasks and remove thick cases while cooling."),
CheckupFaqItem("Why is my Wi-Fi unstable?", "Router channel congestion, weak 5 GHz range, or outdated router firmware often cause drops. Toggle Wi-Fi OFF/ON or switch closer to the access point."),
CheckupFaqItem("Why is my storage almost full?", "Large videos, cached social media files, and leftover APK installers consume space quickly. Use BansilCare Storage Cleaner to review files above 100 MB."),
CheckupFaqItem("Why is my fingerprint sensor not responding?", "Moisture, dry skin, or thick tempered glass protectors reduce sensor accuracy. Clean the sensor area and re-enroll your fingerprint."),
CheckupFaqItem("Why is my phone running slowly?", "Less than 10% free internal storage or heavy background apps slow down flash I/O and RAM allocation. Free up storage space and restart your device periodically."),
CheckupFaqItem("Why is my phone not charging?", "Lint compacted inside the USB-C port or a damaged cable is the most common culprit. Inspect the port gently and test with a known-good charger."),
CheckupFaqItem("What does a failed diagnostic mean?", "An 'Issue Detected' status means a setting is turned off (like GPS/Wi-Fi), a sensor reported an abnormal value, or you indicated a test failed. Follow the troubleshooting tip shown for that item.")
)
}
}