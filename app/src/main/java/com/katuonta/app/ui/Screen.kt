package com.katuonta.app.ui

sealed class Screen {
    data object Welcome : Screen()
    data class Login(val admin: Boolean = false) : Screen()
    data class Register(val asShop: Boolean = false) : Screen()
    data object StudentHome : Screen()
    data class PlaceDetail(val placeId: String) : Screen()
    data object StudentReservations : Screen()
    data class Payment(val reservationId: String) : Screen()
    data object ShopDashboard : Screen()
    data object ShopProfile : Screen()
    data object ShopStudyInfo : Screen()
    data object ShopMenu : Screen()
    data object ShopPromotions : Screen()
    data object ShopReservations : Screen()
    data object ShopReviews : Screen()
    data object ShopChangePassword : Screen()
    data object SuperDashboard : Screen()
    data object SuperPlaces : Screen()
    data object SuperAccounts : Screen()
    data object SuperReports : Screen()
}
