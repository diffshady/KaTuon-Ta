package com.katuonta.app.data

import kotlinx.serialization.Serializable

enum class UserRole {
    STUDENT,
    SHOP_ADMIN,
    SUPER_ADMIN
}

enum class PlaceStatus {
    PENDING,
    APPROVED,
    REJECTED,
    DISABLED
}

enum class ReservationStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    COMPLETED,
    CANCELLED
}

enum class NoiseLevel {
    QUIET,
    MODERATE,
    LIVELY
}

@Serializable
data class UserAccount(
    val id: String,
    val name: String,
    val email: String,
    val password: String,
    val role: UserRole,
    val studyPlaceId: String? = null,
    val enabled: Boolean = true
)

@Serializable
data class OpeningHours(
    val monday: String = "8:00 AM – 10:00 PM",
    val tuesday: String = "8:00 AM – 10:00 PM",
    val wednesday: String = "8:00 AM – 10:00 PM",
    val thursday: String = "8:00 AM – 10:00 PM",
    val friday: String = "8:00 AM – 11:00 PM",
    val saturday: String = "9:00 AM – 11:00 PM",
    val sunday: String = "9:00 AM – 8:00 PM"
)

@Serializable
data class SocialLinks(
    val facebook: String = "",
    val instagram: String = "",
    val tiktok: String = "",
    val website: String = ""
)

/** One kind of table in an area: seats per table, how many such tables exist, and the hourly rate for the whole table. */
@Serializable
data class TableType(
    val id: String,
    val seats: Int,
    val count: Int,
    val pricePerHour: Double
)

@Serializable
data class StudyArea(
    val id: String,
    val name: String,
    val description: String,
    val tables: List<TableType>
) {
    /** Total seats across every table in the area. */
    val capacity: Int get() = tables.sumOf { it.seats * it.count }

    /** The biggest party a single table here can hold. */
    val largestTable: Int get() = tables.maxOfOrNull { it.seats } ?: 0
}

@Serializable
data class StudyPlace(
    val id: String,
    val name: String,
    val type: String,
    val logoEmoji: String,
    val photos: List<String>,
    val description: String,
    val address: String,
    val contactPhone: String,
    val contactEmail: String,
    val openingHours: OpeningHours,
    val socials: SocialLinks,
    val amenities: List<String>,
    val wifi: Boolean,
    val powerOutlets: String,
    /** Null when it isn't known yet. */
    val airConditioning: Boolean?,
    val seatingCapacity: Int,
    val noiseLevel: NoiseLevel,
    val reservationsAvailable: Boolean,
    val studyRules: String,
    val studyAreas: List<StudyArea>,
    val status: PlaceStatus,
    val neighborhood: String,
    /** Map pin; when missing, "View on map" searches by name and address instead. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** Uploaded banner image (file path in app storage); the emoji header is shown when missing. */
    val coverPhoto: String? = null,
    /** Uploaded shop picture used in place of [logoEmoji] on cards and headers. */
    val logoPhoto: String? = null,
    /** Structured weekly hours and closures; null for places saved before schedules existed (see [weekly]). */
    val schedule: WeeklySchedule? = null,
    /** Extra services the place offers (printing, lockers…), managed by the shop. */
    val services: List<PlaceService> = emptyList(),
    /** What the owner submitted when registering, and the Super Admin's review. Null for seeded places. */
    val registration: Registration? = null
)

@Serializable
data class PlaceService(
    val id: String,
    val name: String,
    val description: String = "",
    val emoji: String = "✨",
    /** 0 means free. */
    val price: Double = 0.0,
    /** "per hour", "per page", "per day", "per use" or blank. */
    val unit: String = "",
    val available: Boolean = true
) {
    val priceLabel: String get() = if (price <= 0.0) "Free" else peso(price) + if (unit.isNotBlank()) " $unit" else ""
}

/** An owner's application to list a place, checked by a Super Admin before the place goes live. */
@Serializable
data class Registration(
    val ownerName: String,
    val ownerEmail: String,
    val ownerMobile: String,
    val permitNumber: String,
    /** Photo of the business permit (file path in app storage). */
    val permitPhoto: String? = null,
    val submittedAt: String,
    val reviewedAt: String = "",
    /** The Super Admin's reason when rejecting; shown to the owner. */
    val reviewNote: String = "",
    val resubmissions: Int = 0
)

@Serializable
data class MenuItem(
    val id: String,
    val studyPlaceId: String,
    val name: String,
    val description: String,
    val price: Double,
    val imageEmoji: String,
    val available: Boolean,
    val category: String,
    /** Uploaded product picture (file path in app storage); [imageEmoji] is shown when missing. */
    val photo: String? = null
)

@Serializable
data class Promotion(
    val id: String,
    val studyPlaceId: String,
    val title: String,
    val details: String,
    val studentDeal: Boolean,
    val active: Boolean
)

@Serializable
data class Reservation(
    val id: String,
    val studyPlaceId: String,
    val studentId: String,
    val studentName: String,
    val areaName: String,
    val date: String,
    val timeSlot: String,
    val partySize: Int,
    val notes: String,
    val status: ReservationStatus,
    /** First booked hour (24h clock) and length; [timeSlot] is the matching display label. */
    val startHour: Int = 0,
    val durationHours: Int = 0,
    /** The table booked (one whole table per reservation) and the price agreed at booking time. */
    val tableTypeId: String = "",
    val tableSeats: Int = 0,
    val totalPrice: Double = 0.0,
    /** Student removed it from "My reservations"; the shop still keeps it in its history. */
    val hiddenByStudent: Boolean = false,
    /** Why the shop rejected or cancelled it; shown to the student. */
    val statusNote: String = "",
    /** What happened to the booking, oldest first: requested, approved, payments, cancellation… */
    val history: List<ReservationEvent> = emptyList(),
    /** Recorded at the counter for a customer without a booking (no student account). */
    val walkIn: Boolean = false,
    /** When the customer arrived and left (epoch millis); null until it happens. */
    val checkedInAt: Long? = null,
    val checkedOutAt: Long? = null,
    /** Food, drinks and services added to the bill at the counter. */
    val extras: List<BillItem> = emptyList()
) {
    /** Seat time plus everything added at the counter. */
    val billTotal: Double get() = totalPrice + extras.sumOf { it.total }

    /** In the shop right now. */
    val isCheckedIn: Boolean get() = checkedInAt != null && checkedOutAt == null && status == ReservationStatus.ACCEPTED

    /** Finished bookings (nothing left to pay, cancel, or attend) can be removed from the student's list. */
    val isFinished: Boolean
        get() = status == ReservationStatus.CANCELLED || status == ReservationStatus.REJECTED || status == ReservationStatus.COMPLETED
}

@Serializable
data class Review(
    val id: String,
    val studyPlaceId: String,
    val studentId: String,
    val studentName: String,
    val rating: Int,
    val comment: String,
    val shopReply: String? = null
)

@Serializable
data class ContentReport(
    val id: String,
    val reporterName: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val resolved: Boolean = false
)

@Serializable
data class Payment(
    val id: String,
    val reservationId: String,
    val amount: Double,
    val paymentMethod: String, // "GCash · 0917•••4567", "Maya · …", "Card •••• 4242"
    val status: String, // SUCCESS, REFUNDED, PARTIALLY_REFUNDED
    val transactionRef: String,
    val paidAt: String,
    val refundAmount: Double = 0.0,
    val refundedAt: String = "",
    /** FULL, DOWNPAYMENT or BALANCE (the rest after a downpayment). */
    val kind: String = PaymentKind.FULL
)

object PaymentKind {
    const val FULL = "FULL"
    const val DOWNPAYMENT = "DOWNPAYMENT"
    const val BALANCE = "BALANCE"

    fun label(kind: String) = when (kind) {
        DOWNPAYMENT -> "Downpayment"
        BALANCE -> "Balance"
        else -> "Full payment"
    }
}

@Serializable
data class ReservationEvent(val text: String, val at: String)

/** One line on a counter bill: a menu item, a service, or anything else the shop charges for. */
@Serializable
data class BillItem(
    val id: String,
    val name: String,
    val unitPrice: Double,
    val qty: Int = 1,
    /** MENU, SERVICE or OTHER. */
    val kind: String = "OTHER"
) {
    val total: Double get() = unitPrice * qty
}

@Serializable
data class StudyHubState(
    val users: List<UserAccount> = emptyList(),
    val places: List<StudyPlace> = emptyList(),
    val menu: List<MenuItem> = emptyList(),
    val promotions: List<Promotion> = emptyList(),
    val reservations: List<Reservation> = emptyList(),
    val reviews: List<Review> = emptyList(),
    val reports: List<ContentReport> = emptyList(),
    val payments: List<Payment> = emptyList(),
    /** Saved (♥) study places per user id. */
    val favorites: Map<String, Set<String>> = emptyMap()
)

class ForbiddenActionException(message: String) : Exception(message)
