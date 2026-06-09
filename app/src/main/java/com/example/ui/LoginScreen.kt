package com.example.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLoginSuccess: (String) -> Unit, // Returns user email
    onSkipLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoginMode by remember { mutableStateOf(true) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    
    var pendingGoogleIdToken by remember { mutableStateOf<String?>(null) }

    val webClientId = remember {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (id != 0) context.getString(id) else "347301385078-fs6i706teunlcn76gqjjl8juoggde2pl.apps.googleusercontent.com"
    }

    // Setup Google Sign-In options
    val gso = remember(webClientId) {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    // Launcher per Google Sign-In
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken != null) {
                    isLoading = true
                    errorMessage = null
                    coroutineScope.launch {
                        try {
                            AuthManager.loginWithGoogle(idToken)
                            onLoginSuccess(account.email ?: "Google User")
                        } catch (e: com.example.auth.AccountCollisionException) {
                            pendingGoogleIdToken = idToken
                            email = account.email ?: ""
                            errorMessage = "Siamo quasi pronti! Esiste già un account con questa email creato tramite Password.\nInserisci la tua Password e poi clicca su 'Collega' per unire i metodi di accesso."
                        } catch (e: Exception) {
                            errorMessage = "Errore durante il login Firebase con Google: ${e.localizedMessage}"
                        } finally {
                            isLoading = false
                        }
                    }
                } else {
                    errorMessage = "Impossibile recuperare il token ID da Google."
                }
            } catch (e: ApiException) {
                errorMessage = "Google Sign-In fallito (Codice: ${e.statusCode}). In produzione inserire SHA-1 nel pannello Firebase."
            }
        } else {
            errorMessage = "Autenticazione Google annullata dall'utente."
        }
    }

    // Gradient background defining cool aesthetic tones
    val gradientBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF002244),
                Color(0xFF004071),
                Color(0xFF0F172A)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradientBrush)
            .testTag("login_screen_container"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth(0.9f)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Elegant Icon Header
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Logo",
                tint = Color.White,
                modifier = Modifier
                    .size(64.dp)
                    .background(Color(0xFF0284C7).copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(14.dp)
            )

            // Header titles
            Text(
                text = "DIARIO UNI",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = "Fase 8: Firebase Cloud Auth",
                color = Color(0xFF38BDF8),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // State Messages
            AnimatedVisibility(visible = errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color(0xFF991B1B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            AnimatedVisibility(visible = successMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = successMessage ?: "",
                        color = Color(0xFF166534),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Input Fields Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Email / Username
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text("Email o Nome Utente", color = Color.LightGray) },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = "EmailIcon", tint = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color.LightGray,
                            focusedLabelColor = Color(0xFF38BDF8)
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("email_input")
                    )

                    // Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Parola Chiave (Password)", color = Color.LightGray) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "LockIcon", tint = Color.LightGray) },
                        trailingIcon = {
                            val iconVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = iconVector, contentDescription = "Mostra Password", tint = Color.LightGray)
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color.LightGray,
                            focusedLabelColor = Color(0xFF38BDF8)
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (isLoginMode) ImeAction.Done else ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("password_input")
                    )

                    AnimatedVisibility(visible = !isLoginMode) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                errorMessage = null
                            },
                            label = { Text("Conferma Password", color = Color.LightGray) },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "LockIcon", tint = Color.LightGray) },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF38BDF8),
                                unfocusedBorderColor = Color.LightGray,
                                focusedLabelColor = Color(0xFF38BDF8)
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_password_input")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Action Buttons
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color(0xFF38BDF8),
                    modifier = Modifier.size(40.dp)
                )
            } else if (pendingGoogleIdToken != null) {
                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = "Fornisci email e password!"
                            return@Button
                        }
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        coroutineScope.launch {
                            try {
                                AuthManager.loginAndLinkGoogle(email.trim(), password, pendingGoogleIdToken!!)
                                onLoginSuccess(email.trim())
                            } catch (e: Exception) {
                                errorMessage = "Collegamento fallito: ${e.localizedMessage}"
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("link_google_action_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Collega e Accedi", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            } else {
                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = if (isLoginMode) "Fornisci email/nome utente e password!" else "Fornisci email e password per registrarti!"
                            return@Button
                        }
                        if (!isLoginMode) {
                            if (!email.contains("@")) {
                                errorMessage = "Per registrarti devi fornire un indirizzo email valido."
                                return@Button
                            }
                            if (password.length < 6) {
                                errorMessage = "La password deve contenere almeno 6 caratteri."
                                return@Button
                            }
                            if (password != confirmPassword) {
                                errorMessage = "Le password non coincidono."
                                return@Button
                            }
                        }
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        coroutineScope.launch {
                            try {
                                val identifier = email.trim()
                                if (isLoginMode) {
                                    val realEmail = if (identifier.contains("@")) {
                                        identifier
                                    } else {
                                        AuthManager.resolveUsernameToEmail(identifier) ?: throw Exception("Nome utente non trovato. Registrati o usa un'email valida.")
                                    }
                                    AuthManager.loginWithEmail(realEmail, password)
                                    onLoginSuccess(realEmail)
                                } else {
                                    AuthManager.registerWithEmail(identifier, password)
                                    successMessage = "Registrazione effettuata!\n\nAbbiamo inviato un email di verifica a $identifier. Verifica il tuo indirizzo cliccando sul link prima di effettuare l'accesso."
                                    email = ""
                                    password = ""
                                    confirmPassword = ""
                                    isLoginMode = true
                                }
                            } catch (e: com.example.auth.EmailNotVerifiedException) {
                                errorMessage = e.message
                            } catch (e: Exception) {
                                errorMessage = "${if (isLoginMode) "Login" else "Registrazione"} fallit${if (isLoginMode) "o" else "a"}: ${e.localizedMessage}"
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(if (isLoginMode) "login_button" else "register_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isLoginMode) "Accedi" else "Registrati", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                TextButton(
                    onClick = { 
                        isLoginMode = !isLoginMode
                        errorMessage = null
                        successMessage = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isLoginMode) "Non hai un account? Registrati" else "Hai già un account? Accedi",
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Google Sign In Button
                Button(
                    onClick = {
                        errorMessage = null
                        successMessage = null
                        try {
                            val signInIntent = googleSignInClient.signInIntent
                            googleSignInLauncher.launch(signInIntent)
                        } catch (e: Exception) {
                            errorMessage = "Impossibile lanciare Google Sign In: ${e.localizedMessage}"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_login_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Google Simple G Icon
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "G",
                            tint = Color(0xFF004071),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Accedi con Google",
                            color = Color(0xFF004071),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                // --- OFFLINE / LOCAL MODE ---
                Button(
                    onClick = {
                        onSkipLogin()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("skip_login_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    border = ButtonDefaults.outlinedButtonBorder,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Usa solo sul telefono (Offline)", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                // --- DEVELOPER MOCK BYPASS (CRITICAL FOR TESTING WITHOUT PLAY SERVICES ACCORDING TO GUIDELINES) ---
                Divider(
                    color = Color.White.copy(alpha = 0.2f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                TextButton(
                    onClick = {
                        // Bypass directly to the app for physical/virtual testing layout
                        onLoginSuccess("studente@universita.it")
                    },
                    modifier = Modifier.testTag("developer_bypass_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BugReport, contentDescription = "Debug", tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simula Accesso Sviluppatore (Demo)", color = Color(0xFF38BDF8), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
