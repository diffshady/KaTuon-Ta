package com.katuonta.app

import android.app.Application
import com.katuonta.app.data.StudyHubRepository

class StudyHubApplication : Application() {
    val repository: StudyHubRepository by lazy { StudyHubRepository() }
}
