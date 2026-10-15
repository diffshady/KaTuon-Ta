package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.tablesLeftFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CancellationTest {
    private val hour = 3_600_000L
    private var clock = System.currentTimeMillis()
    private val repo = StudyHubRepository(now = { clock }, initial = TestSeed.state())
    private val student = repo.userById("user_student")!!
    private val shopAdmin = repo.userById("user_coffee_a")!!
    private val placeId = TestSeed.PLACE_COFFEE_A
    private val groupTables = repo.placeById(placeId)!!.studyAreas.first { it.name == "Group tables" }
    private val four = groupTables.tables.first { it.seats == 4 }

    private val date: String = run {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 5) }
        BookingDates.format(BookingDates.todayUtcMillis(day))
    }
    private val start = 14
    private val startMillis = BookingDates.startMillis(date, start)!!

    /** Books 2 hrs of a 4-seat table (₱300), has the shop accept it, and optionally pays. */
    private fun acceptedBooking(pay: Boolean): String {
        val id = repo.createReservation(student, placeId, groupTables.name, date, start, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shopAdmin, id, ReservationStatus.ACCEPTED)
        if (pay) assertTrue(repo.payReservation(student, id, 300.0, "GCash · 0917•••4567").isSuccess)
        return id
    }

    private fun payment(id: String) = repo.state.value.payments.first { it.reservationId == id }
    private fun status(id: String) = repo.state.value.reservations.first { it.id == id }.status

    @Test
    fun unpaidBookingCancelsWithNothingToRefund() {
        val id = acceptedBooking(pay = false)
        assertEquals(0.0, repo.cancelReservation(student, id).getOrThrow(), 0.0)
        assertEquals(ReservationStatus.CANCELLED, status(id))
        // The table is free again.
        assertEquals(2, repo.state.value.reservations.tablesLeftFor(placeId, four, date, start, 2))
    }

    @Test
    fun earlyCancellationGetsFullRefund() {
        val id = acceptedBooking(pay = true)
        clock = startMillis - 48 * hour
        assertEquals(300.0, repo.cancelReservation(student, id).getOrThrow(), 0.0)
        assertEquals("REFUNDED", payment(id).status)
        assertEquals(300.0, payment(id).refundAmount, 0.0)
    }

    @Test
    fun lateCancellationGetsHalfBack() {
        val id = acceptedBooking(pay = true)
        clock = startMillis - 3 * hour
        assertEquals(150.0, repo.cancelReservation(student, id).getOrThrow(), 0.0)
        assertEquals("PARTIALLY_REFUNDED", payment(id).status)
    }

    @Test
    fun cannotCancelAfterStartOrTwiceOrSomeoneElses() {
        val id = acceptedBooking(pay = true)
        val other = repo.userById("user_student_2")!!
        assertEquals("You can only cancel your own reservations.", repo.cancelReservation(other, id).exceptionOrNull()?.message)

        clock = startMillis + hour
        assertEquals("This booking has already started.", repo.cancelReservation(student, id).exceptionOrNull()?.message)

        clock = startMillis - 48 * hour
        assertTrue(repo.cancelReservation(student, id).isSuccess)
        assertEquals("This reservation can't be cancelled any more.", repo.cancelReservation(student, id).exceptionOrNull()?.message)
    }

    @Test
    fun shopCancellingAPaidBookingRefundsInFull() {
        val id = acceptedBooking(pay = true)
        clock = startMillis - hour  // even last-minute, the shop's cancellation refunds everything
        repo.updateReservationStatus(shopAdmin, id, ReservationStatus.CANCELLED)
        assertEquals("REFUNDED", payment(id).status)
        assertEquals(300.0, payment(id).refundAmount, 0.0)
    }

    @Test
    fun onlyFinishedBookingsCanBeRemovedAndShopKeepsThem() {
        val active = acceptedBooking(pay = false)
        assertEquals("Cancel an active booking before removing it.",
            repo.removeFromMyReservations(student, listOf(active)).exceptionOrNull()?.message)

        val other = repo.userById("user_student_2")!!
        repo.cancelReservation(student, active).getOrThrow()
        assertEquals("You can only remove your own reservations.",
            repo.removeFromMyReservations(other, listOf(active)).exceptionOrNull()?.message)

        assertEquals(1, repo.removeFromMyReservations(student, listOf(active)).getOrThrow())
        val stored = repo.state.value.reservations.first { it.id == active }
        assertTrue(stored.hiddenByStudent)                          // hidden for the student…
        assertEquals(ReservationStatus.CANCELLED, stored.status)    // …but still in the shop's records
    }

    @Test
    fun paymentNeedsAKnownMethodAndOnlyOnce() {
        val id = acceptedBooking(pay = false)
        assertEquals("Choose GCash or Maya.", repo.payReservation(student, id, 300.0, "Cash").exceptionOrNull()?.message)
        assertEquals("Choose GCash or Maya.", repo.payReservation(student, id, 300.0, "Credit / Debit Card •••• 4242").exceptionOrNull()?.message)
        assertTrue(repo.payReservation(student, id, 300.0, "Maya · 0918•••1111").isSuccess)
        assertEquals("This reservation is already paid.", repo.payReservation(student, id, 300.0, "GCash · 0917•••4567").exceptionOrNull()?.message)
    }
}
