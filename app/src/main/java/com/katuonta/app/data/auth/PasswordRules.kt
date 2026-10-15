package com.katuonta.app.data.auth

object PasswordRules {
    const val MIN_LENGTH = 8

    /** A message for the user, or null when [newPassword] is acceptable. */
    fun problem(newPassword: String, oldPassword: String): String? = when {
        newPassword.length < MIN_LENGTH -> "New password must be at least $MIN_LENGTH characters."
        newPassword == oldPassword -> "New password must be different from the current one."
        else -> null
    }
}
