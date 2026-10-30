package com.katuonta.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Booking dates are stored as "yyyy-MM-dd". The Material date picker works in UTC-midnight
 * milliseconds, so conversions here use UTC to avoid off-by-one-day shifts.
 */
object BookingDates {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = utc
    }

    /** UTC-midnight millis for a "yyyy-MM-dd" string, or null if it is not a real calendar date. */
    fun parse(date: String): Long? {
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(date)) return null
        return runCatching { isoFormat().parse(date)?.time }.getOrNull()
    }

    fun format(utcMillis: Long): String = isoFormat().format(utcMillis)

    /** e.g. "Sat, Oct 10, 2026" for display. */
    fun display(date: String): String {
        val millis = parse(date) ?: return date
        return SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).apply { timeZone = utc }.format(millis)
    }

    /** Short weekday ("Wed") and day-of-month ("7") for compact day cards. */
    fun weekday(date: String): String = pattern(date, "EEE")
    fun dayOfMonth(date: String): String = pattern(date, "d")

    private fun pattern(date: String, pattern: String): String {
        val millis = parse(date) ?: return ""
        return SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = utc }.format(millis)
    }

    /** The device's local "today" expressed as UTC midnight, comparable with picker values. */
    fun todayUtcMillis(now: Calendar = Calendar.getInstance()): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis

    /** Epoch millis for [hour]:00 local time on [date]; null for an invalid date. */
    fun startMillis(date: String, hour: Int): Long? {
        val utcMidnight = parse(date) ?: return null
        val utcCal = Calendar.getInstance(utc).apply { timeInMillis = utcMidnight }
        return Calendar.getInstance().apply {
            clear()
            set(utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH), utcCal.get(Calendar.DAY_OF_MONTH), hour, 0)
        }.timeInMillis
    }

    /** "Oct 8, 2026 2:15 PM" for receipts and refunds. */
    fun stamp(millis: Long): String = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(millis)

    fun isPast(date: String, today: Long = todayUtcMillis()): Boolean {
        val millis = parse(date) ?: return true
        return millis < today
    }
}

/** The supported (simulated) payment methods: e-wallets only. */
enum class PaymentMethod(val label: String, val hint: String) {
    GCASH("GCash", "Pay with your GCash wallet"),
    MAYA("Maya", "Pay with your Maya wallet")
}

/**
 * Who gets money back when a booking is cancelled:
 * - unpaid bookings: nothing to refund;
 * - student cancels ≥ [FULL_REFUND_HOURS] before the start: full refund;
 * - student cancels later than that: [LATE_REFUND_SHARE] of the amount;
 * - the shop cancels or rejects: always a full refund.
 */
object CancellationPolicy {
    const val FULL_REFUND_HOURS = 24
    const val LATE_REFUND_SHARE = 0.5

    fun studentRefund(paid: Double, msUntilStart: Long): Double =
        if (msUntilStart >= FULL_REFUND_HOURS * 3_600_000L) paid else paid * LATE_REFUND_SHARE
}

/**
 * After the shop approves, a student pays either everything at once or a [DOWNPAYMENT_SHARE] downpayment,
 * with the balance paid later in the app or in cash at the counter. A booking is completed only once fully paid.
 */
object PaymentPolicy {
    const val DOWNPAYMENT_SHARE = 0.5

    fun downpayment(total: Double): Double = Math.round(total * DOWNPAYMENT_SHARE * 100) / 100.0
}

/** Where a booking stands money-wise. */
enum class PaymentState { FREE, UNPAID, VERIFYING, PARTIAL, PAID, REFUNDED }

/** Money currently held for [reservationId]: successful payments only (refunded ones no longer count). */
fun List<Payment>.paidFor(reservationId: String): Double =
    filter { it.reservationId == reservationId && it.status == "SUCCESS" }.sumOf { it.amount }

fun List<Payment>.balanceFor(reservation: Reservation): Double =
    (reservation.billTotal - paidFor(reservation.id)).coerceAtLeast(0.0)

fun List<Payment>.stateFor(reservation: Reservation): PaymentState {
    val mine = filter { it.reservationId == reservation.id }
    val paid = paidFor(reservation.id)
    return when {
        reservation.billTotal <= 0.0 -> PaymentState.FREE
        mine.any { it.status == PaymentStatus.REFUNDED || it.status == PaymentStatus.PARTIALLY_REFUNDED } &&
            mine.none { it.status == PaymentStatus.SUCCESS } -> PaymentState.REFUNDED
        paid <= 0.0 && mine.any { it.status == PaymentStatus.PENDING } -> PaymentState.VERIFYING
        paid <= 0.0 -> PaymentState.UNPAID
        paid + 0.005 < reservation.billTotal -> PaymentState.PARTIAL
        else -> PaymentState.PAID
    }
}

/** Hourly booking window: the first bookable hour and the closing hour (24h clock). */
object BookingHours {
    const val OPEN = 8
    const val CLOSE = 20

    /** Every bookable start hour: 8, 9, … 19. */
    val starts: IntRange = OPEN until CLOSE

    /** "8 AM", "12 PM", "7 PM". */
    fun hourLabel(hour: Int): String {
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "$h ${if (hour < 12 || hour == 24) "AM" else "PM"}"
    }

    /** "2 PM – 5 PM (3 hrs)". */
    fun rangeLabel(start: Int, hours: Int): String =
        "${hourLabel(start)} – ${hourLabel(start + hours)} (${hours} hr${if (hours == 1) "" else "s"})"

    /** Longest stay that still ends by closing time. */
    fun maxHoursFrom(start: Int): Int = (CLOSE - start).coerceAtLeast(0)
}

private val HOLDS_TABLE = setOf(ReservationStatus.PENDING, ReservationStatus.ACCEPTED)

private fun Reservation.covers(hour: Int) = hour >= startHour && hour < startHour + durationHours

/** Tables of one type already held (pending or accepted) on [date] during [hour]. Each reservation holds one table. */
fun List<Reservation>.tablesBookedAt(placeId: String, table: TableType, date: String, hour: Int): Int =
    count {
        it.studyPlaceId == placeId && it.tableTypeId == table.id && it.date == date &&
            it.status in HOLDS_TABLE && it.covers(hour)
    }

/** Tables of [table]'s type still free during [hour]; never negative. */
fun List<Reservation>.tablesLeftAt(placeId: String, table: TableType, date: String, hour: Int): Int =
    (table.count - tablesBookedAt(placeId, table, date, hour)).coerceAtLeast(0)

/** Tables of [table]'s type free for the whole stay — the tightest hour in [start, start + hours). */
fun List<Reservation>.tablesLeftFor(placeId: String, table: TableType, date: String, start: Int, hours: Int): Int =
    (start until start + hours).minOfOrNull { tablesLeftAt(placeId, table, date, it) } ?: 0

/** Seats on free tables in [area] during [hour] — used for the at-a-glance availability views. */
fun List<Reservation>.seatsLeftAt(placeId: String, area: StudyArea, date: String, hour: Int): Int =
    area.tables.sumOf { tablesLeftAt(placeId, it, date, hour) * it.seats }

/** Seats on booked tables in [area] during [hour]. */
fun List<Reservation>.seatsBookedAt(placeId: String, area: StudyArea, date: String, hour: Int): Int =
    area.capacity - seatsLeftAt(placeId, area, date, hour)

/** Hourly rate × hours for one table. */
fun TableType.priceFor(hours: Int): Double = pricePerHour * hours

/** "4-seat table". */
val TableType.label: String get() = "$seats-seat ${if (seats == 1) "desk" else "table"}"

/** "₱150", "₱62.50", or "Free". */
fun peso(amount: Double): String = when {
    amount <= 0.0 -> "Free"
    amount % 1.0 == 0.0 -> "₱${amount.toLong()}"
    else -> "₱${"%.2f".format(amount)}"
}

/** An amount of money, where zero reads ₱0 (unlike [peso], which says "Free" for prices). */
fun money(amount: Double): String = if (amount <= 0.0) "₱0" else peso(amount)

/** Seats free at the quietest and busiest hours of [date]; most == 0 means the day is fully booked. */
data class DaySeats(val most: Int, val fewest: Int)

/** [starts] are the bookable hours that day (from the place's schedule); a closed day has none and no seats. */
fun List<Reservation>.daySeats(placeId: String, area: StudyArea, date: String, starts: IntRange = BookingHours.starts): DaySeats {
    val perHour = starts.map { seatsLeftAt(placeId, area, date, it) }
    return DaySeats(most = perHour.maxOrNull() ?: 0, fewest = perHour.minOrNull() ?: 0)
}

/** How many hours still have at least one free seat; 0 means the day is fully booked (or closed). */
fun List<Reservation>.openHours(placeId: String, area: StudyArea, date: String, starts: IntRange = BookingHours.starts): Int =
    starts.count { seatsLeftAt(placeId, area, date, it) > 0 }

/** What StudyHub still owes [placeId]: the shop's share of confirmed online payments, minus payouts already sent. */
fun StudyHubState.owedTo(placeId: String): Double {
    val reservationIds = reservations.filter { it.studyPlaceId == placeId }.map { it.id }.toSet()
    val earned = payments.filter { it.viaPlatform && it.reservationId in reservationIds }.sumOf { it.shopNet }
    return (earned - payouts.filter { it.studyPlaceId == placeId }.sumOf { it.amount }).coerceAtLeast(0.0)
}
