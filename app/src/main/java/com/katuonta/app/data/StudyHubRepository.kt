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
class StudyHubRepository(
    private val now: () -> Long = System::currentTimeMillis,
    /** Previously saved data; a fresh demo seed is used when null. */
    initial: StudyHubState? = null
) {

    private val _state = MutableStateFlow(initial ?: demoSeed())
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

    /**
     * A study hub owner applies to list their place. Everything is checked here (the form checks too); the place
     * starts PENDING and only goes live once a Super Admin approves it. Returns the owner's Shop Admin account.
     */
    fun registerStudyPlace(application: OwnerApplication): Result<UserAccount> {
        application.problems(_state.value.users.map { it.email }).firstOrNull()?.let { return Result.failure(IllegalArgumentException(it.second)) }
        checkNewName(application.ownerName)?.let { return Result.failure(IllegalArgumentException(it)) }
        placeNameTaken(application.placeName)?.let { return Result.failure(IllegalArgumentException(it)) }
        val email = EmailRules.normalize(application.email)
        val placeId = newId("place")
        val place = StudyPlace(
            id = placeId,
            name = application.placeName.trim().replace(Regex("\\s+"), " "),
            type = application.type.trim().ifBlank { "Study Place" },
            logoEmoji = "📍",
            photos = listOf("🪑", "📚", "☕"),
            description = "Welcome to ${application.placeName.trim()}! More details coming soon.",
            address = application.address.trim(),
            contactPhone = application.mobile,
            contactEmail = email,
            openingHours = OpeningHours(),
            schedule = WeeklySchedule(),
            registration = Registration(
                ownerName = cleanName(application.ownerName),
                ownerEmail = email,
                ownerMobile = application.mobile,
                permitNumber = application.permitNumber.trim().uppercase(),
                permitPhoto = application.permitPhoto,
                submittedAt = BookingDates.stamp(now())
            ),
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
            neighborhood = application.neighborhood.trim().ifBlank { "To be confirmed" },
            latitude = application.latitude,
            longitude = application.longitude
        )
        val admin = UserAccount(
            id = newId("user"),
            name = cleanName(application.ownerName),
            email = email,
            password = application.password,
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
        val existing = placeById(updated.id) ?: throw IllegalArgumentException("Study place not found.")
        // Approval status and the registration record belong to the Super Admin's review, not the shop.
        val cleaned = updated.copy(
            name = updated.name.trim().replace(Regex("\\s+"), " "),
            status = existing.status,
            registration = existing.registration
        )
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

    /**
     * Shop moves a booking along: pending → approved/rejected, approved → completed/cancelled.
     * Rejecting or cancelling refunds everything (never the student's fault) and records [note] as the reason.
     * Completing needs the booking fully paid.
     */
    fun updateReservationStatus(actor: UserAccount, reservationId: String, status: ReservationStatus, note: String = "") {
        val reservation = _state.value.reservations.find { it.id == reservationId }
            ?: throw IllegalArgumentException("Reservation not found.")
        AccessControl.requireShopScope(actor, reservation.studyPlaceId)
        val allowed = when (reservation.status) {
            ReservationStatus.PENDING -> setOf(ReservationStatus.ACCEPTED, ReservationStatus.REJECTED)
            ReservationStatus.ACCEPTED -> setOf(ReservationStatus.COMPLETED, ReservationStatus.CANCELLED)
            else -> emptySet()
        }
        if (status !in allowed) {
            throw IllegalArgumentException("This booking is already ${reservation.status.name.lowercase()}.")
        }
        val balance = _state.value.payments.balanceFor(reservation)
        if (status == ReservationStatus.COMPLETED && balance > 0.0) {
            throw IllegalArgumentException("Collect the ${peso(balance)} balance before completing this booking.")
        }
        val reason = note.trim()
        val refunded = if (status == ReservationStatus.CANCELLED || status == ReservationStatus.REJECTED) {
            refund(reservationId) { paid -> paid }
        } else 0.0
        val event = when (status) {
            ReservationStatus.ACCEPTED -> "Approved by the shop"
            ReservationStatus.REJECTED -> "Rejected by the shop" + reason.ifNotBlank { ": $it" }
            ReservationStatus.CANCELLED -> "Cancelled by the shop" + reason.ifNotBlank { ": $it" }
            ReservationStatus.COMPLETED -> "Marked completed"
            ReservationStatus.PENDING -> "Back to pending"
        } + if (refunded > 0) " · ${peso(refunded)} refunded" else ""
        updateReservation(reservationId, event) { it.copy(status = status, statusNote = if (reason.isNotBlank()) reason else it.statusNote) }
    }

    /** Shop records the remaining balance as paid in cash at the counter (after a downpayment, or nothing paid). */
    fun recordCounterPayment(actor: UserAccount, reservationId: String): Result<Payment> =
        collectPayment(actor, reservationId, COUNTER_CASH)

    /**
     * Shop takes the whole remaining balance at the counter in cash, GCash or Maya — for walk-ins at checkout,
     * or a reservation's balance and anything added to its bill.
     */
    fun collectPayment(actor: UserAccount, reservationId: String, method: String): Result<Payment> {
        val reservation = _state.value.reservations.find { it.id == reservationId }
            ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, reservation.studyPlaceId)
        if (reservation.status != ReservationStatus.ACCEPTED) {
            return Result.failure(IllegalArgumentException("Only approved bookings take payments."))
        }
        if (method !in COUNTER_METHODS) return Result.failure(IllegalArgumentException("Choose cash, GCash or Maya."))
        val payments = _state.value.payments
        val balance = payments.balanceFor(reservation)
        if (balance <= 0.0) return Result.failure(IllegalArgumentException("This booking is already fully paid."))
        val payment = Payment(
            id = newId("pay"),
            reservationId = reservationId,
            amount = balance,
            paymentMethod = if (method == COUNTER_CASH) "Cash at the counter" else "$method at the counter",
            status = "SUCCESS",
            transactionRef = "${if (method == COUNTER_CASH) "CASH" else "POS"}-${now()}",
            paidAt = BookingDates.stamp(now()),
            kind = if (payments.paidFor(reservationId) > 0.0) PaymentKind.BALANCE else PaymentKind.FULL
        )
        _state.update { it.copy(payments = it.payments + payment) }
        updateReservation(reservationId, "${PaymentKind.label(payment.kind)} of ${peso(balance)} paid by ${if (method == COUNTER_CASH) "cash" else method} at the counter") { it }
        return Result.success(payment)
    }

    /** Today's date and the current hour by this repository's clock. */
    private fun todayAndHour(): Pair<String, Int> {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now() }
        return BookingDates.format(BookingDates.todayUtcMillis(cal)) to cal.get(java.util.Calendar.HOUR_OF_DAY)
    }

    /**
     * A customer without a booking sits down now. Holds a free table from the current hour for [hours]
     * (so online bookings can't take it) and opens their bill.
     */
    fun checkInWalkIn(
        actor: UserAccount,
        placeId: String,
        customerName: String,
        partySize: Int,
        areaName: String,
        tableTypeId: String,
        hours: Int
    ): Result<Reservation> {
        AccessControl.requireShopScope(actor, placeId)
        val place = placeById(placeId) ?: return Result.failure(IllegalArgumentException("Study place not found."))
        val area = place.studyAreas.find { it.name == areaName } ?: return Result.failure(IllegalArgumentException("Pick a study area."))
        val table = area.tables.find { it.id == tableTypeId } ?: return Result.failure(IllegalArgumentException("Pick a table."))
        if (partySize < 1) return Result.failure(IllegalArgumentException("Party size must be at least 1."))
        if (partySize > table.seats) return Result.failure(IllegalArgumentException("A ${table.label} fits up to ${table.seats}."))
        if (hours < 1) return Result.failure(IllegalArgumentException("Stay at least 1 hour."))
        val (today, hour) = todayAndHour()
        val open = place.weekly.hoursOn(today) ?: return Result.failure(IllegalArgumentException("${place.name} is closed today."))
        if (hour !in open.openHour until open.closeHour) {
            return Result.failure(IllegalArgumentException("You're outside today's hours (${open.label})."))
        }
        if (hour + hours > open.closeHour) {
            return Result.failure(IllegalArgumentException("The stay must end by ${BookingHours.hourLabel(open.closeHour)}."))
        }
        if (_state.value.reservations.tablesLeftFor(placeId, table, today, hour, hours) == 0) {
            return Result.failure(IllegalArgumentException("No ${table.label}s are free for that long right now."))
        }
        val reservation = Reservation(
            id = newId("walk"),
            studyPlaceId = placeId,
            studentId = "",
            studentName = customerName.trim().ifBlank { "Walk-in guest" },
            areaName = areaName,
            date = today,
            timeSlot = BookingHours.rangeLabel(hour, hours),
            partySize = partySize,
            notes = "",
            status = ReservationStatus.ACCEPTED,
            startHour = hour,
            durationHours = hours,
            tableTypeId = table.id,
            tableSeats = table.seats,
            totalPrice = table.priceFor(hours),
            history = listOf(ReservationEvent("Walk-in checked in at the counter", BookingDates.stamp(now()))),
            walkIn = true,
            checkedInAt = now()
        )
        _state.update { it.copy(reservations = it.reservations + reservation) }
        return Result.success(reservation)
    }

    /** A student with an approved booking for today arrives. */
    fun checkIn(actor: UserAccount, reservationId: String): Result<Unit> {
        val rsv = _state.value.reservations.find { it.id == reservationId } ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, rsv.studyPlaceId)
        if (rsv.status != ReservationStatus.ACCEPTED) return Result.failure(IllegalArgumentException("Only approved bookings can check in."))
        if (rsv.checkedInAt != null) return Result.failure(IllegalArgumentException("Already checked in."))
        if (rsv.date != todayAndHour().first) return Result.failure(IllegalArgumentException("This booking is for ${BookingDates.display(rsv.date)}."))
        updateReservation(reservationId, "Checked in") { it.copy(checkedInAt = now()) }
        return Result.success(Unit)
    }

    /** Adds [hours] to a stay in progress, if the same table is still free and the place is still open. */
    fun extendStay(actor: UserAccount, reservationId: String, hours: Int = 1): Result<Unit> {
        val rsv = _state.value.reservations.find { it.id == reservationId } ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, rsv.studyPlaceId)
        if (!rsv.isCheckedIn) return Result.failure(IllegalArgumentException("Check the customer in first."))
        val place = placeById(rsv.studyPlaceId) ?: return Result.failure(IllegalArgumentException("Study place not found."))
        val table = place.studyAreas.flatMap { it.tables }.find { it.id == rsv.tableTypeId }
            ?: return Result.failure(IllegalArgumentException("That table no longer exists."))
        val end = rsv.startHour + rsv.durationHours
        val close = place.weekly.hoursOn(rsv.date)?.closeHour ?: end
        if (end + hours > close) return Result.failure(IllegalArgumentException("Can't extend past closing (${BookingHours.hourLabel(close)})."))
        if (_state.value.reservations.tablesLeftFor(place.id, table, rsv.date, end, hours) == 0) {
            return Result.failure(IllegalArgumentException("The table is booked from ${BookingHours.hourLabel(end)}."))
        }
        val newHours = rsv.durationHours + hours
        updateReservation(reservationId, "Extended by $hours hr · now until ${BookingHours.hourLabel(rsv.startHour + newHours)}") {
            it.copy(
                durationHours = newHours,
                timeSlot = BookingHours.rangeLabel(it.startHour, newHours),
                totalPrice = it.totalPrice + table.priceFor(hours)
            )
        }
        return Result.success(Unit)
    }

    /** Adds food, a drink or a service to an open bill; the same item again just raises the quantity. */
    fun addBillItem(actor: UserAccount, reservationId: String, name: String, unitPrice: Double, qty: Int = 1, kind: String = "OTHER"): Result<Unit> {
        val rsv = _state.value.reservations.find { it.id == reservationId } ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, rsv.studyPlaceId)
        if (!rsv.isCheckedIn) return Result.failure(IllegalArgumentException("Check the customer in first."))
        if (name.isBlank() || qty < 1 || unitPrice < 0.0) return Result.failure(IllegalArgumentException("Enter an item, a price and a quantity."))
        updateReservation(reservationId, "Added ${qty}× ${name.trim()} (${peso(unitPrice * qty)})") { r ->
            val same = r.extras.find { it.name == name.trim() && it.unitPrice == unitPrice }
            r.copy(extras = if (same != null) r.extras.map { if (it.id == same.id) it.copy(qty = it.qty + qty) else it }
                else r.extras + BillItem(newId("item"), name.trim(), unitPrice, qty, kind))
        }
        return Result.success(Unit)
    }

    fun removeBillItem(actor: UserAccount, reservationId: String, itemId: String): Result<Unit> {
        val rsv = _state.value.reservations.find { it.id == reservationId } ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, rsv.studyPlaceId)
        if (!rsv.isCheckedIn) return Result.failure(IllegalArgumentException("This bill is already closed."))
        val item = rsv.extras.find { it.id == itemId } ?: return Result.failure(IllegalArgumentException("Item not found."))
        updateReservation(reservationId, "Removed ${item.name}") { r -> r.copy(extras = r.extras.filterNot { it.id == itemId }) }
        return Result.success(Unit)
    }

    /** Closes the bill: needs everything paid, then frees the table and completes the booking. */
    fun checkOut(actor: UserAccount, reservationId: String): Result<Unit> {
        val rsv = _state.value.reservations.find { it.id == reservationId } ?: return Result.failure(IllegalArgumentException("Reservation not found."))
        AccessControl.requireShopScope(actor, rsv.studyPlaceId)
        if (!rsv.isCheckedIn) return Result.failure(IllegalArgumentException("This customer isn't checked in."))
        val balance = _state.value.payments.balanceFor(rsv)
        if (balance > 0.0) return Result.failure(IllegalArgumentException("Collect the ${peso(balance)} balance first."))
        updateReservation(reservationId, "Checked out · ${peso(rsv.billTotal)} billed") {
            it.copy(status = ReservationStatus.COMPLETED, checkedOutAt = now())
        }
        return Result.success(Unit)
    }

    private fun updateReservation(reservationId: String, event: String, change: (Reservation) -> Reservation) {
        val entry = ReservationEvent(event, BookingDates.stamp(now()))
        _state.update { current ->
            current.copy(reservations = current.reservations.map {
                if (it.id == reservationId) change(it).let { r -> r.copy(history = r.history + entry) } else it
            })
        }
    }

    private inline fun String.ifNotBlank(text: (String) -> String) = if (isNotBlank()) text(this) else ""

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
        val refunded = refund(reservationId) { paid -> CancellationPolicy.studentRefund(paid, msUntilStart) }
        updateReservation(reservationId, "Cancelled by you" + if (refunded > 0) " · ${peso(refunded)} refunded" else "") {
            it.copy(status = ReservationStatus.CANCELLED)
        }
        return Result.success(refunded)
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

    /**
     * Refunds [amountFor] of everything paid for [reservationId] (downpayment and balance alike), newest payment
     * first, and returns the total refunded.
     */
    private fun refund(reservationId: String, amountFor: (Double) -> Double): Double {
        val paid = _state.value.payments.filter { it.reservationId == reservationId && it.status == "SUCCESS" }
        val total = paid.sumOf { it.amount }
        if (total <= 0.0) return 0.0
        var left = amountFor(total).coerceIn(0.0, total)
        val refunded = left
        val stamp = BookingDates.stamp(now())
        val updates = paid.reversed().associate { payment ->
            val back = minOf(left, payment.amount)
            left -= back
            payment.id to when {
                back <= 0.0 -> payment // kept by the shop under the late-cancellation rule
                else -> payment.copy(
                    status = if (back >= payment.amount) "REFUNDED" else "PARTIALLY_REFUNDED",
                    refundAmount = back,
                    refundedAt = stamp
                )
            }
        }
        _state.update { current -> current.copy(payments = current.payments.map { updates[it.id] ?: it }) }
        return refunded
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
        // Bookings must fit the place's own hours for that day.
        val dayHours = place.weekly.hoursOn(date)
            ?: return Result.failure(IllegalArgumentException(
                place.weekly.closureOn(date)?.let { c -> "${place.name} is closed on ${BookingDates.display(date)}" + if (c.note.isNotBlank()) " (${c.note})." else "." }
                    ?: "${place.name} is closed on ${BookingDates.weekday(date)}s."
            ))
        if (startHour !in dayHours.openHour until dayHours.closeHour) {
            return Result.failure(IllegalArgumentException("Pick a start time between ${BookingHours.hourLabel(dayHours.openHour)} and ${BookingHours.hourLabel(dayHours.closeHour - 1)}."))
        }
        if (hours < 1 || startHour + hours > dayHours.closeHour) {
            return Result.failure(IllegalArgumentException("Bookings must end by ${BookingHours.hourLabel(dayHours.closeHour)}."))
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
            totalPrice = table.priceFor(hours),
            history = listOf(ReservationEvent("Booking requested", BookingDates.stamp(now())))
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
            return Result.failure(IllegalArgumentException("Only approved reservations can be paid."))
        }
        if (reservation.totalPrice <= 0.0) {
            return Result.failure(IllegalArgumentException("This reservation is free — no payment needed."))
        }
        val payments = _state.value.payments
        val paid = payments.paidFor(reservationId)
        val balance = payments.balanceFor(reservation)
        if (balance <= 0.0) {
            return Result.failure(IllegalArgumentException("This reservation is already paid."))
        }
        if (PaymentMethod.entries.none { paymentMethod.startsWith(it.label) }) {
            return Result.failure(IllegalArgumentException("Choose GCash or Maya."))
        }
        // First payment: everything, or the downpayment. After a downpayment: exactly the balance.
        val downpayment = PaymentPolicy.downpayment(reservation.totalPrice)
        val kind = when {
            paid > 0.0 && amount == balance -> PaymentKind.BALANCE
            paid <= 0.0 && amount == reservation.totalPrice -> PaymentKind.FULL
            paid <= 0.0 && amount == downpayment -> PaymentKind.DOWNPAYMENT
            paid > 0.0 -> return Result.failure(IllegalArgumentException("The remaining balance is ${peso(balance)}."))
            else -> return Result.failure(IllegalArgumentException(
                "Pay ${peso(reservation.totalPrice)} in full or a ${peso(downpayment)} downpayment."
            ))
        }

        val payment = Payment(
            id = newId("pay"),
            reservationId = reservationId,
            amount = amount,
            paymentMethod = paymentMethod,
            status = "SUCCESS",
            transactionRef = "TRX-${now()}",
            paidAt = BookingDates.stamp(now()),
            kind = kind
        )
        _state.update { it.copy(payments = it.payments + payment) }
        updateReservation(reservationId, "${PaymentKind.label(kind)} of ${peso(amount)} paid via ${paymentMethod.substringBefore(" ·")}") { it }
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

    /**
     * Super Admin decision on a listing. Rejecting needs a [note] the owner will see; approving a new
     * application records when it was reviewed.
     */
    fun setPlaceStatus(actor: UserAccount, placeId: String, status: PlaceStatus, note: String = "") {
        AccessControl.requireSuperAdmin(actor)
        require(status != PlaceStatus.REJECTED || note.isNotBlank()) { "Give the owner a reason for rejecting." }
        val stamp = BookingDates.stamp(now())
        mutatePlace(placeId) { place ->
            place.copy(
                status = status,
                registration = place.registration?.let { r ->
                    if (status == PlaceStatus.APPROVED || status == PlaceStatus.REJECTED) {
                        r.copy(reviewedAt = stamp, reviewNote = if (status == PlaceStatus.REJECTED) note.trim() else "")
                    } else r
                }
            )
        }
    }

    /** The owner fixes a rejected application (permit details) and sends it back for review. */
    fun resubmitRegistration(actor: UserAccount, placeId: String, permitNumber: String, permitPhoto: String?): Result<Unit> {
        AccessControl.requireShopScope(actor, placeId)
        val place = placeById(placeId) ?: return Result.failure(IllegalArgumentException("Study place not found."))
        val registration = place.registration ?: return Result.failure(IllegalArgumentException("There's no application to resubmit."))
        if (place.status != PlaceStatus.REJECTED) return Result.failure(IllegalArgumentException("Only rejected applications can be resubmitted."))
        OwnerApplication.permitProblem(permitNumber)?.let { return Result.failure(IllegalArgumentException(it)) }
        if (permitPhoto == null) return Result.failure(IllegalArgumentException("Add a photo of your business permit."))
        mutatePlace(placeId) {
            it.copy(
                status = PlaceStatus.PENDING,
                registration = registration.copy(
                    permitNumber = permitNumber.trim().uppercase(),
                    permitPhoto = permitPhoto,
                    submittedAt = BookingDates.stamp(now()),
                    reviewedAt = "",
                    reviewNote = "",
                    resubmissions = registration.resubmissions + 1
                )
            )
        }
        return Result.success(Unit)
    }

    /** Adds or edits one of the place's services. */
    fun upsertService(actor: UserAccount, placeId: String, service: PlaceService) {
        AccessControl.requireShopScope(actor, placeId)
        require(service.name.isNotBlank()) { "Give the service a name." }
        require(service.price >= 0.0) { "Price can't be negative." }
        val clean = service.copy(id = service.id.ifBlank { newId("svc") }, name = service.name.trim(), description = service.description.trim())
        mutatePlace(placeId) { place ->
            val exists = place.services.any { it.id == clean.id }
            place.copy(services = if (exists) place.services.map { if (it.id == clean.id) clean else it } else place.services + clean)
        }
    }

    fun deleteService(actor: UserAccount, placeId: String, serviceId: String) {
        AccessControl.requireShopScope(actor, placeId)
        mutatePlace(placeId) { place -> place.copy(services = place.services.filterNot { it.id == serviceId }) }
    }

    /** Saves the weekly hours and closures; booking hours follow them from now on. */
    fun updateSchedule(actor: UserAccount, placeId: String, schedule: WeeklySchedule) {
        AccessControl.requireShopScope(actor, placeId)
        schedule.problem()?.let { throw IllegalArgumentException(it) }
        val sorted = schedule.copy(closures = schedule.closures.distinctBy { it.date }.sortedBy { it.date })
        mutatePlace(placeId) { it.copy(schedule = sorted, openingHours = sorted.toLegacy()) }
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
        /** Payment methods the shop can take at the counter. */
        const val COUNTER_CASH = "Cash"
        val COUNTER_METHODS = listOf(COUNTER_CASH, "GCash", "Maya")

        fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"
    }
}

