package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.BiometricAuthManager
import com.example.core.BiometricStatus

@Composable
fun BiometricPrivacyGate(
    screenKey: String,
    title: String,
    subtitle: String,
    promptDescription: String,
    unlockButtonTestTag: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricStatus = remember(context, screenKey) {
        BiometricAuthManager.checkBiometricStatus(context)
    }

    var feedbackMessage by remember(screenKey) { mutableStateOf<String?>(null) }
    var autoPrompted by remember(screenKey) { mutableStateOf(false) }

    fun launchPrompt() {
        feedbackMessage = null
        if (activity == null) {
            feedbackMessage = "Unable to access biometric host activity."
            return
        }
        BiometricAuthManager.authenticate(
            activity = activity,
            title = title,
            subtitle = subtitle,
            description = promptDescription,
            allowDeviceCredential = true,
            onSuccess = {
                feedbackMessage = null
                onUnlocked()
            },
            onError = { _, msg ->
                feedbackMessage = msg
            },
            onFailed = {
                feedbackMessage = "Biometric not recognized. Please try again."
            }
        )
    }

    // Automatically present the system biometric prompt once upon entering the locked screen
    LaunchedEffect(screenKey, biometricStatus) {
        if (!autoPrompted &&
            (biometricStatus == BiometricStatus.BIOMETRIC_READY ||
                biometricStatus == BiometricStatus.DEVICE_CREDENTIAL_READY)
        ) {
            autoPrompted = true
            launchPrompt()
        }
    }

    val statusLabel = when (biometricStatus) {
        BiometricStatus.BIOMETRIC_READY -> "Fingerprint & Face Unlock Ready"
        BiometricStatus.DEVICE_CREDENTIAL_READY -> "Device PIN / Pattern Ready"
        BiometricStatus.NONE_ENROLLED -> "No Biometrics Enrolled Yet"
        BiometricStatus.NO_HARDWARE -> "Biometric Hardware Unavailable"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Concentric sanctuary shield emblem
                val ringColor = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = ringColor.copy(alpha = 0.08f),
                            radius = size.minDimension / 2f
                        )
                        drawCircle(
                            color = ringColor.copy(alpha = 0.16f),
                            radius = size.minDimension * 0.37f
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.size(62.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Protected records locked",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = "Fingerprint unlock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Fingerprint",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Face,
                            contentDescription = "Face unlock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Face Unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (feedbackMessage != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                when (biometricStatus) {
                    BiometricStatus.BIOMETRIC_READY,
                    BiometricStatus.DEVICE_CREDENTIAL_READY -> {
                        Button(
                            onClick = { launchPrompt() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag(unlockButtonTestTag)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (biometricStatus == BiometricStatus.BIOMETRIC_READY) {
                                    stringResource(R.string.biometric_unlock_cta)
                                } else {
                                    stringResource(R.string.biometric_unlock_pin_cta)
                                }
                            )
                        }
                    }

                    BiometricStatus.NONE_ENROLLED,
                    BiometricStatus.NO_HARDWARE -> {
                        Text(
                            text = "No fingerprint, face lock, or screen PIN is enrolled on this device yet. Set up biometric security in Android Settings for full protection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(BiometricAuthManager.createEnrollIntent())
                                } catch (_: Exception) {
                                    feedbackMessage = "Open Android Settings > Security to enroll biometrics."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("${unlockButtonTestTag}_enroll")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Set Up Fingerprint / Face")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onUnlocked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag(unlockButtonTestTag)
                        ) {
                            Text("Continue Without Device Lock")
                        }
                    }
                }
            }
        }
    }
}
