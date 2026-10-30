package com.katuonta.app.data.cloud

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Problems talking to the cloud (e.g. a refused write), so the app can tell the user instead of failing silently. */
object CloudStatus {
    private val _problems = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val problems: SharedFlow<String> = _problems

    fun report(message: String) {
        _problems.tryEmit(message)
    }
}
