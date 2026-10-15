package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.CancelledBy
import com.katuonta.app.data.ReportPeriod
import com.katuonta.app.data.Reports
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReportsTest {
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
    private val places = setOf(placeId)

    private fun approved(start: Int): String {
        val id = repo.createReservation(student, placeId, area.name, date, start, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shop, id, ReservationStatus.ACCEPTED)
        return id
    }

    @Test
    fun incomeCountsReceiptsRefundsAndOutstanding() {
        val before = Reports.income(repo.state.value, places, ReportPeriod.TODAY, clock)
        val a = approved(11)
        repo.payReservation(student, a, 150.0, "GCash · 0917•••4567").getOrThrow() // downpayment, ₱150 still owed
        val b = approved(14)
        repo.payReservation(student, b, 300.0, "Maya · 0918•••1111").getOrThrow()
        repo.updateReservationStatus(shop, b, ReservationStatus.CANCELLED, "Closed")  // full ₱300 refund

        val report = Reports.income(repo.state.value, places, ReportPeriod.TODAY, clock)
        assertEquals(before.receipts.size + 2, report.receipts.size)
        assertEquals(before.gross + 450.0, report.gross, 0.0)
        assertEquals(before.refunded + 300.0, report.refunded, 0.0)
        assertEquals(before.net + 150.0, report.net, 0.0)
        assertTrue(report.outstanding >= 150.0)
        assertTrue(Reports.incomeCsv(report).lines().first().startsWith("Paid at,Place,Student"))
    }

    @Test
    fun cancellationsSayWhoCancelledAndWhatWasKept() {
        val late = approved(11)
        repo.payReservation(student, late, 300.0, "GCash").getOrThrow()
        clock = BookingDates.startMillis(date, 11)!! - 2 * hour
        repo.cancelReservation(student, late).getOrThrow()            // late: ₱150 back, ₱150 kept
        val pending = repo.createReservation(student, placeId, area.name, date, 15, 2, 2, four.id, "").getOrThrow().id
        repo.updateReservationStatus(shop, pending, ReservationStatus.REJECTED, "Fully booked")

        val lines = Reports.cancellations(repo.state.value, places, ReportPeriod.ALL, clock).lines
        val studentLine = lines.first { it.reservation.id == late }
        assertEquals(CancelledBy.STUDENT, studentLine.by)
        assertEquals(150.0, studentLine.kept, 0.0)
        val rejectedLine = lines.first { it.reservation.id == pending }
        assertTrue(rejectedLine.rejected)
        assertEquals("Fully booked", rejectedLine.reason)
    }

    @Test
    fun seedStampsParse() {
        assertTrue(Reports.parseStamp("Oct 5, 2026 3:12 PM") != null)
    }
}
