package com.katuonta.app.data.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Photos shared through the cloud. A photo saved on this phone is a file path; once shared it is referred to as
 * `cloud:<id>`, where `<id>` is the file's name. The image itself is a small JPEG in Firestore, downloaded the
 * first time it's shown and kept as `<photos dir>/<id>.jpg` (the same place photos picked on this phone are saved).
 */
object CloudPhotos {
    private const val PREFIX = "cloud:"

    /** Where photos are kept on this phone; set by the application. */
    var dir: File? = null

    /** The cloud, once the app has started it; null in tests or before sign-in. */
    var store: CloudStore? = null

    fun isRef(path: String) = path.startsWith(PREFIX)

    /** `…/photos/abc.jpg` → `cloud:abc`; an existing reference stays as it is. */
    fun refFor(path: String): String = if (isRef(path)) path else PREFIX + File(path).nameWithoutExtension

    /** The local file for [path] (a file path or a `cloud:` reference), downloading it first if needed. */
    suspend fun resolve(path: String): File? {
        if (!isRef(path)) return File(path).takeIf { it.exists() }
        val file = File(dir ?: return null, path.removePrefix(PREFIX) + ".jpg")
        if (file.exists()) return file
        val bytes = runCatching { store?.getPhoto(path.removePrefix(PREFIX)) }.getOrNull() ?: return null
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return file
    }

    /** Local file path used by [path] if it is already on this phone, so it isn't deleted as unused. */
    fun localFile(path: String): String? = if (isRef(path)) dir?.let { File(it, path.removePrefix(PREFIX) + ".jpg").absolutePath } else path

    /** Shrinks a picture so it fits comfortably in a Firestore document (well under 1 MB). */
    fun shrink(file: File, maxSide: Int = 1000): ByteArray? = runCatching {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap
        var quality = 75
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 600_000 && quality > 20)
        bytes
    }.getOrNull()
}
