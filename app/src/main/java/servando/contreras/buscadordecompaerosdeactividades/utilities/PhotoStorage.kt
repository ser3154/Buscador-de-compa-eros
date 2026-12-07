package servando.contreras.buscadordecompaerosdeactividades.utilities

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File.createTempFile("selfie_", ".jpg", dir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun copyToInternalStorage(context: Context, source: Uri, folder: String = "profile_photos"): String? = runCatching {
    val dir = File(context.filesDir, folder).apply { mkdirs() }
    val file = File(dir, "${UUID.randomUUID()}.jpg")
    context.contentResolver.openInputStream(source)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    } ?: return null
    Uri.fromFile(file).toString()
}.getOrNull()