package com.katuonta.app.data.auth

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
data class OtpRecord(val hash: String, val issuedAt: Long, val expiresAt: Long, val attempts: Int = 0)

sealed interface OtpResult {
    data object Ok : OtpResult
    data class Wrong(val record: OtpRecord, val attemptsLeft: Int) : OtpResult
    data object Expired : OtpResult
    data object Locked : OtpResult
}

/** Makes and checks 6-digit codes. Only a hash of the code is kept (in [OtpRecord]). */
class OtpManager(
    private val now: () -> Long = System::currentTimeMillis,
    private val nextCode: () -> Int = { SecureRandom().nextInt(1_000_000) }
) {
    /** Returns the code to email and the record to store. */
    fun issue(userId: String): Pair<String, OtpRecord> {
        val code = nextCode().toString().padStart(CODE_LENGTH, '0')
        val t = now()
        return code to OtpRecord(hash(userId, code), issuedAt = t, expiresAt = t + LIFETIME_MS)
    }

    fun canResend(record: OtpRecord?): Boolean = record == null || now() - record.issuedAt >= RESEND_MS

    fun verify(userId: String, record: OtpRecord, code: String): OtpResult {
        if (record.attempts >= MAX_ATTEMPTS) return OtpResult.Locked
        if (now() > record.expiresAt) return OtpResult.Expired
        if (hash(userId, code.trim()) == record.hash) return OtpResult.Ok
        val updated = record.copy(attempts = record.attempts + 1)
        return OtpResult.Wrong(updated, MAX_ATTEMPTS - updated.attempts)
    }

    private fun hash(userId: String, code: String): String =
        MessageDigest.getInstance("SHA-256").digest("$userId:$code".toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val CODE_LENGTH = 6
        const val LIFETIME_MS = 10 * 60_000L
        const val RESEND_MS = 60_000L
        const val MAX_ATTEMPTS = 5
    }
}
