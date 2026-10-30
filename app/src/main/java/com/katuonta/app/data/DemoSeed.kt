package com.katuonta.app.data

/** The app starts empty: shops register themselves and a Super Admin approves them. */
internal fun demoSeed(): StudyHubState = StudyHubState()

/** Ids of the sample shops and people the app used to ship with. */
private val DEMO_PLACE_IDS = setOf("place_philomath", "place_thnk", "place_akbri", "place_gensan_library", "place_workstation")
private val DEMO_USER_IDS = setOf(
    "user_super", "user_philomath", "user_thnk", "user_akbri", "user_gensan_library", "user_workstation", "user_student", "user_student_2"
)

/**
 * Removes the sample shops (and their menus, promotions, bookings, payments, reviews and admin logins) and
 * the sample people from data saved by an earlier version. Shops registered for real are left alone.
 */
internal fun withoutDemoData(state: StudyHubState): StudyHubState {
    val reservationIds = state.reservations.filter { it.studyPlaceId in DEMO_PLACE_IDS }.map { it.id }.toSet()
    return state.copy(
        users = state.users.filter { it.id !in DEMO_USER_IDS },
        places = state.places.filter { it.id !in DEMO_PLACE_IDS },
        menu = state.menu.filter { it.studyPlaceId !in DEMO_PLACE_IDS },
        promotions = state.promotions.filter { it.studyPlaceId !in DEMO_PLACE_IDS },
        reservations = state.reservations.filter { it.id !in reservationIds },
        reviews = state.reviews.filter { it.studyPlaceId !in DEMO_PLACE_IDS },
        reports = state.reports.filter { it.targetId !in DEMO_PLACE_IDS },
        payments = state.payments.filter { it.reservationId !in reservationIds },
        payouts = state.payouts.filter { it.studyPlaceId !in DEMO_PLACE_IDS },
        notifications = state.notifications.filter { it.toPlaceId !in DEMO_PLACE_IDS },
        favorites = state.favorites.mapValues { (_, ids) -> ids - DEMO_PLACE_IDS }
    )
}
