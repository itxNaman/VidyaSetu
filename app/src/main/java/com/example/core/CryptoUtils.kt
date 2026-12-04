package com.example.core

import java.security.MessageDigest

object CryptoUtils {
    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashIssuedPassword(schoolUserId: String, rawPassword: String): String {
        return sha256("${schoolUserId.trim().uppercase()}:${rawPassword.trim()}")
    }

    fun hashPin(pin: String): String = sha256("vidyasetu_pin:${pin.trim()}")

    fun maskAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) {
            "XXXX-XXXX-${digits.takeLast(4)}"
        } else if (raw.isBlank()) {
            ""
        } else {
            raw.trim().take(20)
        }
    }
}
