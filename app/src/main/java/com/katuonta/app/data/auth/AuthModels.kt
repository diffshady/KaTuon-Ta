package com.katuonta.app.data.auth

import com.katuonta.app.data.UserRole
import kotlinx.serialization.Serializable

data class AuthUser(val uid: String, val email: String, val emailVerified: Boolean)

@Serializable
data class UserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val studyPlaceId: String? = null,
    val mustChangePassword: Boolean = false,
    val disabled: Boolean = false
)

data class SignedIn(val profile: UserProfile, val emailVerified: Boolean)

/** Returned (as a failure) by [AuthBackend.sendPasswordReset] when no account has that email. */
class UserNotFoundException : Exception("No account with that email.")

interface AuthBackend {
    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signUp(email: String, password: String): Result<AuthUser>

    /** Creates another user without changing who is signed in; returns the new uid. */
    suspend fun createUserOnSecondaryApp(email: String, password: String): Result<String>
    suspend fun sendVerificationEmail(): Result<Unit>
    suspend fun reload(): Result<AuthUser?>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    fun currentUser(): AuthUser?
    fun signOut()
}

interface ProfileStore {
    suspend fun get(uid: String): Result<UserProfile?>
    suspend fun save(profile: UserProfile): Result<Unit>
    suspend fun getOtp(uid: String): Result<OtpRecord?>
    suspend fun saveOtp(uid: String, record: OtpRecord): Result<Unit>
}

interface EmailSender {
    suspend fun send(to: String, subject: String, body: String): Result<Unit>
}
