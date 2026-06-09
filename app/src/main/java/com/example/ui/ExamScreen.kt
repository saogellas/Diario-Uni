package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Course
import com.example.data.Exam
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(viewModel: MainViewModel) {
    val examsByCourse by viewModel.examsByCourse.collectAsStateWithLifecycle()
    val coursesByUniversity by viewModel.coursesByUniversity.collectAsStateWithLifecycle()
    var showAddExamDialog by remember { mutableStateOf(false) }
    var examToEdit by remember { mutableStateOf<Exam?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { 
                examToEdit = null
                showAddExamDialog = true 
            }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi Esame")
            }
        }
    ) { paddingValues ->
        if (examsByCourse.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Nessun esame programmato. Aggiungine uno!", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    examsByCourse.forEach { (courseName, exams) ->
                        item {
                            Text(
                                text = if (courseName.isNotBlank()) courseName else "Altri Esami",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(exams) { exam ->
                            ExamCard(
                                exam = exam, 
                                onClick = { 
                                    examToEdit = exam
                                    showAddExamDialog = true
                                },
                                onDelete = { viewModel.deleteExam(exam) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddExamDialog) {
        val allCoursesList = coursesByUniversity.values.flatten()
        AddExamDialog(
            initialExam = examToEdit,
            courses = allCoursesList,
            onDismiss = { showAddExamDialog = false },
            onConfirm = { exam ->
                if (examToEdit != null) {
                    viewModel.updateExam(exam.copy(id = examToEdit!!.id))
                } else {
                    viewModel.insertExam(exam)
                }
                showAddExamDialog = false
            }
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExamCard(exam: Exam, onClick: () -> Unit, onDelete: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(exam.date))

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (exam.status.lowercase() == "superato") 
                MaterialTheme.colorScheme.tertiaryContainer 
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = exam.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(text = "Uni: ${exam.university}", style = MaterialTheme.typography.bodySmall)
                Text(text = "Status: ${exam.status}", style = MaterialTheme.typography.bodySmall)
                
                if (exam.grade > 0) {
                    val gradeText = if (exam.isLaude) "30L" else exam.grade.toString()
                    Text(text = "Voto: $gradeText", style = MaterialTheme.typography.bodySmall)
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Data: $dateString | CFU: ${exam.credits}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                
                if (exam.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Note: ${exam.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Elimina esame", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExamDialog(initialExam: Exam? = null, courses: List<Course>, onDismiss: () -> Unit, onConfirm: (Exam) -> Unit) {
    var name by remember { mutableStateOf(initialExam?.name ?: "") }
    var selectedCourse by remember { mutableStateOf(courses.find { it.name == initialExam?.courseName && it.university == initialExam?.university } ?: courses.firstOrNull()) }
    var selectedDateMs by remember { 
        mutableStateOf(
            initialExam?.date ?: java.util.Calendar.getInstance().let { local ->
                val utcC = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                utcC.set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH), local.get(java.util.Calendar.DAY_OF_MONTH), 0, 0, 0)
                utcC.set(java.util.Calendar.MILLISECOND, 0)
                utcC.timeInMillis
            }
        ) 
    }
    var selectedTime by remember { 
        mutableStateOf(
            if (initialExam != null) {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = initialExam.date }
                val h = cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
                val m = cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')
                "$h:$m"
            } else "09:00"
        ) 
    }
    var grade by remember { mutableStateOf(if ((initialExam?.grade ?: 0) > 0) initialExam?.grade.toString() else "") }
    var isLaude by remember { mutableStateOf(initialExam?.isLaude ?: false) }
    var credits by remember { mutableStateOf((initialExam?.credits ?: "").toString()) }
    var status by remember { mutableStateOf(initialExam?.status ?: "Pianificato") }
    var notes by remember { mutableStateOf(initialExam?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Dropdown for Course Selection
    var expanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi Esame/Appello") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 400.dp).fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome Appello (es. Primo Parziale)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        readOnly = true,
                        value = selectedCourse?.name ?: "Nessun corso",
                        onValueChange = {},
                        label = { Text("Corso associato") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        courses.forEach { course ->
                            DropdownMenuItem(
                                text = { Text("${course.name} - ${course.university}") },
                                onClick = {
                                    selectedCourse = course
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    Text(sdf.format(Date(selectedDateMs)))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(selectedTime)
                    }
                }
                
                OutlinedTextField(
                    value = status,
                    onValueChange = { status = it },
                    label = { Text("Stato (es. Pianificato, Superato)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it },
                        label = { Text(if (status.lowercase() == "superato") "Voto (18-30)" else "Obiettivo") },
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

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isLaude, onCheckedChange = { isLaude = it })
                    Text("Lode (applicabile se voto = 30)")
                }
                
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "Nome appello obbligatorio."
                        return@TextButton
                    }
                    val gradeInt = grade.toIntOrNull() ?: 0
                    if (status.lowercase() == "superato") {
                        if (gradeInt !in 18..30) {
                            errorMessage = "Il voto deve essre tra 18 e 30."
                            return@TextButton
                        }
                        if (isLaude && gradeInt < 30) {
                            errorMessage = "La lode è assegnabile solo con voto 30."
                            return@TextButton
                        }
                    }

                    errorMessage = null

                    val creditsInt = credits.toIntOrNull() ?: selectedCourse?.credits ?: 0
                    val uniStr = selectedCourse?.university ?: "Università Sconosciuta"
                    val courseStr = selectedCourse?.name ?: "Sconosciuto"
                    
                    val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                    utcCal.timeInMillis = selectedDateMs
                    val hr = selectedTime.substringBefore(":").toIntOrNull() ?: 9
                    val mn = selectedTime.substringAfter(":").toIntOrNull() ?: 0
                    
                    val localCal = java.util.Calendar.getInstance()
                    localCal.set(
                        utcCal.get(java.util.Calendar.YEAR),
                        utcCal.get(java.util.Calendar.MONTH),
                        utcCal.get(java.util.Calendar.DAY_OF_MONTH),
                        hr,
                        mn,
                        0
                    )
                    localCal.set(java.util.Calendar.MILLISECOND, 0)
                    val finalDateMs = localCal.timeInMillis
                    
                    onConfirm(
                        Exam(
                            id = initialExam?.id ?: 0,
                            name = name,
                            courseName = courseStr,
                            university = uniStr,
                            date = finalDateMs,
                            grade = gradeInt,
                            credits = creditsInt,
                            isLaude = if (gradeInt == 30) isLaude else false,
                            status = status,
                            notes = notes,
                            syncId = initialExam?.syncId ?: java.util.UUID.randomUUID().toString()
                        )
                    )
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    selectedDateMs = datePickerState.selectedDateMillis ?: selectedDateMs
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annulla") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.substringBefore(":").toIntOrNull() ?: 9,
            initialMinute = selectedTime.substringAfter(":").toIntOrNull() ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val h = timePickerState.hour.toString().padStart(2, '0')
                    val m = timePickerState.minute.toString().padStart(2, '0')
                    selectedTime = "$h:$m"
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Annulla") }
            },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = timePickerState)
                }
            }
        )
    }
}
