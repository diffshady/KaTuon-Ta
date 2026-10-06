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
import com.katuonta.app.ui.shop.ShopChangePasswordScreen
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
            initialAsShop = current.asShop
        )

        Screen.StudentHome -> SignedIn { user ->
            DiscoverScreen(
                user = user,
                hub = hub,
                snackbar = snackbar,
                onOpenPlace = { viewModel.goTo(Screen.PlaceDetail(it)) },
                onMyReservations = { viewModel.goTo(Screen.StudentReservations) },
                onAccount = { viewModel.goTo(Screen.Login()) },
                onLogout = viewModel::logout
            )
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
                    payment = hub.payments.find { it.reservationId == rsv.id },
                    snackbar = snackbar,
                    onBack = { viewModel.back() },
                    onPay = { method -> viewModel.payReservation(rsv.id, rsv.totalPrice, method) },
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
                reservations = hub.reservations.filter { it.studyPlaceId == place.id },
                studentEmail = { id -> hub.users.find { it.id == id }?.email },
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onStatus = viewModel::setReservationStatus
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

        Screen.ShopChangePassword -> SignedIn {
            ShopChangePasswordScreen(
                snackbar = snackbar,
                onBack = { viewModel.back() },
                onChangePassword = { current, new, confirm ->
                    viewModel.changePassword(current, new, confirm)
                }
            )
        }

        Screen.SuperDashboard -> SignedIn { admin ->
            SuperDashboardScreen(
                user = admin,
                hub = hub,
                snackbar = snackbar,
                onLogout = viewModel::logout,
                onPlaces = { viewModel.goTo(Screen.SuperPlaces) },
                onAccounts = { viewModel.goTo(Screen.SuperAccounts) },
                onReports = { viewModel.goTo(Screen.SuperReports) }
            )
        }

        Screen.SuperPlaces -> SuperPlacesScreen(
            places = hub.places,
            snackbar = snackbar,
            onBack = { viewModel.back() },
            onStatus = viewModel::setPlaceStatus,
            onRemove = viewModel::removePlace
        )

        Screen.SuperAccounts -> SuperAccountsScreen(
            hub = hub,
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
