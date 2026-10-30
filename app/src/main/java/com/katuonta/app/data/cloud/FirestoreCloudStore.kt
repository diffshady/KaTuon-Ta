package com.katuonta.app.data.cloud

import android.util.Log
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/** [CloudStore] on Firestore. Photos live in `photos/{id}` as a small compressed JPEG blob. */
class FirestoreCloudStore : CloudStore {
    private val db get() = FirebaseFirestore.getInstance()

    override suspend fun put(collection: String, id: String, fields: Map<String, Any?>) {
        // Not awaited: offline, the write is queued by Firestore and sent later instead of blocking the sync.
        db.collection(collection).document(id).set(fields).addOnFailureListener { Log.e(TAG, "Write to $collection/$id refused: ${it.message}"); CloudStatus.report("Couldn't save $collection to the cloud: ${it.message}") }
    }

    override suspend fun delete(collection: String, id: String) {
        db.collection(collection).document(id).delete().addOnFailureListener { Log.e(TAG, "Delete of $collection/$id refused: ${it.message}"); CloudStatus.report("Couldn't delete from $collection: ${it.message}") }
    }

    override fun listen(collection: String, query: CloudQuery, onChange: (List<CloudDoc>) -> Unit): Subscription {
        val ref = db.collection(collection)
        val q: Query = when (query) {
            CloudQuery.All -> ref
            is CloudQuery.Equals -> ref.whereEqualTo(query.field, query.value)
        }
        val registration = q.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Can't read $collection: ${error.message}"); CloudStatus.report("Couldn't load $collection from the cloud: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot != null) onChange(snapshot.documents.map { CloudDoc(it.id, it.data.orEmpty()) })
        }
        return Subscription { registration.remove() }
    }

    override suspend fun putPhoto(id: String, jpeg: ByteArray) {
        db.collection(PHOTOS).document(id).set(mapOf("data" to Blob.fromBytes(jpeg))).addOnFailureListener { Log.e(TAG, "Photo $id refused: ${it.message}"); CloudStatus.report("Couldn't save a photo to the cloud: ${it.message}") }
    }

    override suspend fun getPhoto(id: String): ByteArray? =
        db.collection(PHOTOS).document(id).get().await().getBlob("data")?.toBytes()

    private companion object {
        const val TAG = "CloudStore"
        const val PHOTOS = "photos"
    }
}
