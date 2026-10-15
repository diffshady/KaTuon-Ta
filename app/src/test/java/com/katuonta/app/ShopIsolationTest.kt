package com.katuonta.app

import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.UserRole
import com.katuonta.app.security.AccessControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopIsolationTest {
    @Test
    fun coffeeShopAAdminCannotEditCoffeeShopB() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        val adminA = repo.userById("user_coffee_a")!!
        val placeB = repo.placeById(TestSeed.PLACE_COFFEE_B)!!
        val originalName = placeB.name

        try {
            repo.updatePlace(adminA, placeB.copy(name = "Hijacked"))
            throw AssertionError("Cross-shop edit should be forbidden")
        } catch (_: ForbiddenActionException) {
        }

        assertEquals(originalName, repo.placeById(TestSeed.PLACE_COFFEE_B)?.name)
        assertEquals(TestSeed.PLACE_COFFEE_A, adminA.studyPlaceId)
        assertEquals(UserRole.SHOP_ADMIN, adminA.role)
    }

    @Test
    fun coffeeShopAAdminCanEditOwnPlace() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        val adminA = repo.userById("user_coffee_a")!!
        val placeA = repo.placeById(TestSeed.PLACE_COFFEE_A)!!
        repo.updatePlace(adminA, placeA.copy(name = "Bean & Quiet updated"))
        assertEquals("Bean & Quiet updated", repo.placeById(TestSeed.PLACE_COFFEE_A)?.name)
        assertEquals("Campus Brew", repo.placeById(TestSeed.PLACE_COFFEE_B)?.name)
    }

    @Test
    fun studentCannotManagePlaces() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        val student = repo.userById("user_student")!!
        val place = repo.placeById(TestSeed.PLACE_COFFEE_A)!!
        try {
            AccessControl.requireShopScope(student, place.id)
            throw AssertionError("Students must not manage shops")
        } catch (_: ForbiddenActionException) {
        }
    }

    @Test
    fun studentsOnlySeeApprovedPlaces() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        val visible = repo.approvedPlaces()
        assertTrue(visible.none { it.id == TestSeed.PLACE_PENDING })
        assertTrue(visible.any { it.id == TestSeed.PLACE_COFFEE_A })
    }
}
