package com.example.pillautomed

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pillautomed.ble.BlePermissionUtils
import com.example.pillautomed.ble.BleUartManager
import com.example.pillautomed.ui.screens.AddMedicineScreen
import com.example.pillautomed.ui.screens.DashboardScreen
import com.example.pillautomed.ui.screens.MedicinesScreen
import com.example.pillautomed.ui.screens.VitalsScreen
import com.example.pillautomed.ui.theme.PILLAUTOMEDTheme
import com.example.pillautomed.ui.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import com.example.pillautomed.data.DoseStatus

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PILLAUTOMEDApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PILLAUTOMEDApp() {
    PILLAUTOMEDTheme {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
        val appViewModel: AppViewModel = viewModel()
        val context = LocalContext.current
        val drawerState = androidx.compose.material3.rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        var bleConnected by remember { mutableStateOf(false) }
        var bleStatus by remember { mutableStateOf("Not connected") }
        var lastBlePacket by remember { mutableStateOf("-") }
        var alarmEnabled by remember { mutableStateOf(true) }
        val bleManager = remember(context) { BleUartManager(context.applicationContext) }
        val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { grantResults ->
            val allGranted = grantResults.values.all { it }
            if (allGranted) {
                bleStatus = "Scanning dispenser..."
                bleManager.startScanAndConnect()
            } else {
                bleStatus = "Bluetooth permission denied"
            }
        }

        DisposableEffect(Unit) {
            val bleListener = object : BleUartManager.Listener {
                override fun onConnectionStateChanged(connected: Boolean) {
                    bleConnected = connected
                    bleStatus = if (connected) "Connected to dispenser" else "Disconnected"
                }

                override fun onDeviceFound(deviceName: String, address: String) {
                    bleStatus = "Found $deviceName"
                }

                override fun onPacketReceived(packet: String) {
                    lastBlePacket = packet
                }

                override fun onError(message: String) {
                    bleStatus = message
                }
            }
            bleManager.setListener(bleListener)
            onDispose {
                bleManager.setListener(null)
                bleManager.disconnect()
                toneGenerator.release()
            }
        }

        val lastRotateSentForDoseId = remember { mutableStateOf<String?>(null) }

        // Keep medicine schedules refreshed, ring alarm, and send ROTATE to box when dose is due.
        androidx.compose.runtime.LaunchedEffect(Unit) {
            while (true) {
                val now = LocalDateTime.now()
                appViewModel.refreshAll(now)
                val dueDose = appViewModel.todaySchedules.firstOrNull { schedule ->
                    if (schedule.status != DoseStatus.PENDING) return@firstOrNull false
                    val scheduled = LocalDateTime.of(schedule.scheduledDate, schedule.scheduledTime)
                    !now.isBefore(scheduled) && now.isBefore(scheduled.plusMinutes(5))
                }

                if (dueDose != null && alarmEnabled) {
                    toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 300)
                }

                // Send ROTATE to BLE box when dose is due (once per dose to avoid spamming).
                if (dueDose != null && bleConnected && lastRotateSentForDoseId.value != dueDose.id) {
                    val slot = appViewModel.getDueSlotForRotation(now)
                    if (slot != null) {
                        bleManager.sendLine("ROTATE:$slot")
                        lastRotateSentForDoseId.value = dueDose.id
                    }
                } else if (dueDose == null) {
                    lastRotateSentForDoseId.value = null
                }
                delay(1000)
            }
        }

        // Send SETUP to box when BLE connects so it knows slot count.
        androidx.compose.runtime.LaunchedEffect(bleConnected) {
            if (bleConnected) {
                val n = if (appViewModel.medicines.isNotEmpty()) {
                    (appViewModel.medicines.maxOf { it.slotIndex } + 1).coerceAtLeast(1).coerceAtMost(20)
                } else {
                    20
                }
                bleManager.sendLine("SETUP:$n")
                val connectRotateSlot = appViewModel.getDueSlotForRotation(LocalDateTime.now()) ?: 0
                bleManager.sendLine("ROTATE_NOW:$connectRotateSlot")
            }
        }

        // Keep BLE attached automatically while app is open.
        androidx.compose.runtime.LaunchedEffect(bleConnected) {
            while (true) {
                if (!bleConnected && BlePermissionUtils.hasRequiredPermissions(context)) {
                    bleStatus = "Auto-reconnecting..."
                    bleManager.startScanAndConnect()
                }
                delay(12000)
            }
        }

        val openDrawer: () -> Unit = {
            scope.launch {
                if (drawerState.isOpen) drawerState.close() else drawerState.open()
            }
        }
        val goHome: () -> Unit = {
            navController.navigate(Routes.HOME) {
                launchSingleTop = true
                popUpTo(Routes.HOME) { inclusive = true }
            }
            scope.launch { drawerState.close() }
        }

        Surface(color = MaterialTheme.colorScheme.background) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = "Profile",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(Color(0xFFE5EAF6))
                                )
                                Column {
                                    Text("User Profile", style = MaterialTheme.typography.titleMedium)
                                    Text("Patient User", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        NavigationDrawerItem(
                            label = { Text("Home") },
                            selected = currentRoute == Routes.HOME,
                            onClick = goHome
                        )
                        NavigationDrawerItem(
                            label = { Text("Add Medicine") },
                            selected = currentRoute == Routes.ADD_MEDICINE,
                            onClick = {
                                navController.navigate(Routes.ADD_MEDICINE) { launchSingleTop = true }
                                scope.launch { drawerState.close() }
                            }
                        )
                        NavigationDrawerItem(
                            label = { Text("View Schedule") },
                            selected = currentRoute == Routes.MEDICINES,
                            onClick = {
                                navController.navigate(Routes.MEDICINES) { launchSingleTop = true }
                                scope.launch { drawerState.close() }
                            }
                        )
                        NavigationDrawerItem(
                            label = { Text("Vitals") },
                            selected = currentRoute == Routes.VITALS,
                            onClick = {
                                navController.navigate(Routes.VITALS) { launchSingleTop = true }
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(text = "AutoMeds") },
                            navigationIcon = {
                                IconButton(onClick = openDrawer) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Menu")
                                }
                            },
                            actions = {
                                if (currentRoute != Routes.HOME) {
                                    IconButton(onClick = goHome) {
                                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                titleContentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Routes.HOME) {
                            DashboardScreen(
                                viewModel = appViewModel,
                                bleConnected = bleConnected,
                                bleStatus = bleStatus,
                                lastBlePacket = lastBlePacket,
                                alarmEnabled = alarmEnabled,
                                onToggleAlarm = { alarmEnabled = !alarmEnabled },
                                onConnectClick = {
                                    if (BlePermissionUtils.hasRequiredPermissions(context)) {
                                        bleStatus = "Scanning dispenser..."
                                        bleManager.startScanAndConnect()
                                    } else {
                                        permissionLauncher.launch(BlePermissionUtils.requiredPermissions())
                                    }
                                },
                                onDisconnectClick = { bleManager.disconnect() },
                                onBuzzerOnClick = {
                                    val ok = bleManager.sendLine("ON")
                                    if (!ok) bleStatus = "Write failed (connect first)"
                                },
                                onBuzzerOffClick = {
                                    val ok = bleManager.sendLine("OFF")
                                    if (!ok) bleStatus = "Write failed (connect first)"
                                },
                                onNavigateToAddMedicine = { navController.navigate(Routes.ADD_MEDICINE) },
                                onNavigateToMedicines = { navController.navigate(Routes.MEDICINES) },
                                onNavigateToVitals = { navController.navigate(Routes.VITALS) }
                            )
                        }
                        composable(
                            route = Routes.MEDICINE_FORM,
                            arguments = listOf(
                                navArgument("medicineId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val medicineId = entry.arguments?.getString("medicineId")
                            AddMedicineScreen(
                                viewModel = appViewModel,
                                medicineId = medicineId,
                                onMedicineSaved = {
                                    navController.navigate(Routes.MEDICINES) {
                                        popUpTo(Routes.HOME)
                                    }
                                }
                            )
                        }
                        composable(Routes.MEDICINES) {
                            MedicinesScreen(
                                viewModel = appViewModel,
                                onEditMedicine = { id ->
                                    navController.navigate(Routes.medicineForm(id))
                                }
                            )
                        }
                        composable(Routes.VITALS) {
                            VitalsScreen()
                        }
                    }
                }
            }
        }
    }
}

object Routes {
    const val HOME = "home"
    const val MEDICINE_FORM = "medicine_form?medicineId={medicineId}"
    const val ADD_MEDICINE = "medicine_form?medicineId="
    const val MEDICINES = "medicines"
    const val VITALS = "vitals"

    fun medicineForm(id: String): String = "medicine_form?medicineId=$id"
}

@Preview(showBackground = true)
@Composable
fun AppPreview() {
    PILLAUTOMEDApp()
}