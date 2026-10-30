package com.katuonta.app.data

import java.text.SimpleDateFormat
import java.util.Locale

/** Time window a report covers. Payments count by when they were paid; bookings by their booking date. */
enum class ReportPeriod(val label: String, val days: Int?) {
    TODAY("Today", 1),
    WEEK("Last 7 days", 7),
    MONTH("Last 30 days", 30),
    ALL("All time", null);

    /** Earliest millis included, or null for all time. "Today" starts at local midnight. */
    fun startMillis(now: Long): Long? {
        val d = days ?: return null
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_MONTH, -(d - 1))
        }
        return cal.timeInMillis
    }
}

/** One payment with the booking details a receipt line needs. */
data class ReceiptLine(
    val payment: Payment,
    val reservation: Reservation?,
    val placeName: String,
    val paidMillis: Long?
) {
    val net: Double get() = payment.amount - payment.refundAmount
}

data class IncomeReport(
    val receipts: List<ReceiptLine>,
    val gross: Double,
    val refunded: Double,
    /** Balances still owed on approved bookings in the period. */
    val outstanding: Double,
    val byMethod: List<Pair<String, Double>>,
    val byKind: List<Pair<String, Double>>
) {
    val net: Double get() = gross - refunded
}

data class ReservationReport(
    val rows: List<Reservation>,
    val counts: Map<ReservationStatus, Int>,
    /** Value of bookings that went ahead or will (approved + completed). */
    val bookedValue: Double,
    /** Share of decided bookings that ended completed rather than rejected or cancelled. */
    val completionRate: Double?
)

enum class CancelledBy(val label: String) { STUDENT("Student"), SHOP("Shop"), UNKNOWN("Not recorded") }

data class CancellationLine(
    val reservation: Reservation,
    val placeName: String,
    val rejected: Boolean,
    val by: CancelledBy,
    val reason: String,
    val paid: Double,
    val refunded: Double
) {
    /** What the shop kept under the late-cancellation rule. */
    val kept: Double get() = (paid - refunded).coerceAtLeast(0.0)
}

data class CancellationReport(val lines: List<CancellationLine>) {
    val byStudents get() = lines.count { !it.rejected && it.by == CancelledBy.STUDENT }
    val byShop get() = lines.count { !it.rejected && it.by == CancelledBy.SHOP }
    val rejected get() = lines.count { it.rejected }
    val refunded get() = lines.sumOf { it.refunded }
    val kept get() = lines.sumOf { it.kept }
}

/** Builds the shop/platform reports from [StudyHubState] for the given places and period. */
object Reports {

    fun income(state: StudyHubState, placeIds: Set<String>, period: ReportPeriod, now: Long): IncomeReport {
        val start = period.startMillis(now)
        val reservations = state.reservations.filter { it.studyPlaceId in placeIds }.associateBy { it.id }
        val receipts = state.payments
            .filter { it.reservationId in reservations && it.counted }
            .map { p ->
                val rsv = reservations[p.reservationId]
                ReceiptLine(p, rsv, placeName(state, rsv?.studyPlaceId), parseStamp(p.paidAt))
            }
            .filter { start == null || (it.paidMillis ?: 0L) >= start }
            .sortedByDescending { it.paidMillis ?: 0L }
        val outstanding = reservations.values
            .filter { it.status == ReservationStatus.ACCEPTED && inPeriod(it, start) }
            .sumOf { state.payments.balanceFor(it) }
        return IncomeReport(
            receipts = receipts,
            gross = receipts.sumOf { it.payment.amount },
            refunded = receipts.sumOf { it.payment.refundAmount },
            outstanding = outstanding,
            byMethod = receipts.groupBy { it.payment.paymentMethod.substringBefore(" ·") }
                .map { (method, lines) -> method to lines.sumOf { it.net } }
                .sortedByDescending { it.second },
            byKind = receipts.groupBy { PaymentKind.label(it.payment.kind) }
                .map { (kind, lines) -> kind to lines.sumOf { it.net } }
                .sortedByDescending { it.second }
        )
    }

    fun reservations(state: StudyHubState, placeIds: Set<String>, period: ReportPeriod, now: Long): ReservationReport {
        val start = period.startMillis(now)
        val rows = state.reservations
            .filter { it.studyPlaceId in placeIds && inPeriod(it, start) }
            .sortedWith(compareByDescending<Reservation> { it.date }.thenByDescending { it.startHour })
        val counts = ReservationStatus.entries.associateWith { s -> rows.count { it.status == s } }
        val decided = rows.count { it.status in setOf(ReservationStatus.COMPLETED, ReservationStatus.CANCELLED, ReservationStatus.REJECTED) }
        return ReservationReport(
            rows = rows,
            counts = counts,
            bookedValue = rows.filter { it.status == ReservationStatus.ACCEPTED || it.status == ReservationStatus.COMPLETED }.sumOf { it.totalPrice },
            completionRate = if (decided == 0) null else counts.getValue(ReservationStatus.COMPLETED).toDouble() / decided
        )
    }

    fun cancellations(state: StudyHubState, placeIds: Set<String>, period: ReportPeriod, now: Long): CancellationReport {
        val start = period.startMillis(now)
        val lines = state.reservations
            .filter { it.studyPlaceId in placeIds && inPeriod(it, start) }
            .filter { it.status == ReservationStatus.CANCELLED || it.status == ReservationStatus.REJECTED }
            .sortedByDescending { it.date }
            .map { rsv ->
                val mine = state.payments.filter { it.reservationId == rsv.id }
                val rejected = rsv.status == ReservationStatus.REJECTED
                val event = rsv.history.lastOrNull { it.text.startsWith("Cancelled") || it.text.startsWith("Rejected") }?.text.orEmpty()
                CancellationLine(
                    reservation = rsv,
                    placeName = placeName(state, rsv.studyPlaceId),
                    rejected = rejected,
                    by = when {
                        rejected || event.startsWith("Cancelled by the shop") -> CancelledBy.SHOP
                        event.startsWith("Cancelled by you") -> CancelledBy.STUDENT
                        else -> CancelledBy.UNKNOWN
                    },
                    reason = rsv.statusNote,
                    paid = mine.sumOf { it.amount },
                    refunded = mine.sumOf { it.refundAmount }
                )
            }
        return CancellationReport(lines)
    }

    /** CSV text for spreadsheets: one header row, then one row per line. */
    fun incomeCsv(report: IncomeReport): String = csv(
        listOf("Paid at", "Place", "Student", "Booking date", "Type", "Method", "Reference", "Amount", "Refunded", "Net", "Status"),
        report.receipts.map { r ->
            listOf(
                r.payment.paidAt, r.placeName, r.reservation?.studentName.orEmpty(), r.reservation?.date.orEmpty(),
                PaymentKind.label(r.payment.kind), r.payment.paymentMethod, r.payment.transactionRef,
                money(r.payment.amount), money(r.payment.refundAmount), money(r.net), r.payment.status
            )
        }
    )

    fun reservationsCsv(report: ReservationReport, state: StudyHubState): String = csv(
        listOf("Booking date", "Time", "Place", "Customer", "Type", "Area", "Party", "Status", "Total", "Paid", "Balance"),
        report.rows.map { r ->
            listOf(
                r.date, r.timeSlot, placeName(state, r.studyPlaceId), r.studentName, if (r.walkIn) "Walk-in" else "Reservation", r.areaName, "${r.partySize}",
                r.status.name.lowercase(), money(r.billTotal), money(state.payments.paidFor(r.id)), money(state.payments.balanceFor(r))
            )
        }
    )

    fun cancellationsCsv(report: CancellationReport): String = csv(
        listOf("Booking date", "Place", "Student", "Type", "By", "Reason", "Paid", "Refunded", "Kept"),
        report.lines.map { l ->
            listOf(
                l.reservation.date, l.placeName, l.reservation.studentName, if (l.rejected) "Rejected" else "Cancelled",
                l.by.label, l.reason, money(l.paid), money(l.refunded), money(l.kept)
            )
        }
    )

    private fun inPeriod(rsv: Reservation, start: Long?): Boolean =
        start == null || (BookingDates.startMillis(rsv.date, rsv.startHour) ?: 0L) >= start

    private fun placeName(state: StudyHubState, placeId: String?) =
        state.places.find { it.id == placeId }?.name ?: placeId.orEmpty()

    private fun money(amount: Double) = "%.2f".format(Locale.US, amount)

    private fun csv(header: List<String>, rows: List<List<String>>): String =
        (listOf(header) + rows).joinToString("\n") { row ->
            row.joinToString(",") { cell -> if (cell.any { it == ',' || it == '"' || it == '\n' }) "\"${cell.replace("\"", "\"\"")}\"" else cell }
        }

    /** Reads a [BookingDates.stamp] string ("Oct 5, 2026 3:12 PM") back to millis. */
    fun parseStamp(stamp: String): Long? = listOf(Locale.getDefault(), Locale.US).firstNotNullOfOrNull { locale ->
        runCatching { SimpleDateFormat("MMM d, yyyy h:mm a", locale).parse(stamp)?.time }.getOrNull()
    }
}
