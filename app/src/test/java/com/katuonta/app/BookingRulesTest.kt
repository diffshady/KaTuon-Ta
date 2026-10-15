package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.BookingHours
import com.katuonta.app.data.DaySeats
import com.katuonta.app.data.DayHours
import com.katuonta.app.data.WeeklySchedule
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.TableType
import com.katuonta.app.data.daySeats
import com.katuonta.app.data.openHours
import com.katuonta.app.data.peso
import com.katuonta.app.data.tablesLeftAt
import com.katuonta.app.data.tablesLeftFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BookingRulesTest {
    private val repo = StudyHubRepository(initial = TestSeed.state()).also { r ->
        // Pin Bean & Quiet to 8 AM – 8 PM every day so these rules don't depend on what weekday the tests run.
        r.updateSchedule(r.userById("user_coffee_a")!!, TestSeed.PLACE_COFFEE_A, WeeklySchedule(List(7) { DayHours(true, BookingHours.OPEN, BookingHours.CLOSE) }))
    }
    private val student = repo.userById("user_student")!!
    private val placeId = TestSeed.PLACE_COFFEE_A
    // Bean & Quiet "Group tables": 2 × 4-seat (₱150/hr) and 1 × 8-seat (₱250/hr).
    private val groupTables = repo.placeById(placeId)!!.studyAreas.first { it.name == "Group tables" }
    private val four = groupTables.tables.first { it.seats == 4 }
    private val eight = groupTables.tables.first { it.seats == 8 }

    private fun futureDate(daysAhead: Int): String {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, daysAhead) }
        return BookingDates.format(BookingDates.todayUtcMillis(day))
    }

    private fun book(date: String, start: Int, hours: Int, party: Int, table: TableType = four) =
        repo.createReservation(student, placeId, groupTables.name, date, start, hours, party, table.id, "")

    private fun message(result: Result<*>) = result.exceptionOrNull()?.message.orEmpty()

    @Test
    fun rejectsTextAndImpossibleDates() {
        assertNull(BookingDates.parse("2026-10-10ccasd"))
        assertNull(BookingDates.parse("2026-02-30"))
        assertEquals("Pick a valid date.", message(book("2026-10-10ccasd", 14, 2, 1)))
    }

    @Test
    fun rejectsPastDates() {
        assertEquals("Pick today or a future date.", message(book(futureDate(-1), 14, 2, 1)))
    }

    @Test
    fun staysMustFitOpeningHours() {
        val date = futureDate(5)
        assertTrue(message(book(date, 7, 2, 1)).startsWith("Pick a start time"))
        assertTrue(message(book(date, 18, 3, 1)).startsWith("Bookings must end by"))
        assertTrue(message(book(date, 14, 0, 1)).startsWith("Bookings must end by"))
        assertTrue(book(date, 18, 2, 1).isSuccess)
    }

    @Test
    fun partyMustFitTheChosenTable() {
        val date = futureDate(5)
        assertEquals("A 4-seat table fits up to 4 people.", message(book(date, 14, 2, 451)))
        assertEquals("A 4-seat table fits up to 4 people.", message(book(date, 14, 2, 5)))
        assertEquals("Party size must be at least 1.", message(book(date, 14, 2, 0)))
        assertEquals("Pick a table.", message(repo.createReservation(student, placeId, groupTables.name, date, 14, 2, 2, "nope", "")))
        assertTrue(book(date, 14, 2, 6, eight).isSuccess)
    }

    @Test
    fun priceIsHourlyRateTimesHours() {
        val rsv = book(futureDate(5), 14, 3, 2).getOrThrow()
        assertEquals(450.0, rsv.totalPrice, 0.0)     // ₱150 × 3
        assertEquals(4, rsv.tableSeats)
        assertEquals("2 PM – 5 PM (3 hrs)", rsv.timeSlot)

        val big = book(futureDate(5), 8, 6, 7, eight).getOrThrow()
        assertEquals(1500.0, big.totalPrice, 0.0)    // ₱250 × 6
        assertEquals("₱1500", peso(big.totalPrice))
        assertEquals("Free", peso(0.0))
    }

    @Test
    fun eachBookingHoldsOneTableHourByHour() {
        val date = futureDate(5)
        assertTrue(book(date, 13, 3, 2).isSuccess)   // 4-seat #1, 1–4 PM
        assertTrue(book(date, 15, 2, 3).isSuccess)   // 4-seat #2, 3–5 PM → both 4-seaters taken at 3 PM

        val rs = repo.state.value.reservations
        assertEquals(1, rs.tablesLeftAt(placeId, four, date, 13))
        assertEquals(0, rs.tablesLeftAt(placeId, four, date, 15))
        assertEquals(1, rs.tablesLeftAt(placeId, four, date, 16))
        assertEquals(0, rs.tablesLeftFor(placeId, four, date, 12, 5))
        assertEquals(1, rs.tablesLeftFor(placeId, eight, date, 12, 5))

        assertEquals("No 4-seat tables are free at 3 PM on ${BookingDates.display(date)}.", message(book(date, 12, 5, 2)))
        // A small group can still take the free 8-seat table at the same time.
        assertTrue(book(date, 12, 5, 2, eight).isSuccess)
    }

    @Test
    fun dayIsFullOnlyWhenEveryTableIsTakenAllDay() {
        val date = futureDate(7)
        val allDay = BookingHours.CLOSE - BookingHours.OPEN
        assertTrue(book(date, BookingHours.OPEN, allDay, 4).isSuccess)
        assertTrue(book(date, BookingHours.OPEN, allDay, 4).isSuccess)
        assertEquals(12, repo.state.value.reservations.openHours(placeId, groupTables, date))
        assertTrue(book(date, BookingHours.OPEN, allDay, 8, eight).isSuccess)
        assertEquals(0, repo.state.value.reservations.openHours(placeId, groupTables, date))
    }

    @Test
    fun daySeatsCountsSeatsOnFreeTables() {
        val date = futureDate(8)
        assertEquals(DaySeats(most = 16, fewest = 16), repo.state.value.reservations.daySeats(placeId, groupTables, date))
        assertTrue(book(date, 14, 3, 6, eight).isSuccess)
        assertEquals(DaySeats(most = 16, fewest = 8), repo.state.value.reservations.daySeats(placeId, groupTables, date))
    }

    @Test
    fun paymentMustMatchThePrice() {
        val rsv = book(futureDate(5), 14, 2, 2).getOrThrow()
        val admin = repo.userById("user_coffee_a")!!
        repo.updateReservationStatus(admin, rsv.id, com.katuonta.app.data.ReservationStatus.ACCEPTED)
        assertEquals("Pay ₱300 in full or a ₱150 downpayment.", message(repo.payReservation(student, rsv.id, 10.0, "GCash")))
        assertTrue(repo.payReservation(student, rsv.id, 300.0, "GCash").isSuccess)
    }

    @Test
    fun shopAdminsDefineValidTables() {
        val admin = repo.userById("user_coffee_a")!!
        val bad = runCatching { repo.addStudyArea(admin, placeId, "Patio", "", listOf(TableType("", 0, 2, 50.0))) }
        assertEquals("Each table needs at least 1 seat.", bad.exceptionOrNull()?.message)

        repo.addStudyArea(admin, placeId, "Patio", "Outdoor", listOf(TableType("", 2, 3, 50.0), TableType("", 6, 1, 120.0)))
        val patio = repo.placeById(placeId)!!.studyAreas.first { it.name == "Patio" }
        assertEquals(12, patio.capacity)
        assertEquals(6, patio.largestTable)
        assertTrue(patio.tables.all { it.id.isNotBlank() })
    }
}
