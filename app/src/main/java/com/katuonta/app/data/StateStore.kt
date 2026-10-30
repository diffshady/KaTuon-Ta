package com.katuonta.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Keeps [StudyHubState] in a JSON file so accounts, listings, bookings and photos survive app restarts.
 * Uploaded photo files that nothing points to any more are deleted.
 */
class StateStore(context: Context) {
    private val file = File(context.filesDir, "studyhub_state.json")
    private val photoDir = File(context.filesDir, "photos")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** The saved state, or null on first launch or if the file can't be read. */
    fun load(): StudyHubState? {
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(StudyHubState.serializer(), file.readText()) }
            .onFailure { Log.e(TAG, "Couldn't read saved data; starting from the demo seed", it) }
            .getOrNull()
            ?.also(::deleteUnusedPhotos)
    }

    /** Saves every change to [state] in the background, deleting photos that were removed or replaced. */
    fun follow(state: StateFlow<StudyHubState>) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1)).launch {
            var previous: StudyHubState? = null
            state.collect { current ->
                if (previous != null) save(current)
                previous?.let { old -> (photosIn(old) - photosIn(current)).forEach { File(it).delete() } }
                previous = current
            }
        }
    }

    private fun save(state: StudyHubState) {
        runCatching {
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(json.encodeToString(StudyHubState.serializer(), state))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }.onFailure { Log.e(TAG, "Couldn't save data", it) }
    }

    /** On start-up nothing is mid-edit, so any photo not used by saved data (e.g. picked but never saved) can go. */
    private fun deleteUnusedPhotos(state: StudyHubState) {
        val used = photosIn(state)
        photoDir.listFiles()?.filter { it.absolutePath !in used }?.forEach { it.delete() }
    }

    private fun photosIn(state: StudyHubState): Set<String> =
        (state.places.flatMap { listOf(it.coverPhoto, it.logoPhoto, it.registration?.permitPhoto) } + state.menu.map { it.photo } + state.platform.gcashQr)
            .filterNotNull()
            .mapNotNull { com.katuonta.app.data.cloud.CloudPhotos.localFile(it) }
            .toSet()

    private companion object {
        const val TAG = "StateStore"
    }
}
