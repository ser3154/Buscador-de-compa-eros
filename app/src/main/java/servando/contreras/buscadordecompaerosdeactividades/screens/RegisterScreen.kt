package servando.contreras.buscadordecompaerosdeactividades.screens

import android.net.Uri
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.BackButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideTextField
import servando.contreras.buscadordecompaerosdeactividades.componenets.InfoBanner
import servando.contreras.buscadordecompaerosdeactividades.componenets.PrimaryButton
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBackground
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideDark
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val registrationDateFormatter = DateTimeFormatter
    .ofPattern("dd/MM/uuuu")
    .withResolverStyle(ResolverStyle.STRICT)

@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegister: () -> Unit
){
    var name by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var birth by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var submitted by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        photoUri = uri
    }

    val validEmail = email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val birthDate = runCatching {
        LocalDate.parse(birth.replace(" ", ""), registrationDateFormatter)
    }.getOrNull()
    val dateIsValid = birthDate != null && !birthDate.isAfter(LocalDate.now())
    val photoError = if (submitted && photoUri == null) "Añade una fotografía para continuar." else null
    val nameError = if (submitted && name.isBlank()) "Escribe tu nombre." else null
    val nicknameError = if (submitted && nickname.isBlank()) "Escribe un nickname." else null
    val genderError = if (submitted && gender.isBlank()) "Indica tu género o pronombres." else null
    val emailError = when {
        !submitted -> null
        email.isBlank() -> "Escribe tu correo electrónico."
        !validEmail -> "Introduce un correo electrónico válido."
        else -> null
    }
    val birthError = when {
        !submitted -> null
        birth.isBlank() -> "Indica tu fecha de nacimiento."
        birthDate == null -> "Usa el formato dd / MM / aaaa."
        birthDate.isAfter(LocalDate.now()) -> "La fecha no puede ser futura."
        else -> null
    }
    val passwordError = if (submitted && password.isBlank()) "Crea una contraseña." else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("Registro de usuario", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        }

        Spacer(Modifier.height(20.dp))
        Text("Empieza por ser tú.", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        Text(
            "Cuéntanos un poco de ti. El próximo buen plan empieza aquí.",
            fontSize = 12.sp, color = CoincideHint
        )
        Spacer(Modifier.height(16.dp))

        InfoBanner(
            title = "Ponle cara a tu perfil",
            subtitle = if (photoUri == null) "Fotografía obligatoria · Añadir foto" else "Foto seleccionada · Toca para cambiarla",
            onClick = { photoPicker.launch("image/*") }
        )
        if (photoError != null) ValidationError(photoError)

        Spacer(Modifier.height(20.dp))
        Text("Un poco sobre ti", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(4.dp))
        Text("Los campos son obligatorios, salvo donde se indique.", fontSize = 11.sp, color = CoincideHint)
        Spacer(Modifier.height(14.dp))

        CoincideTextField("Nombre", name, { name = it }, "Lucía Martín")
        if (nameError != null) ValidationError(nameError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Nickname", nickname, { nickname = it }, "@lucia.en.movimiento",
            helper = "Así te verá la comunidad."
        )
        if (nicknameError != null) ValidationError(nicknameError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Género / pronombres", gender, { gender = it }, "Mujer · ella",
            helper = "Elige cómo quieres que nos dirijamos a ti."
        )
        if (genderError != null) ValidationError(genderError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Correo electrónico", email, { email = it }, "lucia.martin@email.com",
            keyboardType = KeyboardType.Email
        )
        if (emailError != null) ValidationError(emailError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField("Fecha de nacimiento", birth, { birth = it }, "24 / 05 / 2002")
        if (birthError != null) ValidationError(birthError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField("Contraseña", password, { password = it }, "Crea una contraseña", isPassword = true)
        if (passwordError != null) ValidationError(passwordError)

        Spacer(Modifier.height(20.dp))
        PrimaryButton("Crear cuenta", onClick = {
            submitted = true
            if (
                photoUri != null && name.isNotBlank() && nickname.isNotBlank() && gender.isNotBlank() &&
                validEmail && dateIsValid && password.isNotBlank()
            ) {
                onRegister()
            }
        })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ValidationError(message: String) {
    Spacer(Modifier.height(4.dp))
    Text(message, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
}
