package com.example.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CalendarEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.text.style.TextAlign

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(viewModel: MainViewModel) {
    val events by viewModel.allEvents.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    var showAddEventDialog by remember { mutableStateOf(false) }
    var eventToEdit by remember { mutableStateOf<CalendarEvent?>(null) }
    var currentMonth by remember { 
        mutableStateOf(java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }) 
    }
    var selectedDateMs by remember { mutableStateOf<Long?>(null) }
    
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
    
    var hasExactAlarmPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasExactAlarmPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    alarmManager.canScheduleExactAlarms()
                } else {
                    true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    var hasCalendarPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        )
    }

    val multiplePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCalendarPermission = permissions[Manifest.permission.WRITE_CALENDAR] == true && 
                              permissions[Manifest.permission.READ_CALENDAR] == true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        hasNotificationPermission = isGranted
    }

    val filteredEvents = if (selectedDateMs != null) {
        events.filter { event ->
            val eventCal = java.util.Calendar.getInstance()
            eventCal.timeInMillis = event.date
            
            val selCal = java.util.Calendar.getInstance()
            selCal.timeInMillis = selectedDateMs!!
            
            eventCal.get(java.util.Calendar.YEAR) == selCal.get(java.util.Calendar.YEAR) &&
            eventCal.get(java.util.Calendar.DAY_OF_YEAR) == selCal.get(java.util.Calendar.DAY_OF_YEAR)
        }
    } else {
        events
    }

    val eventsByDate = filteredEvents.groupBy { 
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        sdf.format(Date(it.date))
    }.toSortedMap()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddEventDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi Evento")
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = "Notifiche disattivate")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Permesso notifiche mancante", style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text("Consenti")
                        }
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarmPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AlarmOff, contentDescription = "Allarmi inesatti")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Allarmi esatti non permessi", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }) {
                                Text("Impostazioni")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Senza questo permesso i promemoria potrebbero essere in ritardo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            MonthCalendarView(
                currentMonth = currentMonth,
                events = events,
                selectedDateMs = selectedDateMs,
                onDateSelected = { date -> selectedDateMs = date },
                onMonthChange = { offset ->
                    val newMonth = currentMonth.clone() as java.util.Calendar
                    newMonth.add(java.util.Calendar.MONTH, offset)
                    currentMonth = newMonth
                }
            )

            if (eventsByDate.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Nessun evento in calendario.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                eventsByDate.forEach { (dateStr, dateEvents) ->
                    item {
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(dateEvents) { event ->
                        EventCard(
                            event = event,
                            onEdit = { 
                                eventToEdit = event 
                                showAddEventDialog = true
                            },
                            onDelete = { viewModel.deleteEvent(event) }
                        )
                    }
                }
            }
        }
        }
        }
    }

    if (showAddEventDialog) {
        val coursesByUniversity by viewModel.coursesByUniversity.collectAsStateWithLifecycle()
        val allCoursesList = coursesByUniversity.values.flatten()
        val defaultUni = profile?.universityName ?: "Università Principale"
        val externalBackend by viewModel.externalCalendarBackend.collectAsStateWithLifecycle()
        
        LaunchedEffect(externalBackend, hasCalendarPermission) {
            if (externalBackend == "phone" && !hasCalendarPermission) {
                multiplePermissionLauncher.launch(
                    arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR)
                )
            }
        }

        AddEventDialog(
            initialEvent = eventToEdit,
            defaultUniversity = defaultUni,
            courseNames = allCoursesList.map { it.name }.distinct(),
            externalBackend = externalBackend,
            onDismiss = { 
                showAddEventDialog = false 
                eventToEdit = null
            },
            onConfirm = { event ->
                viewModel.insertEvent(event)
                showAddEventDialog = false
                eventToEdit = null
            }
        )
    }
}

@Composable
fun EventCard(event: CalendarEvent, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (event.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = event.description, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "${event.startTime} - ${event.endTime} | ${event.eventType}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (event.reminderActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.NotificationsActive, contentDescription = "Promemoria attivo", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    if (event.exportToExternal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.DateRange, contentDescription = "Sincronizzato esternamente", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
                if (event.courseName.isNotBlank() || event.university.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = listOf(event.courseName, event.university).filter { it.isNotBlank() }.joinToString(" - "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Elimina evento", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEventDialog(initialEvent: CalendarEvent? = null, defaultUniversity: String, courseNames: List<String>, externalBackend: String, onDismiss: () -> Unit, onConfirm: (CalendarEvent) -> Unit) {
    var title by remember { mutableStateOf(initialEvent?.title ?: "") }
    var description by remember { mutableStateOf(initialEvent?.description ?: "") }
    var startTime by remember { mutableStateOf(initialEvent?.startTime ?: "09:00") }
    var endTime by remember { mutableStateOf(initialEvent?.endTime ?: "11:00") }
    var selectedDateMs by remember { 
        mutableStateOf(
            initialEvent?.date ?: java.util.Calendar.getInstance().let { local ->
                val utcC = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                utcC.set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH), local.get(java.util.Calendar.DAY_OF_MONTH), 0, 0, 0)
                utcC.set(java.util.Calendar.MILLISECOND, 0)
                utcC.timeInMillis
            }
        ) 
    }
    var university by remember { mutableStateOf(initialEvent?.university ?: defaultUniversity) }
    var eventType by remember { mutableStateOf(initialEvent?.eventType ?: "Lezione") }
    var reminderActive by remember { mutableStateOf(initialEvent?.reminderActive ?: false) }
    var exportToExternal by remember(externalBackend) { mutableStateOf(initialEvent?.exportToExternal ?: (externalBackend != "none")) }
    
    // Course selection
    var selectedCourse by remember { mutableStateOf(initialEvent?.courseName ?: "") }
    var expanded by remember { mutableStateOf(false) }
    
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi Evento") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titolo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrizione") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    Text("Data: " + sdf.format(Date(selectedDateMs)))
                }
                
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showStartTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Inizio: $startTime")
                    }
                    OutlinedButton(
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Fine: $endTime")
                    }
                }
                
                OutlinedTextField(
                    value = eventType,
                    onValueChange = { eventType = it },
                    label = { Text("Tipo (Lezione, Esame...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Attiva Promemoria (15 min prima)")
                    Switch(
                        checked = reminderActive,
                        onCheckedChange = { reminderActive = it }
                    )
                }
                
                if (externalBackend != "none") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Esporta Calendario Esterno")
                            Text("(${if (externalBackend == "google") "Google Calendar" else "Calendario di Sistema"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(
                            checked = exportToExternal,
                            onCheckedChange = { exportToExternal = it }
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        readOnly = true,
                        value = selectedCourse.ifBlank { "Nessun corso" },
                        onValueChange = {},
                        label = { Text("Corso associato") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Nessun corso") },
                            onClick = {
                                selectedCourse = ""
                                expanded = false
                            }
                        )
                        courseNames.forEach { course ->
                            DropdownMenuItem(
                                text = { Text(course) },
                                onClick = {
                                    selectedCourse = course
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
                    if (title.isNotBlank()) {
                        val newEvent = (initialEvent ?: CalendarEvent()).copy(
                            title = title,
                            description = description,
                            date = selectedDateMs,
                            startTime = startTime,
                            endTime = endTime,
                            university = university,
                            courseName = selectedCourse,
                            eventType = eventType,
                            priority = 0,
                            reminderActive = reminderActive,
                            exportToExternal = exportToExternal,
                            externalCalendarId = initialEvent?.externalCalendarId?.takeIf { it.isNotBlank() } ?: (if (exportToExternal) externalBackend else "")
                        )
                        onConfirm(newEvent)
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

    if (showStartTimePicker) {
        val startTimePickerState = rememberTimePickerState(
            initialHour = startTime.substringBefore(":").toIntOrNull() ?: 9,
            initialMinute = startTime.substringAfter(":").toIntOrNull() ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val h = startTimePickerState.hour.toString().padStart(2, '0')
                    val m = startTimePickerState.minute.toString().padStart(2, '0')
                    startTime = "$h:$m"
                    showStartTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showStartTimePicker = false }) { Text("Annulla") }
            },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = startTimePickerState)
                }
            }
        )
    }

    if (showEndTimePicker) {
        val endTimePickerState = rememberTimePickerState(
            initialHour = endTime.substringBefore(":").toIntOrNull() ?: 11,
            initialMinute = endTime.substringAfter(":").toIntOrNull() ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val h = endTimePickerState.hour.toString().padStart(2, '0')
                    val m = endTimePickerState.minute.toString().padStart(2, '0')
                    endTime = "$h:$m"
                    showEndTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndTimePicker = false }) { Text("Annulla") }
            },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = endTimePickerState)
                }
            }
        )
    }
}

@Composable
fun MonthCalendarView(
    currentMonth: java.util.Calendar,
    events: List<CalendarEvent>,
    selectedDateMs: Long?,
    onDateSelected: (Long?) -> Unit,
    onMonthChange: (Int) -> Unit
) {
    val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    
    // Calculate calendar grid
    val clonedMonthForGrid = currentMonth.clone() as java.util.Calendar
    clonedMonthForGrid.set(java.util.Calendar.DAY_OF_MONTH, 1)
    val daysInMonth = clonedMonthForGrid.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = clonedMonthForGrid.get(java.util.Calendar.DAY_OF_WEEK) // Sun=1, Mon=2,...
    
    // Convert to Monday=0, Sunday=6
    val startOffset = (firstDayOfWeek + 5) % 7 
    val totalDays = startOffset + daysInMonth
    val rows = (totalDays + 6) / 7
    
    // Map of days with events
    val eventsByDay = remember(events, currentMonth) {
        val mappedEvents = mutableSetOf<Int>()
        val cal = java.util.Calendar.getInstance()
        for (event in events) {
            cal.timeInMillis = event.date
            if (cal.get(java.util.Calendar.YEAR) == currentMonth.get(java.util.Calendar.YEAR) &&
                cal.get(java.util.Calendar.MONTH) == currentMonth.get(java.util.Calendar.MONTH)) {
                mappedEvents.add(cal.get(java.util.Calendar.DAY_OF_MONTH))
            }
        }
        mappedEvents
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onMonthChange(-1) }) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Mese precedente")
                }
                Text(
                    text = monthFormat.format(currentMonth.time).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { onMonthChange(1) }) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Mese successivo")
                }
            }
            
            // Weekdays
            val weekdays = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Days Grid
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (col in 0 until 7) {
                        val index = row * 7 + col
                        val dayOfMonth = index - startOffset + 1
                        
                        if (dayOfMonth in 1..daysInMonth) {
                            val isSelected = selectedDateMs != null && run {
                                val cal = java.util.Calendar.getInstance()
                                cal.timeInMillis = selectedDateMs
                                cal.get(java.util.Calendar.YEAR) == currentMonth.get(java.util.Calendar.YEAR) &&
                                cal.get(java.util.Calendar.MONTH) == currentMonth.get(java.util.Calendar.MONTH) &&
                                cal.get(java.util.Calendar.DAY_OF_MONTH) == dayOfMonth
                            }
                            
                            val hasEvent = eventsByDay.contains(dayOfMonth)
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            hasEvent -> MaterialTheme.colorScheme.primaryContainer
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        if (isSelected) {
                                            onDateSelected(null) // Deselect
                                        } else {
                                            val clonedCal = currentMonth.clone() as java.util.Calendar
                                            clonedCal.set(java.util.Calendar.DAY_OF_MONTH, dayOfMonth)
                                            onDateSelected(clonedCal.timeInMillis)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        hasEvent -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f).padding(4.dp))
                        }
                    }
                }
            }
        }
    }
}
