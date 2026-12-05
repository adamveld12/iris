package app.iris

import android.content.ContentResolver
import android.content.ContentValues
import android.provider.MediaStore
import java.io.File

interface ClipStore {
    fun save(file: File)
}

/** Copies the clip into the gallery under Movies/Iris. */
class MediaStoreClipStore(private val resolver: ContentResolver) : ClipStore {
    override fun save(file: File) {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "IRIS_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Iris")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
    }
}
