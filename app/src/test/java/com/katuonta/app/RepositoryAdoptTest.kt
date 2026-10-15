package com.katuonta.app

import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.auth.UserProfile
import org.junit.Assert.*
import org.junit.Test

class RepositoryAdoptTest {
    private fun repo() = StudyHubRepository(initial = TestSeed.state())

    @Test
    fun adoptAccount_adds_new_user_with_uid_as_id() {
        val repo = repo()
        val account = repo.adoptAccount(UserProfile("fb123", "New Owner", "new@gmail.com", UserRole.SHOP_ADMIN, TestSeed.PLACE_COFFEE_A))
        assertEquals("fb123", account.id)
        assertEquals(TestSeed.PLACE_COFFEE_A, account.studyPlaceId)
        assertNotNull(repo.userById("fb123"))
    }

    @Test
    fun adoptAccount_updates_existing_user_without_duplicating() {
        val repo = repo()
        repo.adoptAccount(UserProfile("fb123", "New Owner", "new@gmail.com", UserRole.STUDENT))
        val before = repo.state.value.users.size
        repo.adoptAccount(UserProfile("fb123", "Renamed", "new@gmail.com", UserRole.STUDENT))
        assertEquals(before, repo.state.value.users.size)
        assertEquals("Renamed", repo.userById("fb123")!!.name)
    }

    @Test
    fun adoptAccount_maps_disabled_to_enabled_false() {
        val repo = repo()
        val account = repo.adoptAccount(UserProfile("fb9", "X Y", "xy@gmail.com", UserRole.STUDENT, disabled = true))
        assertFalse(account.enabled)
    }

    @Test
    fun signupProblem_flags_duplicate_name_and_email_before_any_account_is_made() {
        val repo = repo()
        assertNotNull(repo.signupProblem("alex rivera", "fresh@gmail.com"))
        assertNotNull(repo.signupProblem("Fresh Person", "student@katuonta.app"))
        assertNull(repo.signupProblem("Fresh Person", "fresh@gmail.com"))
    }

    @Test
    fun registerStudent_uses_given_id() {
        val repo = repo()
        val user = repo.registerStudent("Fresh Person", "fresh@gmail.com", "fbUid1").getOrThrow()
        assertEquals("fbUid1", user.id)
    }
}
