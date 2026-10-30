package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentState
import com.katuonta.app.data.PaymentStatus
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.stateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Students pay StudyHub's GCash and report the reference; the Super Admin confirms; shops are notified and paid out. */
class PaymentVerificationTest {
    private val repo = StudyHubRepository(initial = TestSeed.state())
    private val student = repo.userById("user_student")!!
    private val shop = repo.userById("user_coffee_a")!!
    private val superAdmin = repo.userById("user_super")!!
    private val placeId = TestSeed.PLACE_COFFEE_A
    private val area = repo.placeById(placeId)!!.studyAreas.first { it.name == "Group tables" }
    private val four = area.tables.first { it.seats == 4 }
    private val date: String = run {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 5) }
        BookingDates.format(BookingDates.todayUtcMillis(day))
    }

    /** 2 hrs of a 4-seat table: ₱300 total. */
    private fun approved(): String {
        val id = repo.createReservation(student, placeId, area.name, date, 14, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shop, id, ReservationStatus.ACCEPTED)
        return id
    }

    private fun rsv(id: String) = repo.state.value.reservations.first { it.id == id }
    private fun state(id: String) = repo.state.value.payments.stateFor(rsv(id))
    private fun message(r: Result<*>) = r.exceptionOrNull()?.message

    @Test
    fun submittedPaymentWaitsForConfirmation() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "1234 5678 9012").getOrThrow()
        assertEquals(PaymentStatus.PENDING, p.status)
        assertEquals("123456789012", p.transactionRef)
        assertEquals(PaymentState.VERIFYING, state(id))
        assertEquals(0.0, repo.state.value.payments.paidFor(id), 0.0)
        assertEquals(300.0, repo.state.value.payments.balanceFor(rsv(id)), 0.0)

        repo.confirmPayment(superAdmin, p.id).getOrThrow()
        assertEquals(PaymentState.PAID, state(id))
        assertEquals(300.0, repo.state.value.payments.paidFor(id), 0.0)
    }

    @Test
    fun referenceIsRequiredAndUnique() {
        val id = approved()
        assertTrue(message(repo.payReservation(student, id, 300.0, "GCash", "123")).orEmpty().startsWith("Enter the reference number"))
        val first = repo.payReservation(student, id, 150.0, "GCash", "REF000111").getOrThrow()
        assertEquals("Your last payment is still waiting for confirmation.", message(repo.payReservation(student, id, 150.0, "GCash", "REF000222")))
        repo.confirmPayment(superAdmin, first.id).getOrThrow()
        assertEquals("That reference number was already submitted.", message(repo.payReservation(student, id, 150.0, "GCash", "ref000111")))
    }

    @Test
    fun rejectedPaymentCanBeRetriedAndTheReferenceFreed() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "REF000333").getOrThrow()
        repo.rejectPayment(superAdmin, p.id, "Amount didn't match").getOrThrow()
        assertEquals(PaymentState.UNPAID, state(id))
        val note = repo.state.value.notifications.last { it.toUserId == student.id }
        assertTrue(note.body.contains("Amount didn't match"))
        assertTrue(repo.payReservation(student, id, 300.0, "GCash", "REF000333").isSuccess)
        assertEquals("This payment was already rejected.", message(repo.rejectPayment(superAdmin, p.id, "")))
    }

    @Test
    fun onlySuperAdminVerifiesAndSetsUpPayments() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "REF000444").getOrThrow()
        assertTrue(runCatching { repo.confirmPayment(shop, p.id) }.exceptionOrNull() is ForbiddenActionException)
        assertTrue(runCatching { repo.confirmPayment(student, p.id) }.exceptionOrNull() is ForbiddenActionException)
        assertTrue(runCatching { repo.updatePlatformSettings(shop, "09171234567", "X", null, 10.0) }.exceptionOrNull() is ForbiddenActionException)
    }

    @Test
    fun everyoneIsNotifiedAtEachStep() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "REF000555").getOrThrow()
        fun notes(user: com.katuonta.app.data.UserAccount) = repo.state.value.notifications.filter { it.isFor(user) }.map { it.title }
        assertEquals(listOf("Payment to verify"), notes(superAdmin))
        assertEquals(listOf("Payment submitted"), notes(shop))
        assertEquals(listOf("Payment submitted"), notes(student))

        repo.confirmPayment(superAdmin, p.id).getOrThrow()
        assertEquals(listOf("Payment submitted", "Payment received"), notes(shop))
        assertEquals(listOf("Payment submitted", "Payment confirmed"), notes(student))
        // Another shop's admin sees none of it.
        assertTrue(repo.state.value.notifications.none { it.isFor(repo.userById("user_coffee_b")!!) })

        repo.markNotificationsRead(shop)
        assertTrue(repo.state.value.notifications.filter { it.isFor(shop) }.all { shop.id in it.readBy })
        assertFalse(repo.state.value.notifications.filter { it.isFor(student) }.any { shop.id in it.readBy })
    }

    @Test
    fun commissionIsKeptAndTheShopIsPaidTheRest() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "REF000666").getOrThrow()
        assertEquals(0.0, repo.owedTo(placeId), 0.0)                     // nothing owed until confirmed
        val confirmed = repo.confirmPayment(superAdmin, p.id).getOrThrow()
        assertEquals(30.0, confirmed.commission, 0.001)                   // 10% of ₱300
        assertEquals(270.0, repo.owedTo(placeId), 0.001)

        assertEquals("Enter the amount you sent.", message(repo.recordPayout(superAdmin, placeId, 0.0)))
        assertTrue(message(repo.recordPayout(superAdmin, placeId, 300.0)).orEmpty().contains("only owed"))
        repo.recordPayout(superAdmin, placeId, 100.0, "GCash ref 123").getOrThrow()
        assertEquals(170.0, repo.owedTo(placeId), 0.001)
        assertTrue(runCatching { repo.recordPayout(shop, placeId, 10.0) }.exceptionOrNull() is ForbiddenActionException)
    }

    @Test
    fun counterPaymentsAreNotOwedByStudyHub() {
        val id = approved()
        repo.collectPayment(shop, id, "Cash").getOrThrow()
        assertEquals(0.0, repo.owedTo(placeId), 0.0)
    }

    @Test
    fun refundsReduceWhatTheShopIsOwed() {
        val id = approved()
        repo.payReservation(student, id, 300.0, "GCash", "REF000777").getOrThrow().let { repo.confirmPayment(superAdmin, it.id).getOrThrow() }
        assertEquals(270.0, repo.owedTo(placeId), 0.001)
        repo.updateReservationStatus(shop, id, ReservationStatus.CANCELLED, "Closed")   // full refund
        assertEquals(0.0, repo.owedTo(placeId), 0.001)
    }

    @Test
    fun cancellingDropsAPaymentStillWaiting() {
        val id = approved()
        val p = repo.payReservation(student, id, 300.0, "GCash", "REF000888").getOrThrow()
        repo.updateReservationStatus(shop, id, ReservationStatus.CANCELLED, "Closed")
        assertEquals(PaymentStatus.REJECTED, repo.state.value.payments.first { it.id == p.id }.status)
        assertTrue(message(repo.confirmPayment(superAdmin, p.id)).orEmpty().startsWith("This payment was already"))
    }

    @Test
    fun counterCollectionWaitsForAPendingGcashPayment() {
        val id = approved()
        repo.payReservation(student, id, 300.0, "GCash", "REF000999").getOrThrow()
        assertEquals("A GCash payment is waiting for StudyHub to confirm it.", message(repo.collectPayment(shop, id, "Cash")))
    }

    @Test
    fun platformSettingsAreChecked() {
        assertEquals("Enter the GCash number as 11 digits starting with 09.", message(repo.updatePlatformSettings(superAdmin, "123", "A", null, 10.0)))
        assertEquals("Commission must be between 0% and 50%.", message(repo.updatePlatformSettings(superAdmin, "09171234567", "A", null, 80.0)))
        val saved = repo.updatePlatformSettings(superAdmin, "09171234567", "StudyHub", "/photos/qr.jpg", 12.5).getOrThrow()
        assertEquals(12.5, repo.state.value.platform.commissionPercent, 0.0)
        assertEquals(saved, repo.state.value.platform)
    }

    @Test
    fun paymentsNeedTheGcashAccountToBeSetUp() {
        val bare = StudyHubRepository(initial = TestSeed.state().copy(platform = com.katuonta.app.data.PlatformSettings()))
        val s = bare.userById("user_student")!!
        val id = bare.createReservation(s, placeId, area.name, date, 14, 2, 2, four.id, "").getOrThrow().id
        bare.updateReservationStatus(bare.userById("user_coffee_a")!!, id, ReservationStatus.ACCEPTED)
        assertNull(bare.payReservation(s, id, 300.0, "GCash", "REF001000").getOrNull())
    }
}
