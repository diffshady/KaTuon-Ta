package com.katuonta.app.data

import java.util.Calendar

/*
 * Starting data: five real study spots in General Santos City, from public listings and reviews.
 * Facts we found are filled in; anything the listings didn't say is left as "Not listed" (or null) for the
 * owner to fill in. TABLE COUNTS AND HOURLY PRICES ARE PLACEHOLDERS — no prices were published — so each
 * shop should set its own in Study information. Addresses and map pins weren't findable except Workstation's
 * street, so owners add their pin in Place profile.
 */

const val PLACE_PHILOMATH = "place_philomath"
const val PLACE_THNK = "place_thnk"
const val PLACE_AKBRI = "place_akbri"
const val PLACE_GENSAN_LIBRARY = "place_gensan_library"
const val PLACE_WORKSTATION = "place_workstation"

private const val NOT_LISTED = "Not listed yet"

private fun table(id: String, seats: Int, count: Int, perHour: Double) = TableType(id, seats, count, perHour)

private fun place(
    id: String,
    name: String,
    type: String,
    emoji: String,
    description: String,
    address: String,
    neighborhood: String,
    schedule: WeeklySchedule,
    amenities: List<String>,
    wifi: Boolean,
    power: String,
    aircon: Boolean?,
    noise: NoiseLevel,
    reservations: Boolean,
    rules: String,
    areas: List<StudyArea>,
    services: List<PlaceService> = emptyList(),
    latitude: Double? = null,
    longitude: Double? = null
) = StudyPlace(
    id = id,
    name = name,
    type = type,
    logoEmoji = emoji,
    photos = listOf(emoji),
    description = description,
    address = address,
    contactPhone = "",
    contactEmail = "",
    openingHours = schedule.toLegacy(),
    schedule = schedule,
    socials = SocialLinks(),
    amenities = amenities,
    wifi = wifi,
    powerOutlets = power,
    airConditioning = aircon,
    seatingCapacity = areas.sumOf { it.capacity },
    noiseLevel = noise,
    reservationsAvailable = reservations,
    studyRules = rules,
    studyAreas = areas,
    status = PlaceStatus.APPROVED,
    neighborhood = neighborhood,
    services = services,
    latitude = latitude,
    longitude = longitude
)

private fun everyDay(open: Int, close: Int) = WeeklySchedule(List(7) { DayHours(true, open, close) })

internal fun demoSeed(): StudyHubState {
    val philomath = place(
        id = PLACE_PHILOMATH,
        name = "Philomath Study and Work Space",
        type = "Study & Work Space",
        emoji = "📖",
        description = "Comfy tables and chairs with unlimited coffee. Stays open until 6 AM; online bookings run until midnight.",
        address = "082 Aparente St., City Heights, General Santos City",
        neighborhood = "City Heights",
        // Barangay City Heights centre; the exact spot on Aparente St. still needs checking.
        latitude = 6.1302, longitude = 125.1687,
        schedule = everyDay(10, 24),
        amenities = listOf("Wi-Fi", "Unlimited coffee", "Many outlets"),
        wifi = true,
        power = "Many outlets at the tables",
        aircon = null,
        noise = NoiseLevel.MODERATE,
        reservations = true,
        rules = "Be considerate of others working nearby.",
        areas = listOf(
            StudyArea("area_ph1", "Open tables", "Comfy tables and chairs", listOf(table("t_ph1", 1, 8, 40.0), table("t_ph4", 4, 4, 120.0)))
        ),
        services = listOf(PlaceService("svc_ph1", "Unlimited coffee", "Free refills while you study", "☕", 0.0))
    )

    // 10 AM – 10 PM daily; Saturday runs until 5 AM, which the app records as midnight.
    val thnkDays = List(7) { DayHours(true, 10, 22) }.toMutableList().also { it[5] = DayHours(true, 10, 24) }
    val thnk = place(
        id = PLACE_THNK,
        name = "ThnK Co-working Space",
        type = "Coworking Space",
        emoji = "💡",
        description = "Co-working space with free coffee and snacks. Open until 5 AM on Saturdays; online bookings run until midnight.",
        address = "Sofronio Y. Manansala St., General Santos City",
        neighborhood = "Manansala St.",
        schedule = WeeklySchedule(thnkDays),
        amenities = listOf("Wi-Fi", "Free coffee & snacks"),
        wifi = true,
        power = NOT_LISTED,
        aircon = null,
        noise = NoiseLevel.MODERATE,
        reservations = true,
        rules = "Keep calls short and away from the desks.",
        areas = listOf(
            StudyArea("area_th1", "Co-working area", "Shared desks and tables", listOf(table("t_th1", 1, 10, 50.0), table("t_th4", 4, 2, 150.0)))
        ),
        services = listOf(PlaceService("svc_th1", "Coffee & snacks", "Free for members working in the space", "🍪", 0.0))
    )

    val akbri = place(
        id = PLACE_AKBRI,
        name = "AKBRI Academy",
        type = "Study Hub",
        emoji = "🎓",
        description = "Hot desks, \"yaka-yaka\" group spaces, study pods and a bookable Executive Pod, all air-conditioned. Charged by the hour.",
        address = "General Santos City",
        neighborhood = "General Santos City",
        schedule = WeeklySchedule(List(7) { DayHours.ALL_DAY }),
        amenities = listOf("Wi-Fi", "Air-conditioned", "Open 24 hours", "Study pods"),
        wifi = true,
        power = "2 sockets per desk",
        aircon = true,
        noise = NoiseLevel.QUIET,
        reservations = true,
        rules = "Keep your desk tidy and your voice down in the pods.",
        areas = listOf(
            StudyArea("area_ak1", "Hot desks", "Shared air-conditioned room, 2 sockets per desk", listOf(table("t_ak1", 1, 12, 50.0))),
            StudyArea("area_ak2", "Yaka-yaka space", "Open space for group work and discussion", listOf(table("t_ak6", 6, 2, 200.0))),
            StudyArea("area_ak3", "Study pods", "Semi-private pods for one or two", listOf(table("t_ak2", 2, 4, 100.0))),
            StudyArea("area_ak4", "Executive Pod", "Private pod you can book", listOf(table("t_akx", 4, 1, 300.0)))
        )
    )

    val weekdays = List(7) { if (it < 5) DayHours(true, 9, 17) else DayHours(open = false) }
    val library = place(
        id = PLACE_GENSAN_LIBRARY,
        name = "GenSan City Public Library",
        type = "Library",
        emoji = "🏛️",
        description = "Free public library with reading seats, a computer room and a kids' room. Seats fill up early, so come in the morning and sign in at the registration table.",
        address = "Senior Citizens St. cor. Matalam St., City Hall Compound, General Santos City",
        neighborhood = "City Hall Compound",
        // City centre point; approximate until checked on a map.
        latitude = 6.1128, longitude = 125.1717,
        schedule = WeeklySchedule(weekdays),
        amenities = listOf("Free Wi-Fi", "Air-conditioned", "Computer room", "Kids' room"),
        wifi = true,
        power = NOT_LISTED,
        aircon = true,
        noise = NoiseLevel.QUIET,
        reservations = false,
        rules = "Sign in at the registration table. Keep quiet in the reading area.",
        areas = listOf(
            StudyArea("area_lb1", "Reading area", "Shared reading tables, first come first served", listOf(table("t_lb4", 4, 8, 0.0))),
            StudyArea("area_lb2", "Computer room", "Public computers", listOf(table("t_lb1", 1, 10, 0.0)))
        ),
        services = listOf(
            PlaceService("svc_lb1", "Computer room", "Ask at the registration table", "🖥️", 0.0),
            PlaceService("svc_lb2", "Kids' room", "Reading space for children", "🧸", 0.0)
        )
    )

    val workstation = place(
        id = PLACE_WORKSTATION,
        name = "Workstation Specialty Coffee",
        type = "Coffee Shop",
        emoji = "☕",
        description = "Specialty coffee, pastries, snacks and rice meals. Good for groups, though it can get cramped and noisy.",
        address = "Door 5 W&HA Bldg., Andrade Subd., Yumang St., Brgy. San Isidro, General Santos City",
        neighborhood = "Yumang St., San Isidro",
        latitude = 6.1327, longitude = 125.1717,
        schedule = everyDay(7, 20),
        amenities = listOf("Wi-Fi", "Many outlets", "Rice meals", "Group-friendly"),
        wifi = true,
        power = "Many outlets",
        aircon = null,
        noise = NoiseLevel.LIVELY,
        reservations = true,
        rules = "Order at the counter. Please share tables when it's busy.",
        areas = listOf(
            StudyArea("area_ws1", "Café floor", "Tables near the outlets", listOf(table("t_ws2", 2, 4, 60.0), table("t_ws4", 4, 3, 120.0)))
        )
    )

    val users = listOf(
        UserAccount("user_super", "KaTuon Ta Super Admin", "superadmin@katuonta.app", "admin123", UserRole.SUPER_ADMIN),
        UserAccount("user_philomath", "Philomath Admin", "philomath@katuonta.app", "shop123", UserRole.SHOP_ADMIN, PLACE_PHILOMATH),
        UserAccount("user_thnk", "ThnK Admin", "thnk@katuonta.app", "shop123", UserRole.SHOP_ADMIN, PLACE_THNK),
        UserAccount("user_akbri", "AKBRI Admin", "akbri@katuonta.app", "shop123", UserRole.SHOP_ADMIN, PLACE_AKBRI),
        UserAccount("user_gensan_library", "Public Library Admin", "library@katuonta.app", "shop123", UserRole.SHOP_ADMIN, PLACE_GENSAN_LIBRARY),
        UserAccount("user_workstation", "Workstation Admin", "workstation@katuonta.app", "shop123", UserRole.SHOP_ADMIN, PLACE_WORKSTATION),
        UserAccount("user_student", "Alex Rivera", "student@katuonta.app", "student123", UserRole.STUDENT),
        UserAccount("user_student_2", "Mia Santos", "mia@katuonta.app", "student123", UserRole.STUDENT)
    )

    // A few sample bookings by the demo students so Billing and Reports have something to show.
    fun day(offset: Int) = BookingDates.format(BookingDates.todayUtcMillis(Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, offset) }))
    fun booking(id: String, place: StudyPlace, student: UserAccount, tableId: String, date: String, start: Int, hours: Int, party: Int, status: ReservationStatus): Reservation {
        val area = place.studyAreas.first { a -> a.tables.any { it.id == tableId } }
        val t = area.tables.first { it.id == tableId }
        return Reservation(
            id, place.id, student.id, student.name, area.name, date, BookingHours.rangeLabel(start, hours), party, "", status,
            startHour = start, durationHours = hours, tableTypeId = t.id, tableSeats = t.seats, totalPrice = t.priceFor(hours),
            history = listOf(ReservationEvent("Booking requested", "Sample booking"))
        )
    }
    val alex = users.first { it.id == "user_student" }
    val mia = users.first { it.id == "user_student_2" }
    val reservations = listOf(
        booking("r_demo1", akbri, alex, "t_ak2", day(1), 13, 3, 2, ReservationStatus.PENDING),
        booking("r_demo2", philomath, mia, "t_ph4", day(2), 14, 2, 3, ReservationStatus.ACCEPTED),
        booking("r_demo3", workstation, alex, "t_ws2", day(3), 15, 2, 2, ReservationStatus.ACCEPTED)
    )
    val payments = listOf(
        Payment("pay_demo1", "r_demo2", reservations[1].totalPrice, "GCash · 0917•••4567", "SUCCESS", "TRX-DEMO0001", BookingDates.stamp(System.currentTimeMillis()))
    )

    return StudyHubState(
        users = users,
        places = listOf(philomath, thnk, akbri, library, workstation),
        reservations = reservations,
        payments = payments
    )
}

/** Earlier wording of the five descriptions, which repeated hours and Wi-Fi shown elsewhere on the page. */
private val OLD_DESCRIPTIONS = setOf(
    "Comfy tables and chairs, lots of outlets, fast and stable Wi-Fi, and unlimited coffee. Open 10 AM until 6 AM the next morning (one reviewer says it's open 24/7). The app takes bookings until midnight.",
    "Co-working space with fast, reliable Wi-Fi and free coffee and snacks. Open 10 AM – 10 PM, and on Saturdays until 5 AM (the app takes bookings until midnight).",
    "Open 24 hours with air-conditioned rooms: hot desks, \"yaka-yaka\" group spaces, study pods and a bookable Executive Pod. Two sockets at every desk. Charged by the hour.",
    "Free public library with reading seats, a computer room and a kids' room. Free Wi-Fi and air-con. Seats fill up early, so come in the morning. Sign in at the registration table. Open Monday to Friday (an older review mentions later hours, so check before you go).",
    "Specialty coffee, pastries, snacks and rice meals, with plenty of outlets and decent Wi-Fi. Good for groups, though it can get cramped and noisy. Open daily 7 AM – 8:30 PM (the app takes bookings until 8 PM)."
)

/**
 * Brings older saved data for the five places up to date: addresses, map pins and descriptions, but only where
 * the shop hasn't set its own (address still the placeholder, no pin yet, description still our old wording).
 */
internal fun withSeedLocations(state: StudyHubState): StudyHubState {
    val seeded = demoSeed().places.associateBy { it.id }
    return state.copy(places = state.places.map { place ->
        val seed = seeded[place.id] ?: return@map place
        val placeholder = place.address == "General Santos City"
        place.copy(
            description = if (place.description in OLD_DESCRIPTIONS) seed.description else place.description,
            address = if (placeholder) seed.address else place.address,
            neighborhood = if (place.neighborhood == "General Santos City") seed.neighborhood else place.neighborhood,
            latitude = place.latitude ?: seed.latitude,
            longitude = if (place.latitude == null) seed.longitude else place.longitude
        )
    })
}
