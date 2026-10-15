package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.DayHours
import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.WeeklySchedule
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.tablesLeftAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Counter billing: walk-ins and reservations — check in, add items, extend, pay, check out. */
class BillingTest {
    /** Today at 10:00 local time, so "now" is inside opening hours whatever time the tests run. */
    private var clock = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private val repo = StudyHubRepository(now = { clock }, initial = TestSeed.state())
    private val shop = repo.userById("user_coffee_a")!!
    private val student = repo.userById("user_student")!!
    private val placeId = TestSeed.PLACE_COFFEE_A
    private val area = repo.placeById(placeId)!!.studyAreas.first { it.name == "Group tables" }
    private val four = area.tables.first { it.seats == 4 }   // 2 tables, ₱150/hr
    private val today = BookingDates.format(BookingDates.todayUtcMillis(Calendar.getInstance().apply { timeInMillis = clock }))

    init {
        repo.updateSchedule(shop, placeId, WeeklySchedule(List(7) { DayHours(true, 8, 20) }))
    }

    private fun rsv(id: String) = repo.state.value.reservations.first { it.id == id }
    private fun balance(id: String) = repo.state.value.payments.balanceFor(rsv(id))

    @Test
    fun walkInHoldsATableAndIsBilledAtCheckout() {
        val before = repo.state.value.reservations.tablesLeftAt(placeId, four, today, 10)
        val walk = repo.checkInWalkIn(shop, placeId, "", 3, area.name, four.id, 2).getOrThrow()
        assertEquals("Walk-in guest", walk.studentName)
        assertTrue(walk.walkIn && walk.isCheckedIn)
        assertEquals(before - 1, repo.state.value.reservations.tablesLeftAt(placeId, four, today, 10))

        repo.addBillItem(shop, walk.id, "Iced latte", 120.0, 2, "MENU").getOrThrow()
        repo.addBillItem(shop, walk.id, "Iced latte", 120.0, 1, "MENU").getOrThrow()   // same item → qty 3
        assertEquals(3, rsv(walk.id).extras.single().qty)
        repo.extendStay(shop, walk.id).getOrThrow()
        assertEquals(3, rsv(walk.id).durationHours)
        assertEquals(450.0 + 360.0, rsv(walk.id).billTotal, 0.0)       // ₱150 × 3 hrs + 3 × ₱120

        assertEquals("Collect the ₱810 balance first.", repo.checkOut(shop, walk.id).exceptionOrNull()?.message)
        assertEquals("Cash at the counter", repo.collectPayment(shop, walk.id, "Cash").getOrThrow().paymentMethod)
        repo.checkOut(shop, walk.id).getOrThrow()
        assertEquals(ReservationStatus.COMPLETED, rsv(walk.id).status)
        assertEquals(before, repo.state.value.reservations.tablesLeftAt(placeId, four, today, 10))   // table freed
    }

    @Test
    fun walkInsNeedAFreeTableAndOpenHours() {
        repo.checkInWalkIn(shop, placeId, "A", 2, area.name, four.id, 2).getOrThrow()
        repo.checkInWalkIn(shop, placeId, "B", 2, area.name, four.id, 2).getOrThrow()
        assertEquals("No 4-seat tables are free for that long right now.",
            repo.checkInWalkIn(shop, placeId, "C", 2, area.name, four.id, 1).exceptionOrNull()?.message)
        assertEquals("The stay must end by 8 PM.", repo.checkInWalkIn(shop, placeId, "D", 1, area.name, area.tables.first { it.seats == 8 }.id, 11).exceptionOrNull()?.message)
        clock += 12 * 3_600_000L   // 10 PM
        assertTrue(repo.checkInWalkIn(shop, placeId, "E", 1, area.name, four.id, 1).exceptionOrNull()!!.message!!.startsWith("You're outside today's hours"))
    }

    @Test
    fun reservationIsCheckedInBilledAndClosed() {
        val id = repo.createReservation(student, placeId, area.name, today, 14, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shop, id, ReservationStatus.ACCEPTED)
        repo.payReservation(student, id, 150.0, "GCash · 0917•••4567").getOrThrow()   // ₱150 downpayment online
        repo.checkIn(shop, id).getOrThrow()
        assertEquals("Already checked in.", repo.checkIn(shop, id).exceptionOrNull()?.message)
        repo.addBillItem(shop, id, "Printing", 5.0, 10, "SERVICE").getOrThrow()
        assertEquals(150.0 + 50.0, balance(id), 0.0)                      // seat balance + ₱50 printing
        repo.collectPayment(shop, id, "Maya").getOrThrow()
        assertEquals(350.0, repo.state.value.payments.paidFor(id), 0.0)
        repo.checkOut(shop, id).getOrThrow()
        assertTrue(rsv(id).checkedOutAt != null)
        assertEquals("This bill is already closed.", repo.removeBillItem(shop, id, rsv(id).extras.first().id).exceptionOrNull()?.message)
    }

    @Test
    fun onlyTheShopItselfCanBill() {
        val walk = repo.checkInWalkIn(shop, placeId, "Guest", 1, area.name, four.id, 1).getOrThrow()
        val other = repo.userById("user_coffee_b")!!
        assertTrue(runCatching { repo.collectPayment(other, walk.id, "Cash") }.exceptionOrNull() is ForbiddenActionException)
        assertEquals("Choose cash, GCash or Maya.", repo.collectPayment(shop, walk.id, "Card").exceptionOrNull()?.message)
    }
}
