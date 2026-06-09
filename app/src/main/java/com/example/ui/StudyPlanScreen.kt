package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudyPlanItem
import com.example.data.Course
import com.example.data.TemplateProvider
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyPlanScreen(viewModel: MainViewModel) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val planItems by viewModel.studyPlanItems.collectAsStateWithLifecycle()
    val courses by viewModel.allCourses.collectAsStateWithLifecycle()

    var showAddItemDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    // Map courses to their names for quick lookup
    val completedCoursesNames = courses.filter { it.grade in 18..31 }.map { it.name.trim().lowercase() }.toSet()
    
    // Group items by year and semester
    val groupedItems = planItems.groupBy { "Anno ${it.year} - Semestre ${it.semester}" }.toSortedMap()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddItemDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi Esame al Piano")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(
                        text = profile?.studyPlanName ?: "Piano di Studi",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showImportDialog = true }) {
                        Icon(Icons.Default.Download, contentDescription = "Importa Template", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Progress summary
                val totalPlanCredits = planItems.sumOf { it.credits }
                val acquiredPlanCredits = planItems.filter { completedCoursesNames.contains(it.courseName.trim().lowercase()) }.sumOf { it.credits }
                
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Progresso Piano", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("CFU Ottenuti: $acquiredPlanCredits / $totalPlanCredits", color = MaterialTheme.colorScheme.onSecondaryContainer)
                        LinearProgressIndicator(
                            progress = if (totalPlanCredits > 0) acquiredPlanCredits.toFloat() / totalPlanCredits else 0f,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    groupedItems.forEach { (groupName, items) ->
                        item {
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(items) { item ->
                            val isCompleted = completedCoursesNames.contains(item.courseName.trim().lowercase())
                            StudyPlanCard(
                                item = item,
                                isCompleted = isCompleted,
                                onDelete = { viewModel.deleteStudyPlanItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddItemDialog) {
        var name by remember { mutableStateOf("") }
        var credits by remember { mutableStateOf("") }
        var year by remember { mutableStateOf("1") }
        var semester by remember { mutableStateOf("1") }
        var type by remember { mutableStateOf("Obbligatorio") }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text("Nuovo Insegnamento Piano") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome Insegnamento") }
                    )
                    OutlinedTextField(
                        value = credits,
                        onValueChange = { credits = it.filter { char -> char.isDigit() } },
                        label = { Text("CFU") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = year,
                            onValueChange = { year = it.filter { char -> char.isDigit() } },
                            label = { Text("Anno") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = semester,
                            onValueChange = { semester = it.filter { char -> char.isDigit() } },
                            label = { Text("Semestre") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = type,
                        onValueChange = { type = it },
                        label = { Text("Tipo (Obbligatorio, A Scelta)") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && credits.isNotBlank()) {
                        viewModel.insertStudyPlanItem(
                            StudyPlanItem(
                                courseName = name.trim(),
                                credits = credits.toIntOrNull() ?: 0,
                                year = year.toIntOrNull() ?: 1,
                                semester = semester.toIntOrNull() ?: 1,
                                type = type
                            )
                        )
                        showAddItemDialog = false
                    }
                }) {
                    Text("Salva")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) { Text("Annulla") }
            }
        )
    }

    if (showImportDialog) {
        var expanded by remember { mutableStateOf(false) }
        var selectedTemplate by remember { mutableStateOf<com.example.data.StudyPlanTemplate?>(null) }
        
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importa Piano di Studi") },
            text = {
                Column {
                    Text("Scegli un piano di studi precompilato. Gli insegnamenti verranno aggiunti al tuo piano attuale.", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(bottom = 16.dp))
                    
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedTemplate?.degreeName ?: "Seleziona un template", modifier = Modifier.weight(1f))
                            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null)
                        }
                        
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.fillMaxWidth(0.8f) // limits width
                        ) {
                            TemplateProvider.templates.forEach { template ->
                                DropdownMenuItem(
                                    text = { 
                                        Column {
                                            Text(template.degreeName, fontWeight = FontWeight.Bold)
                                            Text("${template.universityName} - ${template.degreeLevel}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    },
                                    onClick = {
                                        selectedTemplate = template
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTemplate?.let { template ->
                            viewModel.importStudyPlanTemplate(template)
                        }
                        showImportDialog = false
                    },
                    enabled = selectedTemplate != null
                ) {
                    Text("Importa")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Annulla") }
            }
        )
    }
}

@Composable
fun StudyPlanCard(item: StudyPlanItem, isCompleted: Boolean, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (isCompleted) "Completato" else "Da completare",
                tint = if (isCompleted) Color(0xFF4CAF50) else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.courseName, fontWeight = FontWeight.Bold)
                Text(text = "${item.credits} CFU - ${item.type}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Elimina", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
