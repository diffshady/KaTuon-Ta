package com.katuonta.app.data.cloud

/** One document read from the cloud: its id and fields. */
data class CloudDoc(val id: String, val fields: Map<String, Any?>)

/** What a signed-in user is allowed to read from a collection (must match the Firestore security rules). */
sealed class CloudQuery {
    data object All : CloudQuery()
    data class Equals(val field: String, val value: Any) : CloudQuery()
}

/** Stops a listener. */
fun interface Subscription {
    fun cancel()
}

/** The few cloud operations [CloudSync] needs; backed by Firestore in the app and by a fake in tests. */
interface CloudStore {
    suspend fun put(collection: String, id: String, fields: Map<String, Any?>)

    suspend fun delete(collection: String, id: String)

    /** Calls [onChange] with every matching document each time the result changes (first call = current contents). */
    fun listen(collection: String, query: CloudQuery, onChange: (List<CloudDoc>) -> Unit): Subscription

    suspend fun putPhoto(id: String, jpeg: ByteArray)

    suspend fun getPhoto(id: String): ByteArray?
}
