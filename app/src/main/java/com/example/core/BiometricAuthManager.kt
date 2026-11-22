package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricStatus {
    BIOMETRIC_READY,
    DEVICE_CREDENTIAL_READY,
    NONE_ENROLLED,
    NO_HARDWARE
}

object BiometricAuthManager {

    private const val TAG = "BiometricAuthManager"

    /**
     * Evaluates device support for fingerprint/face biometrics and device credential fallback.
     */
    fun checkBiometricStatus(context: Context): BiometricStatus {
        val biometricManager = BiometricManager.from(context)
        val biometricResult = biometricManager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK)
        if (biometricResult == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricStatus.BIOMETRIC_READY
        }

        val credentialResult = biometricManager.canAuthenticate(DEVICE_CREDENTIAL)
        if (credentialResult == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricStatus.DEVICE_CREDENTIAL_READY
        }

        return when (biometricResult) {
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NONE_ENROLLED
            else -> BiometricStatus.NO_HARDWARE
        }
    }

    /**
     * Resolves an API-safe authenticator bitmask for BiometricPrompt across API 24–36.
     * Note: BIOMETRIC_WEAK includes Class 3 (strong fingerprint/face) and Class 2 (face unlock)
     * and safely combines with DEVICE_CREDENTIAL on API 24+ without throwing on API 28–29.
     */
    fun resolveAuthenticators(allowDeviceCredential: Boolean): Int {
        return if (allowDeviceCredential) {
            BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK
        }
    }

    fun buildPromptInfo(
        title: String,
        subtitle: String,
        description: String,
        allowDeviceCredential: Boolean = true
    ): BiometricPrompt.PromptInfo {
        val authenticators = resolveAuthenticators(allowDeviceCredential)
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(false)

        if (!allowDeviceCredential) {
            builder.setNegativeButtonText("Cancel")
        }
        return builder.build()
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String,
        allowDeviceCredential: Boolean = true,
        onSuccess: () -> Unit,
        onError: (errorCode: Int, message: String) -> Unit,
        onFailed: () -> Unit = {}
    ) {
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Log.w(TAG, "Biometric auth error ($errorCode): $errString")
                    val friendlyMessage = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> "Authentication cancelled. Tap below to try again."
                        BiometricPrompt.ERROR_LOCKOUT -> "Too many attempts. Try again in 30 seconds or use your device PIN."
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> "Biometrics locked. Unlock your device with PIN/password first."
                        else -> errString.toString()
                    }
                    onError(errorCode, friendlyMessage)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val promptInfo = buildPromptInfo(
                title = title,
                subtitle = subtitle,
                description = description,
                allowDeviceCredential = allowDeviceCredential
            )
            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch BiometricPrompt", e)
            onError(-1, e.localizedMessage ?: "Unable to start biometric authentication.")
        }
    }

    fun createEnrollIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_WEAK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }
}
