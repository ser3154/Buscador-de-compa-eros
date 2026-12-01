package servando.contreras.buscadordecompaerosdeactividades.screens

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideTextField
import servando.contreras.buscadordecompaerosdeactividades.componenets.OutlineButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.PrimaryButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.SoftButton
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBackground
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBorder
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideDark
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideTeal

@Composable
fun LoginScreen(
    onLogin: (email: String, password: String) -> Unit,
    loginError: String? = null,
    onForgotPassword: () -> Unit,
    onBiometric: () -> Unit,
    onRegister: () -> Unit
){
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loginAttempted by remember { mutableStateOf(false) }
    val emailError = when {
        !loginAttempted -> null
        email.isBlank() -> "Escribe tu correo electrónico."
        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Introduce un correo electrónico válido."
        else -> null
    }
    val passwordError = if (loginAttempted && password.isBlank()) "Escribe tu contraseña." else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text("Bienvenido", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(26.dp))
        Image(
            painter = painterResource(R.drawable.login_image),
            contentDescription = "Amigos compartiendo un picnic en el parque",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(12.dp))
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "Tu gente. \nTus próximos planes.",
            fontSize = 30.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            color = CoincideDark
        )
        Spacer(Modifier.height(16.dp))
        Text("Encuentra con quién hacer eso que te gusta.", fontSize = 12.sp, color = CoincideHint)
        Spacer(Modifier.height(20.dp))

        CoincideTextField(
            label = "Correo electrónico",
            value = email,
            onValueChange = { email = it },
            placeholder = "hola@tucorreo.com",
            keyboardType = KeyboardType.Email
        )
        if (emailError != null) {
            Spacer(Modifier.height(4.dp))
            Text(emailError, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            label = "Contraseña",
            value = password,
            onValueChange = { password = it },
            placeholder = "Introduce tu contraseña",
            isPassword = true
        )
        if (passwordError != null) {
            Spacer(Modifier.height(4.dp))
            Text(passwordError, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
        }
        if (loginError != null) {
            Spacer(Modifier.height(4.dp))
            Text(loginError, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onForgotPassword,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, CoincideBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = CoincideTeal
            )
        ) {
            Text("¿Olvidaste tu\ncontraseña?", fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Entrar", onClick = {
            loginAttempted = true
            val validEmail = email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
            if (validEmail && password.isNotBlank()) {
                onLogin(email.trim(), password)
            }
        })

        Spacer(Modifier.height(12.dp))
        Text(
            "O entra con tu huella",
            fontSize = 11.sp,
            color = CoincideHint,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(8.dp))
        SoftButton("Usar biometría", onClick = onBiometric)
        Spacer(Modifier.height(12.dp))
        OutlineButton("Crear cuenta", onClick = onRegister)
        Spacer(Modifier.height(16.dp))
    }
}
