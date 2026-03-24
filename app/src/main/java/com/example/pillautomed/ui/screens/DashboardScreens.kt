package com.example.pillautomed.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.pillautomed.data.DoseStatus
import com.example.pillautomed.data.FrequencyType
import com.example.pillautomed.data.FoodInstruction
import com.example.pillautomed.data.Medicine
import com.example.pillautomed.data.MedicineSchedule
import com.example.pillautomed.R
import com.example.pillautomed.ui.AppViewModel
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    bleConnected: Boolean,
    bleStatus: String,
    lastBlePacket: String,
    alarmEnabled: Boolean,
    onToggleAlarm: () -> Unit,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onBuzzerOnClick: () -> Unit,
    onBuzzerOffClick: () -> Unit,
    onNavigateToAddMedicine: () -> Unit,
    onNavigateToMedicines: () -> Unit,
    onNavigateToVitals: () -> Unit
) {
    val stats = viewModel.dashboardStats
    val todaySchedules = viewModel.todaySchedules.take(3)
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val nextDose = viewModel.getNextDose(now)
    val countdownLabel = remember(now, nextDose?.id) {
        if (nextDose == null) return@remember "No upcoming dose"
        val nextDateTime = LocalDateTime.of(nextDose.scheduledDate, nextDose.scheduledTime)
        if (!now.isBefore(nextDateTime)) return@remember "Due now"
        val remaining = Duration.between(now, nextDateTime).seconds.coerceAtLeast(0)
        val hh = remaining / 3600
        val mm = (remaining % 3600) / 60
        val ss = remaining % 60
        "Next in %02d:%02d:%02d".format(hh, mm, ss)
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF0B5ED7), Color(0xFF2F80ED))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column {
                    Text(text = "Good Morning,", color = Color.White.copy(alpha = 0.9f))
                    Text(text = "Patient User", color = Color.White)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (bleConnected) "Dispenser Connected" else "Dispenser Disconnected",
                        color = Color.White
                    )
                    Text(text = "Status: $bleStatus", color = Color.White.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FancyTitleTag("Smart Box")
                        FancyTitleTag("Live Sync")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = countdownLabel, color = Color.White)
                }
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Medicine",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(64.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(
                modifier = Modifier.weight(1f),
                title = "Active Medicines",
                value = stats.activeMedicines.toString()
            )
            StatTile(
                modifier = Modifier.weight(1f),
                title = "Taken Today",
                value = stats.takenToday.toString()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(
                modifier = Modifier.weight(1f),
                title = "Pending",
                value = stats.pendingToday.toString()
            )
            StatTile(
                modifier = Modifier.weight(1f),
                title = "Completion",
                value = "${stats.completionRate}%"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F5FD))
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(text = "Dispenser Control")
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Last packet: $lastBlePacket")
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = countdownLabel, color = Color(0xFF0F1F38))
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onConnectClick, modifier = Modifier.weight(1f)) {
                        Text(text = if (bleConnected) "Reconnect" else "Connect")
                    }
                    OutlinedButton(onClick = onDisconnectClick, modifier = Modifier.weight(1f)) {
                        Text("Disconnect")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onBuzzerOnClick, modifier = Modifier.weight(1f)) { Text("Buzzer ON") }
                    Button(onClick = onBuzzerOffClick, modifier = Modifier.weight(1f)) { Text("Buzzer OFF") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onToggleAlarm, modifier = Modifier.fillMaxWidth()) {
                    Text(if (alarmEnabled) "Turn Alarm OFF" else "Turn Alarm ON")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HealthQuickPill("Heart", "94 bpm")
            HealthQuickPill("Sugar", "108 mg/dL")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = "Today Activity")
        Spacer(modifier = Modifier.height(8.dp))
        if (todaySchedules.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Text(
                    text = "No pending doses for now",
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            todaySchedules.forEach { schedule ->
                SchedulePreviewCard(
                    schedule = schedule,
                    onMarkTaken = { viewModel.markDoseTaken(schedule.id) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onNavigateToAddMedicine, modifier = Modifier.weight(1f)) {
                Text("Add Medicine")
            }
            OutlinedButton(onClick = onNavigateToMedicines, modifier = Modifier.weight(1f)) {
                Text("View Schedule")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onNavigateToVitals, modifier = Modifier.fillMaxWidth()) {
            Text("Vitals Dashboard")
        }
    }
}

@Composable
private fun StatTile(modifier: Modifier = Modifier, title: String, value: String) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Text(text = title, color = Color(0xFF334155))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, color = Color(0xFF0F172A))
        }
    }
}

@Composable
private fun SchedulePreviewCard(
    schedule: MedicineSchedule,
    onMarkTaken: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = schedule.medicineName)
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${schedule.scheduledTime} • ${schedule.dosageInfo}",
                    color = Color(0xFF737383)
                )
            }
            if (schedule.status == DoseStatus.PENDING) {
                TextButton(onClick = onMarkTaken) { Text("Taken") }
            } else {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .background(Color(0xFFEAFCEF))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Done", color = Color(0xFF1A9A46))
                }
            }
        }
    }
}

@Composable
fun VitalsScreen() {
    val vitals = listOf(
        "Heart Rate" to "94 bpm",
        "Blood Sugar" to "108 mg/dL",
        "Temperature" to "98.6 F",
        "SpO2" to "97%",
        "Blood Pressure" to "118/76",
        "Respiratory Rate" to "16/min"
    )
    var pulseAnimation by remember { mutableStateOf(0.2f) }
    LaunchedEffect(Unit) {
        while (true) {
            pulseAnimation = if (pulseAnimation < 0.9f) pulseAnimation + 0.1f else 0.2f
            delay(200)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0B5ED7), Color(0xFF2F80ED))))
                    .padding(16.dp)
            ) {
                Column {
                    Text("Health Dashboard", color = Color.White)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Live Vitals Snapshot", color = Color.White.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pulseAnimation },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.3f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Weekly Recovery Trend", color = Color(0xFF0F172A))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    listOf(0.35f, 0.55f, 0.42f, 0.70f, 0.62f, 0.78f, 0.85f).forEach { h ->
                        Box(
                            modifier = Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                .background(Color(0xFFBFDBFE))
                                .height(72.dp * h + 10.dp)
                                .width(22.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        vitals.forEach { (title, value) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(title, color = Color(0xFF334155))
                    Text(value, color = Color(0xFF0F172A))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(Color(0xFFE6F0FF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(6.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                .background(Color(0xFF0B5ED7))
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FancyTitleTag(text: String) {
    Box(
        modifier = Modifier
            .border(1.dp, Color(0xFFBFDBFE), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = Color(0xFF0B5ED7))
    }
}

@Composable
private fun HealthQuickPill(label: String, value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color(0xFF334155))
            Text(value, color = Color(0xFF0F172A))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddMedicineScreen(
    viewModel: AppViewModel,
    medicineId: String?,
    onMedicineSaved: () -> Unit
) {
    val editingId = medicineId?.takeIf { it.isNotBlank() }
    val existing: Medicine? = editingId?.let { viewModel.getMedicine(it) }

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var dosage by remember { mutableStateOf(existing?.dosageAmount?.toString() ?: "") }
    var unit by remember { mutableStateOf(existing?.dosageUnit ?: "mg") }

    var frequencyType by remember { mutableStateOf(existing?.frequencyType ?: FrequencyType.ONCE_DAILY) }
    var intervalHoursText by remember { mutableStateOf(existing?.intervalHours?.toString() ?: "8") }

    var startDateText by remember { mutableStateOf(existing?.startDate?.toString() ?: LocalDate.now().toString()) }
    var durationText by remember { mutableStateOf(existing?.durationDays?.toString() ?: "30") }
    var indefinite by remember { mutableStateOf(existing?.durationDays == null) }

    var foodInstruction by remember { mutableStateOf(existing?.foodInstruction ?: FoodInstruction.WITH_FOOD) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var slotIndex by remember { mutableStateOf((existing?.slotIndex ?: 0).coerceIn(0, 19)) }

    var times by remember {
        mutableStateOf(existing?.times ?: listOf(LocalTime.of(8, 0)))
    }
    var newTimeText by remember { mutableStateOf("08:00") }

    var freqExpanded by remember { mutableStateOf(false) }
    var foodExpanded by remember { mutableStateOf(false) }

    var error by remember { mutableStateOf<String?>(null) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val nameFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        // Ensure the emulator shows the keyboard and the first field gets focus.
        freqExpanded = false
        foodExpanded = false
        kotlinx.coroutines.delay(250)
        nameFocusRequester.requestFocus()
        keyboardController?.show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 24.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Medicine",
                    modifier = Modifier.height(52.dp)
                )
                Column {
                    Text(text = if (existing == null) "Add New Medicine" else "Edit Medicine", color = Color(0xFF0F172A))
                    Text("Keep schedule details clear and complete.", color = Color(0xFF334155))
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        error?.let {
            Text(text = it)
            Spacer(modifier = Modifier.height(8.dp))
        }

        FancyTitleTag("Medicine Details")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                // Close dropdowns while typing
                freqExpanded = false
                foodExpanded = false
            },
            label = { Text("Medicine Name") },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(nameFocusRequester),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { /* no-op */ }
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = dosage,
                onValueChange = { dosage = it },
                label = { Text("Dosage Amount") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                label = { Text("Unit") },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))
        FancyTitleTag("Schedule")
        Spacer(modifier = Modifier.height(8.dp))

        ExposedDropdownMenuBox(
            expanded = freqExpanded,
            onExpandedChange = { freqExpanded = !freqExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = frequencyType.name.replace('_', ' '),
                onValueChange = {},
                readOnly = true,
                label = { Text("Frequency") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = freqExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            DropdownMenu(
                expanded = freqExpanded,
                onDismissRequest = { freqExpanded = false }
            ) {
                FrequencyType.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.name.replace('_', ' ')) },
                        onClick = {
                            frequencyType = option
                            freqExpanded = false
                            // Adjust default times when switching frequency presets
                            times = when (option) {
                                FrequencyType.ONCE_DAILY -> listOf(times.firstOrNull() ?: LocalTime.of(8, 0))
                                FrequencyType.TWICE_DAILY -> listOf(LocalTime.of(8, 0), LocalTime.of(20, 0))
                                FrequencyType.THRICE_DAILY -> listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0))
                                FrequencyType.EVERY_X_HOURS -> listOf(times.firstOrNull() ?: LocalTime.of(8, 0))
                                FrequencyType.CUSTOM_TIMES -> if (times.isEmpty()) listOf(LocalTime.of(8, 0)) else times
                                FrequencyType.AS_NEEDED -> emptyList()
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (frequencyType == FrequencyType.EVERY_X_HOURS) {
            OutlinedTextField(
                value = intervalHoursText,
                onValueChange = { intervalHoursText = it },
                label = { Text("Interval hours (e.g. 4, 6, 8, 12)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (frequencyType != FrequencyType.AS_NEEDED) {
            Text(text = "Times")
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                times.sorted().forEach { t ->
                    OutlinedButton(onClick = { times = times.filterNot { it == t } }) {
                        Text(text = "${t}  ✕")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTimeText,
                    onValueChange = { newTimeText = it },
                    label = { Text("Add time (HH:MM)") },
                    modifier = Modifier.fillMaxWidth(0.7f)
                )
                Button(
                    onClick = {
                        val parsed = try {
                            LocalTime.parse(newTimeText)
                        } catch (_: Exception) {
                            null
                        }
                        if (parsed != null) {
                            times = (times + parsed).distinct().sorted()
                        }
                    }
                ) {
                    Text("Add")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))

        FancyTitleTag("Start and Duration")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = startDateText,
            onValueChange = { startDateText = it },
            label = { Text("Start date (YYYY-MM-DD)") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = durationText,
                onValueChange = { durationText = it },
                label = { Text("Duration days (1-365)") },
                enabled = !indefinite,
                modifier = Modifier.fillMaxWidth(0.7f)
            )
            OutlinedButton(onClick = { indefinite = !indefinite }) {
                Text(if (indefinite) "Indefinite ✓" else "Indefinite")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        ExposedDropdownMenuBox(
            expanded = foodExpanded,
            onExpandedChange = { foodExpanded = !foodExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = foodInstruction.name.replace('_', ' '),
                onValueChange = {},
                readOnly = true,
                label = { Text("Food instruction") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = foodExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            DropdownMenu(
                expanded = foodExpanded,
                onDismissRequest = { foodExpanded = false }
            ) {
                FoodInstruction.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.name.replace('_', ' ')) },
                        onClick = {
                            foodInstruction = option
                            foodExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = slotIndex.toString(),
            onValueChange = { v ->
                val n = v.toIntOrNull()
                when {
                    v.isEmpty() -> slotIndex = 0
                    n != null && n in 0..19 -> slotIndex = n
                    n != null && n > 19 -> slotIndex = 19
                }
            },
            label = { Text("Box slot/compartment (0-19)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(onClick = {
            error = null
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                error = "Medicine name is required"
                return@Button
            }
            val amount = dosage.toDoubleOrNull()
            if (amount == null || amount <= 0.0) {
                error = "Dosage amount must be a number > 0"
                return@Button
            }
            val parsedStartDate = try {
                LocalDate.parse(startDateText)
            } catch (_: Exception) {
                null
            }
            if (parsedStartDate == null) {
                error = "Start date must be YYYY-MM-DD"
                return@Button
            }

            val durationDays = if (indefinite) null else durationText.toIntOrNull()
            if (!indefinite) {
                if (durationDays == null || durationDays !in 1..365) {
                    error = "Duration days must be 1-365 (or choose Indefinite)"
                    return@Button
                }
            }

            val intervalHours = if (frequencyType == FrequencyType.EVERY_X_HOURS) {
                val v = intervalHoursText.toIntOrNull()
                if (v == null || v !in 1..24) {
                    error = "Interval hours must be 1-24"
                    return@Button
                }
                v
            } else null

            val safeTimes = when (frequencyType) {
                FrequencyType.AS_NEEDED -> emptyList()
                else -> times.distinct()
            }

            if (frequencyType != FrequencyType.AS_NEEDED && safeTimes.isEmpty()) {
                error = "Please add at least one time"
                return@Button
            }

            if (existing == null) {
                viewModel.addMedicine(
                    name = trimmedName,
                    dosageAmount = amount,
                    dosageUnit = unit.trim().ifBlank { "mg" },
                    frequencyType = frequencyType,
                    intervalHours = intervalHours,
                    times = safeTimes,
                    startDate = parsedStartDate,
                    durationDays = durationDays,
                    foodInstruction = foodInstruction,
                    notes = notes.trim().ifBlank { null },
                    slotIndex = slotIndex
                )
            } else {
                viewModel.updateMedicine(
                    id = existing.id,
                    name = trimmedName,
                    dosageAmount = amount,
                    dosageUnit = unit.trim().ifBlank { "mg" },
                    frequencyType = frequencyType,
                    intervalHours = intervalHours,
                    times = safeTimes,
                    startDate = parsedStartDate,
                    durationDays = durationDays,
                    foodInstruction = foodInstruction,
                    notes = notes.trim().ifBlank { null },
                    slotIndex = slotIndex
                )
            }
            onMedicineSaved()
        }, modifier = Modifier.fillMaxWidth()) {
            Text(text = if (existing == null) "Save Medicine" else "Save Changes")
        }
    }
}

@Composable
fun MedicinesScreen(viewModel: AppViewModel, onEditMedicine: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Medicines",
                    modifier = Modifier.height(48.dp)
                )
                Column {
                    Text(text = "Your Medicines", color = Color(0xFF0F172A))
                    Text(text = "Total: ${viewModel.medicines.size}", color = Color(0xFF334155))
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (viewModel.medicines.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = "No medicines yet.")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Add one from Home > Add Medicine.")
                }
            }
        } else {
            viewModel.medicines.forEach { medicine ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "Medicine icon",
                            modifier = Modifier.height(34.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = medicine.name, color = Color(0xFF0F172A))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${medicine.dosageAmount} ${medicine.dosageUnit} - ${medicine.frequencyType}",
                                color = Color(0xFF334155)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "Start: ${medicine.startDate}", color = Color(0xFF334155))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            OutlinedButton(onClick = { onEditMedicine(medicine.id) }) {
                                Text("Edit")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.deleteMedicine(medicine.id) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(viewModel: AppViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(text = "Last 7 Days History")
        Spacer(modifier = Modifier.height(8.dp))
        val today = java.time.LocalDate.now()
        val from = today.minusDays(6)
        val history = viewModel.getHistory(from, today)
        val recentlyAdded = viewModel.medicines
            .filter { it.startDate in from..today }
            .sortedByDescending { it.startDate }

        Text(text = "Recently Added Medicines")
        Spacer(modifier = Modifier.height(6.dp))
        if (recentlyAdded.isEmpty()) {
            Text(text = "No medicines added in the last 7 days.")
        } else {
            recentlyAdded.forEach { med ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(text = med.name)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "Added for start date: ${med.startDate}")
                        Text(text = "${med.dosageAmount} ${med.dosageUnit}")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "Dose Logs")
        Spacer(modifier = Modifier.height(6.dp))

        if (history.isEmpty()) {
            Text(text = "No dose records yet.")
        } else {
            history.groupBy { it.scheduledDate }
                .toSortedMap()
                .forEach { (date, dayEntries) ->
                    Text(text = date.toString())
                    Spacer(modifier = Modifier.height(4.dp))
                    dayEntries.forEach { schedule ->
                        ScheduleRow(
                            schedule = schedule,
                            onMarkTaken = { viewModel.markDoseTaken(schedule.id) }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
        }
    }
}

@Composable
fun TimerScreen(viewModel: com.example.pillautomed.ui.AppViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "Timer (placeholder)")
    }
}

@Composable
private fun ScheduleRow(
    schedule: MedicineSchedule,
    onMarkTaken: () -> Unit
) {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = "${schedule.medicineName} (${schedule.dosageInfo})")
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Time: ${schedule.scheduledTime.format(timeFormatter)}")
            }
            when (schedule.status) {
                DoseStatus.PENDING -> {
                    Button(onClick = onMarkTaken) {
                        Text("Mark Taken")
                    }
                }

                DoseStatus.TAKEN -> {
                    Text(text = "✓ Taken")
                }

                DoseStatus.MISSED -> {
                    Text(text = "✕ Missed")
                }
            }
        }
    }
}
