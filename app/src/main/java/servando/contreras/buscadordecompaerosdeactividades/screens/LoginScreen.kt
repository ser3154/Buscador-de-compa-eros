package servando.contreras.buscadordecompaerosdeactividades.screens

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
import androidx.compose.runtime.saveable.rememberSaveable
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
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar

@Composable
fun LoginScreen(
    onLogin: (email: String, password: String) -> Unit,
    loginError: String? = null,
    onForgotPassword: () -> Unit,
    onBiometric: () -> Unit,
    onRegister: () -> Unit
){
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val emailError = Validar.correo(email)
    val passwordError = if (password.isEmpty()) "Escribe tu contraseña." else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text("Bienvenido", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(14.dp))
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
        Spacer(Modifier.height(10.dp))
        Text("Encuentra con quién hacer eso que te gusta.", fontSize = 15.sp, color = CoincideHint)
        Spacer(Modifier.height(20.dp))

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
            label = "Contraseña",
            value = password,
            onValueChange = { password = Filtro.contrasena(it) },
            placeholder = "Introduce tu contraseña",
            isPassword = true,
            isError = showErrors && passwordError != null,
            helper = if (showErrors) passwordError else null
        )
        if (loginError != null) {
            Spacer(Modifier.height(10.dp))
            Text(loginError, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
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
            Text("¿Olvidaste tu contraseña?", fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Entrar", onClick = {
            showErrors = true
            if (emailError == null && passwordError == null) onLogin(email.trim(), password)
        })

        Spacer(Modifier.height(12.dp))
        Text(
            "O entra con tu huella",
            fontSize = 14.sp,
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
