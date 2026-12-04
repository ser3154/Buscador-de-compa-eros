package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.BackButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideTextField
import servando.contreras.buscadordecompaerosdeactividades.componenets.OutlineButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.PrimaryButton
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBackground
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideDark
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    error: String? = null,
    onSend: (email: String, newPassword: String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }

    val emailError = Validar.correo(email)
    val passwordError = Validar.contrasenaNueva(newPassword)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("Recuperar contraseña", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        }

        Spacer(Modifier.height(20.dp))
        Text("¿Olvidaste tu contraseña?", fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        Text(
            "No pasa nada. Escribe tu correo y la nueva contraseña que quieres usar.",
            fontSize = 15.sp, color = CoincideHint
        )
        Spacer(Modifier.height(16.dp))

        CoincideTextField(
            label = "Correo electrónico",
            value = email,
            onValueChange = { email = Filtro.correo(it) },
            placeholder = "hola@tucorreo.com",
            keyboardType = KeyboardType.Email,
            isError = showErrors && emailError != null,
            helper = if (showErrors) emailError else null
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            label = "Nueva contraseña",
            value = newPassword,
            onValueChange = { newPassword = Filtro.contrasena(it) },
            placeholder = "Crea una contraseña",
            isPassword = true,
            isError = showErrors && passwordError != null,
            helper = if (showErrors) passwordError else null
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Cambiar contraseña", onClick = {
            showErrors = true
            if (emailError == null && passwordError == null) onSend(email.trim(), newPassword)
        })
        Spacer(Modifier.height(12.dp))
        OutlineButton("Volver a iniciar sesión", onClick = onBack)
    }
}
