package com.katuonta.app

import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.withoutDemoData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app ships with no shops; leftovers of the old sample data are cleaned out of saved state. */
class DemoSeedTest {
    @Test
    fun startsEmpty() {
        val state = StudyHubRepository().state.value
        assertTrue(state.places.isEmpty() && state.users.isEmpty() && state.reservations.isEmpty() && state.payments.isEmpty())
    }

    @Test
    fun cleanupRemovesSampleShopsButKeepsRealOnes() {
        val saved = TestSeed.state()
        val demoIds = setOf("place_philomath", "place_thnk")
        val real = saved.places.first { it.id == TestSeed.PLACE_COFFEE_A }
        val withDemo = saved.copy(places = saved.places + demoPlace(real, "place_philomath") + demoPlace(real, "place_thnk"))
        val cleaned = withoutDemoData(withDemo)
        assertTrue(cleaned.places.none { it.id in demoIds })
        assertEquals(saved.places.map { it.id }, cleaned.places.map { it.id })
        assertTrue(cleaned.places.any { it.id == TestSeed.PLACE_COFFEE_A })
    }

    private fun demoPlace(from: com.katuonta.app.data.StudyPlace, id: String) = from.copy(id = id)
}
