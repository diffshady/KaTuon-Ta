package com.katuonta.app

import com.katuonta.app.data.*
import java.util.Calendar

/**
 * The original fictional demo data (Bean & Quiet Coffee, Campus Brew…). The app now ships with real
 * General Santos places, but the rules tests keep using this fixed, fully known data set.
 */
object TestSeed {
    const val PLACE_COFFEE_A = "place_coffee_a"
    const val PLACE_COFFEE_B = "place_coffee_b"
    const val PLACE_LIBRARY = "place_library"
    const val PLACE_COWORK = "place_cowork"
    const val PLACE_PENDING = "place_pending"

    fun state(): StudyHubState = seed()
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
        id = TestSeed.PLACE_COFFEE_A,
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
        latitude = 6.1131, longitude = 125.1716,
        services = listOf(
            PlaceService("svc_a1", "Printing", "Black and white, A4", "🖨️", 5.0, "per page"),
            PlaceService("svc_a2", "Charging station", "Phones and laptops", "🔌", 0.0),
            PlaceService("svc_a3", "Noise-cancelling headphones", "Borrow at the counter", "🎧", 20.0, "per use", available = false)
        )
    )
    val coffeeB = StudyPlace(
        id = TestSeed.PLACE_COFFEE_B,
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
        latitude = 6.0636, longitude = 125.1275,
        services = listOf(
            PlaceService("svc_b1", "Charging station", "USB-C and Lightning cables", "🔌", 0.0),
            PlaceService("svc_b2", "Bottomless brewed coffee", "Refills while you study", "☕", 99.0, "per day")
        )
    )
    val library = StudyPlace(
        id = TestSeed.PLACE_LIBRARY,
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
        latitude = 6.1092, longitude = 125.1683,
        services = listOf(
            PlaceService("svc_c1", "Printing", "Black and white", "🖨️", 3.0, "per page"),
            PlaceService("svc_c2", "Research help desk", "Ask a librarian", "🙋", 0.0)
        )
    )
    val cowork = StudyPlace(
        id = TestSeed.PLACE_COWORK,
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
        latitude = 6.1205, longitude = 125.1868,
        services = listOf(
            PlaceService("svc_d1", "Meeting room", "Projector and whiteboard, seats 8", "📽️", 250.0, "per hour"),
            PlaceService("svc_d2", "Printing & scanning", "Black and white or colour", "🖨️", 5.0, "per page"),
            PlaceService("svc_d3", "Personal locker", "Keep your things overnight", "🔒", 50.0, "per day")
        )
    )
    val pending = StudyPlace(
        id = TestSeed.PLACE_PENDING,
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
        latitude = 6.1149, longitude = 125.1760,
        registration = Registration(
            ownerName = "Night Owl Owner",
            ownerEmail = "owl@nightowl.example",
            ownerMobile = "09194440004",
            permitNumber = "GSC-2026-004417",
            submittedAt = "Oct 6, 2026 8:45 PM"
        )
    )

    val users = listOf(
        UserAccount("user_super", "KaTuon Ta Super Admin", "superadmin@katuonta.app", UserRole.SUPER_ADMIN),
        UserAccount("user_coffee_a", "Bean & Quiet Admin", "coffeea@katuonta.app", UserRole.SHOP_ADMIN, TestSeed.PLACE_COFFEE_A),
        UserAccount("user_coffee_b", "Campus Brew Admin", "coffeeb@katuonta.app", UserRole.SHOP_ADMIN, TestSeed.PLACE_COFFEE_B),
        UserAccount("user_library", "Library Admin", "library@katuonta.app", UserRole.SHOP_ADMIN, TestSeed.PLACE_LIBRARY),
        UserAccount("user_cowork", "Focus Loft Admin", "cowork@katuonta.app", UserRole.SHOP_ADMIN, TestSeed.PLACE_COWORK),
        UserAccount("user_owl", "Night Owl Owner", "owl@nightowl.example", UserRole.SHOP_ADMIN, TestSeed.PLACE_PENDING),
        UserAccount("user_student", "Alex Rivera", "student@katuonta.app", UserRole.STUDENT),
        UserAccount("user_student_2", "Mia Santos", "mia@katuonta.app", UserRole.STUDENT)
    )

    val menu = listOf(
        MenuItem("m1", TestSeed.PLACE_COFFEE_A, "Americano", "Double shot, hot or iced", 95.0, "☕", true, "Drinks"),
        MenuItem("m2", TestSeed.PLACE_COFFEE_A, "Matcha latte", "Ceremonial grade", 140.0, "🍵", true, "Drinks"),
        MenuItem("m3", TestSeed.PLACE_COFFEE_A, "Banana bread", "Walnut slice", 85.0, "🍞", true, "Food"),
        MenuItem("m4", TestSeed.PLACE_COFFEE_B, "Iced latte", "Student size", 79.0, "🧊", true, "Drinks"),
        MenuItem("m5", TestSeed.PLACE_COFFEE_B, "Tuna panini", "Toasted on request", 120.0, "🥪", true, "Food"),
        MenuItem("m6", TestSeed.PLACE_COFFEE_B, "Halo-halo frappe", "Seasonal", 99.0, "🍧", false, "Drinks"),
        MenuItem("m7", TestSeed.PLACE_LIBRARY, "Lobby drip coffee", "From the cafe kiosk", 60.0, "☕", true, "Drinks"),
        MenuItem("m8", TestSeed.PLACE_COWORK, "Filter coffee", "Included with day pass", 0.0, "☕", true, "Drinks"),
        MenuItem("m9", TestSeed.PLACE_COWORK, "Day pass", "8 hours + Wi-Fi", 350.0, "🎟️", true, "Access")
    )

    val promos = listOf(
        Promotion("p1", TestSeed.PLACE_COFFEE_A, "Student hours", "10% off drinks 1–5 PM with school ID", true, true),
        Promotion("p2", TestSeed.PLACE_COFFEE_B, "Thesis Thursdays", "Buy 1 frappe, get 1 pastry 50% off", true, true),
        Promotion("p3", TestSeed.PLACE_COWORK, "Exam week", "Day pass ₱299 for students this month", true, true)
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
        Review("v1", TestSeed.PLACE_COFFEE_A, "user_student", "Alex Rivera", 5, "Perfect quiet corner. Wi-Fi held through my exam review."),
        Review("v2", TestSeed.PLACE_COFFEE_B, "user_student_2", "Mia Santos", 4, "Great prices, a bit noisy after 4 PM.", "Thanks Mia — we added extra study tables upstairs!"),
        Review("v3", TestSeed.PLACE_LIBRARY, "user_student", "Alex Rivera", 5, "Group room booking was smooth.")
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
        payments = payments,
        platform = PlatformSettings("09171234567", "StudyHub Test", null, 10.0)
    )
}

private var refCounter = 0

/** Submits an online payment and has the Super Admin confirm it, like the real flow ends up. */
fun StudyHubRepository.payConfirmed(student: UserAccount, reservationId: String, amount: Double, method: String): Result<Payment> =
    payReservation(student, reservationId, amount, method, "REF%08d".format(++refCounter)).mapCatching {
        confirmPayment(userById("user_super")!!, it.id).getOrThrow()
    }
