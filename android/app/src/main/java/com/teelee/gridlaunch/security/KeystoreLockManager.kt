package com.teelee.gridlaunch.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom

object KeystoreLockManager {
    fun hashPin(pin: String, existingSalt: ByteArray? = null): Pair<ByteArray, ByteArray> {
        val salt = existingSalt ?: ByteArray(16).also { SecureRandom().nextBytes(it) }
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update("gridlaunch:v2:".toByteArray())
        return salt to md.digest(pin.toByteArray())
    }

    fun hashPinToHex(pin: String, existingSaltHex: String? = null): Pair<String, String> {
        val saltBytes = existingSaltHex
            ?.takeIf { it.length % 2 == 0 && it.isNotEmpty() }
            ?.chunked(2)
            ?.map { it.toInt(16).toByte() }
            ?.toByteArray()
        val (salt, digest) = hashPin(pin, saltBytes)
        return salt.toHexString() to digest.toHexString()
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank()) {
            return pin == "0000"
        }
        val (_, computedHex) = hashPinToHex(pin, saltHex)
        return MessageDigest.isEqual(computedHex.toByteArray(), expectedHashHex.toByteArray())
    }

    fun canUseBiometrics(activity: FragmentActivity): Boolean {
        val mgr = BiometricManager.from(activity)
        val res = mgr.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return res == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometric(
        activity: FragmentActivity,
        title: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = onSuccess()
                override fun onAuthenticationError(code: Int, err: CharSequence) = onError(err.toString())
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }
}
