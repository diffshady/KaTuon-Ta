package com.katuonta.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.katuonta.app.StudyHubApplication
import com.katuonta.app.data.ContentReport
import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.OwnerApplication
import com.katuonta.app.data.PlaceService
import com.katuonta.app.data.WeeklySchedule
import com.katuonta.app.data.Promotion
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.Review
import com.katuonta.app.data.auth.AuthService
import com.katuonta.app.data.auth.ProfileNotFoundException
import com.katuonta.app.data.auth.SignedIn
import com.katuonta.app.data.auth.UserProfile
import com.katuonta.app.data.StudyArea
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.TableType
import com.katuonta.app.data.peso
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StudyHubViewModel(application: Application) : AndroidViewModel(application) {
    val repository: StudyHubRepository = (application as StudyHubApplication).repository
    private val auth: AuthService = (application as StudyHubApplication).authService
    private val cloud = (application as StudyHubApplication).cloud

    val hubState = repository.state

    /** The signed-in user's Firebase profile (carries the temp-password flag); null when signed out. */
    private var profile: UserProfile? = null

    private val _emailVerified = MutableStateFlow(true)
    val emailVerified: StateFlow<Boolean> = _emailVerified.asStateFlow()

    /** Ignores taps on a button while its network call is still running. */
    private var working = false

    private val _sessionUser = MutableStateFlow<UserAccount?>(null)
    val sessionUser: StateFlow<UserAccount?> = _sessionUser.asStateFlow()

    private val _screen = MutableStateFlow<Screen>(Screen.Welcome)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val backStack = ArrayDeque<Screen>()

    private val _canGoBack = MutableStateFlow(false)

    /** True when there is an earlier screen to return to; the system Back button then goes there instead of leaving the app. */
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private fun trackBack() {
        _canGoBack.value = backStack.isNotEmpty()
    }

    init {
        viewModelScope.launch { runCatching { auth.restoreSession() }.getOrNull()?.let(::enter) }
        // A refused upload or read shows on screen, so a sharing problem is never silent.
        viewModelScope.launch { com.katuonta.app.data.cloud.CloudStatus.problems.collect { _message.value = it } }
    }

    fun goTo(screen: Screen) {
        backStack.addLast(_screen.value)
        trackBack()
        _screen.value = screen
    }

    fun back() {
        val previous = backStack.removeLastOrNull()
        trackBack()
        _screen.value = previous ?: homeFor(_sessionUser.value) ?: Screen.Welcome
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun login(email: String, password: String) {
        launchOnce {
            auth.signIn(email, password)
                .onSuccess(::enter)
                .onFailure { showError(it) }
        }
    }

    fun registerStudent(name: String, email: String, password: String) {
        if (password.length < 6) {
            _message.value = "Password must be at least 6 characters."
            return
        }
        repository.signupProblem(name, email)?.let { _message.value = it; return }
        launchOnce {
            auth.registerStudent(name, email, password)
                .onSuccess {
                    enter(it)
                    _message.value = "Account created. We emailed you a link to verify your email."
                }
                .onFailure { showError(it) }
        }
    }

    fun registerShop(application: OwnerApplication) {
        repository.ownerApplicationProblem(application)?.let { _message.value = it; return }
        val placeId = StudyHubRepository.newId("place")
        launchOnce {
            auth.registerOwner(application.ownerName, application.email, application.password, placeId)
                .onSuccess { signedIn ->
                    repository.registerStudyPlace(application, ownerId = signedIn.profile.uid, placeId = placeId)
                        .onSuccess {
                            enter(signedIn)
                            _message.value = "Application submitted. Verify your email, then a Super Admin will review your permit before students can see your listing."
                        }
                        .onFailure { showError(it) }
                }
                .onFailure { showError(it) }
        }
    }

    fun forgotPassword(email: String) {
        if (email.isBlank()) {
            _message.value = "Enter your email."
            return
        }
        launchOnce {
            auth.forgotPassword(email)
                .onSuccess { _message.value = "If an account exists for that email, we sent a link to reset the password." }
                .onFailure { showError(it) }
        }
    }

    fun sendCode() {
        launchOnce {
            auth.requestOtp()
                .onSuccess { _message.value = "We emailed you a 6-digit code. It expires in 10 minutes." }
                .onFailure { showError(it) }
        }
    }

    fun resendVerification() {
        launchOnce {
            auth.resendVerification()
                .onSuccess { _message.value = "Verification email sent." }
                .onFailure { showError(it) }
        }
    }

    /** Called from the "I've verified" button. */
    fun refreshVerified() {
        launchOnce {
            _emailVerified.value = auth.refreshVerified()
            _message.value = if (_emailVerified.value) "Email verified. Thank you!" else "Not verified yet. Open the link in the email first."
        }
    }

    private fun launchOnce(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                working = false
            }
        }
    }

    private fun requireVerified(actor: UserAccount): Boolean {
        if (canBookOrPay(actor, _emailVerified.value)) return true
        _message.value = "Verify your email first. Open the link we emailed you, then tap \"I've verified\"."
        return false
    }

    fun resubmitRegistration(placeId: String, permitNumber: String, permitPhoto: String?) {
        val actor = requireActor() ?: return
        repository.resubmitRegistration(actor, placeId, permitNumber, permitPhoto)
            .onSuccess { _message.value = "Application resubmitted for review." }
            .onFailure { showError(it) }
    }

    fun saveService(placeId: String, service: PlaceService) {
        runCatching { repository.upsertService(requireActor() ?: return, placeId, service) }
            .onSuccess { _message.value = "Service saved." }
            .onFailure { showError(it) }
    }

    fun deleteService(placeId: String, serviceId: String) {
        runCatching { repository.deleteService(requireActor() ?: return, placeId, serviceId) }
            .onSuccess { _message.value = "Service removed." }
            .onFailure { showError(it) }
    }

    fun saveSchedule(placeId: String, schedule: WeeklySchedule) {
        runCatching { repository.updateSchedule(requireActor() ?: return, placeId, schedule) }
            .onSuccess { _message.value = "Schedule saved. Students can only book during these hours." }
            .onFailure { showError(it) }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String, code: String) {
        requireActor() ?: return
        if (newPassword != confirmPassword) {
            _message.value = "New passwords do not match."
            return
        }
        launchOnce {
            auth.changePassword(currentPassword, newPassword, code)
                .onSuccess { updated ->
                    profile = updated
                    _message.value = "Password changed successfully."
                    if (_screen.value == Screen.ForceChangePassword) {
                        backStack.clear()
                        trackBack()
                        _screen.value = homeFor(_sessionUser.value)
                    }
                }
                .onFailure { showError(it) }
        }
    }

    /** Recovers from a screen whose required state (user or bound place) is gone. */
    fun resetToHome(reason: String? = null) {
        backStack.clear()
        trackBack()
        _screen.value = homeFor(_sessionUser.value)
        if (reason != null) _message.value = reason
    }

    fun logout() {
        cloud.stop()
        auth.signOut()
        profile = null
        _emailVerified.value = true
        _sessionUser.value = null
        backStack.clear()
        trackBack()
        _screen.value = Screen.Welcome
    }

    fun requireActor(): UserAccount? {
        val user = _sessionUser.value
        if (user == null) {
            _message.value = "Please sign in."
            return null
        }
        val fresh = repository.userById(user.id)
        if (fresh == null || !fresh.enabled) {
            logout()
            _message.value = "This account is no longer active."
            return null
        }
        _sessionUser.value = fresh
        return fresh
    }

    fun boundPlaceId(): String? = requireActor()?.studyPlaceId

    fun savePlace(place: StudyPlace) {
        runCatching { repository.updatePlace(requireActor() ?: return, place) }
            .onSuccess { _message.value = "Study place updated. Students will see this immediately." }
            .onFailure { showError(it) }
    }

    fun addStudyArea(placeId: String, name: String, description: String, tables: List<TableType>) {
        runCatching { repository.addStudyArea(requireActor() ?: return, placeId, name, description, tables) }
            .onSuccess { _message.value = "Study area added." }
            .onFailure { showError(it) }
    }

    fun updateStudyArea(placeId: String, area: StudyArea) {
        runCatching { repository.updateStudyArea(requireActor() ?: return, placeId, area) }
            .onSuccess { _message.value = "Area updated." }
            .onFailure { showError(it) }
    }

    fun removeStudyArea(placeId: String, areaId: String) {
        runCatching { repository.removeStudyArea(requireActor() ?: return, placeId, areaId) }
            .onFailure { showError(it) }
    }

    fun saveMenuItem(item: MenuItem) {
        runCatching { repository.upsertMenuItem(requireActor() ?: return, item) }
            .onSuccess { _message.value = "Menu updated." }
            .onFailure { showError(it) }
    }

    fun deleteMenuItem(placeId: String, itemId: String) {
        runCatching { repository.deleteMenuItem(requireActor() ?: return, placeId, itemId) }
            .onSuccess { _message.value = "Product removed." }
            .onFailure { showError(it) }
    }

    fun savePromotion(promo: Promotion) {
        runCatching { repository.upsertPromotion(requireActor() ?: return, promo) }
            .onSuccess { _message.value = "Promotion saved." }
            .onFailure { showError(it) }
    }

    fun deletePromotion(placeId: String, promoId: String) {
        runCatching { repository.deletePromotion(requireActor() ?: return, placeId, promoId) }
            .onFailure { showError(it) }
    }

    fun setReservationStatus(id: String, status: ReservationStatus, note: String = "") {
        runCatching { repository.updateReservationStatus(requireActor() ?: return, id, status, note) }
            .onSuccess {
                _message.value = when (status) {
                    ReservationStatus.ACCEPTED -> "Booking approved. The student can now pay."
                    ReservationStatus.REJECTED -> "Booking rejected. Any payment was refunded."
                    ReservationStatus.CANCELLED -> "Booking cancelled. The student was refunded in full."
                    ReservationStatus.COMPLETED -> "Booking marked completed."
                    ReservationStatus.PENDING -> "Booking updated."
                }
            }
            .onFailure { showError(it) }
    }

    fun checkInWalkIn(placeId: String, name: String, party: Int, areaName: String, tableTypeId: String, hours: Int) {
        val actor = requireActor() ?: return
        repository.checkInWalkIn(actor, placeId, name, party, areaName, tableTypeId, hours)
            .onSuccess { _message.value = "${it.studentName} checked in · ${it.timeSlot}." }
            .onFailure { showError(it) }
    }

    fun checkIn(id: String) {
        val actor = requireActor() ?: return
        repository.checkIn(actor, id).onSuccess { _message.value = "Checked in." }.onFailure { showError(it) }
    }

    fun extendStay(id: String) {
        val actor = requireActor() ?: return
        repository.extendStay(actor, id).onSuccess { _message.value = "Extended by 1 hour." }.onFailure { showError(it) }
    }

    fun addBillItem(id: String, name: String, price: Double, qty: Int, kind: String) {
        val actor = requireActor() ?: return
        repository.addBillItem(actor, id, name, price, qty, kind).onFailure { showError(it) }
    }

    fun removeBillItem(id: String, itemId: String) {
        val actor = requireActor() ?: return
        repository.removeBillItem(actor, id, itemId).onFailure { showError(it) }
    }

    /** Takes whatever is still owed in [method] (if anything), then closes the bill. */
    fun settleAndCheckOut(id: String, method: String) {
        val actor = requireActor() ?: return
        val rsv = repository.state.value.reservations.find { it.id == id } ?: return
        val due = repository.state.value.payments.balanceFor(rsv)
        val paid = if (due > 0) repository.collectPayment(actor, id, method) else Result.success(null)
        paid.onFailure { showError(it); return }
        repository.checkOut(actor, id)
            .onSuccess { _message.value = if (due > 0) "${peso(due)} received. Checked out." else "Checked out." }
            .onFailure { showError(it) }
    }

    fun recordCounterPayment(id: String) {
        val actor = requireActor() ?: return
        repository.recordCounterPayment(actor, id)
            .onSuccess { _message.value = "${peso(it.amount)} cash payment recorded." }
            .onFailure { showError(it) }
    }

    fun replyToReview(reviewId: String, reply: String) {
        runCatching { repository.replyToReview(requireActor() ?: return, reviewId, reply) }
            .onSuccess { _message.value = "Reply posted." }
            .onFailure { showError(it) }
    }

    fun book(
        placeId: String,
        areaName: String,
        date: String,
        startHour: Int,
        hours: Int,
        partySize: Int,
        tableTypeId: String,
        notes: String
    ) {
        val actor = requireActor() ?: return
        if (!requireVerified(actor)) return
        repository.createReservation(actor, placeId, areaName, date, startHour, hours, partySize, tableTypeId, notes)
            .onSuccess { _message.value = "Reservation requested. Wait for the shop to accept it." }
            .onFailure { showError(it) }
    }

    fun payReservation(reservationId: String, amount: Double, paymentMethod: String, reference: String) {
        val actor = requireActor() ?: return
        if (!requireVerified(actor)) return
        // On success the payment screen switches to its "Booking confirmed" state, so no snackbar.
        repository.payReservation(actor, reservationId, amount, paymentMethod, reference)
            .onFailure { showError(it) }
    }

    fun confirmPayment(paymentId: String) {
        val actor = requireActor() ?: return
        repository.confirmPayment(actor, paymentId)
            .onSuccess { _message.value = "Payment confirmed. The student and shop were notified." }
            .onFailure { showError(it) }
    }

    fun rejectPayment(paymentId: String, reason: String) {
        val actor = requireActor() ?: return
        repository.rejectPayment(actor, paymentId, reason)
            .onSuccess { _message.value = "Payment rejected. The student was told why." }
            .onFailure { showError(it) }
    }

    fun savePlatformSettings(number: String, name: String, qr: String?, commissionPercent: Double) {
        val actor = requireActor() ?: return
        repository.updatePlatformSettings(actor, number, name, qr, commissionPercent)
            .onSuccess { _message.value = "Payment settings saved." }
            .onFailure { showError(it) }
    }

    fun recordPayout(placeId: String, amount: Double, note: String) {
        val actor = requireActor() ?: return
        repository.recordPayout(actor, placeId, amount, note)
            .onSuccess { _message.value = "Payout of ${peso(it.amount)} recorded." }
            .onFailure { showError(it) }
    }

    fun markNotificationsRead() {
        val actor = _sessionUser.value ?: return
        repository.markNotificationsRead(actor)
    }

    fun toggleFavorite(placeId: String) {
        val actor = requireActor() ?: return
        _message.value = if (repository.toggleFavorite(actor, placeId)) "Saved to favourites." else "Removed from favourites."
    }

    fun removeReservations(reservationIds: List<String>) {
        val actor = requireActor() ?: return
        repository.removeFromMyReservations(actor, reservationIds)
            .onSuccess { n -> _message.value = if (n == 1) "Booking removed." else "$n bookings removed." }
            .onFailure { showError(it) }
    }

    fun cancelReservation(reservationId: String) {
        val actor = requireActor() ?: return
        repository.cancelReservation(actor, reservationId)
            .onSuccess { refunded ->
                _message.value = if (refunded > 0) "Booking cancelled. ${peso(refunded)} will be refunded." else "Booking cancelled."
            }
            .onFailure { showError(it) }
    }

    fun editReview(reviewId: String, rating: Int, comment: String) {
        val actor = requireActor() ?: return
        repository.editReview(actor, reviewId, rating, comment)
            .onSuccess { _message.value = "Review updated." }
            .onFailure { showError(it) }
    }

    fun deleteReview(reviewId: String) {
        val actor = requireActor() ?: return
        repository.deleteReview(actor, reviewId)
            .onSuccess { _message.value = "Review deleted." }
            .onFailure { showError(it) }
    }

    fun review(placeId: String, rating: Int, comment: String) {
        val actor = requireActor() ?: return
        repository.addReview(actor, placeId, rating, comment)
            .onSuccess { _message.value = "Thanks for the feedback." }
            .onFailure { showError(it) }
    }

    fun report(targetType: String, targetId: String, reason: String) {
        val actor = requireActor() ?: return
        runCatching { repository.reportContent(actor, targetType, targetId, reason) }
            .onSuccess { _message.value = "Report sent to Super Admin." }
            .onFailure { showError(it) }
    }

    fun setPlaceStatus(placeId: String, status: PlaceStatus, note: String = "") {
        runCatching { repository.setPlaceStatus(requireActor() ?: return, placeId, status, note) }
            .onSuccess {
                _message.value = when (status) {
                    PlaceStatus.APPROVED -> "Listing approved. It's now visible to students."
                    PlaceStatus.REJECTED -> "Application rejected. The owner will see your reason."
                    PlaceStatus.DISABLED -> "Listing disabled."
                    PlaceStatus.PENDING -> "Listing set to pending."
                }
            }
            .onFailure { showError(it) }
    }

    fun setUserEnabled(userId: String, enabled: Boolean) {
        val actor = requireActor() ?: return
        val admin = profile ?: return
        launchOnce {
            // Block (or allow) sign-in itself first; only then change the local copy and say it worked.
            // Seeded demo users have no Firebase profile, so for them only the local copy changes.
            val remote = auth.setDisabled(admin, userId, !enabled)
            if (remote.isFailure && remote.exceptionOrNull() !is ProfileNotFoundException) {
                showError(remote.exceptionOrNull()!!)
                return@launchOnce
            }
            runCatching { repository.setUserEnabled(actor, userId, enabled) }
                .onSuccess { _message.value = if (enabled) "Account enabled." else "Account disabled." }
                .onFailure { showError(it) }
        }
    }

    fun createShopAdmin(name: String, email: String, placeId: String) {
        val admin = profile ?: return
        requireActor() ?: return
        repository.signupProblem(name, email)?.let { _message.value = it; return }
        launchOnce {
            auth.createShopAdmin(admin, name, email, placeId)
                .onSuccess { created ->
                    repository.adoptAccount(created)
                    _message.value = "Shop Admin created. A temporary password was emailed to ${created.email}."
                }
                .onFailure { showError(it) }
        }
    }

    fun resolveReport(report: ContentReport) {
        runCatching { repository.resolveReport(requireActor() ?: return, report.id) }
            .onFailure { showError(it) }
    }

    fun removePlace(placeId: String) {
        runCatching { repository.removePlace(requireActor() ?: return, placeId) }
            .onSuccess { _message.value = "Listing removed from the student directory." }
            .onFailure { showError(it) }
    }

    fun averageRating(reviews: List<Review>): Double {
        if (reviews.isEmpty()) return 0.0
        return reviews.map { it.rating }.average()
    }

    private fun enter(signedIn: SignedIn) {
        profile = signedIn.profile
        _emailVerified.value = signedIn.emailVerified
        val account = repository.adoptAccount(signedIn.profile)
        _sessionUser.value = account
        cloud.start(account)
        backStack.clear()
        trackBack()
        _screen.value = nextScreenAfterSignIn(signedIn)
    }

    private fun homeFor(user: UserAccount?): Screen = when (user?.role) {
        UserRole.SUPER_ADMIN -> Screen.SuperDashboard
        UserRole.SHOP_ADMIN -> Screen.ShopDashboard
        UserRole.STUDENT -> Screen.StudentHome
        null -> Screen.Welcome
    }

    private fun showError(error: Throwable) {
        _message.value = when (error) {
            is ForbiddenActionException -> error.message
            else -> error.message ?: "Something went wrong."
        }
    }
}
