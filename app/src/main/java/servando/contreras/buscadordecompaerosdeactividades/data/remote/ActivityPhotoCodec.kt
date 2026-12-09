package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File

/** Convierte fotos locales de actividades a Base64 compacto para Firestore y las reconstruye en caché local. */
internal object ActivityPhotoCodec {

    fun encodeToBase64(uriTexto: String?): String? {
        val ruta = uriTexto?.let { Uri.parse(it).path } ?: return null
        val archivo = File(ruta)
        if (!archivo.exists() || !archivo.canRead()) return null

        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, limites)
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null

        var muestreo = 1
        while (limites.outWidth / muestreo > 1024 || limites.outHeight / muestreo > 1024) muestreo *= 2
        val bitmap = BitmapFactory.decodeFile(
            ruta,
            BitmapFactory.Options().apply { inSampleSize = muestreo }
        ) ?: return null

        var calidad = 75
        var bytes: ByteArray
        do {
            val salida = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
            bytes = salida.toByteArray()
            calidad -= 15
        } while (bytes.size > 500_000 && calidad > 10)
        bitmap.recycle()
        if (bytes.size > 500_000) return null
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decodeToLocalFile(context: Context, remoteId: String, base64: String?, actual: String?): String? {
        if (actual != null && File(Uri.parse(actual).path.orEmpty()).exists()) return actual
        if (base64.isNullOrBlank()) return actual
        return runCatching {
            val carpeta = File(context.filesDir, "activity_photos").apply { mkdirs() }
            val archivo = File(carpeta, "$remoteId.jpg")
            archivo.writeBytes(Base64.decode(base64, Base64.DEFAULT))
            Uri.fromFile(archivo).toString()
        }.getOrDefault(actual)
    }
}
