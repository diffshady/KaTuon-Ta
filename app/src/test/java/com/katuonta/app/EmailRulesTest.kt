package com.katuonta.app

import com.katuonta.app.data.EmailRules
import com.katuonta.app.data.StudyHubRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailRulesTest {
    @Test
    fun acceptsNormalAddresses() {
        listOf("steph@gmail.com", "Steph.Curry+study@Gmail.com", "a_b@school.edu.ph", "owner@beanquiet.coffee", "x@proton.me")
            .forEach { assertNull(it, EmailRules.problem(it)) }
    }

    @Test
    fun rejectsJunkAfterProvider() {
        assertEquals("Did you mean steph@gmail.com?", EmailRules.problem("Steph@gmail.comsdsadsdasd"))
        assertEquals("Did you mean steph@gmail.com?", EmailRules.problem("steph@gmail.com.ph"))
    }

    @Test
    fun catchesProviderTypos() {
        assertEquals("Did you mean steph@gmail.com?", EmailRules.problem("steph@gmial.com"))
        assertEquals("Did you mean steph@gmail.com?", EmailRules.problem("steph@gmail.con"))
        assertEquals("Did you mean steph@yahoo.com?", EmailRules.problem("steph@yaho.com"))
    }

    @Test
    fun rejectsMalformedAddresses() {
        listOf("steph", "steph@", "@gmail.com", "steph@@gmail.com", "steph gmail@x.com", "steph@gmail", "steph@gmail.c")
            .forEach { assertTrue(it, EmailRules.problem(it) != null) }
    }

    @Test
    fun accountNamesAndStudyPlaceNamesMustBeUnique() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        assertTrue(repo.registerStudent("Stephen Curry", "steph@gmail.com", "secret1").isSuccess)
        val nameMessage = "An account named \"Stephen Curry\" already exists. Add a middle initial or a nickname to make yours different."
        assertEquals(nameMessage, repo.registerStudent("  stephen   CURRY ", "stephen.c@yahoo.com", "secret1").exceptionOrNull()?.message)
        assertEquals(nameMessage, repo.registerStudyPlace(ownerApp("Stephen Curry", "owner2@gmail.com", "Splash Cafe")).exceptionOrNull()?.message)
        val superAdmin = repo.userById("user_super")!!
        assertEquals(nameMessage, repo.createShopAdmin(superAdmin, "Stephen Curry", "admin2@gmail.com", "secret1", TestSeed.PLACE_COFFEE_A).exceptionOrNull()?.message)
        // A different name (middle initial) is fine.
        assertTrue(repo.registerStudent("Stephen W. Curry", "stephen.c@yahoo.com", "secret1").isSuccess)
        // Seeded names are taken too.
        assertTrue(repo.registerStudent("alex rivera", "alex2@gmail.com", "secret1").isFailure)

        val copy = repo.registerStudyPlace(ownerApp("Owner", "owner@gmail.com", "bean AND  quiet coffee"))
        assertEquals("A study place called \"Bean & Quiet Coffee\" already exists. Please use a different name.",
            copy.exceptionOrNull()?.message)

        // A shop can't rename itself to another shop's name, but can keep (or re-case) its own.
        val adminB = repo.userById("user_coffee_b")!!
        val campusBrew = repo.placeById(TestSeed.PLACE_COFFEE_B)!!
        val clash = runCatching { repo.updatePlace(adminB, campusBrew.copy(name = "Bean & Quiet Coffee")) }
        assertTrue(clash.exceptionOrNull()?.message!!.startsWith("A study place called"))
        repo.updatePlace(adminB, campusBrew.copy(name = "campus brew"))
        assertEquals("campus brew", repo.placeById(TestSeed.PLACE_COFFEE_B)!!.name)
    }

    @Test
    fun registrationUsesTheRules() {
        val repo = StudyHubRepository(initial = TestSeed.state())
        val bad = repo.registerStudent("Stephen Curry", "Steph@gmail.comsdsadsdasd", "secret1")
        assertEquals("Did you mean steph@gmail.com?", bad.exceptionOrNull()?.message)

        val ok = repo.registerStudent("Stephen Curry", "  Steph@Gmail.com ", "secret1").getOrThrow()
        assertEquals("steph@gmail.com", ok.email)
        assertEquals("An account with this email already exists.",
            repo.registerStudent("Other", "STEPH@gmail.com", "secret1").exceptionOrNull()?.message)
        assertTrue(repo.login("Steph@gmail.com", "secret1").isSuccess)
    }
}

/** A complete, valid owner application; tests change only what they're checking. */
internal fun ownerApp(owner: String, email: String, place: String) = com.katuonta.app.data.OwnerApplication(
    ownerName = owner, email = email, mobile = "09171234567", password = "secret123", confirmPassword = "secret123",
    latitude = 6.12, longitude = 125.17,
    placeName = place, type = "Coffee Shop", address = "123 Main Street, Lagao", permitNumber = "GSC-2026-0001",
    permitPhoto = "/data/permit.jpg", agreed = true
)
