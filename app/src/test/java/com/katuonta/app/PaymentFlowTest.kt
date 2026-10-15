package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentState
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.stateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Approve/reject, partial vs full payment, cash at the counter, completion and refunds across payments. */
class PaymentFlowTest {
    private val hour = 3_600_000L
    private var clock = System.currentTimeMillis()
    private val repo = StudyHubRepository(now = { clock }, initial = TestSeed.state())
    private val student = repo.userById("user_student")!!
    private val shop = repo.userById("user_coffee_a")!!
    private val placeId = TestSeed.PLACE_COFFEE_A
    private val area = repo.placeById(placeId)!!.studyAreas.first { it.name == "Group tables" }
    private val four = area.tables.first { it.seats == 4 }
    private val date: String = run {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 5) }
        BookingDates.format(BookingDates.todayUtcMillis(day))
    }
    private val startMillis = BookingDates.startMillis(date, 14)!!

    /** 2 hrs of a 4-seat table: ₱300 total, ₱150 downpayment. */
    private fun approved(): String {
        val id = repo.createReservation(student, placeId, area.name, date, 14, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shop, id, ReservationStatus.ACCEPTED)
        return id
    }

    private fun rsv(id: String) = repo.state.value.reservations.first { it.id == id }
    private fun paymentState(id: String) = repo.state.value.payments.stateFor(rsv(id))
    private fun balance(id: String) = repo.state.value.payments.balanceFor(rsv(id))
    private fun error(block: () -> Unit) = runCatching(block).exceptionOrNull()?.message

    @Test
    fun downpaymentThenBalanceInApp() {
        val id = approved()
        assertEquals(PaymentState.UNPAID, paymentState(id))
        assertEquals(PaymentKind.DOWNPAYMENT, repo.payReservation(student, id, 150.0, "GCash · 0917•••4567").getOrThrow().kind)
        assertEquals(PaymentState.PARTIAL, paymentState(id))
        assertEquals(150.0, balance(id), 0.0)
        assertEquals("The remaining balance is ₱150.", repo.payReservation(student, id, 300.0, "GCash").exceptionOrNull()?.message)
        assertEquals(PaymentKind.BALANCE, repo.payReservation(student, id, 150.0, "Maya · 0918•••1111").getOrThrow().kind)
        assertEquals(PaymentState.PAID, paymentState(id))
        assertEquals("This reservation is already paid.", repo.payReservation(student, id, 150.0, "GCash").exceptionOrNull()?.message)
    }

    @Test
    fun balanceCanBePaidInCashAndCompletionNeedsFullPayment() {
        val id = approved()
        repo.payReservation(student, id, 150.0, "GCash").getOrThrow()
        assertEquals(
            "Collect the ₱150 balance before completing this booking.",
            error { repo.updateReservationStatus(shop, id, ReservationStatus.COMPLETED) }
        )
        assertEquals("Cash at the counter", repo.recordCounterPayment(shop, id).getOrThrow().paymentMethod)
        assertEquals(PaymentState.PAID, paymentState(id))
        repo.updateReservationStatus(shop, id, ReservationStatus.COMPLETED)
        assertEquals(ReservationStatus.COMPLETED, rsv(id).status)
    }

    @Test
    fun onlyValidStatusChanges() {
        val id = repo.createReservation(student, placeId, area.name, date, 14, 2, 2, four.id, "").getOrThrow().id
        assertEquals("Only approved reservations can be paid.", repo.payReservation(student, id, 300.0, "GCash").exceptionOrNull()?.message)
        repo.updateReservationStatus(shop, id, ReservationStatus.REJECTED, "Fully booked that day")
        assertEquals("Fully booked that day", rsv(id).statusNote)
        assertEquals("This booking is already rejected.", error { repo.updateReservationStatus(shop, id, ReservationStatus.ACCEPTED) })
        assertEquals(listOf("Booking requested", "Rejected by the shop: Fully booked that day"), rsv(id).history.map { it.text })
    }

    @Test
    fun shopCancelRefundsEveryPayment() {
        val id = approved()
        repo.payReservation(student, id, 150.0, "GCash").getOrThrow()
        repo.payReservation(student, id, 150.0, "GCash").getOrThrow()
        repo.updateReservationStatus(shop, id, ReservationStatus.CANCELLED, "Power outage")
        assertEquals(PaymentState.REFUNDED, paymentState(id))
        assertEquals(300.0, repo.state.value.payments.filter { it.reservationId == id }.sumOf { it.refundAmount }, 0.0)
    }

    @Test
    fun lateStudentCancelRefundsHalfOfEverythingPaid() {
        val id = approved()
        repo.payReservation(student, id, 150.0, "GCash").getOrThrow()
        repo.payReservation(student, id, 150.0, "GCash").getOrThrow()
        clock = startMillis - 2 * hour
        assertEquals(150.0, repo.cancelReservation(student, id).getOrThrow(), 0.0)
        assertTrue(rsv(id).history.last().text.startsWith("Cancelled by you · ₱150 refunded"))
    }
}
