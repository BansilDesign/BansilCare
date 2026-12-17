package `in`.bansil.care.applock

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class LockScreenActivity : FragmentActivity() {

    private lateinit var prefs: CarePrefs
    private var failedAttempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 17-compliant screenshot & screen-record protection for PIN screen
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        prefs = CarePrefs(this)

        val targetPkg = intent.getStringExtra("target_package") ?: "Protected App"

        if (prefs.biometricUnlockEnabled && !prefs.fakeCrashCoverEnabled) {
            triggerBiometricPrompt()
        }

        setContent {
            BansilCareTheme {
                var showFakeCrash by remember { mutableStateOf(prefs.fakeCrashCoverEnabled) }
                var enteredPin by remember { mutableStateOf("") }
                var errorMsg by remember { mutableStateOf("") }
                val keypadDigits = remember { listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").shuffled() }

                if (showFakeCrash) {
                    // Fake Crash Decoy Cover (Long-press "OK" to reveal real PIN screen)
                    Box(
                        modifier = Modifier.fillMaxSize().background(OledBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.padding(24.dp).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("App keeps stopping", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("This application encountered an unexpected error.", color = TextSecondary, fontSize = 14.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { moveTaskToBack(true) }) {
                                        Text("Close app", color = TextSecondary)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = WarmGold,
                                        modifier = Modifier.clickable(onClick = { showFakeCrash = false })
                                    ) {
                                        Text(
                                            "Wait / OK",
                                            color = OledBlack,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().background(OledBlack).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarmGold, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("BansilCare AppLock", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("Locked: $targetPkg", color = TextSecondary, fontSize = 12.sp)
                            if (errorMsg.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(errorMsg, color = CoralAlert, fontSize = 13.sp)
                            }
                        }

                        // PIN Dots
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            repeat(4) { index ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(
                                            if (index < enteredPin.length) WarmGold else CardBorder,
                                            CircleShape
                                        )
                                )
                            }
                        }

                        // Randomized Keypad
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val rows = listOf(
                                keypadDigits.subList(0, 3),
                                keypadDigits.subList(3, 6),
                                keypadDigits.subList(6, 9)
                            )
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    row.forEach { digit ->
                                        PinKeyButton(label = digit) {
                                            if (enteredPin.length < 4) {
                                                enteredPin += digit
                                                if (enteredPin.length == 4) {
                                                    if (enteredPin == prefs.masterPin) {
                                                        AppLockAccessibilityService.temporarilyUnlockedPkg = targetPkg
                                                        finish()
                                                    } else {
                                                        failedAttempts++
                                                        errorMsg = "Incorrect PIN ($failedAttempts)"
                                                        enteredPin = ""
                                                        if (prefs.intruderSelfieEnabled) {
                                                            captureSilentIntruderSelfie()
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                PinKeyButton(icon = Icons.Rounded.Fingerprint) { triggerBiometricPrompt() }
                                PinKeyButton(label = keypadDigits[9]) {
                                    if (enteredPin.length < 4) {
                                        enteredPin += keypadDigits[9]
                                        if (enteredPin.length == 4 && enteredPin == prefs.masterPin) {
                                            AppLockAccessibilityService.temporarilyUnlockedPkg = targetPkg
                                            finish()
                                        } else if (enteredPin.length == 4) {
                                            failedAttempts++
                                            errorMsg = "Incorrect PIN ($failedAttempts)"
                                            enteredPin = ""
                                            if (prefs.intruderSelfieEnabled) captureSilentIntruderSelfie()
                                        }
                                    }
                                }
                                PinKeyButton(icon = Icons.Rounded.Backspace) {
                                    if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

private fun triggerBiometricPrompt() {
val executor = ContextCompat.getMainExecutor(this)
val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
finish()
}
})
val info = BiometricPrompt.PromptInfo.Builder()
.setTitle("BansilCare Unlock")
.setSubtitle("Use Face or Fingerprint to unlock")
.setNegativeButtonText("Use PIN")
.build()
prompt.authenticate(info)
}
private fun captureSilentIntruderSelfie() {
val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
cameraProviderFuture.addListener({
try {
val cameraProvider = cameraProviderFuture.get()
val imageCapture = ImageCapture.Builder().build()
val selector = CameraSelector.DEFAULT_FRONT_CAMERA
cameraProvider.unbindAll()
cameraProvider.bindToLifecycle(this, selector, imageCapture)
val logDir = File(filesDir, "intruder_logs").apply { mkdirs() }
val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date())
val photoFile = File(logDir, "Intruder_$stamp.jpg")
val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
imageCapture.takePicture(
outputOptions,
ContextCompat.getMainExecutor(this),
object : ImageCapture.OnImageSavedCallback {
override fun onImageSaved(output: ImageCapture.OutputFileResults) {
cameraProvider.unbindAll()
}
override fun onError(exc: ImageCaptureException) {
cameraProvider.unbindAll()
}
}
)
} catch (_: Exception) {}
}, ContextCompat.getMainExecutor(this))
}
}
@Composable
private fun PinKeyButton(
label: String? = null,
icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
onClick: () -> Unit
) {
Box(
modifier = Modifier
.size(72.dp)
.background(CardSurface, CircleShape)
.clip(CircleShape)
.clickable(onClick = onClick),
contentAlignment = Alignment.Center
) {
if (label != null) {
Text(label, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
} else if (icon != null) {
Icon(icon, contentDescription = null, tint = WarmGold, modifier = Modifier.size(28.dp))
}
}
}