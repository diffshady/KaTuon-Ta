package com.katuonta.app.auth

import com.katuonta.app.data.auth.*

class FakeAuthBackend : AuthBackend {
    data class Account(val uid: String, var password: String, var verified: Boolean = false)

    val accounts = mutableMapOf<String, Account>()
    var signedIn: String? = null
    var verificationsSent = 0
    val resetsSent = mutableListOf<String>()
    private var next = 1

    fun add(email: String, password: String, verified: Boolean = true): String {
        val a = Account("uid${next++}", password, verified)
        accounts[email] = a
        return a.uid
    }

    private fun userOf(email: String) = accounts[email]?.let { AuthUser(it.uid, email, it.verified) }

    override suspend fun signIn(email: String, password: String): Result<AuthUser> {
        val a = accounts[email]
        if (a == null || a.password != password) return Result.failure(Exception("bad credentials"))
        signedIn = email
        return Result.success(userOf(email)!!)
    }

    override suspend fun signUp(email: String, password: String): Result<AuthUser> {
        if (accounts.containsKey(email)) return Result.failure(Exception("An account with this email already exists."))
        add(email, password, verified = false)
        signedIn = email
        return Result.success(userOf(email)!!)
    }

    override suspend fun createUserOnSecondaryApp(email: String, password: String): Result<String> {
        if (accounts.containsKey(email)) return Result.failure(Exception("An account with this email already exists."))
        return Result.success(add(email, password, verified = false))
    }

    override suspend fun deleteCreatedUser(email: String, password: String): Result<Unit> {
        accounts.remove(email)
        return Result.success(Unit)
    }

    override suspend fun sendVerificationEmail(): Result<Unit> {
        verificationsSent++
        return Result.success(Unit)
    }

    override suspend fun reload(): Result<AuthUser?> = Result.success(currentUser())

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        if (!accounts.containsKey(email)) return Result.failure(UserNotFoundException())
        resetsSent += email
        return Result.success(Unit)
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        val a = accounts[signedIn] ?: return Result.failure(Exception("not signed in"))
        if (a.password != currentPassword) return Result.failure(Exception("wrong password"))
        a.password = newPassword
        return Result.success(Unit)
    }

    override fun currentUser(): AuthUser? = signedIn?.let(::userOf)

    override fun signOut() {
        signedIn = null
    }
}

class FakeProfileStore : ProfileStore {
    val profiles = mutableMapOf<String, UserProfile>()
    val otps = mutableMapOf<String, OtpRecord>()

    var failGet = false
    override suspend fun get(uid: String): Result<UserProfile?> =
        if (failGet) Result.failure(Exception("offline")) else Result.success(profiles[uid])

    override suspend fun save(profile: UserProfile): Result<Unit> {
        profiles[profile.uid] = profile
        return Result.success(Unit)
    }

    override suspend fun getOtp(uid: String) = Result.success(otps[uid])

    override suspend fun saveOtp(uid: String, record: OtpRecord): Result<Unit> {
        otps[uid] = record
        return Result.success(Unit)
    }
}

class FakeEmailSender : EmailSender {
    data class Mail(val to: String, val subject: String, val body: String)

    val sent = mutableListOf<Mail>()
    var fail = false

    override suspend fun send(to: String, subject: String, body: String): Result<Unit> {
        if (fail) return Result.failure(Exception("email down"))
        sent += Mail(to, subject, body)
        return Result.success(Unit)
    }
}
