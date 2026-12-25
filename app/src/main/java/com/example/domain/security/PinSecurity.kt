package com.example.domain.security

import java.security.MessageDigest
import java.security.SecureRandom

object PinSecurity {

    private const val SALT_BYTES = 16

    fun generateSaltHex(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (pin.isBlank() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = hashPin(pin, saltHex).toByteArray(Charsets.UTF_8)
        val expected = expectedHashHex.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in 4..8 && pin.all { it.isDigit() }
    }
}

/**
 * Ensures existing users upgrading from v1 with saved data are never locked out
 * by the first-launch license acceptance screen.
 */
object LicenseGatePolicy {
    fun shouldRequireBlockingAcceptance(
        licenseAccepted: Boolean,
        hasExistingData: Boolean,
    ): Boolean = !licenseAccepted && !hasExistingData

    fun shouldShowNonBlockingReviewBanner(
        licenseAccepted: Boolean,
        hasExistingData: Boolean,
        licenseReviewPending: Boolean,
    ): Boolean = !licenseAccepted && (hasExistingData || licenseReviewPending)
}
