package servando.contreras.buscadordecompaerosdeactividades.screens

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.utilities.canUseBiometrics
import servando.contreras.buscadordecompaerosdeactividades.utilities.showBiometricPrompt
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AuthViewModel

/*
 * Rutas de inicio de sesión. Cada "Route" toma su ViewModel y se lo conecta a la pantalla;
 * la pantalla solo dibuja y avisa qué tocó el usuario.
 */

@Composable
fun LoginRoute(
    onLoggedIn: () -> Unit,
    onForgotPassword: () -> Unit,
    onRegister: () -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    LoginScreen(
        onLogin = { email, password -> authViewModel.login(email, password, onSuccess = onLoggedIn) },
        loginError = authViewModel.loginError,
        onForgotPassword = onForgotPassword,
        onBiometric = { entrarConBiometria(context, authViewModel, onLoggedIn) },
        onRegister = onRegister
    )
}

@Composable
fun RegisterRoute(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    RegisterScreen(
        onBack = onBack,
        registerError = authViewModel.registerError,
        onRegister = { name, nickname, gender, email, birth, password, photo, biometric ->
            authViewModel.register(
                name, nickname, gender, email, birth, password, photo,
                onSuccess = {
                    authViewModel.updateBiometric(biometric)
                    onRegistered()
                }
            )
        }
    )
}

@Composable
fun ForgotPasswordRoute(
    onBack: () -> Unit,
    onPasswordChanged: () -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    ForgotPasswordScreen(
        onBack = onBack,
        error = authViewModel.forgotPasswordError,
        onSend = { email, newPassword ->
            authViewModel.resetPassword(email, newPassword, onSuccess = onPasswordChanged)
        }
    )
}

/** Revisa que la biometría esté activada y disponible; si sí, muestra el lector de huella o rostro. */
private fun entrarConBiometria(context: Context, authViewModel: AuthViewModel, onLoggedIn: () -> Unit) {
    val activity = context as? FragmentActivity
    when {
        !authViewModel.biometricEnabled ->
            authViewModel.showLoginError("La biometría está desactivada en Configuración.")
        activity == null || !canUseBiometrics(context) ->
            authViewModel.showLoginError("Este dispositivo no tiene huella o rostro configurados.")
        else -> showBiometricPrompt(
            activity,
            onSuccess = { authViewModel.loginWithBiometric(onSuccess = onLoggedIn) },
            onError = authViewModel::showLoginError
        )
    }
}
