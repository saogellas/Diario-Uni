package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Course
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrettoScreen(viewModel: MainViewModel) {
    val coursesByUniversity by viewModel.coursesByUniversity.collectAsStateWithLifecycle()
    val stats by viewModel.globalStats.collectAsStateWithLifecycle()
    val uniStatsMap by viewModel.statsByUniversity.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    var showAddCourseDialog by remember { mutableStateOf(false) }
    var courseToEdit by remember { mutableStateOf<Course?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { 
                courseToEdit = null
                showAddCourseDialog = true 
            }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi Corso")
            }
        }
    ) { paddingValues ->
        if (coursesByUniversity.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Nessun corso presente. Aggiungine uno!", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        StatsSection(stats = stats, title = "Statistiche Globali")
                    }
                    
                    coursesByUniversity.forEach { (university, courses) ->
                    item {
                        val uniStats = uniStatsMap[university]
                        if (uniStats != null) {
                            StatsSection(stats = uniStats, title = university)
                        } else {
                            Text(
                                text = university,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                    }
                    items(courses) { course ->
                        CourseCard(
                            course = course, 
                            onClick = {
                                courseToEdit = course
                                showAddCourseDialog = true
                            },
                            onDelete = { viewModel.deleteCourse(course) }
                        )
                    }
                }
                }
            }
        }
    }

    if (showAddCourseDialog) {
        val defaultUni = profile?.universityName ?: "La Mia Università"
        AddCourseDialog(
            initialCourse = courseToEdit,
            defaultUniversity = defaultUni,
            onDismiss = { showAddCourseDialog = false },
            onConfirm = { course ->
                if (courseToEdit != null) {
                    viewModel.updateCourse(course.copy(id = courseToEdit!!.id))
                } else {
                    viewModel.insertCourse(course)
                }
                showAddCourseDialog = false
            }
        )
    }
}

@Composable
fun StatsSection(stats: UniStats, title: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatItem(label = "Media Pond.", value = String.format(Locale.getDefault(), "%.2f", stats.weightedAverage))
                StatItem(label = "Media Aritm.", value = String.format(Locale.getDefault(), "%.2f", stats.arithmeticAverage))
                StatItem(label = "CFU / Esami", value = "${stats.totalCredits} / ${stats.totalExams}")
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseCard(course: Course, onClick: () -> Unit, onDelete: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    val dateString = dateFormat.format(Date(course.date))
    val gradeString = if (course.isLaude) "30 e Lode" else course.grade.toString()

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = course.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Voto: $gradeString", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = "CFU: ${course.credits}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Data: $dateString", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Elimina corso", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun AddCourseDialog(initialCourse: Course? = null, defaultUniversity: String, onDismiss: () -> Unit, onConfirm: (Course) -> Unit) {
    var name by remember { mutableStateOf(initialCourse?.name ?: "") }
    var grade by remember { mutableStateOf(initialCourse?.grade?.toString() ?: "") }
    var isLaude by remember { mutableStateOf(initialCourse?.isLaude ?: false) }
    var credits by remember { mutableStateOf(initialCourse?.credits?.toString() ?: "") }
    var university by remember { mutableStateOf(initialCourse?.university ?: defaultUniversity) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialCourse != null) "Modifica Corso" else "Aggiungi Corso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome corso") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it },
                        label = { Text("Voto (18-30)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = credits,
                        onValueChange = { credits = it },
                        label = { Text("CFU") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isLaude, onCheckedChange = { isLaude = it })
                    Text("Lode (solo per voto 30)")
                }
                
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = university,
                    onValueChange = { university = it },
                    label = { Text("Università") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val gradeInt = grade.toIntOrNull() ?: 18
                    val creditsInt = credits.toIntOrNull() ?: 0
                    
                    if (name.isBlank()) {
                        errorMessage = "Il nome del corso è obbligatorio."
                        return@TextButton
                    }
                    if (gradeInt !in 18..30) {
                        errorMessage = "Il voto non è valido. (Minimo 18, Massimo 30)"
                        return@TextButton
                    }
                    if (isLaude && gradeInt < 30) {
                        errorMessage = "La lode è assegnabile solo con 30."
                        return@TextButton
                    }
                    
                    errorMessage = null
                    
                    val finalGrade = gradeInt
                    if (name.isNotBlank()) {
                        onConfirm(
                            Course(
                                id = initialCourse?.id ?: 0,
                                name = name,
                                grade = finalGrade,
                                isLaude = isLaude,
                                credits = creditsInt,
                                date = initialCourse?.date ?: System.currentTimeMillis(),
                                university = university.ifBlank { "Università Principale" },
                                syncId = initialCourse?.syncId ?: java.util.UUID.randomUUID().toString()
                            )
                        )
                    }
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
