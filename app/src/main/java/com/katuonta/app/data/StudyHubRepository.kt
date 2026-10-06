package com.katuonta.app.data

import com.katuonta.app.security.AccessControl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-process source of truth for StudyHub.
 *
 * Every shop mutation is scoped to the actor's [UserAccount.studyPlaceId].
 * Student screens collect the same [StateFlow], so shop edits appear immediately.
 */
class StudyHubRepository(private val now: () -> Long = System::currentTimeMillis) {

    private val _state = MutableStateFlow(seed())
    val state: StateFlow<StudyHubState> = _state.asStateFlow()

    fun login(email: String, password: String): Result<UserAccount> {
        val user = _state.value.users.find {
            it.email.equals(email.trim(), ignoreCase = true) && it.password == password
        } ?: return Result.failure(IllegalArgumentException("Invalid email or password."))
        if (!user.enabled) {
            return Result.failure(ForbiddenActionException("This account has been disabled."))
        }
        return Result.success(user)
    }

    /**
     * Account names must be unique (ignoring case and extra spaces) so people can be told apart on
     * reservations, reviews and the admin's account list.
     */
    private fun checkNewName(name: String): String? {
        fun key(n: String) = n.trim().lowercase().replace(Regex("\\s+"), " ")
        val clash = _state.value.users.firstOrNull { key(it.name) == key(name) } ?: return null
        return "An account named \"${clash.name}\" already exists. Add a middle initial or a nickname to make yours different."
    }

    /** "  stephen   curry " → "stephen curry" (keeps the user's own capitals). */
    private fun cleanName(name: String) = name.trim().replace(Regex("\\s+"), " ")

    /** Validation message for an email being used for a new account, or null if it's fine. */
    private fun checkNewEmail(email: String): String? =
        EmailRules.problem(email)
            ?: if (_state.value.users.any { it.email.equals(EmailRules.normalize(email), ignoreCase = true) }) {
                "An account with this email already exists."
            } else null

    fun registerStudent(name: String, email: String, password: String): Result<UserAccount> {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a name, email, and a password of at least 6 characters."))
        }
        checkNewName(name)?.let { return Result.failure(IllegalArgumentException(it)) }
        checkNewEmail(email)?.let { return Result.failure(IllegalArgumentException(it)) }
        val user = UserAccount(
            id = newId("user"),
            name = cleanName(name),
            email = EmailRules.normalize(email),
            password = password,
            role = UserRole.STUDENT
        )
        _state.update { it.copy(users = it.users + user) }
        return Result.success(user)
    }

    fun registerStudyPlace(
        ownerName: String,
        email: String,
        password: String,
        placeName: String,
        type: String,
        address: String
    ): Result<UserAccount> {
        if (ownerName.isBlank() || email.isBlank() || password.length < 6 || placeName.isBlank()) {
            return Result.failure(IllegalArgumentException("Fill in owner name, place name, email, and a password of at least 6 characters."))
        }
        checkNewName(ownerName)?.let { return Result.failure(IllegalArgumentException(it)) }
        checkNewEmail(email)?.let { return Result.failure(IllegalArgumentException(it)) }
        placeNameTaken(placeName)?.let { return Result.failure(IllegalArgumentException(it)) }
        val placeId = newId("place")
        val place = StudyPlace(
            id = placeId,
            name = placeName.trim().replace(Regex("\\s+"), " "),
            type = type.ifBlank { "Study Place" },
            logoEmoji = "📍",
            photos = listOf("🪑", "📚", "☕"),
            description = "New study place pending Super Admin approval.",
            address = address.ifBlank { "Address to be updated" },
            contactPhone = "",
            contactEmail = EmailRules.normalize(email),
            openingHours = OpeningHours(),
            socials = SocialLinks(),
            amenities = listOf("Wi-Fi"),
            wifi = true,
            powerOutlets = "Limited outlets — details coming soon",
            airConditioning = true,
            seatingCapacity = 20,
            noiseLevel = NoiseLevel.MODERATE,
            reservationsAvailable = false,
            studyRules = "Be respectful of other students.",
            studyAreas = listOf(
                StudyArea(newId("area"), "Main hall", "Shared tables", listOf(TableType(newId("table"), 4, 5, 0.0)))
            ),
            status = PlaceStatus.PENDING,
            neighborhood = "To be confirmed"
        )
        val admin = UserAccount(
            id = newId("user"),
            name = cleanName(ownerName),
            email = EmailRules.normalize(email),
            password = password,
            role = UserRole.SHOP_ADMIN,
            studyPlaceId = placeId
        )
        _state.update {
            it.copy(
                users = it.users + admin,
                places = it.places + place
            )
        }
        return Result.success(admin)
    }

    fun approvedPlaces(): List<StudyPlace> =
        _state.value.places.filter { it.status == PlaceStatus.APPROVED }

    fun placeById(id: String): StudyPlace? = _state.value.places.find { it.id == id }

    fun menuFor(placeId: String): List<MenuItem> =
        _state.value.menu.filter { it.studyPlaceId == placeId }

    fun promotionsFor(placeId: String): List<Promotion> =
        _state.value.promotions.filter { it.studyPlaceId == placeId }

    fun reviewsFor(placeId: String): List<Review> =
        _state.value.reviews.filter { it.studyPlaceId == placeId }

    fun reservationsForPlace(placeId: String): List<Reservation> =
        _state.value.reservations.filter { it.studyPlaceId == placeId }

    fun reservationsForStudent(studentId: String): List<Reservation> =
        _state.value.reservations.filter { it.studentId == studentId }

    fun userById(id: String): UserAccount? = _state.value.users.find { it.id == id }

    fun updatePlace(actor: UserAccount, updated: StudyPlace) {
        AccessControl.requireShopScope(actor, updated.id)
        require(updated.name.isNotBlank()) { "Give your study place a name." }
        placeNameTaken(updated.name, exceptId = updated.id)?.let { throw IllegalArgumentException(it) }
        val cleaned = updated.copy(name = updated.name.trim().replace(Regex("\\s+"), " "))
        _state.update { current ->
            current.copy(places = current.places.map { if (it.id == updated.id) cleaned else it })
        }
    }

    /**
     * Study place names must be unique so students can tell places apart. Comparison ignores case,
     * extra spaces and "&" vs "and" ("Bean & Quiet Coffee" == "bean and  quiet coffee").
     */
    private fun placeNameTaken(name: String, exceptId: String? = null): String? {
        fun key(n: String) = n.lowercase().replace("&", " and ").replace(Regex("[^a-z0-9]+"), " ").trim()
        val clash = _state.value.places.firstOrNull { it.id != exceptId && key(it.name) == key(name) } ?: return null
        return "A study place called \"${clash.name}\" already exists. Please use a different name."
    }

    fun addStudyArea(actor: UserAccount, placeId: String, name: String, description: String, tables: List<TableType>) {
        AccessControl.requireShopScope(actor, placeId)
        require(name.isNotBlank()) { "Give the area a name." }
        val area = StudyArea(newId("area"), name.trim(), description.trim(), checkedTables(tables))
        mutatePlace(placeId) { place -> place.copy(studyAreas = place.studyAreas + area) }
    }

    fun updateStudyArea(actor: UserAccount, placeId: String, area: StudyArea) {
        AccessControl.requireShopScope(actor, placeId)
        require(area.name.isNotBlank()) { "Give the area a name." }
        val checked = area.copy(tables = checkedTables(area.tables))
        mutatePlace(placeId) { place ->
            place.copy(studyAreas = place.studyAreas.map { if (it.id == area.id) checked else it })
        }
    }

    /** Every area needs at least one table; seats and counts must be positive, prices not negative. */
    private fun checkedTables(tables: List<TableType>): List<TableType> {
        require(tables.isNotEmpty()) { "Add at least one table type." }
        tables.forEach {
            require(it.seats >= 1) { "Each table needs at least 1 seat." }
            require(it.count >= 1) { "Each table type needs at least 1 table." }
            require(it.pricePerHour >= 0.0) { "Prices can't be negative." }
        }
        return tables.map { if (it.id.isBlank()) it.copy(id = newId("table")) else it }
    }

    fun removeStudyArea(actor: UserAccount, placeId: String, areaId: String) {
        AccessControl.requireShopScope(actor, placeId)
        mutatePlace(placeId) { place ->
            place.copy(studyAreas = place.studyAreas.filterNot { it.id == areaId })
        }
    }

    fun upsertMenuItem(actor: UserAccount, item: MenuItem) {
        AccessControl.requireShopScope(actor, item.studyPlaceId)
        _state.update { current ->
            val exists = current.menu.any { it.id == item.id }
            current.copy(
                menu = if (exists) {
                    current.menu.map { if (it.id == item.id) item else it }
                } else {
                    current.menu + item.copy(id = item.id.ifBlank { newId("menu") })
                }
            )
        }
    }

    fun deleteMenuItem(actor: UserAccount, placeId: String, itemId: String) {
        AccessControl.requireShopScope(actor, placeId)
        _state.update { current ->
            current.copy(
                menu = current.menu.filterNot {
                    it.id == itemId && it.studyPlaceId == placeId
                }
            )
        }
    }

    fun upsertPromotion(actor: UserAccount, promo: Promotion) {
        AccessControl.requireShopScope(actor, promo.studyPlaceId)
        _state.update { current ->
            val exists = current.promotions.any { it.id == promo.id }
            current.copy(
                promotions = if (exists) {
                    current.promotions.map { if (it.id == promo.id) promo else it }
                } else {
                    current.promotions + promo.copy(id = promo.id.ifBlank { newId("promo") })
                }
            )
        }
    }

    fun deletePromotion(actor: UserAccount, placeId: String, promoId: String) {
        AccessControl.requireShopScope(actor, placeId)
        _state.update { current ->
            current.copy(
                promotions = current.promotions.filterNot {
                    it.id == promoId && it.studyPlaceId == placeId
                }
            )
        }
    }

    fun updateReservationStatus(actor: UserAccount, reservationId: String, status: ReservationStatus) {
        val reservation = _state.value.reservations.find { it.id == reservationId }
            ?: throw IllegalArgumentException("Reservation not found.")
        AccessControl.requireShopScope(actor, reservation.studyPlaceId)
        _state.update { current ->
            current.copy(
                reservations = current.reservations.map {
                    if (it.id == reservationId) it.copy(status = status) else it
                }
            )
        }
        // The shop backing out is never the student's fault: refund in full.
        if (status == ReservationStatus.CANCELLED || status == ReservationStatus.REJECTED) {
            refund(reservationId) { paid -> paid }
        }
    }

    /**
     * Student cancels their own pending or accepted booking before it starts. Frees the table and refunds
     * any payment according to [CancellationPolicy]. Returns the amount refunded (0 if nothing was paid).
     */
    fun cancelReservation(student: UserAccount, reservationId: String): Result<Double> {
        AccessControl.requireEnabled(student)
        val reservation = _state.value.reservations.find { it.id == reservationId }
            ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        if (reservation.studentId != student.id) {
            return Result.failure(ForbiddenActionException("You can only cancel your own reservations."))
        }
        if (reservation.status != ReservationStatus.PENDING && reservation.status != ReservationStatus.ACCEPTED) {
            return Result.failure(IllegalArgumentException("This reservation can't be cancelled any more."))
        }
        val start = BookingDates.startMillis(reservation.date, reservation.startHour)
        val msUntilStart = (start ?: 0L) - now()
        if (msUntilStart <= 0) {
            return Result.failure(IllegalArgumentException("This booking has already started."))
        }
        _state.update { current ->
            current.copy(reservations = current.reservations.map {
                if (it.id == reservationId) it.copy(status = ReservationStatus.CANCELLED) else it
            })
        }
        return Result.success(refund(reservationId) { paid -> CancellationPolicy.studentRefund(paid, msUntilStart) })
    }

    /**
     * Removes finished bookings from the student's own list. Active (pending/accepted) bookings must be
     * cancelled first so the table is released and the refund rules apply. Returns how many were removed.
     */
    fun removeFromMyReservations(student: UserAccount, reservationIds: Collection<String>): Result<Int> {
        AccessControl.requireEnabled(student)
        val targets = _state.value.reservations.filter { it.id in reservationIds }
        if (targets.size != reservationIds.toSet().size) {
            return Result.failure(IllegalArgumentException("Reservation not found."))
        }
        if (targets.any { it.studentId != student.id }) {
            return Result.failure(ForbiddenActionException("You can only remove your own reservations."))
        }
        if (targets.any { !it.isFinished }) {
            return Result.failure(IllegalArgumentException("Cancel an active booking before removing it."))
        }
        _state.update { current ->
            current.copy(reservations = current.reservations.map {
                if (it.id in reservationIds) it.copy(hiddenByStudent = true) else it
            })
        }
        return Result.success(targets.size)
    }

    /** Refunds the successful payment for [reservationId], if any, and returns the amount refunded. */
    private fun refund(reservationId: String, amountFor: (Double) -> Double): Double {
        val payment = _state.value.payments.find { it.reservationId == reservationId && it.status == "SUCCESS" } ?: return 0.0
        val amount = amountFor(payment.amount).coerceIn(0.0, payment.amount)
        val refunded = payment.copy(
            status = if (amount >= payment.amount) "REFUNDED" else "PARTIALLY_REFUNDED",
            refundAmount = amount,
            refundedAt = BookingDates.stamp(now())
        )
        _state.update { current -> current.copy(payments = current.payments.map { if (it.id == payment.id) refunded else it }) }
        return amount
    }

    fun replyToReview(actor: UserAccount, reviewId: String, reply: String) {
        val review = _state.value.reviews.find { it.id == reviewId }
            ?: throw IllegalArgumentException("Review not found.")
        AccessControl.requireShopScope(actor, review.studyPlaceId)
        _state.update { current ->
            current.copy(
                reviews = current.reviews.map {
                    if (it.id == reviewId) it.copy(shopReply = reply.trim()) else it
                }
            )
        }
    }

    fun createReservation(
        student: UserAccount,
        placeId: String,
        areaName: String,
        date: String,
        startHour: Int,
        hours: Int,
        partySize: Int,
        tableTypeId: String,
        notes: String
    ): Result<Reservation> {
        AccessControl.requireEnabled(student)
        if (student.role != UserRole.STUDENT) {
            return Result.failure(ForbiddenActionException("Only students can book study spaces."))
        }
        val place = placeById(placeId)
            ?: return Result.failure(IllegalArgumentException("Study place not found."))
        if (place.status != PlaceStatus.APPROVED) {
            return Result.failure(ForbiddenActionException("This study place is not available."))
        }
        if (!place.reservationsAvailable) {
            return Result.failure(IllegalArgumentException("This place does not take reservations."))
        }
        if (BookingDates.parse(date) == null) {
            return Result.failure(IllegalArgumentException("Pick a valid date."))
        }
        if (BookingDates.isPast(date)) {
            return Result.failure(IllegalArgumentException("Pick today or a future date."))
        }
        val area = place.studyAreas.find { it.name == areaName }
            ?: return Result.failure(IllegalArgumentException("Pick a study area."))
        if (startHour !in BookingHours.starts) {
            return Result.failure(IllegalArgumentException("Pick a start time between ${BookingHours.hourLabel(BookingHours.OPEN)} and ${BookingHours.hourLabel(BookingHours.CLOSE - 1)}."))
        }
        if (hours < 1 || hours > BookingHours.maxHoursFrom(startHour)) {
            return Result.failure(IllegalArgumentException("Bookings must end by ${BookingHours.hourLabel(BookingHours.CLOSE)}."))
        }
        if (partySize < 1) {
            return Result.failure(IllegalArgumentException("Party size must be at least 1."))
        }
        val table = area.tables.find { it.id == tableTypeId }
            ?: return Result.failure(IllegalArgumentException("Pick a table."))
        if (partySize > table.seats) {
            return Result.failure(IllegalArgumentException("A ${table.label} fits up to ${table.seats} ${if (table.seats == 1) "person" else "people"}."))
        }
        val reservations = _state.value.reservations
        (startHour until startHour + hours).firstOrNull { reservations.tablesLeftAt(placeId, table, date, it) == 0 }?.let { busyHour ->
            return Result.failure(IllegalArgumentException(
                "No ${table.label}s are free at ${BookingHours.hourLabel(busyHour)} on ${BookingDates.display(date)}."
            ))
        }
        val reservation = Reservation(
            id = newId("rsv"),
            studyPlaceId = placeId,
            studentId = student.id,
            studentName = student.name,
            areaName = areaName,
            date = date,
            timeSlot = BookingHours.rangeLabel(startHour, hours),
            partySize = partySize,
            notes = notes,
            status = ReservationStatus.PENDING,
            startHour = startHour,
            durationHours = hours,
            tableTypeId = table.id,
            tableSeats = table.seats,
            totalPrice = table.priceFor(hours)
        )
        _state.update { it.copy(reservations = it.reservations + reservation) }
        return Result.success(reservation)
    }

    fun payReservation(
        student: UserAccount,
        reservationId: String,
        amount: Double,
        paymentMethod: String
    ): Result<Payment> {
        AccessControl.requireEnabled(student)
        val reservation = _state.value.reservations.find { it.id == reservationId }
            ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        if (reservation.studentId != student.id) {
            return Result.failure(ForbiddenActionException("You can only pay for your own reservations."))
        }
        if (reservation.status != ReservationStatus.ACCEPTED) {
            return Result.failure(IllegalArgumentException("Only accepted reservations can be paid."))
        }
        if (_state.value.payments.any { it.reservationId == reservationId }) {
            return Result.failure(IllegalArgumentException("This reservation is already paid."))
        }
        if (PaymentMethod.entries.none { paymentMethod.startsWith(it.label) }) {
            return Result.failure(IllegalArgumentException("Choose GCash or Maya."))
        }
        if (reservation.totalPrice <= 0.0) {
            return Result.failure(IllegalArgumentException("This reservation is free — no payment needed."))
        }
        if (amount != reservation.totalPrice) {
            return Result.failure(IllegalArgumentException("The amount due is ${peso(reservation.totalPrice)}."))
        }

        val payment = Payment(
            id = newId("pay"),
            reservationId = reservationId,
            amount = amount,
            paymentMethod = paymentMethod,
            status = "SUCCESS",
            transactionRef = "TRX-${now()}",
            paidAt = BookingDates.stamp(now())
        )
        _state.update { it.copy(payments = it.payments + payment) }
        return Result.success(payment)
    }

    fun addReview(student: UserAccount, placeId: String, rating: Int, comment: String): Result<Review> {
        AccessControl.requireEnabled(student)
        if (student.role != UserRole.STUDENT) {
            return Result.failure(ForbiddenActionException("Only students can leave reviews."))
        }
        val place = placeById(placeId)
            ?: return Result.failure(IllegalArgumentException("Study place not found."))
        if (place.status != PlaceStatus.APPROVED) {
            return Result.failure(ForbiddenActionException("This study place is not available."))
        }
        val review = Review(
            id = newId("rev"),
            studyPlaceId = placeId,
            studentId = student.id,
            studentName = student.name,
            rating = rating.coerceIn(1, 5),
            comment = comment.trim()
        )
        _state.update { it.copy(reviews = it.reviews + review) }
        return Result.success(review)
    }

    /** Saves or un-saves a place for [user]; returns true when it is now a favourite. */
    fun toggleFavorite(user: UserAccount, placeId: String): Boolean {
        AccessControl.requireEnabled(user)
        val current = _state.value.favorites[user.id].orEmpty()
        val nowFavorite = placeId !in current
        val updated = if (nowFavorite) current + placeId else current - placeId
        _state.update { it.copy(favorites = it.favorites + (user.id to updated)) }
        return nowFavorite
    }

    fun reportContent(reporter: UserAccount, targetType: String, targetId: String, reason: String) {
        AccessControl.requireEnabled(reporter)
        val report = ContentReport(
            id = newId("rpt"),
            reporterName = reporter.name,
            targetType = targetType,
            targetId = targetId,
            reason = reason
        )
        _state.update { it.copy(reports = it.reports + report) }
    }

    fun setPlaceStatus(actor: UserAccount, placeId: String, status: PlaceStatus) {
        AccessControl.requireSuperAdmin(actor)
        mutatePlace(placeId) { it.copy(status = status) }
    }

    fun setUserEnabled(actor: UserAccount, userId: String, enabled: Boolean) {
        AccessControl.requireSuperAdmin(actor)
        if (userId == actor.id) throw ForbiddenActionException("You cannot disable your own Super Admin account.")
        _state.update { current ->
            current.copy(
                users = current.users.map {
                    if (it.id == userId) it.copy(enabled = enabled) else it
                }
            )
        }
    }

    fun createShopAdmin(
        actor: UserAccount,
        name: String,
        email: String,
        password: String,
        studyPlaceId: String
    ): Result<UserAccount> {
        AccessControl.requireSuperAdmin(actor)
        if (_state.value.places.none { it.id == studyPlaceId }) {
            return Result.failure(IllegalArgumentException("Study place not found."))
        }
        if (name.isBlank() || password.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a name and a password of at least 6 characters."))
        }
        checkNewName(name)?.let { return Result.failure(IllegalArgumentException(it)) }
        checkNewEmail(email)?.let { return Result.failure(IllegalArgumentException(it)) }
        val admin = UserAccount(
            id = newId("user"),
            name = cleanName(name),
            email = EmailRules.normalize(email),
            password = password,
            role = UserRole.SHOP_ADMIN,
            studyPlaceId = studyPlaceId
        )
        _state.update { it.copy(users = it.users + admin) }
        return Result.success(admin)
    }

    fun resolveReport(actor: UserAccount, reportId: String) {
        AccessControl.requireSuperAdmin(actor)
        _state.update { current ->
            current.copy(
                reports = current.reports.map {
                    if (it.id == reportId) it.copy(resolved = true) else it
                }
            )
        }
    }

    fun removePlace(actor: UserAccount, placeId: String) {
        AccessControl.requireSuperAdmin(actor)
        mutatePlace(placeId) { it.copy(status = PlaceStatus.DISABLED) }
    }

    fun changePassword(actor: UserAccount, currentPassword: String, newPassword: String): Result<Unit> {
        if (actor.password != currentPassword) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        _state.update { current ->
            current.copy(
                users = current.users.map {
                    if (it.id == actor.id) it.copy(password = newPassword) else it
                }
            )
        }
        return Result.success(Unit)
    }

    private fun mutatePlace(placeId: String, transform: (StudyPlace) -> StudyPlace) {
        _state.update { current ->
            current.copy(places = current.places.map { if (it.id == placeId) transform(it) else it })
        }
    }

    companion object {
        const val PLACE_COFFEE_A = "place_coffee_a"
        const val PLACE_COFFEE_B = "place_coffee_b"
        const val PLACE_LIBRARY = "place_library"
        const val PLACE_COWORK = "place_cowork"
        const val PLACE_PENDING = "place_pending"

        fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"
    }
}

private fun seedReservation(
    id: String, place: StudyPlace, studentId: String, studentName: String, tableId: String, date: String,
    startHour: Int, hours: Int, party: Int, notes: String, status: ReservationStatus
): Reservation {
    val area = place.studyAreas.first { a -> a.tables.any { it.id == tableId } }
    val table = area.tables.first { it.id == tableId }
    return Reservation(
        id, place.id, studentId, studentName, area.name, date, BookingHours.rangeLabel(startHour, hours),
        party, notes, status, startHour = startHour, durationHours = hours,
        tableTypeId = table.id, tableSeats = table.seats, totalPrice = table.priceFor(hours)
    )
}

private fun seed(): StudyHubState {
    val coffeeA = StudyPlace(
        id = StudyHubRepository.PLACE_COFFEE_A,
        name = "Bean & Quiet Coffee",
        type = "Coffee Shop",
        logoEmoji = "☕",
        photos = listOf("☕", "📖", "🪴"),
        description = "Specialty coffee, long tables, and a no-call zone for focused studying.",
        address = "12 Pioneer Ave, Dadiangas North, General Santos City",
        contactPhone = "0917 111 0001",
        contactEmail = "hello@beanquiet.example",
        openingHours = OpeningHours(sunday = "10:00 AM – 6:00 PM"),
        socials = SocialLinks(
            instagram = "@beanandquiet",
            facebook = "Bean and Quiet Coffee",
            website = "https://beanquiet.example"
        ),
        amenities = listOf("Wi-Fi", "Power outlets", "Air-con", "Restroom", "Quiet zone"),
        wifi = true,
        powerOutlets = "Outlet at every table along the wall seats",
        airConditioning = true,
        seatingCapacity = 42,
        noiseLevel = NoiseLevel.QUIET,
        reservationsAvailable = true,
        studyRules = "Headphones for calls. Keep conversations low. One drink minimum after 2 hours.",
        studyAreas = listOf(
            StudyArea("area_a1", "Quiet wall seats", "Desks with outlets along the wall", listOf(TableType("t_a1_1", 1, 8, 40.0), TableType("t_a1_2", 2, 2, 70.0))),
            StudyArea("area_a2", "Group tables", "Big tables for projects", listOf(TableType("t_a2_4", 4, 2, 150.0), TableType("t_a2_8", 8, 1, 250.0))),
            StudyArea("area_a3", "Mezzanine", "Laptop-friendly high tables", listOf(TableType("t_a3_2", 2, 5, 60.0)))
        ),
        status = PlaceStatus.APPROVED,
        neighborhood = "Pioneer Ave / city center",
        latitude = 6.1131, longitude = 125.1716
    )
    val coffeeB = StudyPlace(
        id = StudyHubRepository.PLACE_COFFEE_B,
        name = "Campus Brew",
        type = "Coffee Shop",
        logoEmoji = "🥐",
        photos = listOf("🥐", "🧃", "💻"),
        description = "Student-priced drinks, pastries, and a livelier vibe near campus.",
        address = "88 Mabuhay Rd, Fatima, General Santos City",
        contactPhone = "0917 222 0002",
        contactEmail = "hi@campusbrew.example",
        openingHours = OpeningHours(friday = "7:00 AM – 12:00 AM", saturday = "8:00 AM – 12:00 AM"),
        socials = SocialLinks(instagram = "@campusbrew", tiktok = "@campusbrew"),
        amenities = listOf("Wi-Fi", "Air-con", "Pastries", "Restroom"),
        wifi = true,
        powerOutlets = "Shared outlets on every other table",
        airConditioning = true,
        seatingCapacity = 60,
        noiseLevel = NoiseLevel.LIVELY,
        reservationsAvailable = false,
        studyRules = "No saving seats for more than 15 minutes. Clean up after group work.",
        studyAreas = listOf(
            StudyArea("area_b1", "Bar seating", "Quick laptop spots", listOf(TableType("t_b1_1", 1, 8, 30.0))),
            StudyArea("area_b2", "Commons", "Open tables", listOf(TableType("t_b2_4", 4, 6, 100.0), TableType("t_b2_8", 8, 2, 180.0)))
        ),
        status = PlaceStatus.APPROVED,
        neighborhood = "Fatima / near MSU campus",
        latitude = 6.0636, longitude = 125.1275
    )
    val library = StudyPlace(
        id = StudyHubRepository.PLACE_LIBRARY,
        name = "Riverside Public Library",
        type = "Library",
        logoEmoji = "📚",
        photos = listOf("📚", "🛋️", "🔇"),
        description = "Silent floors, group study rooms, and free public Wi-Fi.",
        address = "5 Santiago Blvd, Dadiangas South, General Santos City",
        contactPhone = "(083) 555-0100",
        contactEmail = "info@riverside-lib.example",
        openingHours = OpeningHours(
            monday = "9:00 AM – 7:00 PM",
            tuesday = "9:00 AM – 7:00 PM",
            wednesday = "9:00 AM – 7:00 PM",
            thursday = "9:00 AM – 7:00 PM",
            friday = "9:00 AM – 5:00 PM",
            saturday = "9:00 AM – 4:00 PM",
            sunday = "Closed"
        ),
        socials = SocialLinks(facebook = "Riverside Public Library", website = "https://riverside-lib.example"),
        amenities = listOf("Wi-Fi", "Power outlets", "Air-con", "Printer", "Lockers"),
        wifi = true,
        powerOutlets = "Carrels and group rooms fully wired",
        airConditioning = true,
        seatingCapacity = 180,
        noiseLevel = NoiseLevel.QUIET,
        reservationsAvailable = true,
        studyRules = "Silent floor on 3F. Food only in the lobby cafe. Valid ID for room booking.",
        studyAreas = listOf(
            StudyArea("area_l1", "Silent 3F", "Individual carrels", listOf(TableType("t_l1_1", 1, 40, 0.0))),
            StudyArea("area_l2", "Group room A", "Whiteboard room", listOf(TableType("t_l2_8", 8, 1, 200.0))),
            StudyArea("area_l3", "Reading hall", "Open tables", listOf(TableType("t_l3_4", 4, 20, 0.0)))
        ),
        status = PlaceStatus.APPROVED,
        neighborhood = "Santiago Blvd",
        latitude = 6.1092, longitude = 125.1683
    )
    val cowork = StudyPlace(
        id = StudyHubRepository.PLACE_COWORK,
        name = "Focus Loft Coworking",
        type = "Coworking Space",
        logoEmoji = "🏢",
        photos = listOf("🏢", "🧠", "🔌"),
        description = "Day-pass coworking with meeting rooms and strong Wi-Fi for thesis sprints.",
        address = "20 J. Catolico Ave, Lagao, General Santos City",
        contactPhone = "0918 333 0003",
        contactEmail = "stay@focusloft.example",
        openingHours = OpeningHours(),
        socials = SocialLinks(instagram = "@focusloft", website = "https://focusloft.example"),
        amenities = listOf("Wi-Fi", "Power outlets", "Air-con", "Meeting rooms", "Printer", "Kitchenette"),
        wifi = true,
        powerOutlets = "Dedicated outlet and USB-C at every hot desk",
        airConditioning = true,
        seatingCapacity = 48,
        noiseLevel = NoiseLevel.MODERATE,
        reservationsAvailable = true,
        studyRules = "Day pass required. Phone booths for calls. No overnight storage.",
        studyAreas = listOf(
            StudyArea("area_c1", "Hot desks", "Open coworking", listOf(TableType("t_c1_1", 1, 30, 60.0))),
            StudyArea("area_c2", "Phone booths", "Private calls", listOf(TableType("t_c2_1", 1, 4, 50.0))),
            StudyArea("area_c3", "Huddle room", "Meeting room with screen", listOf(TableType("t_c3_4", 4, 1, 180.0)))
        ),
        status = PlaceStatus.APPROVED,
        neighborhood = "Lagao / KCC area",
        latitude = 6.1205, longitude = 125.1868
    )
    val pending = StudyPlace(
        id = StudyHubRepository.PLACE_PENDING,
        name = "Night Owl Study Cafe",
        type = "Coffee Shop",
        logoEmoji = "🦉",
        photos = listOf("🦉", "🌙"),
        description = "24-hour study cafe application awaiting Super Admin review.",
        address = "3 Laurel Ave, Dadiangas East, General Santos City",
        contactPhone = "0919 444 0004",
        contactEmail = "owl@nightowl.example",
        openingHours = OpeningHours(
            monday = "Open 24 hours",
            tuesday = "Open 24 hours",
            wednesday = "Open 24 hours",
            thursday = "Open 24 hours",
            friday = "Open 24 hours",
            saturday = "Open 24 hours",
            sunday = "Open 24 hours"
        ),
        socials = SocialLinks(),
        amenities = listOf("Wi-Fi", "Air-con"),
        wifi = true,
        powerOutlets = "To be listed after approval",
        airConditioning = true,
        seatingCapacity = 28,
        noiseLevel = NoiseLevel.MODERATE,
        reservationsAvailable = false,
        studyRules = "Draft rules.",
        studyAreas = listOf(StudyArea("area_p1", "Main cafe", "Open seating", listOf(TableType("t_p1_4", 4, 7, 80.0)))),
        status = PlaceStatus.PENDING,
        neighborhood = "Downtown / Laurel Ave",
        latitude = 6.1149, longitude = 125.1760
    )

    val users = listOf(
        UserAccount("user_super", "KaTuon Ta Super Admin", "superadmin@katuonta.app", "admin123", UserRole.SUPER_ADMIN),
        UserAccount("user_coffee_a", "Bean & Quiet Admin", "coffeea@katuonta.app", "shop123", UserRole.SHOP_ADMIN, StudyHubRepository.PLACE_COFFEE_A),
        UserAccount("user_coffee_b", "Campus Brew Admin", "coffeeb@katuonta.app", "shop123", UserRole.SHOP_ADMIN, StudyHubRepository.PLACE_COFFEE_B),
        UserAccount("user_library", "Library Admin", "library@katuonta.app", "shop123", UserRole.SHOP_ADMIN, StudyHubRepository.PLACE_LIBRARY),
        UserAccount("user_cowork", "Focus Loft Admin", "cowork@katuonta.app", "shop123", UserRole.SHOP_ADMIN, StudyHubRepository.PLACE_COWORK),
        UserAccount("user_owl", "Night Owl Owner", "owl@nightowl.example", "shop123", UserRole.SHOP_ADMIN, StudyHubRepository.PLACE_PENDING),
        UserAccount("user_student", "Alex Rivera", "student@katuonta.app", "student123", UserRole.STUDENT),
        UserAccount("user_student_2", "Mia Santos", "mia@katuonta.app", "student123", UserRole.STUDENT)
    )

    val menu = listOf(
        MenuItem("m1", StudyHubRepository.PLACE_COFFEE_A, "Americano", "Double shot, hot or iced", 95.0, "☕", true, "Drinks"),
        MenuItem("m2", StudyHubRepository.PLACE_COFFEE_A, "Matcha latte", "Ceremonial grade", 140.0, "🍵", true, "Drinks"),
        MenuItem("m3", StudyHubRepository.PLACE_COFFEE_A, "Banana bread", "Walnut slice", 85.0, "🍞", true, "Food"),
        MenuItem("m4", StudyHubRepository.PLACE_COFFEE_B, "Iced latte", "Student size", 79.0, "🧊", true, "Drinks"),
        MenuItem("m5", StudyHubRepository.PLACE_COFFEE_B, "Tuna panini", "Toasted on request", 120.0, "🥪", true, "Food"),
        MenuItem("m6", StudyHubRepository.PLACE_COFFEE_B, "Halo-halo frappe", "Seasonal", 99.0, "🍧", false, "Drinks"),
        MenuItem("m7", StudyHubRepository.PLACE_LIBRARY, "Lobby drip coffee", "From the cafe kiosk", 60.0, "☕", true, "Drinks"),
        MenuItem("m8", StudyHubRepository.PLACE_COWORK, "Filter coffee", "Included with day pass", 0.0, "☕", true, "Drinks"),
        MenuItem("m9", StudyHubRepository.PLACE_COWORK, "Day pass", "8 hours + Wi-Fi", 350.0, "🎟️", true, "Access")
    )

    val promos = listOf(
        Promotion("p1", StudyHubRepository.PLACE_COFFEE_A, "Student hours", "10% off drinks 1–5 PM with school ID", true, true),
        Promotion("p2", StudyHubRepository.PLACE_COFFEE_B, "Thesis Thursdays", "Buy 1 frappe, get 1 pastry 50% off", true, true),
        Promotion("p3", StudyHubRepository.PLACE_COWORK, "Exam week", "Day pass ₱299 for students this month", true, true)
    )

    val reservations = listOf(
        seedReservation("r1", coffeeA, "user_student", "Alex Rivera", "t_a1_1", "2026-10-07", 14, 3, 1, "Need an outlet seat", ReservationStatus.PENDING),
        // Demo: accepted but not yet paid, so the student can try checkout and cancellation.
        seedReservation("r6", coffeeA, "user_student", "Alex Rivera", "t_a3_2", "2026-10-12", 10, 2, 2, "Study date with a classmate", ReservationStatus.ACCEPTED),
        seedReservation("r2", library, "user_student_2", "Mia Santos", "t_l2_8", "2026-10-08", 10, 2, 5, "OS report", ReservationStatus.ACCEPTED),
        // Demo: the 8-seat group table is taken 1–4 PM on Oct 8, so bigger parties must pick another time.
        seedReservation("r3", coffeeA, "user_student_2", "Mia Santos", "t_a2_8", "2026-10-08", 13, 3, 7, "Thesis defense prep", ReservationStatus.ACCEPTED)
    ) +
        // Demo: every Quiet wall desk is booked 2–5 PM on Oct 9; the rest of the day is open.
        (1..8).map { seedReservation("r_q1_$it", coffeeA, "user_student_2", "Mia Santos", "t_a1_1", "2026-10-09", 14, 3, 1, "Review class", ReservationStatus.ACCEPTED) } +
        (1..2).map { seedReservation("r_q2_$it", coffeeA, "user_student_2", "Mia Santos", "t_a1_2", "2026-10-09", 14, 3, 2, "Review class", ReservationStatus.ACCEPTED) } +
        // Demo: every Group table is booked all day on Oct 10, so the day shows "Full".
        listOf("t_a2_4", "t_a2_4", "t_a2_8").mapIndexed { i, table ->
            seedReservation("r_g_$i", coffeeA, "user_student_2", "Mia Santos", table, "2026-10-10",
                BookingHours.OPEN, BookingHours.CLOSE - BookingHours.OPEN, 4, "All-day study group", ReservationStatus.ACCEPTED)
        }

    val reviews = listOf(
        Review("v1", StudyHubRepository.PLACE_COFFEE_A, "user_student", "Alex Rivera", 5, "Perfect quiet corner. Wi-Fi held through my exam review."),
        Review("v2", StudyHubRepository.PLACE_COFFEE_B, "user_student_2", "Mia Santos", 4, "Great prices, a bit noisy after 4 PM.", "Thanks Mia — we added extra study tables upstairs!"),
        Review("v3", StudyHubRepository.PLACE_LIBRARY, "user_student", "Alex Rivera", 5, "Group room booking was smooth.")
    )

    val reports = listOf(
        ContentReport("rpt1", "Mia Santos", "Review", "v2", "Checking spam — looks genuine", resolved = false)
    )

    val payments = listOf(
        Payment("pay1", "r2", reservations.first { it.id == "r2" }.totalPrice, "GCash", "SUCCESS", "TRX-12345678", "Oct 5, 2026 3:12 PM")
    )

    return StudyHubState(
        users = users,
        places = listOf(coffeeA, coffeeB, library, cowork, pending),
        menu = menu,
        promotions = promos,
        reservations = reservations,
        reviews = reviews,
        reports = reports,
        payments = payments
    )
}
