package com.example.ui.camera

// =============================================================================
//  COMPONENTI UI SICUREZZA ACCOUNT CHAT:
//   - Banner per collegare un'email reale agli account legacy
//   - Dialog "Collega email reale"
//   - Dialog "Accedi con email / Recupera password"
// =============================================================================

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LegacyEmailUpgradeBanner(
    accentColor: Color,
    trans: Trans6,
    onLinkClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val onAccent = if (accentColor.luminance() > 0.55f) Color.Black else Color.White
    ChatGlassCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.MarkEmailUnread,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trans(
                        "Protect your chat account",
                        "Proteggi il tuo account chat",
                        "Protégez votre compte chat",
                        "Chat-Konto schützen",
                        "Protege tu cuenta de chat",
                        "Защитите аккаунт чата"
                    ),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = trans(
                    "Link a real email address so you can recover your password and sign in on a new phone.",
                    "Collega un'email reale per poter recuperare la password e accedere su un nuovo telefono.",
                    "Associez un vrai e-mail pour récupérer votre mot de passe et vous connecter ailleurs.",
                    "Verknüpfe eine echte E-Mail für Passwort-Reset und Anmeldung auf neuen Geräten.",
                    "Vincula un correo real para recuperar tu contraseña e iniciar sesión en otro teléfono.",
                    "Привяжите реальную почту для сброса пароля и входа с нового устройства."
                ),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trans("Later", "Più tardi", "Plus tard", "Später", "Luego", "Позже"),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                        .testTag("chat_link_email_banner_button")
                        .bounceClick(onClick = onLinkClick)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trans("Link email", "Collega email", "Associer e-mail", "E-Mail verknüpfen", "Vincular correo", "Привязать почту"),
                        color = onAccent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun LinkRealEmailDialog(
    username: String,
    accentColor: Color,
    trans: Trans6,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            if (!busy) {
                password = ""
                onDismiss()
            }
        },
        containerColor = Color(0xFF17181D),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trans("Link real email", "Collega email reale", "Associer un e-mail réel", "Echte E-Mail verknüpfen", "Vincular correo real", "Привязать почту"),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = trans(
                        "We will send a confirmation link to your email address. Enter your current password to verify.",
                        "Invieremo un link di conferma alla tua email. Inserisci la tua password attuale per confermare.",
                        "Nous enverrons un lien de confirmation. Saisissez votre mot de passe actuel.",
                        "Wir senden einen Bestätigungslink. Gib zur Bestätigung dein aktuelles Passwort ein.",
                        "Enviaremos un enlace de confirmación. Ingresa tu contraseña actual.",
                        "Мы отправим письмо для подтверждения. Введите текущий пароль."
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp
                )
                AccountDialogField(
                    value = email,
                    onValueChange = { email = it; errorText = null },
                    label = trans("Real email", "Email reale", "E-mail réel", "Echte E-Mail", "Correo real", "Эл. почта"),
                    icon = Icons.Default.Email,
                    keyboardType = KeyboardType.Email,
                    isPassword = false,
                    passVisible = false,
                    onToggleVisible = {},
                    modifier = Modifier.testTag("chat_link_email_input")
                )
                AccountDialogField(
                    value = password,
                    onValueChange = { password = it; errorText = null },
                    label = trans("Current password", "Password attuale", "Mot de passe actuel", "Aktuelles Passwort", "Contraseña actual", "Текущий пароль"),
                    icon = Icons.Default.Lock,
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    passVisible = passVisible,
                    onToggleVisible = { passVisible = !passVisible },
                    modifier = Modifier.testTag("chat_link_password_input")
                )
                errorText?.let {
                    Text(it, color = Color(0xFFFF7A7A), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val e = email
                    val p = password
                    if (!InputValidation.isValidRealEmail(e)) {
                        errorText = InputValidation.validationMessage("invalid_email", trans)
                        return@TextButton
                    }
                    if (p.isEmpty()) {
                        errorText = InputValidation.validationMessage("invalid_password", trans)
                        return@TextButton
                    }
                    busy = true
                    errorText = null
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            ChatIdentity.linkRealEmail(username, e, p)
                        }
                        busy = false
                        res.fold(
                            onSuccess = {
                                password = ""
                                onSuccess(InputValidation.normalizeEmail(e))
                            },
                            onFailure = { err ->
                                errorText = mapAuthError(err, trans)
                            }
                        )
                    }
                },
                modifier = Modifier.testTag("chat_link_email_confirm_button")
            ) {
                Text(
                    text = if (busy) "..." else trans("Send confirmation", "Invia conferma", "Envoyer", "Senden", "Enviar", "Отправить"),
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    password = ""
                    onDismiss()
                }
            ) {
                Text(
                    text = trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    )
}

@Composable
fun CloudSignInDialog(
    accentColor: Color,
    trans: Trans6,
    onDismiss: () -> Unit,
    onSignedIn: (UserProfile, Pair<String, Boolean>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var isResetMode by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            if (!busy) {
                password = ""
                onDismiss()
            }
        },
        containerColor = Color(0xFF17181D),
        title = {
            Text(
                text = if (isResetMode) {
                    trans("Reset password", "Recupera password", "Réinitialiser", "Passwort zurücksetzen", "Restablecer", "Сброс пароля")
                } else {
                    trans("Sign in with email", "Accedi con email", "Connexion par e-mail", "Mit E-Mail anmelden", "Entrar con correo", "Вход по почте")
                },
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isResetMode) {
                        trans(
                            "Enter your account email to receive a password reset link.",
                            "Inserisci l'email del tuo account per ricevere il link di reset password.",
                            "Entrez votre e-mail pour recevoir le lien de réinitialisation.",
                            "Gib deine E-Mail ein, um einen Reset-Link zu erhalten.",
                            "Ingresa tu correo para recibir el enlace de recuperación.",
                            "Введите вашу почту для получения ссылки сброса пароля."
                        )
                    } else {
                        trans(
                            "Restore your profile and chats on this device using your verified email.",
                            "Ripristina profilo e chat su questo telefono usando la tua email.",
                            "Restaurez votre profil sur cet appareil avec votre e-mail.",
                            "Stelle dein Profil auf diesem Gerät per E-Mail wieder her.",
                            "Restaura tu perfil en este dispositivo usando tu correo.",
                            "Восстановите профиль на этом устройстве по эл. почте."
                        )
                    },
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp
                )
                AccountDialogField(
                    value = email,
                    onValueChange = { email = it; errorText = null; infoText = null },
                    label = trans("Email", "Email", "E-mail", "E-Mail", "Correo", "Почта"),
                    icon = Icons.Default.Email,
                    keyboardType = KeyboardType.Email,
                    isPassword = false,
                    passVisible = false,
                    onToggleVisible = {},
                    modifier = Modifier.testTag("cloud_signin_email_input")
                )
                if (!isResetMode) {
                    AccountDialogField(
                        value = password,
                        onValueChange = { password = it; errorText = null },
                        label = trans("Password", "Password", "Mot de passe", "Passwort", "Contraseña", "Пароль"),
                        icon = Icons.Default.Lock,
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                        passVisible = passVisible,
                        onToggleVisible = { passVisible = !passVisible },
                        modifier = Modifier.testTag("cloud_signin_password_input")
                    )
                }
                Text(
                    text = if (isResetMode) {
                        trans("Back to sign in", "Torna all'accesso", "Retour à la connexion", "Zurück zur Anmeldung", "Volver al acceso", "Назад ко входу")
                    } else {
                        trans("Forgot password?", "Password dimenticata?", "Mot de passe oublié ?", "Passwort vergessen?", "¿Olvidaste tu contraseña?", "Забыли пароль?")
                    },
                    color = accentColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable(enabled = !busy) {
                            isResetMode = !isResetMode
                            errorText = null
                            infoText = null
                        }
                        .padding(vertical = 2.dp)
                )
                errorText?.let { Text(it, color = Color(0xFFFF7A7A), fontSize = 12.sp) }
                infoText?.let { Text(it, color = accentColor, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val e = email
                    val p = password
                    if (!InputValidation.isValidRealEmail(e)) {
                        errorText = InputValidation.validationMessage("invalid_email", trans)
                        return@TextButton
                    }
                    if (!isResetMode && p.isEmpty()) {
                        errorText = InputValidation.validationMessage("invalid_password", trans)
                        return@TextButton
                    }
                    busy = true
                    errorText = null
                    infoText = null
                    scope.launch {
                        if (isResetMode) {
                            val res = withContext(Dispatchers.IO) { ChatIdentity.sendPasswordReset(e) }
                            busy = false
                            res.fold(
                                onSuccess = {
                                    infoText = trans(
                                        "Password reset email sent. Check your inbox.",
                                        "Email di reset inviata. Controlla la posta.",
                                        "E-mail de réinitialisation envoyé.",
                                        "Reset-E-Mail wurde gesendet.",
                                        "Correo de recuperación enviado.",
                                        "Письмо для сброса пароля отправлено."
                                    )
                                },
                                onFailure = { err ->
                                    errorText = mapAuthError(err, trans)
                                }
                            )
                        } else {
                            val res = withContext(Dispatchers.IO) {
                                runCatching { ChatIdentity.signInWithEmail(context, e, p) }
                            }
                            busy = false
                            res.fold(
                                onSuccess = { localProfile ->
                                    password = ""
                                    if (localProfile != null) {
                                        val msg = trans(
                                            "Signed in with cloud account",
                                            "Accesso cloud effettuato",
                                            "Connecté avec le compte cloud",
                                            "Mit Cloud-Konto angemeldet",
                                            "Sesión cloud iniciada",
                                            "Выполнен вход в облачный аккаунт"
                                        )
                                        onSignedIn(localProfile, msg to false)
                                    } else {
                                        errorText = trans(
                                            "Unable to restore local profile",
                                            "Impossibile ricostruire il profilo locale",
                                            "Impossible de restaurer le profil",
                                            "Profil konnte nicht geladen werden",
                                            "No se pudo restaurar el perfil",
                                            "Не удалось восстановить профиль"
                                        )
                                    }
                                },
                                onFailure = { err ->
                                    errorText = mapAuthError(err, trans)
                                }
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("cloud_signin_confirm_button")
            ) {
                Text(
                    text = if (busy) "..." else if (isResetMode) {
                        trans("Send", "Invia", "Envoyer", "Senden", "Enviar", "Отправить")
                    } else {
                        trans("Sign In", "Accedi", "Se connecter", "Anmelden", "Entrar", "Войти")
                    },
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    password = ""
                    onDismiss()
                }
            ) {
                Text(
                    text = trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    )
}

@Composable
private fun AccountDialogField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType,
    isPassword: Boolean,
    passVisible: Boolean,
    onToggleVisible: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.6f)) },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        imageVector = if (passVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passVisible) "Hide password" else "Show password",
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        } else null,
        singleLine = true,
        visualTransformation = if (isPassword && !passVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White.copy(alpha = 0.4f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
            cursorColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

private fun mapAuthError(err: Throwable, trans: Trans6): String {
    val msg = err.message.orEmpty().lowercase()
    return when {
        "email-already-in-use" in msg || "already in use" in msg -> trans(
            "This email is already in use",
            "Questa email è già registrata",
            "Cet e-mail est déjà utilisé",
            "Diese E-Mail wird bereits verwendet",
            "Este correo ya está en uso",
            "Эта почта уже используется"
        )
        "invalid_email" in msg || "badly formatted" in msg -> InputValidation.validationMessage("invalid_email", trans)
        "wrong_password" in msg || "invalid-credential" in msg || "password is invalid" in msg -> trans(
            "Incorrect email or password",
            "Credenziali non valide",
            "Identifiants incorrects",
            "E-Mail oder Passwort falsch",
            "Credenciales incorrectas",
            "Неверная почта или пароль"
        )
        "too-many-requests" in msg -> trans(
            "Too many attempts. Try again later.",
            "Troppi tentativi. Riprova tra poco.",
            "Trop de tentatives. Réessayez plus tard.",
            "Zu viele Versuche. Bitte später erneut.",
            "Demasiados intentos. Intenta más tarde.",
            "Слишком много попыток. Попробуйте позже."
        )
        else -> trans(
            "Authentication failed. Check your connection and try again.",
            "Operazione non riuscita. Controlla la connessione e riprova.",
            "Échec de l'opération. Vérifiez votre connexion.",
            "Fehlgeschlagen. Verbindung prüfen und erneut versuchen.",
            "Error de autenticación. Revisa tu conexión.",
            "Ошибка аутентификации. Проверьте подключение."
        )
    }
}
