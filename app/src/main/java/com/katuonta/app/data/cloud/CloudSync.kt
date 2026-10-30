package com.katuonta.app.data.cloud

import android.util.Log
import com.katuonta.app.data.AppNotification
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.Payment
import com.katuonta.app.data.Payout
import com.katuonta.app.data.PlatformSettings
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.Promotion
import com.katuonta.app.data.Registration
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.Review
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** A shop's application (permit details), kept apart from the public listing so students never see it. */
@Serializable
data class PlaceApplication(val placeId: String, val registration: Registration)

/**
 * Shares shops, applications, menus, promotions and the GCash settings between phones through the cloud.
 *
 * For each kind of data ([Spec]) it does two things while someone is signed in:
 *  - listens to what that person is allowed to read and merges it into the local state, and
 *  - uploads whatever that person is allowed to change when the local state differs from what the cloud has.
 *
 * Remote copies replace local ones (last write wins); things created here and not uploaded yet are kept.
 * Nothing is uploaded for a kind of data until its first cloud snapshot has arrived, so a phone with stale
 * data can't overwrite newer cloud data.
 */
class CloudSync(
    private val store: CloudStore,
    private val repo: StudyHubRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1)),
    private val shrinkPhoto: (File) -> ByteArray? = CloudPhotos::shrink
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val uploadedPhotos = mutableSetOf<String>()

    /** Everything known about the signed-in session; replaced on every sign-in so stale callbacks do nothing. */
    private class Session(val user: UserAccount) {
        /** collection → id → the cloud JSON as last seen in (or sent to) the cloud. */
        val synced = mutableMapOf<String, MutableMap<String, String>>()
        val ready = mutableSetOf<String>()

        /** collection → ids this phone has uploaded; if the cloud later doesn't show them to this user, they leave the local state. */
        val uploaded = mutableMapOf<String, MutableSet<String>>()
        var registrations = emptyMap<String, Registration>()
    }

    @Volatile private var current: Session? = null
    private var subscriptions = emptyList<Subscription>()
    private var collector: Job? = null

    private abstract inner class Spec<T : Any>(val collection: String, val serializer: KSerializer<T>, val deletable: Boolean) {
        abstract fun id(item: T): String
        abstract fun query(user: UserAccount): CloudQuery?
        abstract fun writable(item: T, user: UserAccount): Boolean
        abstract fun items(state: StudyHubState): List<T>
        abstract fun withItems(state: StudyHubState, items: List<T>, session: Session): StudyHubState

        /** The form stored in the cloud: private parts removed, photos turned into `cloud:` references. */
        abstract fun toCloud(item: T): T
        open fun fields(item: T): Map<String, Any?> = emptyMap()
        open fun photos(item: T): List<String> = emptyList()
        open fun received(items: List<T>, session: Session) {}

        /** Who may delete an item from the cloud; by default whoever may change it. */
        open fun canDelete(item: T, user: UserAccount): Boolean = writable(item, user)

        /** Whether something that exists only on this phone (not in the cloud) is kept and uploaded for [user]. */
        open fun keepPending(item: T, user: UserAccount): Boolean = writable(item, user)

        fun encode(item: T): String = json.encodeToString(serializer, toCloud(item))
        fun decode(text: String): T? = runCatching { json.decodeFromString(serializer, text) }.getOrNull()
    }

    private val placeSpec = object : Spec<StudyPlace>("places", StudyPlace.serializer(), deletable = false) {
        override fun id(item: StudyPlace) = item.id
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.All
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("id", it) }
            UserRole.STUDENT -> CloudQuery.Equals("status", PlaceStatus.APPROVED.name)
        }
        override fun writable(item: StudyPlace, user: UserAccount) = ownsPlace(user, item.id)
        override fun items(state: StudyHubState) = state.places
        override fun withItems(state: StudyHubState, items: List<StudyPlace>, session: Session) = state.copy(
            places = items.map { p ->
                // Applications arrive separately; keep whatever we already have for the place.
                p.copy(registration = p.registration ?: state.places.find { it.id == p.id }?.registration ?: session.registrations[p.id])
            }
        )
        override fun toCloud(item: StudyPlace) = item.copy(
            registration = null,
            coverPhoto = item.coverPhoto?.let(CloudPhotos::refFor),
            logoPhoto = item.logoPhoto?.let(CloudPhotos::refFor)
        )
        override fun fields(item: StudyPlace) = mapOf("status" to item.status.name)
        override fun photos(item: StudyPlace) = listOfNotNull(item.coverPhoto, item.logoPhoto)
    }

    private val applicationSpec = object : Spec<PlaceApplication>("applications", PlaceApplication.serializer(), deletable = false) {
        override fun id(item: PlaceApplication) = item.placeId
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.All
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("id", it) }
            UserRole.STUDENT -> null
        }
        override fun writable(item: PlaceApplication, user: UserAccount) = ownsPlace(user, item.placeId)
        override fun items(state: StudyHubState) = state.places.mapNotNull { p -> p.registration?.let { PlaceApplication(p.id, it) } }
        override fun received(items: List<PlaceApplication>, session: Session) {
            session.registrations = items.associate { it.placeId to it.registration }
        }
        override fun withItems(state: StudyHubState, items: List<PlaceApplication>, session: Session) = state.copy(
            places = state.places.map { p -> session.registrations[p.id]?.let { p.copy(registration = it) } ?: p }
        )
        override fun toCloud(item: PlaceApplication) =
            item.copy(registration = item.registration.copy(permitPhoto = item.registration.permitPhoto?.let(CloudPhotos::refFor)))
        override fun photos(item: PlaceApplication) = listOfNotNull(item.registration.permitPhoto)
    }

    private val menuSpec = object : Spec<MenuItem>("menu", MenuItem.serializer(), deletable = true) {
        override fun id(item: MenuItem) = item.id
        override fun query(user: UserAccount) = CloudQuery.All
        override fun writable(item: MenuItem, user: UserAccount) = ownsPlace(user, item.studyPlaceId)
        override fun items(state: StudyHubState) = state.menu
        override fun withItems(state: StudyHubState, items: List<MenuItem>, session: Session) = state.copy(menu = items)
        override fun toCloud(item: MenuItem) = item.copy(photo = item.photo?.let(CloudPhotos::refFor))
        override fun fields(item: MenuItem) = mapOf("studyPlaceId" to item.studyPlaceId)
        override fun photos(item: MenuItem) = listOfNotNull(item.photo)
    }

    private val promotionSpec = object : Spec<Promotion>("promotions", Promotion.serializer(), deletable = true) {
        override fun id(item: Promotion) = item.id
        override fun query(user: UserAccount) = CloudQuery.All
        override fun writable(item: Promotion, user: UserAccount) = ownsPlace(user, item.studyPlaceId)
        override fun items(state: StudyHubState) = state.promotions
        override fun withItems(state: StudyHubState, items: List<Promotion>, session: Session) = state.copy(promotions = items)
        override fun toCloud(item: Promotion) = item
        override fun fields(item: Promotion) = mapOf("studyPlaceId" to item.studyPlaceId)
    }

    /** A booking in full: the student who made it, the shop it is for, and the Super Admin can see it. */
    private val reservationSpec = object : Spec<Reservation>("reservations", Reservation.serializer(), deletable = false) {
        override fun id(item: Reservation) = item.id
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.All
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("studyPlaceId", it) }
            UserRole.STUDENT -> CloudQuery.Equals("studentId", user.id)
        }
        override fun writable(item: Reservation, user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> true
            UserRole.SHOP_ADMIN -> user.studyPlaceId == item.studyPlaceId
            UserRole.STUDENT -> item.studentId == user.id
        }
        override fun items(state: StudyHubState) = state.reservations.filter { !it.slotOnly }
        override fun withItems(state: StudyHubState, items: List<Reservation>, session: Session) = state.copy(
            // Availability-only entries stay, except where the full booking has now arrived.
            reservations = items + state.reservations.filter { it.slotOnly && items.none { r -> r.id == it.id } }
        )
        override fun toCloud(item: Reservation) = item
        override fun fields(item: Reservation) = mapOf(
            "studentId" to item.studentId,
            "studyPlaceId" to item.studyPlaceId,
            "status" to item.status.name,
            "totalPrice" to item.totalPrice
        )
    }

    /**
     * What everyone may know about a booking: which table is taken when. Students use these to see what is free
     * without getting other students' names, notes or bills.
     */
    private val slotSpec = object : Spec<Reservation>("slots", Reservation.serializer(), deletable = false) {
        override fun id(item: Reservation) = item.id
        override fun query(user: UserAccount) = CloudQuery.All
        override fun writable(item: Reservation, user: UserAccount) = reservationSpec.writable(item, user)
        override fun items(state: StudyHubState) = state.reservations.filter { !it.slotOnly }
        override fun withItems(state: StudyHubState, items: List<Reservation>, session: Session): StudyHubState {
            val real = state.reservations.filter { !it.slotOnly }
            val realIds = real.map { it.id }.toSet()
            return state.copy(reservations = real + items.filter { it.id !in realIds }.map { it.copy(slotOnly = true) })
        }
        override fun toCloud(item: Reservation) = item.copy(
            studentId = "", studentName = "", notes = "", statusNote = "", hiddenByStudent = false,
            history = emptyList(), extras = emptyList(), slotOnly = true
        )
        override fun fields(item: Reservation) = mapOf(
            "studentId" to item.studentId,
            "studyPlaceId" to item.studyPlaceId,
            "status" to item.status.name
        )
    }

    /** Reviews are public; a student writes their own and the shop replies. */
    private val reviewSpec = object : Spec<Review>("reviews", Review.serializer(), deletable = true) {
        override fun id(item: Review) = item.id
        override fun query(user: UserAccount) = CloudQuery.All
        override fun writable(item: Review, user: UserAccount) = item.studentId == user.id || ownsPlace(user, item.studyPlaceId)
        // Shop owners may reply but not delete.
        override fun canDelete(item: Review, user: UserAccount) = item.studentId == user.id || user.role == UserRole.SUPER_ADMIN
        override fun items(state: StudyHubState) = state.reviews
        override fun withItems(state: StudyHubState, items: List<Review>, session: Session) = state.copy(reviews = items)
        override fun toCloud(item: Review) = item
        override fun fields(item: Review) = mapOf("studentId" to item.studentId, "studyPlaceId" to item.studyPlaceId)
    }

    /**
     * Payments: the student who paid, the shop it is for, and the Super Admin can see them. A student submits one as
     * PENDING; only the Super Admin confirms it (the security rules enforce that).
     */
    private val paymentSpec = object : Spec<Payment>("payments", Payment.serializer(), deletable = false) {
        override fun id(item: Payment) = item.id
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.All
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("studyPlaceId", it) }
            UserRole.STUDENT -> CloudQuery.Equals("studentId", user.id)
        }
        override fun writable(item: Payment, user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> true
            UserRole.SHOP_ADMIN -> item.studyPlaceId.isNotBlank() && item.studyPlaceId == user.studyPlaceId
            UserRole.STUDENT -> item.studentId.isNotBlank() && item.studentId == user.id
        }
        override fun items(state: StudyHubState) = state.payments.filter { it.studyPlaceId.isNotBlank() }
        override fun withItems(state: StudyHubState, items: List<Payment>, session: Session) = state.copy(payments = items)
        override fun toCloud(item: Payment) = item
        override fun fields(item: Payment) = mapOf(
            "studentId" to item.studentId,
            "studyPlaceId" to item.studyPlaceId,
            "reservationId" to item.reservationId,
            "status" to item.status,
            "amount" to item.amount,
            "refundAmount" to item.refundAmount,
            "viaPlatform" to item.viaPlatform
        )
    }

    /** Money StudyHub sent to a shop; recorded by the Super Admin and visible to that shop. */
    private val payoutSpec = object : Spec<Payout>("payouts", Payout.serializer(), deletable = false) {
        override fun id(item: Payout) = item.id
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.All
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("studyPlaceId", it) }
            UserRole.STUDENT -> null
        }
        override fun writable(item: Payout, user: UserAccount) = user.role == UserRole.SUPER_ADMIN
        override fun items(state: StudyHubState) = state.payouts
        override fun withItems(state: StudyHubState, items: List<Payout>, session: Session) = state.copy(payouts = items)
        override fun toCloud(item: Payout) = item
        override fun fields(item: Payout) = mapOf("studyPlaceId" to item.studyPlaceId)
    }

    /**
     * In-app alerts. Whoever causes one creates it (a student's payment alerts the Super Admin and the shop); each
     * person then reads only what is addressed to them and marks it read.
     */
    private val notificationSpec = object : Spec<AppNotification>("notifications", AppNotification.serializer(), deletable = false) {
        override fun id(item: AppNotification) = item.id
        override fun query(user: UserAccount) = when (user.role) {
            UserRole.SUPER_ADMIN -> CloudQuery.Equals("toSuperAdmins", true)
            UserRole.SHOP_ADMIN -> user.studyPlaceId?.let { CloudQuery.Equals("toPlaceId", it) }
            UserRole.STUDENT -> CloudQuery.Equals("toUserId", user.id)
        }
        override fun writable(item: AppNotification, user: UserAccount) = true
        // Alerts for other people that are still sitting on this device (from an earlier sign-in) are not ours to upload.
        override fun keepPending(item: AppNotification, user: UserAccount) = item.isFor(user)
        override fun items(state: StudyHubState) = state.notifications
        override fun withItems(state: StudyHubState, items: List<AppNotification>, session: Session) =
            state.copy(notifications = items.takeLast(300))
        override fun toCloud(item: AppNotification) = item
        override fun fields(item: AppNotification) = mapOf(
            "toUserId" to item.toUserId,
            "toPlaceId" to item.toPlaceId,
            "toSuperAdmins" to item.toSuperAdmins
        )
    }

    /** One document, `platform/settings`: the GCash account students pay and the commission. */
    private val platformSpec = object : Spec<PlatformSettings>("platform", PlatformSettings.serializer(), deletable = false) {
        override fun id(item: PlatformSettings) = PLATFORM_ID
        override fun query(user: UserAccount) = CloudQuery.All
        override fun writable(item: PlatformSettings, user: UserAccount) = user.role == UserRole.SUPER_ADMIN
        override fun items(state: StudyHubState) = if (state.platform.configured) listOf(state.platform) else emptyList()
        override fun withItems(state: StudyHubState, items: List<PlatformSettings>, session: Session) =
            state.copy(platform = items.firstOrNull() ?: PlatformSettings())
        override fun toCloud(item: PlatformSettings) = item.copy(gcashQr = item.gcashQr?.let(CloudPhotos::refFor))
        override fun photos(item: PlatformSettings) = listOfNotNull(item.gcashQr)
    }

    private val specs: List<Spec<*>> = listOf(
        placeSpec, applicationSpec, menuSpec, promotionSpec, platformSpec, reservationSpec, slotSpec, reviewSpec,
        paymentSpec, payoutSpec, notificationSpec
    )

    private fun ownsPlace(user: UserAccount, placeId: String) =
        user.role == UserRole.SUPER_ADMIN || (user.role == UserRole.SHOP_ADMIN && user.studyPlaceId == placeId)

    /** Starts sharing for [account] (call after sign-in). */
    fun start(account: UserAccount) {
        stop()
        val session = Session(account)
        current = session
        subscriptions = specs.mapNotNull { spec -> listenTo(spec, session) }
        collector = scope.launch { repo.state.collect { push(session) } }
    }

    /** Stops sharing (call on sign-out). */
    fun stop() {
        subscriptions.forEach { it.cancel() }
        subscriptions = emptyList()
        collector?.cancel()
        collector = null
        current = null
    }

    private fun <T : Any> listenTo(spec: Spec<T>, session: Session): Subscription? {
        val query = spec.query(session.user) ?: return null
        return store.listen(spec.collection, query) { docs -> scope.launch { onRemote(spec, session, docs) } }
    }

    /** The cloud's copy of [spec]'s data changed: merge it into the local state. */
    private suspend fun <T : Any> onRemote(s: Spec<T>, ses: Session, docs: List<CloudDoc>) {
        mutex.withLock {
            if (current !== ses) return
            val remote = docs.mapNotNull { d -> (d.fields["json"] as? String)?.let(s::decode) }
            val known = ses.synced.getOrPut(s.collection) { mutableMapOf() }
            val sent = ses.uploaded.getOrPut(s.collection) { mutableSetOf() }
            val previous = known.keys.toSet() + sent
            known.clear()
            remote.forEach { known[s.id(it)] = s.encode(it) }
            ses.ready += s.collection
            s.received(remote, ses)
            val remoteIds = remote.map(s::id).toSet()
            repo.mergeRemote { state ->
                // Keep what this person created here and hasn't uploaded yet; everything else follows the cloud.
                val pending = s.items(state).filter { s.id(it) !in remoteIds && s.id(it) !in previous && s.keepPending(it, ses.user) }
                s.withItems(state, remote + pending, ses)
            }
            // The cloud has now been heard from, so anything created here before this moment can be uploaded.
            // (The state may be unchanged by the merge, so the state collector alone wouldn't notice.)
            pushSpec(s, ses, repo.state.value)
        }
    }

    /** Uploads (and deletes) whatever differs between the local state and the cloud. */
    private suspend fun push(session: Session) {
        mutex.withLock {
            if (current !== session) return
            val state = repo.state.value
            specs.forEach { pushSpec(it, session, state) }
        }
    }

    private suspend fun <T : Any> pushSpec(spec: Spec<T>, session: Session, state: StudyHubState) {
        if (spec.collection !in session.ready) return
        val known = session.synced.getOrPut(spec.collection) { mutableMapOf() }
        val local = spec.items(state)
        for (item in local) {
            if (!spec.writable(item, session.user)) continue
            val id = spec.id(item)
            val body = spec.encode(item)
            if (known[id] == body) continue
            runCatching {
                spec.photos(item).forEach { uploadPhoto(it) }
                store.put(spec.collection, id, spec.fields(item) + mapOf("id" to id, "json" to body))
                known[id] = body
                session.uploaded.getOrPut(spec.collection) { mutableSetOf() }.add(id)
            }.onFailure { Log.e(TAG, "Couldn't upload ${spec.collection}/$id", it) }
        }
        if (spec.deletable) {
            val localIds = local.map(spec::id).toSet()
            for ((id, body) in known.toMap()) {
                if (id in localIds) continue
                val old = spec.decode(body) ?: continue
                if (!spec.canDelete(old, session.user)) continue
                runCatching {
                    store.delete(spec.collection, id)
                    known.remove(id)
                }.onFailure { Log.e(TAG, "Couldn't delete ${spec.collection}/$id", it) }
            }
        }
    }

    private suspend fun uploadPhoto(path: String) {
        if (CloudPhotos.isRef(path)) return
        val id = File(path).nameWithoutExtension
        if (id in uploadedPhotos) return
        val file = File(path)
        if (!file.exists()) return
        val bytes = shrinkPhoto(file) ?: return
        store.putPhoto(id, bytes)
        uploadedPhotos += id
    }



    private companion object {
        const val TAG = "CloudSync"
        const val PLATFORM_ID = "settings"
    }
}
