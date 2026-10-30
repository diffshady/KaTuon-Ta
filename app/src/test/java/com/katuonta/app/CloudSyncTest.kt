package com.katuonta.app

import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.tablesLeftAt
import com.katuonta.app.data.stateFor
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.PlatformSettings
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.cloud.CloudDoc
import com.katuonta.app.data.cloud.CloudQuery
import com.katuonta.app.data.cloud.CloudStore
import com.katuonta.app.data.cloud.CloudSync
import com.katuonta.app.data.cloud.Subscription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** An in-memory cloud shared by several "phones", each with its own repository. */
private class FakeCloud : CloudStore {
    val docs = mutableMapOf<String, MutableMap<String, Map<String, Any?>>>()
    val photos = mutableMapOf<String, ByteArray>()

    /** Every upload in order, as "collection/id". */
    val puts = mutableListOf<String>()
    private class Listener(val collection: String, val query: CloudQuery, val onChange: (List<CloudDoc>) -> Unit)
    private val listeners = mutableListOf<Listener>()

    /** While true, listeners are told nothing (simulates a phone that hasn't heard from the cloud yet). */
    var holdSnapshots = false

    private fun matching(l: Listener) = docs[l.collection].orEmpty().filter { (id, f) ->
        when (val q = l.query) {
            CloudQuery.All -> true
            is CloudQuery.Equals -> (if (q.field == "id") id else f[q.field]) == q.value
        }
    }.map { (id, f) -> CloudDoc(id, f) }

    private fun notifyAll(collection: String) = listeners.filter { it.collection == collection && !holdSnapshots }.forEach { it.onChange(matching(it)) }

    fun release() {
        holdSnapshots = false
        listeners.forEach { it.onChange(matching(it)) }
    }

    override suspend fun put(collection: String, id: String, fields: Map<String, Any?>) {
        puts += "$collection/$id"
        docs.getOrPut(collection) { mutableMapOf() }[id] = fields
        notifyAll(collection)
    }

    override suspend fun delete(collection: String, id: String) {
        docs[collection]?.remove(id)
        notifyAll(collection)
    }

    override fun listen(collection: String, query: CloudQuery, onChange: (List<CloudDoc>) -> Unit): Subscription {
        val l = Listener(collection, query, onChange)
        listeners += l
        if (!holdSnapshots) onChange(matching(l))
        return Subscription { listeners.remove(l) }
    }

    override suspend fun putPhoto(id: String, jpeg: ByteArray) { photos[id] = jpeg }
    override suspend fun getPhoto(id: String): ByteArray? = photos[id]
}

class CloudSyncTest {
    private val cloud = FakeCloud()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val syncs = mutableListOf<CloudSync>()

    /** One phone: its own repository and sync, signed in as [user]. */
    private inner class Phone(user: UserAccount, initial: StudyHubState = StudyHubState()) {
        val repo = StudyHubRepository(initial = initial)
        val account = user
        val sync = CloudSync(cloud, repo, scope) { it.readBytes() }.also { syncs += it }
        fun signIn() = sync.start(account)
        val places get() = repo.state.value.places
    }

    private val superUser = UserAccount("u_super", "Super", "super@x.com", UserRole.SUPER_ADMIN)
    private val studentUser = UserAccount("u_student", "Student", "student@x.com", UserRole.STUDENT)

    private fun registerOwner(phone: Phone, permit: String? = "/data/permit.jpg"): UserAccount {
        val owner = phone.repo.registerStudyPlace(ownerApp("Juan Dela Cruz", "juan@gmail.com", "Juan's Study Hub").copy(permitPhoto = permit), ownerId = "u_owner", placeId = "place_juan").getOrThrow()
        return owner
    }

    @After
    fun stopAll() = syncs.forEach { it.stop() }

    @Test
    fun anOwnersApplicationReachesTheSuperAdminOnAnotherPhone() {
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()

        val superPhone = Phone(superUser).also { it.signIn() }
        val seen = superPhone.places.single()
        assertEquals("Juan's Study Hub", seen.name)
        assertEquals(PlaceStatus.PENDING, seen.status)
        assertEquals("GSC-2026-0001", seen.registration?.permitNumber)
    }

    @Test
    fun theSuperAdminsDecisionReachesTheOwnerAndStudents() {
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()
        val superPhone = Phone(superUser).also { it.signIn() }
        val studentPhone = Phone(studentUser).also { it.signIn() }
        assertTrue("students don't see pending shops", studentPhone.places.isEmpty())

        superPhone.repo.setPlaceStatus(superUser, "place_juan", PlaceStatus.REJECTED, "Permit photo unreadable")
        assertEquals(PlaceStatus.REJECTED, ownerPhone.places.single().status)
        assertEquals("Permit photo unreadable", ownerPhone.places.single().registration?.reviewNote)
        assertTrue(studentPhone.places.isEmpty())

        superPhone.repo.setPlaceStatus(superUser, "place_juan", PlaceStatus.APPROVED)
        assertEquals(PlaceStatus.APPROVED, ownerPhone.places.single().status)
        val forStudent = studentPhone.places.single()
        assertEquals("Juan's Study Hub", forStudent.name)
        assertNull("students never get the permit details", forStudent.registration)
        assertNotNull(cloud.docs["applications"]?.get("place_juan"))
    }

    @Test
    fun aDisabledShopDisappearsFromStudents() {
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()
        val superPhone = Phone(superUser).also { it.signIn() }
        val studentPhone = Phone(studentUser).also { it.signIn() }
        superPhone.repo.setPlaceStatus(superUser, "place_juan", PlaceStatus.APPROVED)
        assertEquals(1, studentPhone.places.size)
        superPhone.repo.setPlaceStatus(superUser, "place_juan", PlaceStatus.DISABLED)
        assertTrue(studentPhone.places.isEmpty())
    }

    @Test
    fun studentsCantChangeTheCloudAndStaleLocalShopsAreDropped() {
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()
        val before = cloud.docs["places"].orEmpty().toMap()

        // A student's phone still has an old local shop; it is not theirs, so it must not be uploaded and goes away.
        val stale = ownerPhone.places.single().copy(id = "place_old", name = "Old local shop", status = PlaceStatus.APPROVED)
        val studentPhone = Phone(studentUser, StudyHubState(users = listOf(studentUser), places = listOf(stale)))
        studentPhone.signIn()
        assertTrue(studentPhone.places.isEmpty())
        assertEquals(before.keys, cloud.docs["places"].orEmpty().keys)
    }

    @Test
    fun menuItemsAndTheirDeletionAreShared() {
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()
        val studentPhone = Phone(studentUser).also { it.signIn() }
        val owner = ownerPhone.account
        val item = MenuItem("m1", "place_juan", "Latte", "", 90.0, "☕", true, "Coffee")
        ownerPhone.repo.upsertMenuItem(owner, item)
        assertEquals(listOf("Latte"), studentPhone.repo.state.value.menu.map { it.name })
        ownerPhone.repo.deleteMenuItem(owner, "place_juan", "m1")
        assertTrue(studentPhone.repo.state.value.menu.isEmpty())
    }

    @Test
    fun theGcashSettingsAreSharedAndOnlyTheSuperAdminSetsThem() {
        val superPhone = Phone(superUser).also { it.signIn() }
        val studentPhone = Phone(studentUser).also { it.signIn() }
        assertFalse(studentPhone.repo.state.value.platform.configured)
        superPhone.repo.updatePlatformSettings(superUser, "09171234567", "StudyHub", null, 12.0).getOrThrow()
        assertEquals("09171234567", studentPhone.repo.state.value.platform.gcashNumber)
        assertEquals(12.0, studentPhone.repo.state.value.platform.commissionPercent, 0.0)
    }

    @Test
    fun nothingIsUploadedBeforeTheCloudHasBeenHeardFrom() {
        val superPhone = Phone(superUser)
        superPhone.repo.updatePlatformSettings(superUser, "09170000000", "Stale", null, 5.0).getOrThrow()
        cloud.docs["platform"] = mutableMapOf("settings" to mapOf("id" to "settings", "json" to
            """{"gcashNumber":"09171234567","gcashName":"Real","commissionPercent":10.0}"""))
        cloud.holdSnapshots = true
        superPhone.signIn()
        assertNull("stale settings must not overwrite the cloud", (cloud.docs["platform"]!!["settings"]!!["json"] as String).takeIf { "Stale" in it })
        cloud.release()
        assertEquals("Real", superPhone.repo.state.value.platform.gcashName)
    }

    @Test
    fun photosAreSharedAsSmallCloudReferences() {
        val photo = File.createTempFile("permit", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)); deleteOnExit() }
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone, permit = photo.absolutePath)
        ownerPhone.signIn()
        val ref = "cloud:" + photo.nameWithoutExtension
        assertTrue(cloud.photos.containsKey(photo.nameWithoutExtension))
        val superPhone = Phone(superUser).also { it.signIn() }
        assertEquals(ref, superPhone.places.single().registration?.permitPhoto)
    }

    @Test
    fun aShopCreatedBeforeTheCloudRepliesIsUploadedOnceItDoes() {
        // The real cloud answers after the app has started, not instantly.
        cloud.holdSnapshots = true
        val ownerPhone = Phone(UserAccount("u_owner", "Juan", "juan@gmail.com", UserRole.SHOP_ADMIN, "place_juan"))
        registerOwner(ownerPhone)
        ownerPhone.signIn()
        assertTrue(cloud.docs["places"].orEmpty().isEmpty())
        cloud.release()
        assertNotNull(cloud.docs["places"]?.get("place_juan"))
        assertNotNull(cloud.docs["applications"]?.get("place_juan"))

        val superPhone = Phone(superUser).also { it.signIn() }
        assertEquals(PlaceStatus.PENDING, superPhone.places.single().status)
    }

    // ---- bookings -------------------------------------------------------------------------------------------

    private val placeId = TestSeed.PLACE_COFFEE_A
    private val shopUser = UserAccount("user_coffee_a", "Bean & Quiet Admin", "coffeea@katuonta.app", UserRole.SHOP_ADMIN, placeId)
    private val studentA = UserAccount("u_a", "Alex Rivera", "a@x.com", UserRole.STUDENT)
    private val studentB = UserAccount("u_b", "Mia Santos", "b@x.com", UserRole.STUDENT)
    private val date = com.katuonta.app.data.BookingDates.format(
        com.katuonta.app.data.BookingDates.todayUtcMillis(java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_MONTH, 5) })
    )

    /** A live shop (Bean & Quiet) on its own phone, plus the phones of students A and B, all signed in. */
    private inner class Shop {
        val shop = Phone(shopUser, TestSeed.state().copy(reservations = emptyList(), payments = emptyList(), reviews = emptyList()))
            .also { it.signIn() }
        val a = Phone(studentA).also { it.signIn() }
        val b = Phone(studentB).also { it.signIn() }
        val area = shop.places.first { it.id == placeId }.studyAreas.first { it.name == "Group tables" }
        val four = area.tables.first { it.seats == 4 }
        fun book(phone: Phone) = phone.repo.createReservation(phone.account, placeId, area.name, date, 14, 2, 2, four.id, "").getOrThrow()
    }

    @Test
    fun aBookingReachesTheShopAndTheShopsDecisionReachesTheStudent() {
        val s = Shop()
        val booking = s.book(s.a)
        assertEquals(com.katuonta.app.data.ReservationStatus.PENDING, s.shop.repo.state.value.reservations.first { it.id == booking.id }.status)
        assertEquals("Alex Rivera", s.shop.repo.state.value.reservations.first { it.id == booking.id }.studentName)

        s.shop.repo.updateReservationStatus(shopUser, booking.id, com.katuonta.app.data.ReservationStatus.ACCEPTED)
        assertEquals(com.katuonta.app.data.ReservationStatus.ACCEPTED, s.a.repo.state.value.reservations.first { it.id == booking.id }.status)
        assertTrue(s.a.repo.state.value.reservations.first { it.id == booking.id }.history.any { "Approved" in it.text })
    }

    @Test
    fun otherStudentsSeeATakenTableButNotWho() {
        val s = Shop()
        val freeBefore = s.b.repo.state.value.reservations.let { it.tablesLeftAt(placeId, s.four, date, 14) }
        val booking = s.book(s.a)
        val seenByB = s.b.repo.state.value.reservations.single { it.id == booking.id }
        assertTrue(seenByB.slotOnly)
        assertEquals("", seenByB.studentName)
        assertEquals("", seenByB.studentId)
        assertEquals(freeBefore - 1, s.b.repo.state.value.reservations.tablesLeftAt(placeId, s.four, date, 14))
        // B's own list never includes A's booking.
        assertTrue(s.b.repo.state.value.reservations.none { it.studentId == studentB.id })
        // The slot document carries no name or notes.
        assertFalse((cloud.docs["slots"]!![booking.id]!!["json"] as String).contains("Alex"))
    }

    @Test
    fun cancellingFreesTheTableForEveryone() {
        val s = Shop()
        val booking = s.book(s.a)
        s.a.repo.cancelReservation(studentA, booking.id).getOrThrow()
        assertEquals(com.katuonta.app.data.ReservationStatus.CANCELLED, s.shop.repo.state.value.reservations.first { it.id == booking.id }.status)
        assertEquals(com.katuonta.app.data.ReservationStatus.CANCELLED, s.b.repo.state.value.reservations.first { it.id == booking.id }.status)
    }

    @Test
    fun reviewsAreSharedAndTheShopsReplyComesBack() {
        val s = Shop()
        s.a.repo.addReview(studentA, placeId, 5, "Great").getOrThrow()
        val review = s.shop.repo.state.value.reviews.single()
        assertEquals("Great", s.b.repo.state.value.reviews.single().comment)
        s.shop.repo.replyToReview(shopUser, review.id, "Thank you!")
        assertEquals("Thank you!", s.a.repo.state.value.reviews.single().shopReply)
    }

    @Test
    fun aStudentCanEditAndDeleteTheirOwnReviewEverywhere() {
        val s = Shop()
        s.a.repo.addReview(studentA, placeId, 5, "Great").getOrThrow()
        val id = s.a.repo.state.value.reviews.single().id
        s.shop.repo.replyToReview(shopUser, id, "Thank you!")

        s.a.repo.editReview(studentA, id, 3, "  It was okay ").getOrThrow()
        val edited = s.b.repo.state.value.reviews.single()
        assertEquals(3, edited.rating)
        assertEquals("It was okay", edited.comment)
        assertEquals("the shop's reply stays", "Thank you!", edited.shopReply)

        s.a.repo.deleteReview(studentA, id).getOrThrow()
        assertTrue(s.shop.repo.state.value.reviews.isEmpty())
        assertTrue(s.b.repo.state.value.reviews.isEmpty())
        assertTrue(cloud.docs["reviews"].orEmpty().isEmpty())
    }

    @Test
    fun onlyTheAuthorOrTheSuperAdminCanDeleteAReview() {
        val s = Shop()
        val superPhone = Phone(superUser).also { it.signIn() }
        s.a.repo.addReview(studentA, placeId, 1, "Bad").getOrThrow()
        val id = s.a.repo.state.value.reviews.single().id

        // The shop owner and another student can't delete it or edit it.
        assertTrue(s.shop.repo.deleteReview(shopUser, id).exceptionOrNull() is com.katuonta.app.data.ForbiddenActionException)
        assertTrue(s.b.repo.deleteReview(studentB, id).exceptionOrNull() is com.katuonta.app.data.ForbiddenActionException)
        assertTrue(s.b.repo.editReview(studentB, id, 5, "Hacked").exceptionOrNull() is com.katuonta.app.data.ForbiddenActionException)
        assertEquals(1, cloud.docs["reviews"].orEmpty().size)

        // The Super Admin can remove it, and it disappears for everyone.
        superPhone.repo.deleteReview(superUser, id).getOrThrow()
        assertTrue(s.a.repo.state.value.reviews.isEmpty())
        assertTrue(s.shop.repo.state.value.reviews.isEmpty())
    }

    // ---- payments, payouts, notifications -------------------------------------------------------------------

    /** An approved booking by student A (₱300) with the GCash account set up and the Super Admin signed in. */
    private inner class PaidShop {
        val s = Shop()
        val superPhone = Phone(superUser).also { it.signIn() }
        init {
            superPhone.repo.updatePlatformSettings(superUser, "09171234567", "StudyHub", null, 10.0).getOrThrow()
        }
        val booking = s.book(s.a).also {
            s.shop.repo.updateReservationStatus(shopUser, it.id, com.katuonta.app.data.ReservationStatus.ACCEPTED)
        }
        fun pay(ref: String = "REF000123456") = s.a.repo.payReservation(studentA, booking.id, 300.0, "GCash", ref).getOrThrow()
        fun notes(phone: Phone) = phone.repo.state.value.notifications.map { it.title }
    }

    @Test
    fun aPaymentReachesTheSuperAdminAndTheConfirmationComesBackToEveryone() {
        val p = PaidShop()
        assertTrue("students get the GCash account", p.s.a.repo.state.value.platform.configured)
        val payment = p.pay()

        // The Super Admin has a payment to verify; the shop knows one is on its way.
        assertEquals(com.katuonta.app.data.PaymentStatus.PENDING, p.superPhone.repo.state.value.payments.single().status)
        assertEquals(listOf("Payment to verify"), p.notes(p.superPhone))
        assertEquals(listOf("Payment submitted"), p.notes(p.s.shop))
        assertEquals(listOf("Payment submitted"), p.notes(p.s.a))
        assertEquals(com.katuonta.app.data.PaymentState.VERIFYING, p.s.shop.repo.state.value.payments.stateFor(p.s.shop.repo.state.value.reservations.first { it.id == p.booking.id }))

        p.superPhone.repo.confirmPayment(superUser, payment.id).getOrThrow()
        val onStudent = p.s.a.repo.state.value
        assertEquals(com.katuonta.app.data.PaymentStatus.SUCCESS, onStudent.payments.single().status)
        assertEquals(com.katuonta.app.data.PaymentState.PAID, onStudent.payments.stateFor(onStudent.reservations.first { it.id == p.booking.id }))
        assertTrue("Payment confirmed" in p.notes(p.s.a))
        assertTrue("Payment received" in p.notes(p.s.shop))

        // The shop is owed its share; a payout from the Super Admin shows on the shop's phone.
        assertEquals(270.0, p.s.shop.repo.owedTo(placeId), 0.001)
        p.superPhone.repo.recordPayout(superUser, placeId, 100.0, "GCash ref 1").getOrThrow()
        assertEquals(170.0, p.s.shop.repo.owedTo(placeId), 0.001)
        assertTrue("Payout sent" in p.notes(p.s.shop))
    }

    @Test
    fun peopleOnlyReceiveTheirOwnPaymentsAndAlerts() {
        val p = PaidShop()
        p.pay()
        // Student B sees nothing of A's payment; A's phone holds no alerts meant for others.
        assertTrue(p.s.b.repo.state.value.payments.isEmpty())
        assertTrue(p.s.b.repo.state.value.notifications.isEmpty())
        assertTrue(p.s.a.repo.state.value.notifications.all { it.isFor(studentA) })
        assertTrue(p.s.shop.repo.state.value.notifications.all { it.isFor(shopUser) })
        assertTrue(p.superPhone.repo.state.value.notifications.all { it.isFor(superUser) })
    }

    @Test
    fun aRejectedPaymentTellsTheStudentWhyAndTheyCanTryAgain() {
        val p = PaidShop()
        val payment = p.pay()
        p.superPhone.repo.rejectPayment(superUser, payment.id, "Amount didn't match").getOrThrow()
        val rsv = p.s.a.repo.state.value.reservations.first { it.id == p.booking.id }
        assertEquals(com.katuonta.app.data.PaymentState.UNPAID, p.s.a.repo.state.value.payments.stateFor(rsv))
        assertTrue(p.s.a.repo.state.value.notifications.any { it.title == "Payment rejected" && "Amount didn't match" in it.body })
        assertTrue(p.pay("REF000999888").status == com.katuonta.app.data.PaymentStatus.PENDING)
    }

    @Test
    fun cancellingAPaidBookingRefundsOnEveryPhone() {
        val p = PaidShop()
        p.superPhone.repo.confirmPayment(superUser, p.pay().id).getOrThrow()
        assertEquals(270.0, p.s.shop.repo.owedTo(placeId), 0.001)
        p.s.shop.repo.updateReservationStatus(shopUser, p.booking.id, com.katuonta.app.data.ReservationStatus.CANCELLED, "Closed")   // full refund
        assertEquals(com.katuonta.app.data.PaymentStatus.REFUNDED, p.s.a.repo.state.value.payments.single().status)
        assertEquals(com.katuonta.app.data.PaymentStatus.REFUNDED, p.superPhone.repo.state.value.payments.single().status)
        assertEquals(0.0, p.superPhone.repo.owedTo(placeId), 0.001)
    }

    @Test
    fun aPaymentWaitingWhenTheBookingIsCancelledIsDroppedEverywhere() {
        val p = PaidShop()
        p.pay()
        p.s.a.repo.cancelReservation(studentA, p.booking.id).getOrThrow()
        assertEquals(com.katuonta.app.data.PaymentStatus.REJECTED, p.superPhone.repo.state.value.payments.single().status)
    }

    @Test
    fun counterPaymentsAreSharedWithTheStudentToo() {
        val p = PaidShop()
        p.s.shop.repo.collectPayment(shopUser, p.booking.id, "Cash").getOrThrow()
        val seen = p.s.a.repo.state.value.payments.single()
        assertEquals(com.katuonta.app.data.PaymentStatus.SUCCESS, seen.status)
        assertFalse(seen.viaPlatform)
        assertEquals(0.0, p.s.shop.repo.owedTo(placeId), 0.0)   // cash at the counter isn't owed by StudyHub
    }

    @Test
    fun markingAlertsReadIsSharedButOnlyForThatPerson() {
        val p = PaidShop()
        p.pay()
        p.s.shop.repo.markNotificationsRead(shopUser)
        assertTrue(p.s.shop.repo.state.value.notifications.all { shopUser.id in it.readBy })
        assertTrue(p.s.a.repo.state.value.notifications.none { studentA.id in it.readBy })
        assertTrue(p.superPhone.repo.state.value.notifications.none { shopUser.id in it.readBy })
    }

    @Test
    fun signingInAsSomeoneElseOnTheSameDeviceDoesNotReuploadTheirAlerts() {
        val p = PaidShop()
        p.pay()
        val device = p.s.a.repo
        assertTrue(device.state.value.notifications.isNotEmpty())

        // The student signs out and the Super Admin signs in on the same device (it still holds the student's data).
        p.s.a.sync.stop()
        val putsBefore = cloud.puts.size
        val other = CloudSync(cloud, device, scope) { it.readBytes() }.also { syncs += it }
        other.start(superUser)

        assertEquals(emptyList<String>(), cloud.puts.drop(putsBefore).filter { it.startsWith("notifications/") })
        assertTrue("only the Super Admin's own alerts remain", device.state.value.notifications.all { it.isFor(superUser) })
        // ...and the payment is there to verify.
        assertEquals(com.katuonta.app.data.PaymentStatus.PENDING, device.state.value.payments.single().status)
    }

    @Test
    fun signingOutStopsSharing() {
        val superPhone = Phone(superUser).also { it.signIn() }
        superPhone.sync.stop()
        cloud.docs["platform"] = mutableMapOf("settings" to mapOf("id" to "settings", "json" to
            """{"gcashNumber":"09171234567","gcashName":"Later","commissionPercent":10.0}"""))
        assertEquals(PlatformSettings(), superPhone.repo.state.value.platform)
    }
}
