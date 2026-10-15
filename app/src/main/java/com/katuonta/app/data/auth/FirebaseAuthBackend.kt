package com.katuonta.app.data.auth

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

class FirebaseAuthBackend(private val context: Context) : AuthBackend {
    private val auth get() = FirebaseAuth.getInstance()

    private fun FirebaseUser.toAuthUser() = AuthUser(uid, email.orEmpty(), isEmailVerified)

    override suspend fun signIn(email: String, password: String): Result<AuthUser> = runCatching {
        auth.signInWithEmailAndPassword(email, password).await().user!!.toAuthUser()
    }

    override suspend fun signUp(email: String, password: String): Result<AuthUser> = runCatching {
        auth.createUserWithEmailAndPassword(email, password).await().user!!.toAuthUser()
    }

    override suspend fun createUserOnSecondaryApp(email: String, password: String): Result<String> = runCatching {
        val secondary = runCatching { FirebaseApp.getInstance(SECONDARY) }
            .getOrElse { FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, SECONDARY) }
        val secondaryAuth = FirebaseAuth.getInstance(secondary)
        val uid = secondaryAuth.createUserWithEmailAndPassword(email, password).await().user!!.uid
        secondaryAuth.signOut()
        uid
    }

    override suspend fun deleteCreatedUser(email: String, password: String): Result<Unit> = runCatching {
        val secondaryAuth = FirebaseAuth.getInstance(FirebaseApp.getInstance(SECONDARY))
        secondaryAuth.signInWithEmailAndPassword(email, password).await().user!!.delete().await()
        secondaryAuth.signOut()
    }

    override suspend fun sendVerificationEmail(): Result<Unit> = runCatching {
        auth.currentUser!!.sendEmailVerification().await()
        Unit
    }

    override suspend fun reload(): Result<AuthUser?> = runCatching {
        val user = auth.currentUser
        user?.reload()?.await()
        auth.currentUser?.toAuthUser()
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = try {
        auth.sendPasswordResetEmail(email).await()
        Result.success(Unit)
    } catch (e: FirebaseAuthInvalidUserException) {
        Result.failure(UserNotFoundException())
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = runCatching {
        val user = auth.currentUser!!
        user.reauthenticate(EmailAuthProvider.getCredential(user.email!!, currentPassword)).await()
        user.updatePassword(newPassword).await()
        Unit
    }

    // Firebase isn't initialised when google-services.json is missing; treat that as "nobody signed in".
    override fun currentUser(): AuthUser? = runCatching { auth.currentUser?.toAuthUser() }.getOrNull()

    override fun signOut() {
        runCatching { auth.signOut() }
    }

    private companion object {
        const val SECONDARY = "secondary"
    }
}
