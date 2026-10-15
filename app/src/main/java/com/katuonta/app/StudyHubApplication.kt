package com.katuonta.app

import android.app.Application
import com.katuonta.app.data.StateStore
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.withSeedLocations

class StudyHubApplication : Application() {
    val repository: StudyHubRepository by lazy {
        val store = StateStore(this)
        StudyHubRepository(initial = store.load()?.let(::withSeedLocations)).also { store.follow(it.state) }
    }
}
