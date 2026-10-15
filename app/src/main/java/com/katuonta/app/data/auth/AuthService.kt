package com.katuonta.app.data.auth

import com.katuonta.app.data.EmailRules
import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.UserRole
import java.security.SecureRandom

/**
 * The only place that combines Firebase sign-in, the Firestore profile and emailed codes.
 * Screens go through the ViewModel, which goes through this class.
 */
class AuthService(
    private val backend: AuthBackend,
    private val profiles: ProfileStore,
    private val email: EmailSender,
    private val otp: OtpManager = OtpManager(),
    private val tempPassword: () -> String = ::randomTempPassword
) {
    suspend fun signIn(email: String, password: String): Result<SignedIn> {
        val user = backend.signIn(EmailRules.normalize(email), password).getOrNull()
            ?: return Result.failure(IllegalArgumentException(INVALID_LOGIN))
        val fetched = profiles.get(user.uid)
        if (fetched.isFailure) {
            backend.signOut()
            return Result.failure(IllegalStateException(SERVER_UNREACHABLE))
        }
        val profile = fetched.getOrNull()
        if (profile == null) {
            backend.signOut()
            return Result.failure(IllegalStateException("This account isn't set up yet. Please contact the Super Admin."))
        }
        if (profile.disabled) {
            backend.signOut()
            return Result.failure(ForbiddenActionException("This account has been disabled."))
        }
        return Result.success(SignedIn(profile, user.emailVerified))
    }

    suspend fun registerStudent(name: String, email: String, password: String): Result<SignedIn> {
        val user = backend.signUp(EmailRules.normalize(email), password).getOrElse { return Result.failure(it) }
        val profile = UserProfile(user.uid, name.trim(), user.email, UserRole.STUDENT)
        profiles.save(profile).getOrElse { return Result.failure(it) }
        backend.sendVerificationEmail()
        return Result.success(SignedIn(profile, emailVerified = false))
    }

    /** A study-place owner signs themselves up; their place is created locally as PENDING by the caller. */
    suspend fun registerOwner(name: String, email: String, password: String, studyPlaceId: String): Result<SignedIn> {
        val user = backend.signUp(EmailRules.normalize(email), password).getOrElse { return Result.failure(it) }
        val profile = UserProfile(user.uid, name.trim(), user.email, UserRole.SHOP_ADMIN, studyPlaceId)
        profiles.save(profile).getOrElse { return Result.failure(it) }
        backend.sendVerificationEmail()
        return Result.success(SignedIn(profile, emailVerified = false))
    }

    suspend fun createShopAdmin(actor: UserProfile, name: String, email: String, studyPlaceId: String): Result<UserProfile> {
        if (actor.role != UserRole.SUPER_ADMIN || actor.disabled) {
            return Result.failure(ForbiddenActionException("Only the Super Admin can perform this action."))
        }
        val address = EmailRules.normalize(email)
        val temp = tempPassword()
        val uid = backend.createUserOnSecondaryApp(address, temp).getOrElse { return Result.failure(it) }
        // If a later step fails, remove the new user again so the Super Admin can simply retry with the same email.
        this.email.send(address, "Your KaTuon Ta temporary password", tempPasswordMail(name, temp))
            .getOrElse {
                backend.deleteCreatedUser(address, temp)
                return Result.failure(IllegalStateException("Couldn't send the email: ${it.message}"))
            }
        val profile = UserProfile(uid, name.trim(), address, UserRole.SHOP_ADMIN, studyPlaceId, mustChangePassword = true)
        profiles.save(profile).getOrElse {
            backend.deleteCreatedUser(address, temp)
            return Result.failure(it)
        }
        return Result.success(profile)
    }

    /** Always succeeds for unknown emails, so the screen can't be used to find out who has an account. */
    suspend fun forgotPassword(email: String): Result<Unit> {
        val result = backend.sendPasswordReset(EmailRules.normalize(email))
        return if (result.exceptionOrNull() is UserNotFoundException) Result.success(Unit) else result
    }

    suspend fun requestOtp(): Result<Unit> {
        val user = backend.currentUser() ?: return Result.failure(IllegalStateException("Please sign in."))
        val existing = profiles.getOtp(user.uid).getOrNull()
        if (!otp.canResend(existing)) {
            return Result.failure(IllegalStateException("Please wait a minute before asking for another code."))
        }
        val (code, record) = otp.issue(user.uid)
        email.send(user.email, "Your KaTuon Ta security code", codeMail(code))
            .getOrElse { return Result.failure(IllegalStateException("Couldn't send the code: ${it.message}")) }
        return profiles.saveOtp(user.uid, record)
    }

    /** Changes the password after checking [code]; also clears the temp-password flag. */
    suspend fun changePassword(currentPassword: String, newPassword: String, code: String): Result<UserProfile> {
        val user = backend.currentUser() ?: return Result.failure(IllegalStateException("Please sign in."))
        PasswordRules.problem(newPassword, currentPassword)?.let { return Result.failure(IllegalArgumentException(it)) }
        val record = profiles.getOtp(user.uid).getOrNull()
            ?: return Result.failure(IllegalStateException("Request a code first."))
        when (val result = otp.verify(user.uid, record, code)) {
            OtpResult.Ok -> Unit
            is OtpResult.Wrong -> {
                profiles.saveOtp(user.uid, result.record)
                return Result.failure(IllegalArgumentException("Wrong code. ${result.attemptsLeft} tries left."))
            }
            OtpResult.Expired -> return Result.failure(IllegalStateException("That code has expired. Request a new code."))
            OtpResult.Locked -> return Result.failure(IllegalStateException("Too many wrong tries. Request a new code."))
        }
        backend.changePassword(currentPassword, newPassword)
            .getOrElse { return Result.failure(IllegalArgumentException("Couldn't change the password. Check your current password.")) }
        profiles.saveOtp(user.uid, record.copy(expiresAt = 0))
        val profile = profiles.get(user.uid).getOrNull()
            ?: return Result.failure(IllegalStateException("Profile not found."))
        val updated = profile.copy(mustChangePassword = false)
        profiles.save(updated).getOrElse { return Result.failure(it) }
        return Result.success(updated)
    }

    suspend fun resendVerification(): Result<Unit> = backend.sendVerificationEmail()

    suspend fun refreshVerified(): Boolean = backend.reload().getOrNull()?.emailVerified ?: false

    suspend fun setDisabled(actor: UserProfile, uid: String, disabled: Boolean): Result<Unit> {
        if (actor.role != UserRole.SUPER_ADMIN || actor.disabled) {
            return Result.failure(ForbiddenActionException("Only the Super Admin can perform this action."))
        }
        val profile = profiles.get(uid).getOrElse { return Result.failure(it) }
            ?: return Result.failure(ProfileNotFoundException())
        return profiles.save(profile.copy(disabled = disabled))
    }

    /**
     * The saved Firebase session as a [SignedIn]. Null if there is none, or if the profile is missing or disabled
     * (then the user is signed out). If the profile can't be fetched (offline), the session is kept for next time.
     */
    suspend fun restoreSession(): SignedIn? {
        val user = backend.reload().getOrNull() ?: backend.currentUser() ?: return null
        val fetched = profiles.get(user.uid)
        if (fetched.isFailure) return null
        val profile = fetched.getOrNull()
        if (profile == null || profile.disabled) {
            backend.signOut()
            return null
        }
        return SignedIn(profile, user.emailVerified)
    }

    fun signOut() = backend.signOut()

    private fun tempPasswordMail(name: String, temp: String) =
        "Hello ${name.trim()},\n\nA KaTuon Ta shop admin account was created for you.\n" +
            "Temporary password: $temp\n\nSign in with it, then you'll be asked to choose a new password " +
            "and enter a code we email you."

    private fun codeMail(code: String) =
        "Your KaTuon Ta security code is $code. It expires in 10 minutes. If you didn't ask for it, ignore this email."

    companion object {
        const val INVALID_LOGIN = "Invalid email or password."
        const val SERVER_UNREACHABLE = "Couldn't reach the server. Check your connection and try again."
    }
}

fun randomTempPassword(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
    val random = SecureRandom()
    return (1..12).map { chars[random.nextInt(chars.length)] }.joinToString("")
}
