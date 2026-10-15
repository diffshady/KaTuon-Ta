package com.katuonta.app

import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.weekly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The data the app ships with: the five General Santos study spots. */
class DemoSeedTest {
    private val repo = StudyHubRepository()
    private val state = repo.state.value

    @Test
    fun shipsWithTheFiveGenSanPlaces() {
        assertEquals(
            listOf("Philomath Study and Work Space", "ThnK Co-working Space", "AKBRI Academy", "GenSan City Public Library", "Workstation Specialty Coffee"),
            state.places.map { it.name }
        )
        state.places.forEach { place ->
            assertEquals(PlaceStatus.APPROVED, place.status)
            assertNull("${place.name} hours", place.weekly.problem())
            // Every shop has exactly one admin login.
            assertEquals(1, state.users.count { it.role == UserRole.SHOP_ADMIN && it.studyPlaceId == place.id })
        }
        assertTrue(repo.login("akbri@katuonta.app", "shop123").isSuccess)
        assertTrue(state.places.first { it.name == "AKBRI Academy" }.weekly.days.all { it.is24Hours })
        assertTrue(state.places.first { it.name == "GenSan City Public Library" }.weekly.days.drop(5).none { it.open })
    }

    @Test
    fun sampleBookingsFitEachPlacesHours() {
        state.reservations.forEach { r ->
            val hours = state.places.first { it.id == r.studyPlaceId }.weekly.hoursOn(r.date)
            assertTrue("${r.id} on a closed day", hours != null)
            assertTrue("${r.id} outside hours", r.startHour >= hours!!.openHour && r.startHour + r.durationHours <= hours.closeHour)
        }
    }
}
