package com.example.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AuthManager
import com.example.ui.theme.AppTheme
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val selectedTheme by viewModel.theme.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val notificationHour by viewModel.notificationHour.collectAsStateWithLifecycle()
    val notificationMinute by viewModel.notificationMinute.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsStateWithLifecycle()

    var isLinkingLoading by remember { mutableStateOf(false) }
    var linkingError by remember { mutableStateOf<String?>(null) }
    var linkingSuccess by remember { mutableStateOf<String?>(null) }

    // Dynamic Firebase User State management
    val currentUser = remember {
        mutableStateOf(
            try {
                FirebaseAuth.getInstance().currentUser
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        )
    }
    
    // Check if google.com provider is already linked
    val isGoogleLinked = remember(currentUser.value) {
        currentUser.value?.providerData?.any { it.providerId == "google.com" } == true
    }
    
    val isPasswordLinked = remember(currentUser.value) {
        currentUser.value?.providerData?.any { it.providerId == "password" } == true
    }
    
    var emailLinkInput by remember { mutableStateOf("") }
    var passwordLinkInput by remember { mutableStateOf("") }
    var showEmailLinkDialog by remember { mutableStateOf(false) }
    
    var showUsernameDialog by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }

    val webClientId = remember {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (id != 0) context.getString(id) else "347301385078-fs6i706teunlcn76gqjjl8juoggde2pl.apps.googleusercontent.com"
    }

    // Google Sign-In structure for Linking
    val gso = remember(webClientId) {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    // Launcher for account linking sign-in info
    val googleLauncherForLinking = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken != null) {
                    isLinkingLoading = true
                    linkingError = null
                    linkingSuccess = null
                    coroutineScope.launch {
                        try {
                            AuthManager.linkGoogleAccount(idToken)
                            // Correct state and notify context
                            viewModel.refreshUser()
                            currentUser.value = try {
                                FirebaseAuth.getInstance().currentUser
                            } catch (e: Exception) {
                                e.printStackTrace()
                                null
                            }
                            linkingSuccess = "Account Google collegato con successo! 🎉"
                        } catch (e: Exception) {
                            linkingError = e.localizedMessage ?: "Errore sconosciuto nel linking."
                        } finally {
                            isLinkingLoading = false
                        }
                    }
                } else {
                    linkingError = "Nessun ID Token valido ricevuto per il collegamento."
                }
            } catch (e: ApiException) {
                linkingError = "Google Play Services Error (Codice: ${e.statusCode})."
            }
        } else {
            linkingError = "Procedura di collegamento annullata."
        }
    }

    val googleCalendarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.setExternalCalendarBackend("google")
        }
    }

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Upper Title Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Impostazioni Cloud",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)

        // Error and Success alerts
        AnimatedVisibility(visible = linkingError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = linkingError ?: "",
                    color = Color(0xFF991B1B),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        AnimatedVisibility(visible = linkingSuccess != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Ok", tint = Color(0xFF166534))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = linkingSuccess ?: "",
                        color = Color(0xFF166534),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // SECTION 1: UNIVERSITY PROFILE
        Text(
            text = "PROFILO UNIVERSITARIO",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        val profile by viewModel.userProfile.collectAsStateWithLifecycle()
        var showProfileDialog by remember { mutableStateOf(false) }

        Card(
            modifier = Modifier.fillMaxWidth().clickable { showProfileDialog = true },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.School, contentDescription = "University", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = profile?.universityName ?: "La Mia Università",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${profile?.degreeName ?: "Ingegneria"} (${profile?.degreeLevel ?: "Triennale"}) - ${profile?.academicYear ?: "2023/2024"}",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = "Piano: ${profile?.studyPlanName ?: "Base"} • CFU Target: ${profile?.totalCredits ?: 180}",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = "Obiettivo Laurea: ${profile?.targetGraduationGrade ?: 110} (${profile?.gradingFormula ?: "Ponderata"})",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }

        if (showProfileDialog) {
            var tempUni by remember { mutableStateOf(profile?.universityName ?: "La Mia Università") }
            var tempDegree by remember { mutableStateOf(profile?.degreeName ?: "Il Mio Corso") }
            var tempLevel by remember { mutableStateOf(profile?.degreeLevel ?: "Triennale") }
            var tempCredits by remember { mutableStateOf((profile?.totalCredits ?: 180).toString()) }
            var tempYear by remember { mutableStateOf(profile?.academicYear ?: "2023/2024") }
            var tempPlan by remember { mutableStateOf(profile?.studyPlanName ?: "Piano di Studi") }
            var tempTarget by remember { mutableStateOf((profile?.targetGraduationGrade ?: 110).toString()) }
            var tempFormula by remember { mutableStateOf(profile?.gradingFormula ?: "Ponderata") }

            AlertDialog(
                onDismissRequest = { showProfileDialog = false },
                title = { Text("Modifica Profilo Universitario") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tempUni,
                            onValueChange = { tempUni = it },
                            label = { Text("Ateneo") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempDegree,
                            onValueChange = { tempDegree = it },
                            label = { Text("Corso di Laurea") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempLevel,
                            onValueChange = { tempLevel = it },
                            label = { Text("Livello (Triennale, Magistrale...)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempYear,
                            onValueChange = { tempYear = it },
                            label = { Text("Anno Accademico (es. 2023/2024)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempPlan,
                            onValueChange = { tempPlan = it },
                            label = { Text("Piano di Studi") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tempCredits,
                                onValueChange = { tempCredits = it.filter { char -> char.isDigit() } },
                                label = { Text("CFU Totali") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tempTarget,
                                onValueChange = { tempTarget = it.filter { char -> char.isDigit() } },
                                label = { Text("Voto Target") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = tempFormula,
                            onValueChange = { tempFormula = it },
                            label = { Text("Formula Media (Ponderata/Aritmetica)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.saveProfile(
                            com.example.data.UniversityProfile(
                                id = 1,
                                universityName = tempUni,
                                degreeName = tempDegree,
                                degreeLevel = tempLevel,
                                totalCredits = tempCredits.toIntOrNull() ?: 180,
                                academicYear = tempYear,
                                studyPlanName = tempPlan,
                                targetGraduationGrade = tempTarget.toIntOrNull() ?: 110,
                                gradingFormula = tempFormula
                            )
                        )
                        showProfileDialog = false
                    }) {
                        Text("Salva")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProfileDialog = false }) {
                        Text("Annulla")
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // SECTION 2: CLOUD ACCOUNT & LINKING STATUS
        Text(
            text = "PROFILO E SINCRONIZZAZIONE",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (currentUser.value != null) Icons.Default.CloudQueue else Icons.Default.Smartphone, 
                        contentDescription = "User", 
                        tint = if (currentUser.value != null) MaterialTheme.colorScheme.primary else Color.Gray, 
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = currentUser.value?.email ?: "Modalità Locale (Offline)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (currentUser.value != null && !viewModel.currentUsername.collectAsState().value.isNullOrEmpty()) {
                            Text(
                                text = "Username: " + viewModel.currentUsername.collectAsState().value,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = if (currentUser.value != null) "Sincronizzazione attiva nel Cloud" else "I dati restano sul tuo dispositivo",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }

                Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)

                if (currentUser.value == null) {
                    // LOCAL MODE -> Show option to login
                    Text(
                        text = "La sincronizzazione cloud è disattivata. Accedi con email o Google per attivare il backup automatico e accedere ai tuoi dati da altri dispositivi.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    Button(
                        onClick = { onLogout() }, // onLogout will reset the state and go to Login Screen
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Accedi al Cloud", fontWeight = FontWeight.Bold)
                    }
                } else {
                    // CLOUD MODE -> Show linking and sync options
                    
                    // Providers Status Display
                    Text(
                        text = "Metodi di Accesso Collegati (massimo uno per tipo)",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    // Google Linked Status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Link",
                                tint = if (isGoogleLinked) Color(0xFF10B981) else Color.Gray
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isGoogleLinked) "Google App collegato" else "Google Non Attivo",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (isGoogleLinked) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFE6F4EA))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Attivo", color = Color(0xFF137333), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Dynamic display of Google linking action button
                    if (!isGoogleLinked) {
                        Button(
                            onClick = {
                                linkingError = null
                                linkingSuccess = null
                                try {
                                    val signInIntent = googleSignInClient.signInIntent
                                    googleLauncherForLinking.launch(signInIntent)
                                } catch (e: Exception) {
                                    linkingError = "Impossibile avviare il binding: ${e.localizedMessage}"
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("collega_google_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isLinkingLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AddCircle, contentDescription = "LinkGoogle")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Collega Account Google", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Email/Password Linked Status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = "Email",
                                tint = if (isPasswordLinked) Color(0xFF10B981) else Color.Gray
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isPasswordLinked) "Email/Password collegato" else "Email/Password Non Attivo",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isPasswordLinked && currentUser.value?.isEmailVerified == false) {
                                    Text(
                                        text = "Non Verificata",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (isPasswordLinked) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFE6F4EA))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Attivo", color = Color(0xFF137333), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Email linking button
                    if (!isPasswordLinked) {
                        Button(
                            onClick = {
                                linkingError = null
                                linkingSuccess = null
                                showEmailLinkDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AddCircle, contentDescription = "LinkEmail")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Collega Email/Password", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Username Set Status
                    Text(
                        text = "Alias Accassibilità",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    
                    val isUsernameSet = !viewModel.currentUsername.collectAsState().value.isNullOrEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Username",
                                tint = if (isUsernameSet) Color(0xFF10B981) else Color.Gray
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isUsernameSet) "Nome utente impostato" else "Nome Utente Unico",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (isUsernameSet) {
                            Button(
                                onClick = { showUsernameDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Modifica", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { showUsernameDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Imposta", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (showEmailLinkDialog) {
                        AlertDialog(
                            onDismissRequest = { showEmailLinkDialog = false },
                            title = { Text("Collega Email/Password") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Aggiungi un indirizzo Email e Password per poter accedere al tuo account senza Google. Questa email può essere diversa da quella usata per Google.\nRiceverai un link di verifica.",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                    OutlinedTextField(
                                        value = emailLinkInput,
                                        onValueChange = { emailLinkInput = it },
                                        label = { Text("Email") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = passwordLinkInput,
                                        onValueChange = { passwordLinkInput = it },
                                        label = { Text("Password") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showEmailLinkDialog = false
                                        isLinkingLoading = true
                                        linkingError = null
                                        linkingSuccess = null
                                        coroutineScope.launch {
                                            try {
                                                AuthManager.linkEmailAccount(emailLinkInput.trim(), passwordLinkInput)
                                                currentUser.value = FirebaseAuth.getInstance().currentUser
                                                linkingSuccess = "Email collegata! Ti abbiamo inviato una mail di verifica. 🎉"
                                            } catch (e: Exception) {
                                                linkingError = e.localizedMessage ?: "Errore durante il collegamento"
                                            } finally {
                                                isLinkingLoading = false
                                                emailLinkInput = ""
                                                passwordLinkInput = ""
                                            }
                                        }
                                    }
                                ) {
                                    Text("Collega")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showEmailLinkDialog = false }) {
                                    Text("Annulla")
                                }
                            }
                        )
                    }

                    if (showUsernameDialog) {
                        AlertDialog(
                            onDismissRequest = { showUsernameDialog = false },
                            title = { Text(if (isUsernameSet) "Modifica Nome Utente" else "Scegli un Nome Utente") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Il nome utente deve essere univoco e non può contenere spazi. Potrai usarlo al posto dell'email per accedere.",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                    OutlinedTextField(
                                        value = usernameInput,
                                        onValueChange = { usernameInput = it },
                                        label = { Text("Nome Utente (es. mario_rossi)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        if (usernameInput.isBlank()) return@TextButton
                                        showUsernameDialog = false
                                        isLinkingLoading = true
                                        linkingError = null
                                        linkingSuccess = null
                                        coroutineScope.launch {
                                            try {
                                                AuthManager.setUsername(usernameInput)
                                                viewModel.refreshUser()
                                                linkingSuccess = "Nome utente impostato con successo!"
                                            } catch (e: Exception) {
                                                linkingError = e.localizedMessage ?: "Errore durante l'impostazione"
                                            } finally {
                                                isLinkingLoading = false
                                                usernameInput = ""
                                            }
                                        }
                                    }
                                ) {
                                    Text("Salva")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showUsernameDialog = false }) {
                                    Text("Annulla")
                                }
                            }
                        )
                    }

                    Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                    
                    // MULTI-DEVICE CLOUD SYNC
                    Text("Sincronizzazione Multi-Dispositivo", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = "La sincronizzazione cloud è offline-first. Policy di eliminazione: se cancelli un elemento, questo scompare ovunque. La cancellazione prevale sempre su eventuali modifiche offline ritardate.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = syncStatus, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { viewModel.triggerCloudSync() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Sync Ora")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sincronizzazione Automatica", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text("Sincronizza in background", fontSize = 12.sp, color = Color.Gray)
                        }
                        Switch(
                            checked = autoSyncEnabled,
                            onCheckedChange = { viewModel.setAutoSyncEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        // SECTION 2: THEME SELECTION
        Text(
            text = "TEMA VISIVO",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Scegli l'aspetto dell'app. L'opzione 'Sistema' seguirà automaticamente il tema impostato nel tuo dispositivo.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTheme.values().forEach { themeItem ->
                        val (label, icon, isSelected) = when (themeItem) {
                            AppTheme.LIGHT -> Triple("Chiaro", Icons.Default.LightMode, selectedTheme == themeItem)
                            AppTheme.DARK -> Triple("Scuro", Icons.Default.DarkMode, selectedTheme == themeItem)
                            AppTheme.SYSTEM -> Triple("Sistema", Icons.Default.SettingsBrightness, selectedTheme == themeItem)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.LightGray.copy(alpha = 0.15f))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { viewModel.setTheme(themeItem) }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECTION 3: LOCAL NOTIFICATIONS REMINDERS
        Text(
            text = "PROMEMORIA NOTIFICHE LOCALI",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(0.7f)) {
                        Text(
                            text = "Promemoria Giornaliero",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Invia notifiche per ricordarti l'aula e l'orario delle lezioni del giorno.",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                }

                if (notificationsEnabled) {
                    Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ora del promemoria:",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.Gray
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Hour Stepper
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "Ora", fontSize = 11.sp, color = Color.Gray)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val newHour = if (notificationHour == 0) 23 else notificationHour - 1
                                            viewModel.setNotificationTime(newHour, notificationMinute)
                                        }
                                    ) {
                                        Text("-", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = String.format(Locale.UK, "%02d", notificationHour),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            val newHour = if (notificationHour == 23) 0 else notificationHour + 1
                                            viewModel.setNotificationTime(newHour, notificationMinute)
                                        }
                                    ) {
                                        Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }

                            Text(
                                text = ":",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )

                            // Minutes Stepper
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "Minuto", fontSize = 11.sp, color = Color.Gray)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val newMinute = if (notificationMinute == 0) 55 else (notificationMinute - 5 + 60) % 60
                                            viewModel.setNotificationTime(notificationHour, newMinute)
                                        }
                                    ) {
                                        Text("-", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = String.format(Locale.UK, "%02d", notificationMinute),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            val newMinute = if (notificationMinute == 55) 0 else (notificationMinute + 5) % 60
                                            viewModel.setNotificationTime(notificationHour, newMinute)
                                        }
                                    ) {
                                        Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Riceverai la sveglia del Diario ogni mattina alle " +
                                    String.format(Locale.UK, "%02d:%02d", notificationHour, notificationMinute) + ".",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // SECTION 4: BACKUP E RIPRISTINO (JSON)
        Text(
            text = "BACKUP E RIPRISTINO DATI",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        
        var backupMessage by remember { mutableStateOf<String?>(null) }
        var showRestoreDialog by remember { mutableStateOf(false) }
        var pendingBackupData by remember { mutableStateOf<com.example.data.BackupData?>(null) }
        
        val createDocumentLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json")
        ) { uri: android.net.Uri? ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        val jsonStr = viewModel.createBackupString()
                        context.contentResolver.openOutputStream(it)?.use { outputStream ->
                            outputStream.write(jsonStr.toByteArray())
                        }
                        backupMessage = "Backup salvato con successo."
                    } catch (e: Exception) {
                        e.printStackTrace()
                        backupMessage = "Errore durante il salvataggio del backup."
                    }
                }
            }
        }
        
        val openDocumentLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: android.net.Uri? ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        val jsonStr = context.contentResolver.openInputStream(it)?.use { inputStream ->
                            inputStream.bufferedReader().use { reader -> reader.readText() }
                        }
                        if (jsonStr != null) {
                            val data = viewModel.parseBackupString(jsonStr)
                            if (data != null) {
                                pendingBackupData = data
                                showRestoreDialog = true
                            } else {
                                backupMessage = "Errore: Il file selezionato non è un backup valido o ha un formato incompatibile."
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        backupMessage = "Errore durante l'apertura del file di backup."
                    }
                }
            }
        }

        if (showRestoreDialog) {
            val data = pendingBackupData
            if (data != null) {
                val dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
                dateFormat.timeZone = java.util.TimeZone.getTimeZone("UTC")
                val dateStr = dateFormat.format(java.util.Date(data.exportDate))

                AlertDialog(
                    onDismissRequest = { 
                        showRestoreDialog = false 
                        pendingBackupData = null
                    },
                    title = { Text("Ripristina Backup") },
                    text = {
                        Column {
                            Text("Versione Backup: ${data.version}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Text("Data: $dateStr", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Scegli la modalità di ripristino:", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("• Sovrascrivi Tutto: Cancella definitivamente tutti i dati attuali sull'app sostituendoli con quelli del backup (opzione consigliata e sicura).", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("• Unisci Dati: Mantiene i dati correnti, aggiungendo solo gli elementi del backup con nomi/date differenti. NOTA: Dati logicamente uguali ma con leggeri errori di battitura potrebbero risultare in duplicati.", style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    val success = viewModel.restoreFromBackupData(data, overwrite = true)
                                    backupMessage = if (success) "Dati sovrascritti e ripristinati correttamente." else "Errore durante la sovrascrittura dei dati."
                                    showRestoreDialog = false
                                    pendingBackupData = null
                                }
                            }
                        ) {
                            Text("Sovrascrivi Tutto", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    showRestoreDialog = false
                                    pendingBackupData = null
                                }
                            ) {
                                Text("Annulla")
                            }
                            TextButton(
                                onClick = {
                                    coroutineScope.launch {
                                        val success = viewModel.restoreFromBackupData(data, overwrite = false)
                                        backupMessage = if (success) "Dati uniti correttamente." else "Errore durante l'unione dei dati."
                                        showRestoreDialog = false
                                        pendingBackupData = null
                                    }
                                }
                            ) {
                                Text("Unisci Dati")
                            }
                        }
                    }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Esporta un file JSON con tutti i tuoi corsi, esami, eventi e stato del piano di studi per conservarli al sicuro. In fase di ripristino potrai scegliere se sovrascrivere o unire i dati al database attuale.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                
                if (backupMessage != null) {
                    Text(text = backupMessage ?: "", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { createDocumentLauncher.launch("diariouni_backup.json") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Esporta JSON")
                    }
                    Button(
                        onClick = { openDocumentLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ripristina da File")
                    }
                }
            }
        }

        // SECTION 5: CALENDARIO ESTERNO
        Text(
            text = "CALENDARIO ESTERNO",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        
        val externalCalendarBackend by viewModel.externalCalendarBackend.collectAsStateWithLifecycle()

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Sincronizza gli eventi dell'app in un calendario di sistema o cloud. Questa opzione diventa il default quando aggiungi un nuovo evento all'interno dell'app.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { viewModel.setExternalCalendarBackend("none") }) {
                    RadioButton(
                        selected = externalCalendarBackend == "none",
                        onClick = { viewModel.setExternalCalendarBackend("none") }
                    )
                    Text("Nessuno (Solo dentro l'app)")
                }
                
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { viewModel.setExternalCalendarBackend("phone") }) {
                    RadioButton(
                        selected = externalCalendarBackend == "phone",
                        onClick = { viewModel.setExternalCalendarBackend("phone") }
                    )
                    Column {
                        Text("Calendario di Sistema")
                        Text("App Calendario del telefono", fontSize = 12.sp, color = Color.Gray)
                    }
                }
                
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { 
                    val gsoCal = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestScopes(com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/calendar"))
                        .requestEmail()
                        .build()
                    googleCalendarLauncher.launch(GoogleSignIn.getClient(context, gsoCal).signInIntent)
                }) {
                    RadioButton(
                        selected = externalCalendarBackend == "google",
                        onClick = { 
                            val gsoCal = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestScopes(com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/calendar"))
                                .requestEmail()
                                .build()
                            googleCalendarLauncher.launch(GoogleSignIn.getClient(context, gsoCal).signInIntent)
                        }
                    )
                    Column {
                        Text("Google Calendar")
                        Text("Account Google collegato", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // LOGOUT BUTTON
        if (currentUser.value != null) {
            Button(
                onClick = { onLogout() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button"),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ExitToApp, contentDescription = "Esci", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Disconnetti Account", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    }
}
