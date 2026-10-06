package com.katuonta.app.data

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

data class UserAccount(
    val id: String,
    val name: String,
    val email: String,
    val password: String,
    val role: UserRole,
    val studyPlaceId: String? = null,
    val enabled: Boolean = true
)

data class OpeningHours(
    val monday: String = "8:00 AM – 10:00 PM",
    val tuesday: String = "8:00 AM – 10:00 PM",
    val wednesday: String = "8:00 AM – 10:00 PM",
    val thursday: String = "8:00 AM – 10:00 PM",
    val friday: String = "8:00 AM – 11:00 PM",
    val saturday: String = "9:00 AM – 11:00 PM",
    val sunday: String = "9:00 AM – 8:00 PM"
)

data class SocialLinks(
    val facebook: String = "",
    val instagram: String = "",
    val tiktok: String = "",
    val website: String = ""
)

/** One kind of table in an area: seats per table, how many such tables exist, and the hourly rate for the whole table. */
data class TableType(
    val id: String,
    val seats: Int,
    val count: Int,
    val pricePerHour: Double
)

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
    val airConditioning: Boolean,
    val seatingCapacity: Int,
    val noiseLevel: NoiseLevel,
    val reservationsAvailable: Boolean,
    val studyRules: String,
    val studyAreas: List<StudyArea>,
    val status: PlaceStatus,
    val neighborhood: String,
    /** Map pin; when missing, "View on map" searches by name and address instead. */
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class MenuItem(
    val id: String,
    val studyPlaceId: String,
    val name: String,
    val description: String,
    val price: Double,
    val imageEmoji: String,
    val available: Boolean,
    val category: String
)

data class Promotion(
    val id: String,
    val studyPlaceId: String,
    val title: String,
    val details: String,
    val studentDeal: Boolean,
    val active: Boolean
)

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
    val hiddenByStudent: Boolean = false
) {
    /** Finished bookings (nothing left to pay, cancel, or attend) can be removed from the student's list. */
    val isFinished: Boolean
        get() = status == ReservationStatus.CANCELLED || status == ReservationStatus.REJECTED || status == ReservationStatus.COMPLETED
}

data class Review(
    val id: String,
    val studyPlaceId: String,
    val studentId: String,
    val studentName: String,
    val rating: Int,
    val comment: String,
    val shopReply: String? = null
)

data class ContentReport(
    val id: String,
    val reporterName: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val resolved: Boolean = false
)

data class Payment(
    val id: String,
    val reservationId: String,
    val amount: Double,
    val paymentMethod: String, // "GCash · 0917•••4567", "Maya · …", "Card •••• 4242"
    val status: String, // SUCCESS, REFUNDED, PARTIALLY_REFUNDED
    val transactionRef: String,
    val paidAt: String,
    val refundAmount: Double = 0.0,
    val refundedAt: String = ""
)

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
