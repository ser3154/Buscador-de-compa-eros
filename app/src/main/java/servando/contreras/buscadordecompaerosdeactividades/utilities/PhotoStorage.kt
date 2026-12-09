package servando.contreras.buscadordecompaerosdeactividades.utilities

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

private const val MAX_PHOTO_BYTES = 10L * 1024L * 1024L

fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File.createTempFile("selfie_", ".jpg", dir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/**
 * Copia una foto elegida por el usuario al almacenamiento interno de la app.
 * Rechaza archivos ilegibles, sin permiso vigente o mayores a 10 MB para evitar fallos al mostrarla.
 */
fun copyToInternalStorage(context: Context, source: Uri, folder: String = "profile_photos"): String? = runCatching {
    val dir = File(context.filesDir, folder).apply { mkdirs() }
    val file = File(dir, "${UUID.randomUUID()}.jpg")
    var totalBytes = 0L
    val copied = context.contentResolver.openInputStream(source)?.use { input ->
        file.outputStream().use { output ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                totalBytes += read
                if (totalBytes > MAX_PHOTO_BYTES) return@use false
                output.write(buffer, 0, read)
            }
            true
        }
    } ?: false

    if (!copied || totalBytes == 0L) {
        file.delete()
        return null
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        file.delete()
        return null
    }
    Uri.fromFile(file).toString()
}.getOrNull()
