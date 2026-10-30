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
    val extras: List<BillItem> = emptyList(),
    /** Someone else's booking known only as "this table is taken then" (no name, notes or bill); used for availability. */
    val slotOnly: Boolean = false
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
    val kind: String = PaymentKind.FULL,
    /** Share of the amount StudyHub keeps, fixed when the payment was confirmed. */
    val commissionRate: Double = 0.0,
    /** When StudyHub confirmed or rejected it; blank while [status] is PENDING. */
    val reviewedAt: String = "",
    /** Why StudyHub rejected it (or why it was dropped); shown to the student. */
    val reviewNote: String = "",
    /** Sent to StudyHub's GCash (so StudyHub owes the shop its share); false for cash/wallet taken at the shop counter. */
    val viaPlatform: Boolean = false,
    /** Who paid and which shop it is for, so the right phones can read it (blank on payments made before sharing existed). */
    val studentId: String = "",
    val studyPlaceId: String = ""
) {
    /** True once StudyHub confirmed the money (including payments refunded afterwards). */
    val counted: Boolean
        get() = status == PaymentStatus.SUCCESS || status == PaymentStatus.REFUNDED || status == PaymentStatus.PARTIALLY_REFUNDED

    /** What the shop earns from this payment after StudyHub's commission and any refund. */
    val shopNet: Double get() = if (counted) Math.round((amount - refundAmount) * (1 - commissionRate) * 100) / 100.0 else 0.0

    /** StudyHub's cut of what was kept (after refunds). */
    val commission: Double get() = if (counted) Math.round((amount - refundAmount) * commissionRate * 100) / 100.0 else 0.0
}

object PaymentStatus {
    /** Student says they paid StudyHub's GCash; waiting for the Super Admin to check the reference. */
    const val PENDING = "PENDING"
    const val SUCCESS = "SUCCESS"
    const val REJECTED = "REJECTED"
    const val REFUNDED = "REFUNDED"
    const val PARTIALLY_REFUNDED = "PARTIALLY_REFUNDED"

    fun label(status: String) = when (status) {
        PENDING -> "Pending verification"
        SUCCESS -> "Confirmed"
        REJECTED -> "Rejected"
        REFUNDED -> "Refunded"
        PARTIALLY_REFUNDED -> "Partly refunded"
        else -> status
    }
}

/** Where students send their payments: one StudyHub GCash account, set by the Super Admin. */
@Serializable
data class PlatformSettings(
    val gcashNumber: String = "",
    val gcashName: String = "",
    /** Uploaded GCash QR image (file path in app storage). */
    val gcashQr: String? = null,
    /** Percentage of every confirmed payment StudyHub keeps; the rest is paid out to the shop. */
    val commissionPercent: Double = 10.0
) {
    val configured: Boolean get() = gcashNumber.isNotBlank()
}

/** Money StudyHub sent to a shop from what it collected for it. */
@Serializable
data class Payout(
    val id: String,
    val studyPlaceId: String,
    val amount: Double,
    val paidAt: String,
    val note: String = ""
)

/** An in-app alert. Addressed to one user, to every admin of a place, or to the Super Admins. */
@Serializable
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val at: String,
    val toUserId: String? = null,
    val toPlaceId: String? = null,
    val toSuperAdmins: Boolean = false,
    val paymentId: String? = null,
    val readBy: Set<String> = emptySet()
) {
    fun isFor(user: UserAccount): Boolean = when {
        toUserId != null -> toUserId == user.id
        toPlaceId != null -> user.role == UserRole.SHOP_ADMIN && user.studyPlaceId == toPlaceId
        toSuperAdmins -> user.role == UserRole.SUPER_ADMIN
        else -> false
    }
}

object PaymentTerms {
    val points = listOf(
        "Send the exact amount shown to the StudyHub GCash account, then enter the reference number from your GCash receipt.",
        "Your booking is only marked paid once StudyHub checks the reference and confirms it. Until then it shows \"Pending verification\".",
        "A wrong amount, a reused reference or a payment we can't find will be rejected.",
        "Free cancellation up to ${CancellationPolicy.FULL_REFUND_HOURS} hours before your start time. Cancel later and you get ${(CancellationPolicy.LATE_REFUND_SHARE * 100).toInt()}% of what you paid back.",
        "If the shop rejects or cancels your booking, you are refunded in full.",
        "Keep your GCash receipt until your payment is confirmed."
    )
}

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
    val platform: PlatformSettings = PlatformSettings(),
    val payouts: List<Payout> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    /** Saved (♥) study places per user id. */
    val favorites: Map<String, Set<String>> = emptyMap()
)

class ForbiddenActionException(message: String) : Exception(message)
