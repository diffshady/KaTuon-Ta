package com.katuonta.app.ui

import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.auth.SignedIn

/** Where a user lands right after signing in. A temp-password user must pick a new password first. */
fun nextScreenAfterSignIn(signedIn: SignedIn): Screen = when {
    signedIn.profile.mustChangePassword -> Screen.ForceChangePassword
    else -> when (signedIn.profile.role) {
        UserRole.SUPER_ADMIN -> Screen.SuperDashboard
        UserRole.SHOP_ADMIN -> Screen.ShopDashboard
        UserRole.STUDENT -> Screen.StudentHome
    }
}

/** Students must have a verified email before they can book or pay; admins are not held to that. */
fun canBookOrPay(user: UserAccount, emailVerified: Boolean): Boolean =
    user.role != UserRole.STUDENT || emailVerified
