package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class FotosSync(
    private val context: Context,
    db: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val usuarioDao = db.usuarioDao()
    private val consultados = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun miCorreo() = auth.currentUser?.email?.trim()?.lowercase()

    /** Sube mi foto (miniatura) a users/{uid}. No espera a la red para no trabar el guardado. */
    suspend fun publicarMiFoto() {
        val uid = auth.currentUser?.uid ?: return
        val correo = miCorreo() ?: return
        val uri = usuarioDao.buscarPorCorreo(correo)?.fotoUri ?: userDao.findByEmail(correo)?.photoUri
        val ref = firestore.collection(USERS).document(uid)
        val valor: Any = if (uri.isNullOrBlank()) {
            FieldValue.delete()
        } else {
            // si no se puede leer la foto (permiso vencido), no tocamos la que ya está en la nube
            withContext(Dispatchers.IO) { miniatura(uri) } ?: return
        }
        ref.set(mapOf("email" to correo, "photoBase64" to valor), SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "publicarMiFoto", it) }
    }

    /** Baja la foto de cada correo (una vez por sesión) y la deja en users.photoUri. */
    suspend fun bajarFotosDe(correos: Collection<String>) {
        val yo = miCorreo()
        for (correo in correos.map { it.trim().lowercase() }.distinct()) {
            if (correo.isBlank() || correo == yo || !consultados.add(correo)) continue
            try {
                val doc = firestore.collection(USERS)
                    .whereEqualTo("email", correo).limit(1).get().await()
                    .documents.firstOrNull()
                val base64 = doc?.getString("photoBase64")
                if (base64.isNullOrBlank()) continue
                val uri = withContext(Dispatchers.IO) { guardarArchivo(correo, base64) } ?: continue
                userDao.updatePhoto(correo, uri)
            } catch (e: CancellationException) {
                consultados.remove(correo)
                throw e
            } catch (e: Exception) {
                consultados.remove(correo)
                Log.w(TAG, "bajarFotosDe $correo", e)
            }
        }
    }

    private fun miniatura(uriTexto: String): String? {
        return runCatching {
            val uri = Uri.parse(uriTexto)
            val resolver = context.contentResolver
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
            if (limites.outWidth <= 0) return null
            var muestreo = 1
            while (minOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= LADO) muestreo *= 2
            val bmp = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestreo })
            } ?: return null
            val lado = minOf(bmp.width, bmp.height)
            val cuadrado = Bitmap.createBitmap(bmp, (bmp.width - lado) / 2, (bmp.height - lado) / 2, lado, lado)
            val final = Bitmap.createScaledBitmap(cuadrado, minOf(LADO, lado), minOf(LADO, lado), true)
            var calidad = 80
            var bytes: ByteArray
            do {
                val salida = ByteArrayOutputStream()
                final.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
                bytes = salida.toByteArray()
                calidad -= 15
            } while (bytes.size > 150_000 && calidad > 20)
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun guardarArchivo(correo: String, base64: String): String? {
        return runCatching {
            val dir = File(context.filesDir, "user_photos").apply { mkdirs() }
            val prefijo = MessageDigest.getInstance("SHA-1").digest(correo.toByteArray())
                .joinToString("") { "%02x".format(it) }.take(16)
            // el nombre cambia si la foto cambia, así Compose la vuelve a cargar
            val archivo = File(dir, "${prefijo}_${Integer.toHexString(base64.hashCode())}.jpg")
            if (!archivo.exists()) {
                archivo.writeBytes(Base64.decode(base64, Base64.DEFAULT))
                dir.listFiles { f -> f.name.startsWith(prefijo) && f != archivo }?.forEach { it.delete() }
            }
            Uri.fromFile(archivo).toString()
        }.getOrNull()
    }

    private companion object {
        const val TAG = "FotosSync"
        const val USERS = "users"
        const val LADO = 256
    }
}