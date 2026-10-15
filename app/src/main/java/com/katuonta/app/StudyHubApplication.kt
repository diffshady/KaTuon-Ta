package com.katuonta.app

import android.app.Application
import com.katuonta.app.data.StateStore
import com.katuonta.app.data.auth.AuthService
import com.katuonta.app.data.auth.EmailJsSender
import com.katuonta.app.data.auth.FirebaseAuthBackend
import com.katuonta.app.data.auth.FirestoreProfileStore
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.withSeedLocations

class StudyHubApplication : Application() {
    val authService: AuthService by lazy {
        AuthService(
            backend = FirebaseAuthBackend(this),
            profiles = FirestoreProfileStore(),
            email = EmailJsSender(BuildConfig.EMAILJS_SERVICEID, BuildConfig.EMAILJS_TEMPLATEID, BuildConfig.EMAILJS_PUBLICKEY)
        )
    }

    val repository: StudyHubRepository by lazy {
        val store = StateStore(this)
        StudyHubRepository(initial = store.load()?.let(::withSeedLocations)).also { store.follow(it.state) }
    }
}
