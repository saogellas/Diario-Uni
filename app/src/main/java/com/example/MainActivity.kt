package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LoginScreen
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.SettingsScreen
import com.example.ui.LibrettoScreen
import com.example.ui.ExamScreen
import com.example.ui.ProgressScreen
import com.example.ui.CalendarScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels { MainViewModelFactory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Inizializzazione dinamica o di fallback per Firebase per prevenire crash a runtime
        try {
            if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                val hasGoogleServicesJson = try {
                    val id = resources.getIdentifier("google_app_id", "string", packageName)
                    id != 0 && getString(id).isNotEmpty()
                } catch (_: Exception) {
                    false
                }

                if (hasGoogleServicesJson) {
                    FirebaseApp.initializeApp(applicationContext)
                } else {
                    // Fallback con opzioni programmatiche per evitare l'eccezione 'FirebaseApp is not initialized'
                    val options = FirebaseOptions.Builder()
                        .setApplicationId("1:1234567890:android:mockdiariouniapp")
                        .setApiKey("MockApiKey7890ForDemoOfDiarioUniAppOnly")
                        .setProjectId("mock-diario-uni")
                        .build()
                    FirebaseApp.initializeApp(applicationContext, options)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        enableEdgeToEdge()
        setContent {
            val selectedTheme by mainViewModel.theme.collectAsStateWithLifecycle()

            MyApplicationTheme(selectedTheme = selectedTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigationRouter(viewModel = mainViewModel)
                }
            }
        }
    }
}

@Composable
fun AppNavigationRouter(viewModel: MainViewModel) {
    val userEmail by viewModel.userEmail.collectAsStateWithLifecycle()
    val isLocalOnly by viewModel.isLocalOnly.collectAsStateWithLifecycle()
    
    // Refresh user's session state initially
    LaunchedEffect(Unit) {
        viewModel.refreshUser()
    }

    Crossfade(targetState = (userEmail != null || isLocalOnly), label = "AppNav") { showDashboard ->
        if (!showDashboard) {
            LoginScreen(
                onLoginSuccess = { _ ->
                    viewModel.refreshUser()
                    viewModel.triggerCloudSync()
                },
                onSkipLogin = {
                    viewModel.setLocalOnly(true)
                }
            )
        } else {
            MainDashboard(
                userEmail = userEmail ?: "Utente Locale",
                viewModel = viewModel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(
    userEmail: String,
    viewModel: MainViewModel
) {
    var activeTab by remember { mutableStateOf("home") }

    Scaffold(
        modifier = Modifier.testTag("dashboard_scaffold"),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = activeTab == "home",
                    onClick = { activeTab = "home" },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = activeTab == "libretto",
                    onClick = { activeTab = "libretto" },
                    icon = { Icon(Icons.Default.List, contentDescription = "Libretto") },
                    label = { Text("Libretto") },
                    modifier = Modifier.testTag("nav_libretto")
                )
                NavigationBarItem(
                    selected = activeTab == "piano",
                    onClick = { activeTab = "piano" },
                    icon = { Icon(androidx.compose.material.icons.Icons.Default.AccountTree, contentDescription = "Piano") },
                    label = { Text("Piano", maxLines=1, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("nav_piano")
                )
                NavigationBarItem(
                    selected = activeTab == "esami",
                    onClick = { activeTab = "esami" },
                    icon = { Icon(Icons.Default.Event, contentDescription = "Esami") },
                    label = { Text("Esami") },
                    modifier = Modifier.testTag("nav_esami")
                )
                NavigationBarItem(
                    selected = activeTab == "progress",
                    onClick = { activeTab = "progress" },
                    icon = { Icon(Icons.Default.TrendingUp, contentDescription = "Progresso") },
                    label = { Text("Progresso") },
                    modifier = Modifier.testTag("nav_progress")
                )
                NavigationBarItem(
                    selected = activeTab == "calendar",
                    onClick = { activeTab = "calendar" },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Calendario") },
                    label = { Text("Calendario") },
                    modifier = Modifier.testTag("nav_calendar")
                )
                NavigationBarItem(
                    selected = activeTab == "settings",
                    onClick = { activeTab = "settings" },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Impostazioni") },
                    label = { Text("Impostazioni") },
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                "home" -> HomeScreen(userEmail = userEmail, viewModel = viewModel)
                "libretto" -> LibrettoScreen(viewModel = viewModel)
                "piano" -> com.example.ui.StudyPlanScreen(viewModel = viewModel)
                "esami" -> ExamScreen(viewModel = viewModel)
                "progress" -> ProgressScreen(viewModel = viewModel)
                "calendar" -> CalendarScreen(viewModel = viewModel)
                "settings" -> SettingsScreen(
                    viewModel = viewModel,
                    onLogout = { viewModel.logout() }
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    userEmail: String,
    viewModel: MainViewModel
) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val progress by viewModel.careerProgress.collectAsStateWithLifecycle()
    val exams by viewModel.allExams.collectAsStateWithLifecycle()
    val events by viewModel.allEvents.collectAsStateWithLifecycle()
    val planItems by viewModel.studyPlanItems.collectAsStateWithLifecycle()
    val allCourses by viewModel.allCourses.collectAsStateWithLifecycle()

    val completedCoursesNames = allCourses.filter { it.grade in 18..31 }.map { it.name.trim().lowercase() }.toSet()
    val totalPlanCredits = planItems.sumOf { it.credits }
    val acquiredPlanCredits = planItems.filter { completedCoursesNames.contains(it.courseName.trim().lowercase()) }.sumOf { it.credits }
    
    val now = System.currentTimeMillis()
    val upcomingExams = exams.filter { it.date >= now - 86400000L }.sortedBy { it.date }.take(3)
    val upcomingEvents = events.filter { it.date >= now - 86400000L }.sortedBy { it.date }.take(3)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left Column: Welcome, Progress, Plan
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 24.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Text(
                            text = "Benvenuto, ${userEmail.substringBefore("@")}!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${profile?.universityName ?: "Ateneo non impostato"} • ${profile?.degreeName ?: "Corso non impostato"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.Gray
                        )
                    }
                    item { HomeProgressCard(progress) }
                    item { HomeStudyPlanCard(totalPlanCredits, acquiredPlanCredits) }
                }

                // Right Column: Exams, Events
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 24.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { Text("Prossimi Esami", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (upcomingExams.isEmpty()) {
                        item { Text("Nessun esame in programma", style = MaterialTheme.typography.bodyMedium, color = Color.Gray) }
                    } else {
                        items(upcomingExams) { exam -> HomeExamCard(exam) }
                    }

                    item { Text("Calendario Universitario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (upcomingEvents.isEmpty()) {
                        item { Text("Nessun evento in arrivo", style = MaterialTheme.typography.bodyMedium, color = Color.Gray) }
                    } else {
                        items(upcomingEvents) { event -> HomeEventCard(event) }
                    }
                }
            }
        } else {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "Benvenuto, ${userEmail.substringBefore("@")}!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${profile?.universityName ?: "Ateneo non impostato"} • ${profile?.degreeName ?: "Corso non impostato"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.Gray
                    )
                }

                item { HomeProgressCard(progress) }
                item { HomeStudyPlanCard(totalPlanCredits, acquiredPlanCredits) }
                
                item { Text("Prossimi Esami", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                if (upcomingExams.isEmpty()) {
                    item { Text("Nessun esame in programma", style = MaterialTheme.typography.bodyMedium, color = Color.Gray) }
                } else {
                    items(upcomingExams) { exam -> HomeExamCard(exam) }
                }

                item { Text("Calendario Universitario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                if (upcomingEvents.isEmpty()) {
                    item { Text("Nessun evento in arrivo", style = MaterialTheme.typography.bodyMedium, color = Color.Gray) }
                } else {
                    items(upcomingEvents) { event -> HomeEventCard(event) }
                }
            }
        }
    }
}

@Composable
fun HomeProgressCard(progress: com.example.ui.CareerProgress) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Progresso Carriera", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Media", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    Text(String.format(java.util.Locale.getDefault(), "%.2f", progress.weightedAverage), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CFU", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    Text("${progress.cfuAcquired} / ${progress.cfuAcquired + progress.cfuMissing}", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Base Laurea", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    Text(String.format(java.util.Locale.getDefault(), "%.1f", progress.estimatedGraduationScore), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = progress.percentageComplete,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.2f)
            )
        }
    }
}

@Composable
fun HomeStudyPlanCard(totalPlanCredits: Int, acquiredPlanCredits: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("Piano di Studi", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                if (totalPlanCredits > 0) {
                    Text("Completo al ${((acquiredPlanCredits.toFloat() / totalPlanCredits.coerceAtLeast(1)) * 100).toInt()}% • ${acquiredPlanCredits}/${totalPlanCredits} CFU", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                } else {
                    Text("Nessun piano inserito", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
fun HomeExamCard(exam: com.example.data.Exam) {
     val dateFormat = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
     dateFormat.timeZone = java.util.TimeZone.getTimeZone("UTC")
     val dateStr = dateFormat.format(java.util.Date(exam.date))
     val day = dateStr.substringBefore(" ")
     val month = dateStr.substringAfter(" ").substringBefore(" ").uppercase()
     
     Card(
         modifier = Modifier.fillMaxWidth(),
         colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
         elevation = CardDefaults.cardElevation(1.dp)
     ) {
         Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(60.dp)) {
                   Text(day, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
                   Text(month, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
              }
              Box(modifier = Modifier.height(40.dp).width(1.dp).background(Color.LightGray))
              Spacer(modifier = Modifier.width(16.dp))
              Column {
                   Text(exam.name, fontWeight = FontWeight.Bold)
                   Text(exam.courseName, fontSize = 12.sp, color = Color.Gray)
              }
         }
     }
}

@Composable
fun HomeEventCard(event: com.example.data.CalendarEvent) {
     val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
     sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
     Card(
         modifier = Modifier.fillMaxWidth(),
         colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
         elevation = CardDefaults.cardElevation(1.dp)
     ) {
         Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
               Icon(Icons.Default.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
               Spacer(modifier = Modifier.width(16.dp))
               Column {
                    Text(event.title, fontWeight = FontWeight.Bold)
                    Text("${sdf.format(java.util.Date(event.date))} • ${event.startTime}", fontSize = 12.sp, color = Color.Gray)
               }
         }
     }
}
