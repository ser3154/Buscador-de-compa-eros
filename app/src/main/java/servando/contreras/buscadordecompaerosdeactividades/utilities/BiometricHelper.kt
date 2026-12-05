package servando.contreras.buscadordecompaerosdeactividades.utilities


import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

private const val AUTH = BiometricManager.Authenticators.BIOMETRIC_WEAK

fun canUseBiometrics(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    title: String = "Entrar a coincide.",
    negativeText: String = "Usar contraseña",
    onNegative: () -> Unit = {}
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            when (errorCode) {
                BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onNegative()
                BiometricPrompt.ERROR_USER_CANCELED -> Unit
                else -> onError(errString.toString())
            }
        }
    })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle("Usa tu huella o tu rostro")
        .setNegativeButtonText(negativeText)
        .setAllowedAuthenticators(AUTH)
        .build()
    prompt.authenticate(info)
}