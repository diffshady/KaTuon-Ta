package com.katuonta.app.auth

import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.auth.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AuthServiceTest {
    private var time = 5_000_000L
    private lateinit var backend: FakeAuthBackend
    private lateinit var store: FakeProfileStore
    private lateinit var mail: FakeEmailSender
    private lateinit var service: AuthService
    private val superAdmin = UserProfile("sa", "Super", "sa@x.com", UserRole.SUPER_ADMIN)

    @Before
    fun setUp() {
        backend = FakeAuthBackend()
        store = FakeProfileStore()
        mail = FakeEmailSender()
        service = AuthService(
            backend, store, mail,
            otp = OtpManager(now = { time }, nextCode = { 123456 }),
            tempPassword = { "TempPass1234" }
        )
    }

    private fun seedUser(
        email: String,
        role: UserRole = UserRole.STUDENT,
        mustChange: Boolean = false,
        disabled: Boolean = false,
        pw: String = "password1"
    ): String {
        val uid = backend.add(email, pw)
        store.profiles[uid] = UserProfile(uid, "Name $uid", email, role, mustChangePassword = mustChange, disabled = disabled)
        return uid
    }

    @Test
    fun signIn_normalizes_email() = runBlocking {
        seedUser("steph@gmail.com")
        assertTrue(service.signIn("  Steph@Gmail.com ", "password1").isSuccess)
    }

    @Test
    fun signIn_wrong_password_returns_generic_message() = runBlocking {
        seedUser("steph@gmail.com")
        assertEquals("Invalid email or password.", service.signIn("steph@gmail.com", "nope").exceptionOrNull()?.message)
        assertEquals("Invalid email or password.", service.signIn("ghost@gmail.com", "nope").exceptionOrNull()?.message)
    }

    @Test
    fun signIn_disabled_user_signs_out_and_fails() = runBlocking {
        seedUser("d@gmail.com", disabled = true)
        val r = service.signIn("d@gmail.com", "password1")
        assertTrue(r.exceptionOrNull() is ForbiddenActionException)
        assertNull(backend.signedIn)
    }

    @Test
    fun registerStudent_creates_profile_and_sends_verification() = runBlocking {
        val r = service.registerStudent("Mia Santos", "Mia@Gmail.com", "password1").getOrThrow()
        assertEquals(UserRole.STUDENT, r.profile.role)
        assertEquals("mia@gmail.com", r.profile.email)
        assertFalse(r.emailVerified)
        assertEquals(1, backend.verificationsSent)
        assertNotNull(store.profiles[r.profile.uid])
    }

    @Test
    fun registerOwner_creates_shop_admin_profile_bound_to_place() = runBlocking {
        val r = service.registerOwner("Juan Dela Cruz", "Juan@Gmail.com", "password1", "place_x").getOrThrow()
        assertEquals(UserRole.SHOP_ADMIN, r.profile.role)
        assertEquals("place_x", r.profile.studyPlaceId)
        assertFalse(r.profile.mustChangePassword)
        assertEquals(1, backend.verificationsSent)
        assertEquals("juan@gmail.com", store.profiles[r.profile.uid]!!.email)
    }

    @Test
    fun createShopAdmin_requires_super_admin() = runBlocking {
        val student = UserProfile("s", "S", "s@x.com", UserRole.STUDENT)
        val r = service.createShopAdmin(student, "Owner One", "o@gmail.com", "place1")
        assertTrue(r.exceptionOrNull() is ForbiddenActionException)
        assertTrue(backend.accounts.isEmpty())
    }

    @Test
    fun createShopAdmin_emails_temp_password_and_sets_mustChange() = runBlocking {
        val p = service.createShopAdmin(superAdmin, "Owner One", "O@gmail.com", "place1").getOrThrow()
        assertTrue(p.mustChangePassword)
        assertEquals("place1", p.studyPlaceId)
        assertEquals(UserRole.SHOP_ADMIN, p.role)
        assertEquals(1, mail.sent.size)
        assertEquals("o@gmail.com", mail.sent[0].to)
        assertTrue(mail.sent[0].body.contains("TempPass1234"))
        assertEquals("TempPass1234", backend.accounts["o@gmail.com"]!!.password)
    }

    @Test
    fun createShopAdmin_keeps_current_session() = runBlocking {
        seedUser("sa@x.com", UserRole.SUPER_ADMIN)
        service.signIn("sa@x.com", "password1")
        service.createShopAdmin(superAdmin, "Owner One", "o@gmail.com", "place1")
        assertEquals("sa@x.com", backend.signedIn)
    }

    @Test
    fun createShopAdmin_email_failure_saves_no_profile() = runBlocking {
        mail.fail = true
        val r = service.createShopAdmin(superAdmin, "Owner One", "o@gmail.com", "place1")
        assertTrue(r.isFailure)
        assertTrue(store.profiles.isEmpty())
    }

    @Test
    fun createShopAdmin_email_failure_removes_new_user_so_retry_works() = runBlocking {
        mail.fail = true
        assertTrue(service.createShopAdmin(superAdmin, "Owner One", "o@gmail.com", "place1").isFailure)
        assertTrue(backend.accounts.isEmpty())
        mail.fail = false
        assertTrue(service.createShopAdmin(superAdmin, "Owner One", "o@gmail.com", "place1").isSuccess)
    }

    @Test
    fun signIn_profile_fetch_failure_says_try_again_and_signs_out() = runBlocking {
        seedUser("a@gmail.com")
        store.failGet = true
        val msg = service.signIn("a@gmail.com", "password1").exceptionOrNull()?.message
        assertTrue(msg!!.contains("try again", ignoreCase = true))
        assertNull(backend.signedIn)
    }

    @Test
    fun restoreSession_keeps_firebase_session_when_profile_fetch_fails() = runBlocking {
        seedUser("a@gmail.com")
        backend.signedIn = "a@gmail.com"
        store.failGet = true
        assertNull(service.restoreSession())
        assertEquals("a@gmail.com", backend.signedIn)
    }

    @Test
    fun setDisabled_on_account_without_profile_fails_with_ProfileNotFound() = runBlocking {
        val r = service.setDisabled(superAdmin, "nobody", true)
        assertTrue(r.exceptionOrNull() is ProfileNotFoundException)
    }

    @Test
    fun setDisabled_propagates_fetch_failure() = runBlocking {
        val uid = seedUser("a@gmail.com")
        store.failGet = true
        val r = service.setDisabled(superAdmin, uid, true)
        assertTrue(r.isFailure)
        assertFalse(r.exceptionOrNull() is ProfileNotFoundException)
    }

    @Test
    fun forgotPassword_unknown_email_still_succeeds() = runBlocking {
        assertTrue(service.forgotPassword("ghost@gmail.com").isSuccess)
        seedUser("real@gmail.com")
        assertTrue(service.forgotPassword("Real@gmail.com").isSuccess)
        assertEquals(listOf("real@gmail.com"), backend.resetsSent)
    }

    @Test
    fun requestOtp_twice_within_60s_sends_one_email() = runBlocking {
        seedUser("a@gmail.com")
        service.signIn("a@gmail.com", "password1")
        assertTrue(service.requestOtp().isSuccess)
        assertTrue(service.requestOtp().isFailure)
        assertEquals(1, mail.sent.size)
        assertTrue(mail.sent[0].body.contains("123456"))
        time += 60_000
        assertTrue(service.requestOtp().isSuccess)
    }

    @Test
    fun changePassword_with_good_code_clears_mustChange() = runBlocking {
        val uid = seedUser("a@gmail.com", mustChange = true, pw = "TempPass1234")
        service.signIn("a@gmail.com", "TempPass1234")
        service.requestOtp()
        val p = service.changePassword("TempPass1234", "brandnew99", "123456").getOrThrow()
        assertFalse(p.mustChangePassword)
        assertFalse(store.profiles[uid]!!.mustChangePassword)
        assertEquals("brandnew99", backend.accounts["a@gmail.com"]!!.password)
    }

    @Test
    fun changePassword_with_expired_code_says_request_new_code() = runBlocking {
        seedUser("a@gmail.com")
        service.signIn("a@gmail.com", "password1")
        service.requestOtp()
        time += 10 * 60_000L + 1
        val msg = service.changePassword("password1", "brandnew99", "123456").exceptionOrNull()?.message
        assertTrue(msg!!.contains("new code"))
    }

    @Test
    fun changePassword_wrong_code_reports_tries_left_then_locks() = runBlocking {
        seedUser("a@gmail.com")
        service.signIn("a@gmail.com", "password1")
        service.requestOtp()
        val first = service.changePassword("password1", "brandnew99", "000000").exceptionOrNull()?.message
        assertTrue(first!!.contains("4"))
        repeat(4) { service.changePassword("password1", "brandnew99", "000000") }
        val locked = service.changePassword("password1", "brandnew99", "123456").exceptionOrNull()?.message
        assertTrue(locked!!.contains("new code"))
        assertEquals("password1", backend.accounts["a@gmail.com"]!!.password)
    }

    @Test
    fun changePassword_rejects_short_or_same_password_before_checking_code() = runBlocking {
        seedUser("a@gmail.com")
        service.signIn("a@gmail.com", "password1")
        service.requestOtp()
        assertTrue(service.changePassword("password1", "short", "000000").isFailure)
        assertTrue(service.changePassword("password1", "password1", "000000").isFailure)
        assertEquals(0, store.otps.values.first().attempts)
    }

    @Test
    fun used_code_cannot_be_reused() = runBlocking {
        seedUser("a@gmail.com")
        service.signIn("a@gmail.com", "password1")
        service.requestOtp()
        service.changePassword("password1", "brandnew99", "123456").getOrThrow()
        assertTrue(service.changePassword("brandnew99", "another999", "123456").isFailure)
    }

    @Test
    fun restoreSession_returns_null_when_profile_missing() = runBlocking {
        backend.add("ghost@gmail.com", "password1")
        backend.signedIn = "ghost@gmail.com"
        assertNull(service.restoreSession())
        assertNull(backend.signedIn)
    }

    @Test
    fun restoreSession_returns_signedIn_for_valid_user() = runBlocking {
        seedUser("a@gmail.com")
        backend.signedIn = "a@gmail.com"
        assertEquals("a@gmail.com", service.restoreSession()?.profile?.email)
    }

    @Test
    fun setDisabled_requires_super_admin_and_updates_profile() = runBlocking {
        val uid = seedUser("a@gmail.com")
        assertTrue(service.setDisabled(UserProfile("s", "S", "s@x.com", UserRole.STUDENT), uid, true).isFailure)
        assertTrue(service.setDisabled(superAdmin, uid, true).isSuccess)
        assertTrue(store.profiles[uid]!!.disabled)
    }
}
