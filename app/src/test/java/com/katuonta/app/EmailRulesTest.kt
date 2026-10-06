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
        val repo = StudyHubRepository()
        assertTrue(repo.registerStudent("Stephen Curry", "steph@gmail.com", "secret1").isSuccess)
        val nameMessage = "An account named \"Stephen Curry\" already exists. Add a middle initial or a nickname to make yours different."
        assertEquals(nameMessage, repo.registerStudent("  stephen   CURRY ", "stephen.c@yahoo.com", "secret1").exceptionOrNull()?.message)
        assertEquals(nameMessage, repo.registerStudyPlace("Stephen Curry", "owner2@gmail.com", "secret1", "Splash Cafe", "Cafe", "").exceptionOrNull()?.message)
        val superAdmin = repo.userById("user_super")!!
        assertEquals(nameMessage, repo.createShopAdmin(superAdmin, "Stephen Curry", "admin2@gmail.com", "secret1", StudyHubRepository.PLACE_COFFEE_A).exceptionOrNull()?.message)
        // A different name (middle initial) is fine.
        assertTrue(repo.registerStudent("Stephen W. Curry", "stephen.c@yahoo.com", "secret1").isSuccess)
        // Seeded names are taken too.
        assertTrue(repo.registerStudent("alex rivera", "alex2@gmail.com", "secret1").isFailure)

        val copy = repo.registerStudyPlace("Owner", "owner@gmail.com", "secret1", "bean AND  quiet coffee", "Cafe", "")
        assertEquals("A study place called \"Bean & Quiet Coffee\" already exists. Please use a different name.",
            copy.exceptionOrNull()?.message)

        // A shop can't rename itself to another shop's name, but can keep (or re-case) its own.
        val adminB = repo.userById("user_coffee_b")!!
        val campusBrew = repo.placeById(StudyHubRepository.PLACE_COFFEE_B)!!
        val clash = runCatching { repo.updatePlace(adminB, campusBrew.copy(name = "Bean & Quiet Coffee")) }
        assertTrue(clash.exceptionOrNull()?.message!!.startsWith("A study place called"))
        repo.updatePlace(adminB, campusBrew.copy(name = "campus brew"))
        assertEquals("campus brew", repo.placeById(StudyHubRepository.PLACE_COFFEE_B)!!.name)
    }

    @Test
    fun registrationUsesTheRules() {
        val repo = StudyHubRepository()
        val bad = repo.registerStudent("Stephen Curry", "Steph@gmail.comsdsadsdasd", "secret1")
        assertEquals("Did you mean steph@gmail.com?", bad.exceptionOrNull()?.message)

        val ok = repo.registerStudent("Stephen Curry", "  Steph@Gmail.com ", "secret1").getOrThrow()
        assertEquals("steph@gmail.com", ok.email)
        assertEquals("An account with this email already exists.",
            repo.registerStudent("Other", "STEPH@gmail.com", "secret1").exceptionOrNull()?.message)
        assertTrue(repo.login("Steph@gmail.com", "secret1").isSuccess)
    }
}
