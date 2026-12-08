package io.github.yashvanth1114.vaultnotes.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.crypto.Cipher
import kotlin.coroutines.resume

sealed interface AuthResult {
    data class Success(val cipher: Cipher) : AuthResult
    data object Cancelled : AuthResult
    data class Error(val message: String) : AuthResult
}

/** Shows the system fingerprint / screen-lock prompt, bound to a Keystore cipher. */
class Authenticator(private val activity: FragmentActivity) {

    /** Null when the prompt can be shown, otherwise why not. */
    fun unavailableReason(): String? =
        when (BiometricManager.from(activity).canAuthenticate(ALLOWED)) {
            BiometricManager.BIOMETRIC_SUCCESS -> null
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "Set up a screen lock (and fingerprint) in your phone's Settings first."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                "The fingerprint sensor is busy. Try again in a moment."
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                "A security update is needed before the fingerprint can be used."
            else -> "This phone can't confirm your screen lock."
        }

    suspend fun authenticate(title: String, subtitle: String, cipher: Cipher): AuthResult =
        suspendCancellableCoroutine { cont ->
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        val c = result.cryptoObject?.cipher
                        if (cont.isActive) cont.resume(if (c != null) AuthResult.Success(c) else AuthResult.Error("No key"))
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (!cont.isActive) return
                        val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            errorCode == BiometricPrompt.ERROR_CANCELED
                        cont.resume(if (cancelled) AuthResult.Cancelled else AuthResult.Error(errString.toString()))
                    }
                    // onAuthenticationFailed (finger not recognised): the prompt itself lets the user retry.
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(ALLOWED)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            cont.invokeOnCancellation { prompt.cancelAuthentication() }
        }

    companion object {
        const val ALLOWED = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
    }
}
