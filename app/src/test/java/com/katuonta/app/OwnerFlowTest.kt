package com.katuonta.app

import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.Closure
import com.katuonta.app.data.DayHours
import com.katuonta.app.data.OpeningHours
import com.katuonta.app.data.OwnerApplication
import com.katuonta.app.data.PlaceService
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.WeeklySchedule
import com.katuonta.app.data.weekly
import com.katuonta.app.data.ForbiddenActionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Owner registration and Super Admin review, services, and schedule-driven booking. */
class OwnerFlowTest {
    private val repo = StudyHubRepository(initial = TestSeed.state())
    private val superAdmin = repo.userById("user_super")!!
    private val student = repo.userById("user_student")!!
    private val shopA = repo.userById("user_coffee_a")!!
    private val placeA = TestSeed.PLACE_COFFEE_A

    private fun error(block: () -> Unit) = runCatching(block).exceptionOrNull()?.message

    @Test
    fun applicationFieldsAreValidated() {
        val good = ownerApp("Juan Dela Cruz", "juan@gmail.com", "Juan's Study Hub")
        assertTrue(good.problems().isEmpty())
        val fields = { app: OwnerApplication -> app.problems().map { it.first } }
        assertEquals(listOf(OwnerApplication.Field.MOBILE), fields(good.copy(mobile = "0917123")))
        assertEquals(listOf(OwnerApplication.Field.PASSWORD, OwnerApplication.Field.CONFIRM), fields(good.copy(password = "short")))
        assertEquals(listOf(OwnerApplication.Field.PASSWORD), fields(good.copy(password = "lettersonly", confirmPassword = "lettersonly")))
        assertEquals(listOf(OwnerApplication.Field.PERMIT), fields(good.copy(permitNumber = "12")))
        assertEquals(listOf(OwnerApplication.Field.PERMIT_PHOTO), fields(good.copy(permitPhoto = null)))
        assertEquals(listOf(OwnerApplication.Field.EMAIL), good.accountProblems(listOf("juan@gmail.com")).map { it.first })
        assertEquals("Add a photo of your business permit.", repo.registerStudyPlace(good.copy(permitPhoto = null)).exceptionOrNull()?.message)
    }

    @Test
    fun registrationIsReviewedRejectedResubmittedAndApproved() {
        val owner = repo.registerStudyPlace(ownerApp("Juan Dela Cruz", "juan@gmail.com", "Juan's Study Hub")).getOrThrow()
        val placeId = owner.studyPlaceId!!
        val place = { repo.placeById(placeId)!! }
        assertEquals(PlaceStatus.PENDING, place().status)
        assertEquals("GSC-2026-0001", place().registration!!.permitNumber)

        // A reason is required to reject, and the owner sees it.
        assertEquals("Give the owner a reason for rejecting.", error { repo.setPlaceStatus(superAdmin, placeId, PlaceStatus.REJECTED) })
        repo.setPlaceStatus(superAdmin, placeId, PlaceStatus.REJECTED, "Permit photo unreadable")
        assertEquals("Permit photo unreadable", place().registration!!.reviewNote)

        // The owner can't approve themselves by editing their profile.
        repo.updatePlace(owner, place().copy(status = PlaceStatus.APPROVED, description = "Updated"))
        assertEquals(PlaceStatus.REJECTED, place().status)
        assertEquals("Updated", place().description)

        assertTrue(repo.resubmitRegistration(owner, placeId, "GSC-2026-0002", "/data/permit2.jpg").isSuccess)
        assertEquals(PlaceStatus.PENDING, place().status)
        assertEquals(1, place().registration!!.resubmissions)
        assertEquals("", place().registration!!.reviewNote)

        repo.setPlaceStatus(superAdmin, placeId, PlaceStatus.APPROVED)
        assertEquals(PlaceStatus.APPROVED, place().status)
        assertTrue(place().registration!!.reviewedAt.isNotBlank())
        assertEquals("Only rejected applications can be resubmitted.",
            repo.resubmitRegistration(owner, placeId, "GSC-2026-0003", "/data/p.jpg").exceptionOrNull()?.message)
    }

    @Test
    fun servicesAreManagedOnlyByTheirShop() {
        repo.upsertService(shopA, placeA, PlaceService("", "Locker", price = 20.0, unit = "per day"))
        val added = repo.placeById(placeA)!!.services.last()
        assertEquals("₱20 per day", added.priceLabel)
        repo.upsertService(shopA, placeA, added.copy(available = false))
        assertFalse(repo.placeById(placeA)!!.services.last().available)
        assertEquals("Give the service a name.", error { repo.upsertService(shopA, placeA, PlaceService("", " ")) })

        val shopB = repo.userById("user_coffee_b")!!
        assertTrue(runCatching { repo.deleteService(shopB, placeA, added.id) }.exceptionOrNull() is ForbiddenActionException)
        repo.deleteService(shopA, placeA, added.id)
        assertTrue(repo.placeById(placeA)!!.services.none { it.id == added.id })
    }

    @Test
    fun bookingsFollowTheSchedule() {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 6) }
        val date = BookingDates.format(BookingDates.todayUtcMillis(day))
        val weekday = WeeklySchedule.weekdayIndex(date)!!
        val area = repo.placeById(placeA)!!.studyAreas.first { it.name == "Group tables" }
        val table = area.tables.first { it.seats == 4 }
        val book = { start: Int, hours: Int -> repo.createReservation(student, placeA, area.name, date, start, hours, 2, table.id, "") }

        // That weekday 10 AM – 4 PM.
        val days = List(7) { DayHours(true, 8, 20) }.toMutableList().also { it[weekday] = DayHours(true, 10, 16) }
        repo.updateSchedule(shopA, placeA, WeeklySchedule(days))
        assertEquals("Pick a start time between 10 AM and 3 PM.", book(9, 2).exceptionOrNull()?.message)
        assertEquals("Bookings must end by 4 PM.", book(14, 3).exceptionOrNull()?.message)
        assertTrue(book(14, 2).isSuccess)

        // Closed that weekday, then a one-off closure on an otherwise open day.
        repo.updateSchedule(shopA, placeA, WeeklySchedule(days.also { it[weekday] = DayHours(open = false) }))
        assertTrue(book(12, 1).exceptionOrNull()!!.message!!.contains("is closed on"))
        repo.updateSchedule(shopA, placeA, WeeklySchedule(List(7) { DayHours(true, 8, 20) }, listOf(Closure(date, "Holiday"))))
        assertTrue(book(12, 1).exceptionOrNull()!!.message!!.endsWith("(Holiday)."))

        assertEquals("Wednesday: closing time must be after opening time.",
            error { repo.updateSchedule(shopA, placeA, WeeklySchedule(List(7) { if (it == 2) DayHours(true, 18, 9) else DayHours() })) })
    }

    @Test
    fun registrationNeedsAMapPinAndKeepsIt() {
        val good = ownerApp("Lea Cruz", "lea@gmail.com", "Lea's Study Corner")
        assertEquals(listOf(OwnerApplication.Field.LOCATION), good.copy(latitude = null).problems().map { it.first })
        assertEquals("Drop a pin on your study hub's location.", repo.registerStudyPlace(good.copy(longitude = null)).exceptionOrNull()?.message)
        assertEquals(listOf(OwnerApplication.Field.LOCATION), good.copy(latitude = 123.0).problems().map { it.first })

        val owner = repo.registerStudyPlace(good).getOrThrow()
        repo.setPlaceStatus(superAdmin, owner.studyPlaceId!!, PlaceStatus.APPROVED)
        val place = repo.placeById(owner.studyPlaceId!!)!!
        assertEquals(6.12, place.latitude!!, 0.0)
        assertEquals(125.17, place.longitude!!, 0.0)
    }

    @Test
    fun placesCanBeOpen24Hours() {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 4) }
        val date = BookingDates.format(BookingDates.todayUtcMillis(day))
        val area = repo.placeById(placeA)!!.studyAreas.first { it.name == "Group tables" }
        val table = area.tables.first { it.seats == 4 }
        val book = { start: Int, hours: Int -> repo.createReservation(student, placeA, area.name, date, start, hours, 2, table.id, "") }

        repo.updateSchedule(shopA, placeA, WeeklySchedule(List(7) { DayHours.ALL_DAY }))
        assertEquals("Open 24 hours", repo.placeById(placeA)!!.weekly.days[0].label)
        assertEquals(0 until 24, repo.placeById(placeA)!!.weekly.bookableStarts(date))
        assertTrue(book(0, 2).isSuccess)      // 12 AM – 2 AM
        assertTrue(book(22, 2).isSuccess)     // 10 PM – midnight
        // A stay can't run past midnight into the next day.
        assertEquals("Bookings must end by 12 AM.", book(23, 2).exceptionOrNull()?.message)
    }

    @Test
    fun oldTextHoursAreRead() {
        val parsed = WeeklySchedule.fromLegacy(OpeningHours(friday = "7:00 AM – 12:00 AM", sunday = "Closed", monday = "Open 24 hours"))
        assertEquals(DayHours(true, 7, 24), parsed.days[4])
        assertFalse(parsed.days[6].open)
        assertEquals(DayHours(true, 0, 24), parsed.days[0])
        assertEquals(DayHours(true, 8, 22), parsed.days[1])
        assertNull(repo.placeById(TestSeed.PLACE_LIBRARY)!!.weekly.hoursOn(nextSunday()))
    }

    private fun nextSunday(): String {
        val cal = Calendar.getInstance()
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) cal.add(Calendar.DAY_OF_MONTH, 1)
        return BookingDates.format(BookingDates.todayUtcMillis(cal))
    }
}
