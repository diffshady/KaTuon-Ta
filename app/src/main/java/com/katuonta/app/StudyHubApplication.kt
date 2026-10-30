package com.katuonta.app

import android.app.Application
import com.katuonta.app.data.StateStore
import com.katuonta.app.data.auth.AuthService
import com.katuonta.app.data.auth.EmailJsSender
import com.katuonta.app.data.auth.FirebaseAuthBackend
import com.katuonta.app.data.auth.FirestoreProfileStore
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.cloud.CloudPhotos
import com.katuonta.app.data.cloud.CloudSync
import com.katuonta.app.data.cloud.FirestoreCloudStore
import com.katuonta.app.data.withoutDemoData

class StudyHubApplication : Application() {
    val authService: AuthService by lazy {
        AuthService(
            backend = FirebaseAuthBackend(this),
            profiles = FirestoreProfileStore(),
            email = EmailJsSender(BuildConfig.EMAILJS_SERVICEID, BuildConfig.EMAILJS_TEMPLATEID, BuildConfig.EMAILJS_PUBLICKEY)
        )
    }

    val repository: StudyHubRepository by lazy {
        CloudPhotos.dir = java.io.File(filesDir, "photos")
        val store = StateStore(this)
        StudyHubRepository(initial = store.load()?.let(::withoutDemoData)).also { store.follow(it.state) }
    }

    /** Shares shops, menus and settings between phones while someone is signed in. */
    val cloud: CloudSync by lazy {
        val store = FirestoreCloudStore()
        CloudPhotos.store = store
        CloudSync(store, repository)
    }
}
