package com.katuonta.app

import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.auth.SignedIn
import com.katuonta.app.data.auth.UserProfile
import com.katuonta.app.ui.Screen
import com.katuonta.app.ui.canBookOrPay
import com.katuonta.app.ui.nextScreenAfterSignIn
import org.junit.Assert.*
import org.junit.Test

class SessionGateTest {
    private fun profile(role: UserRole, mustChange: Boolean = false) =
        UserProfile("u1", "Name Here", "n@gmail.com", role, mustChangePassword = mustChange)

    private fun account(role: UserRole) = UserAccount("u1", "Name Here", "n@gmail.com", role)

    @Test
    fun temp_password_user_goes_to_force_change() {
        assertEquals(Screen.ForceChangePassword, nextScreenAfterSignIn(SignedIn(profile(UserRole.SHOP_ADMIN, mustChange = true), true)))
    }

    @Test
    fun verified_student_goes_to_student_home() {
        assertEquals(Screen.StudentHome, nextScreenAfterSignIn(SignedIn(profile(UserRole.STUDENT), true)))
    }

    @Test
    fun admins_go_to_their_dashboards() {
        assertEquals(Screen.ShopDashboard, nextScreenAfterSignIn(SignedIn(profile(UserRole.SHOP_ADMIN), false)))
        assertEquals(Screen.SuperDashboard, nextScreenAfterSignIn(SignedIn(profile(UserRole.SUPER_ADMIN), false)))
    }

    @Test
    fun unverified_student_cannot_book_or_pay() {
        assertFalse(canBookOrPay(account(UserRole.STUDENT), emailVerified = false))
        assertTrue(canBookOrPay(account(UserRole.STUDENT), emailVerified = true))
    }

    @Test
    fun shop_admin_can_act_without_student_verification() {
        assertTrue(canBookOrPay(account(UserRole.SHOP_ADMIN), emailVerified = false))
    }
}
