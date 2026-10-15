package com.katuonta.app.data.auth

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.katuonta.app.data.UserRole
import kotlinx.coroutines.tasks.await

/** Profiles in `users/{uid}` and emailed-code records in `otps/{uid}`. */
class FirestoreProfileStore : ProfileStore {
    private val db get() = FirebaseFirestore.getInstance()

    override suspend fun get(uid: String): Result<UserProfile?> = runCatching {
        db.collection(USERS).document(uid).get().await().toProfile()
    }

    override suspend fun save(profile: UserProfile): Result<Unit> = runCatching {
        db.collection(USERS).document(profile.uid).set(
            mapOf(
                "uid" to profile.uid,
                "name" to profile.name,
                "email" to profile.email,
                "role" to profile.role.name,
                "studyPlaceId" to profile.studyPlaceId,
                "mustChangePassword" to profile.mustChangePassword,
                "disabled" to profile.disabled
            )
        ).await()
        Unit
    }

    override suspend fun getOtp(uid: String): Result<OtpRecord?> = runCatching {
        val doc = db.collection(OTPS).document(uid).get().await()
        if (!doc.exists()) null else OtpRecord(
            hash = doc.getString("hash").orEmpty(),
            issuedAt = doc.getLong("issuedAt") ?: 0,
            expiresAt = doc.getLong("expiresAt") ?: 0,
            attempts = (doc.getLong("attempts") ?: 0).toInt()
        )
    }

    override suspend fun saveOtp(uid: String, record: OtpRecord): Result<Unit> = runCatching {
        db.collection(OTPS).document(uid).set(
            mapOf(
                "hash" to record.hash,
                "issuedAt" to record.issuedAt,
                "expiresAt" to record.expiresAt,
                "attempts" to record.attempts
            )
        ).await()
        Unit
    }

    private fun DocumentSnapshot.toProfile(): UserProfile? {
        if (!exists()) return null
        val role = runCatching { UserRole.valueOf(getString("role").orEmpty()) }.getOrNull() ?: return null
        return UserProfile(
            uid = id,
            name = getString("name").orEmpty(),
            email = getString("email").orEmpty(),
            role = role,
            studyPlaceId = getString("studyPlaceId"),
            mustChangePassword = getBoolean("mustChangePassword") ?: false,
            disabled = getBoolean("disabled") ?: false
        )
    }

    private companion object {
        const val USERS = "users"
        const val OTPS = "otps"
    }
}
