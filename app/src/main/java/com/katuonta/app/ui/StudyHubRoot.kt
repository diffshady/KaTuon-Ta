package com.katuonta.app.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.UserAccount
import com.katuonta.app.ui.auth.LoginScreen
import com.katuonta.app.ui.auth.RegisterScreen
import com.katuonta.app.ui.reports.ReportsScreen
import com.katuonta.app.ui.auth.ForceChangePasswordScreen
import com.katuonta.app.ui.auth.ForgotPasswordScreen
import com.katuonta.app.ui.auth.VerifyEmailBanner
import com.katuonta.app.ui.shop.ShopChangePasswordScreen
import com.katuonta.app.ui.shop.BillingActions
import com.katuonta.app.ui.shop.ShopBillingScreen
import com.katuonta.app.data.owedTo
import com.katuonta.app.ui.shop.ShopPaymentsScreen
import com.katuonta.app.ui.superadmin.SuperPaymentsScreen
import com.katuonta.app.ui.components.NotificationsScreen
import com.katuonta.app.ui.shop.ShopScheduleScreen
import com.katuonta.app.ui.shop.ShopServicesScreen
import com.katuonta.app.ui.shop.ShopDashboardScreen
import com.katuonta.app.ui.shop.ShopMenuScreen
import com.katuonta.app.ui.shop.ShopProfileScreen
import com.katuonta.app.ui.shop.ShopPromotionsScreen
import com.katuonta.app.ui.shop.ShopReservationsScreen
import com.katuonta.app.ui.shop.ShopReviewsScreen
import com.katuonta.app.ui.shop.ShopStudyInfoScreen
import com.katuonta.app.ui.student.DiscoverScreen
import com.katuonta.app.ui.student.PaymentScreen
import com.katuonta.app.ui.student.PlaceDetailScreen
import com.katuonta.app.ui.student.StudentReservationsScreen
import com.katuonta.app.ui.superadmin.SuperAccountsScreen
import com.katuonta.app.ui.superadmin.SuperDashboardScreen
import com.katuonta.app.ui.superadmin.SuperPlacesScreen
import com.katuonta.app.ui.superadmin.SuperReportsScreen

@Composable
fun StudyHubRoot(viewModel: StudyHubViewModel) {
    val screen by viewModel.screen.collectAsState()
    val sessionUser by viewModel.sessionUser.collectAsState()
    val currentUser = sessionUser
    val hub by viewModel.hubState.collectAsState()
    val message by viewModel.message.collectAsState()
    val emailVerified by viewModel.emailVerified.collectAsState()
    val canGoBack by viewModel.canGoBack.collectAsState()
    // The phone's own Back button does what the in-app arrow does, instead of leaving the app.
    androidx.activity.compose.BackHandler(enabled = canGoBack) { viewModel.back() }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        viewModel.consumeMessage()
    }

    val boundPlace = currentUser?.studyPlaceId?.let { id -> hub.places.find { it.id == id } }

    @Composable
    fun Login(admin: Boolean = false, onBack: () -> Unit = { viewModel.back() }) = LoginScreen(
        snackbar = snackbar,
        onBack = onBack,
        onSubmit = viewModel::login,
        onRegister = { viewModel.goTo(Screen.Register(asShop = admin)) },
        onForgot = { viewModel.goTo(Screen.ForgotPassword) },
        admin = admin
    )

    /** Renders [content] for a signed-in user, otherwise falls back to sign in. */
    @Composable
    fun SignedIn(content: @Composable (UserAccount) -> Unit) {
        if (currentUser == null) Login(onBack = { viewModel.resetToHome() }) else content(currentUser)
    }

    /** Shop sub-screens need a bound place; without one, send the admin back to their dashboard. */
    @Composable
    fun WithBoundPlace(content: @Composable (com.katuonta.app.data.StudyPlace) -> Unit) {
        if (boundPlace != null) {
            content(boundPlace)
        } else {
            LaunchedEffect(Unit) { viewModel.resetToHome("No study place is linked to this account.") }
        }
    }

    when (val current = screen) {
        Screen.Welcome -> {
            com.katuonta.app.ui.auth.WelcomeScreen(
                onDiscover = { viewModel.goTo(Screen.Login()) },
                onAdmin = { viewModel.goTo(Screen.Login(admin = true)) }
            )
        }

        is Screen.Login -> Login(admin = current.admin)

        is Screen.Register -> RegisterScreen(
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onStudent = viewModel::registerStudent,
            onShop = viewModel::registerShop,
            takenEmails = hub.users.map { it.email },
            initialAsShop = current.asShop
        )

        Screen.ForgotPassword -> ForgotPasswordScreen(
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onSubmit = viewModel::forgotPassword
        )

        Screen.ForceChangePassword -> SignedIn {
            ForceChangePasswordScreen(
                snackbar = snackbar,
                onSendCode = viewModel::sendCode,
                onSubmit = viewModel::changePassword,
                onLogout = viewModel::logout
            )
        }

        Screen.StudentHome -> SignedIn { user ->
            androidx.compose.foundation.layout.Column {
                if (!emailVerified) {
                    VerifyEmailBanner(onResend = viewModel::resendVerification, onVerified = viewModel::refreshVerified)
                }
                DiscoverScreen(
                    user = user,
                    hub = hub,
                    favoriteIds = hub.favorites[user.id].orEmpty(),
                    snackbar = snackbar,
                    onOpenPlace = { viewModel.goTo(Screen.PlaceDetail(it)) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onMyReservations = { viewModel.goTo(Screen.StudentReservations) },
                    onNotifications = { viewModel.goTo(Screen.Notifications) },
                    onAccount = { viewModel.goTo(Screen.Login()) },
                    onLogout = viewModel::logout
                )
            }
        }

        is Screen.PlaceDetail -> SignedIn { user ->
            val place = hub.places.find { it.id == current.placeId && it.status == PlaceStatus.APPROVED }
            if (place == null) {
                LaunchedEffect(current.placeId) { viewModel.back() }
            } else {
                PlaceDetailScreen(
                    user = user,
                    place = place,
                    menu = hub.menu.filter { it.studyPlaceId == place.id },
                    promos = hub.promotions.filter { it.studyPlaceId == place.id },
                    reviews = hub.reviews.filter { it.studyPlaceId == place.id },
                    reservations = hub.reservations.filter { it.studyPlaceId == place.id },
                    isFavorite = place.id in hub.favorites[user.id].orEmpty(),
                    snackbar = snackbar,
                    onBack = { viewModel.back() },
                    onToggleFavorite = { viewModel.toggleFavorite(place.id) },
                    onBook = { request ->
                        viewModel.book(
                            place.id, request.area, request.date, request.startHour, request.hours,
                            request.partySize, request.tableTypeId, request.notes
                        )
                    },
                    onReview = { rating, comment -> viewModel.review(place.id, rating, comment) },
                    onEditReview = viewModel::editReview,
                    onDeleteReview = viewModel::deleteReview,
                    onReport = { reason -> viewModel.report("StudyPlace", place.id, reason) }
                )
            }
        }

        Screen.StudentReservations -> SignedIn { student ->
            val mine = hub.reservations.filter { it.studentId == student.id && !it.hiddenByStudent }
            StudentReservationsScreen(
                reservations = mine,
                places = hub.places,
                payments = hub.payments.filter { p -> mine.any { it.id == p.reservationId } },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onOpenPayment = { viewModel.goTo(Screen.Payment(it)) },
                onCancel = viewModel::cancelReservation,
                onRemove = viewModel::removeReservations
            )
        }

        is Screen.Payment -> SignedIn { student ->
            val rsv = hub.reservations.find { it.id == current.reservationId && it.studentId == student.id }
            if (rsv == null) {
                LaunchedEffect(current.reservationId) { viewModel.back() }
            } else {
                PaymentScreen(
                    reservation = rsv,
                    placeName = hub.places.find { it.id == rsv.studyPlaceId }?.name ?: rsv.studyPlaceId,
                    payments = hub.payments.filter { it.reservationId == rsv.id },
                    snackbar = snackbar,
                    onBack = { viewModel.back() },
                    platform = hub.platform,
                    onPay = { amount, method, ref -> viewModel.payReservation(rsv.id, amount, method, ref) },
                    onViewBooking = { viewModel.back() }
                )
            }
        }

        Screen.ShopDashboard -> SignedIn { admin ->
            ShopDashboardScreen(
                user = admin,
                place = boundPlace,
                pendingReservations = hub.reservations.count {
                    it.studyPlaceId == admin.studyPlaceId && it.status == ReservationStatus.PENDING
                },
                reviewCount = hub.reviews.count { it.studyPlaceId == admin.studyPlaceId },
                snackbar = snackbar,
                onLogout = viewModel::logout,
                onProfile = { viewModel.goTo(Screen.ShopProfile) },
                onStudyInfo = { viewModel.goTo(Screen.ShopStudyInfo) },
                onMenu = { viewModel.goTo(Screen.ShopMenu) },
                onPromos = { viewModel.goTo(Screen.ShopPromotions) },
                onReservations = { viewModel.goTo(Screen.ShopReservations) },
                onReviews = { viewModel.goTo(Screen.ShopReviews) },
                onReports = { viewModel.goTo(Screen.ShopReports) },
                onServices = { viewModel.goTo(Screen.ShopServices) },
                onSchedule = { viewModel.goTo(Screen.ShopSchedule) },
                onBilling = { viewModel.goTo(Screen.ShopBilling) },
                onPayments = { viewModel.goTo(Screen.ShopPayments) },
                onNotifications = { viewModel.goTo(Screen.Notifications) },
                unreadCount = hub.notifications.count { it.isFor(admin) && admin.id !in it.readBy },
                onResubmit = { permit, photo -> boundPlace?.let { viewModel.resubmitRegistration(it.id, permit, photo) } },
                onChangePassword = { viewModel.goTo(Screen.ShopChangePassword) }
            )
        }

        Screen.ShopProfile -> WithBoundPlace { place ->
            ShopProfileScreen(
                place = place,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = viewModel::savePlace
            )
        }

        Screen.ShopStudyInfo -> WithBoundPlace { place ->
            ShopStudyInfoScreen(
                place = place,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = viewModel::savePlace,
                onAddArea = { name, desc, tables -> viewModel.addStudyArea(place.id, name, desc, tables) },
                onUpdateArea = { viewModel.updateStudyArea(place.id, it) },
                onRemoveArea = { viewModel.removeStudyArea(place.id, it) }
            )
        }

        Screen.ShopMenu -> WithBoundPlace { place ->
            ShopMenuScreen(
                placeId = place.id,
                items = hub.menu.filter { it.studyPlaceId == place.id },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = viewModel::saveMenuItem,
                onDelete = { viewModel.deleteMenuItem(place.id, it) }
            )
        }

        Screen.ShopPromotions -> WithBoundPlace { place ->
            ShopPromotionsScreen(
                placeId = place.id,
                promos = hub.promotions.filter { it.studyPlaceId == place.id },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = viewModel::savePromotion,
                onDelete = { viewModel.deletePromotion(place.id, it) }
            )
        }

        Screen.ShopReservations -> WithBoundPlace { place ->
            ShopReservationsScreen(
                // Walk-ins are handled in Billing.
                reservations = hub.reservations.filter { it.studyPlaceId == place.id && !it.walkIn },
                payments = hub.payments,
                studentEmail = { id -> hub.users.find { it.id == id }?.email },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onStatus = viewModel::setReservationStatus,
                onCollectBalance = viewModel::recordCounterPayment
            )
        }

        Screen.ShopReviews -> WithBoundPlace { place ->
            ShopReviewsScreen(
                reviews = hub.reviews.filter { it.studyPlaceId == place.id },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onReply = viewModel::replyToReview
            )
        }

        Screen.ShopBilling -> WithBoundPlace { place ->
            ShopBillingScreen(
                place = place,
                reservations = hub.reservations.filter { it.studyPlaceId == place.id },
                payments = hub.payments,
                menu = hub.menu.filter { it.studyPlaceId == place.id },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                actions = BillingActions(
                    onWalkIn = { name, party, area, table, hours -> viewModel.checkInWalkIn(place.id, name, party, area, table, hours) },
                    onCheckIn = viewModel::checkIn,
                    onExtend = viewModel::extendStay,
                    onAddItem = viewModel::addBillItem,
                    onRemoveItem = viewModel::removeBillItem,
                    onSettle = viewModel::settleAndCheckOut
                )
            )
        }

        Screen.ShopPayments -> WithBoundPlace { place ->
            ShopPaymentsScreen(
                place = place,
                reservations = hub.reservations.filter { it.studyPlaceId == place.id },
                payments = hub.payments,
                payouts = hub.payouts,
                owed = hub.owedTo(place.id),
                snackbar = snackbar,
                onBack = { viewModel.back() }
            )
        }

        Screen.Notifications -> SignedIn { user ->
            NotificationsScreen(
                user = user,
                notifications = hub.notifications,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onOpened = viewModel::markNotificationsRead
            )
        }

        Screen.SuperPayments -> SignedIn { admin ->
            if (admin.role != com.katuonta.app.data.UserRole.SUPER_ADMIN) {
                LaunchedEffect(Unit) { viewModel.resetToHome() }
                return@SignedIn
            }
            SuperPaymentsScreen(
                hub = hub,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onConfirm = viewModel::confirmPayment,
                onReject = viewModel::rejectPayment,
                onPayout = viewModel::recordPayout,
                onSaveSettings = viewModel::savePlatformSettings
            )
        }

        Screen.ShopServices -> WithBoundPlace { place ->
            ShopServicesScreen(
                place = place,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = { viewModel.saveService(place.id, it) },
                onDelete = { viewModel.deleteService(place.id, it) }
            )
        }

        Screen.ShopSchedule -> WithBoundPlace { place ->
            ShopScheduleScreen(
                place = place,
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSave = { viewModel.saveSchedule(place.id, it) }
            )
        }

        Screen.ShopReports -> WithBoundPlace { place ->
            ReportsScreen(
                hub = hub,
                places = listOf(place),
                showPlacePicker = false,
                snackbar = snackbar,
                onBack = { viewModel.back() }
            )
        }

        Screen.SuperBusinessReports -> SignedIn { admin ->
            // Platform-wide figures are for Super Admins only.
            if (admin.role != com.katuonta.app.data.UserRole.SUPER_ADMIN) {
                LaunchedEffect(Unit) { viewModel.resetToHome() }
                return@SignedIn
            }
            ReportsScreen(
                hub = hub,
                places = hub.places.filter { it.status != PlaceStatus.PENDING },
                showPlacePicker = true,
                snackbar = snackbar,
                onBack = { viewModel.back() }
            )
        }

        Screen.ShopChangePassword -> SignedIn {
            ShopChangePasswordScreen(
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onSendCode = viewModel::sendCode,
                onChangePassword = viewModel::changePassword
            )
        }

        Screen.SuperDashboard -> SignedIn { admin ->
            SuperDashboardScreen(
                user = admin,
                hub = hub,
                snackbar = snackbar,
                onLogout = viewModel::logout,
                onPlaces = { viewModel.goTo(Screen.SuperPlaces) },
                onStudents = { viewModel.goTo(Screen.SuperAccounts(shops = false)) },
                onShops = { viewModel.goTo(Screen.SuperAccounts(shops = true)) },
                onBusinessReports = { viewModel.goTo(Screen.SuperBusinessReports) },
                onPayments = { viewModel.goTo(Screen.SuperPayments) },
                onNotifications = { viewModel.goTo(Screen.Notifications) },
                unreadCount = hub.notifications.count { it.isFor(admin) && admin.id !in it.readBy },
                onReports = { viewModel.goTo(Screen.SuperReports) }
            )
        }

        Screen.SuperPlaces -> SuperPlacesScreen(
            places = hub.places,
            users = hub.users,
            reviews = hub.reviews,
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onStatus = viewModel::setPlaceStatus,
            onRemove = viewModel::removePlace,
            onDeleteReview = viewModel::deleteReview
        )

        is Screen.SuperAccounts -> SuperAccountsScreen(
            hub = hub,
            shops = current.shops,
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onEnabled = viewModel::setUserEnabled,
            onCreateAdmin = viewModel::createShopAdmin
        )

        Screen.SuperReports -> SuperReportsScreen(
            reports = hub.reports,
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onResolve = viewModel::resolveReport
        )
    }
}
