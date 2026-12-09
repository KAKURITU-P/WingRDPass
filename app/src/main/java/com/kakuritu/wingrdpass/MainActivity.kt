package com.kakuritu.wingrdpass

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WingRDPassTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BridgeScreen()
                }
            }
        }
    }
}

data class PairedDevice(
    val name: String,
    val address: String,
)

@Composable
fun BridgeScreen() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(BridgePreferences.NAME, Context.MODE_PRIVATE)
    }

    var mode by remember {
        mutableStateOf(BridgeMode.fromStoredName(preferences.getString(BridgePreferences.KEY_MODE, null)))
    }
    var selectedAddress by remember {
        mutableStateOf(preferences.getString(BridgePreferences.KEY_DEVICE_ADDRESS, "").orEmpty())
    }
    var selectedName by remember {
        mutableStateOf(preferences.getString(BridgePreferences.KEY_DEVICE_NAME, "").orEmpty())
    }
    var devices by remember { mutableStateOf<List<PairedDevice>>(emptyList()) }
    var deviceMenuExpanded by remember { mutableStateOf(false) }
    var serviceRequested by remember { mutableStateOf(false) }

    val bridgeStatus by BridgeStatus.state.collectAsState()
    val statusMessage = if (bridgeStatus == BridgeStatusSnapshot()) {
        stringResource(R.string.status_idle)
    } else {
        bridgeStatus.message
    }

    fun refreshPairedDevices() {
        if (!hasBluetoothPermissions(context)) {
            devices = emptyList()
            return
        }

        devices = readPairedDevices(context)
        if (selectedAddress.isNotBlank()) {
            devices.firstOrNull { it.address == selectedAddress }?.let { savedDevice ->
                selectedName = savedDevice.name
                preferences.edit().putString(BridgePreferences.KEY_DEVICE_NAME, savedDevice.name).apply()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPairedDevices()
    }

    LaunchedEffect(Unit) {
        refreshPairedDevices()
    }

    fun startBridge() {
        val missingPermissions = requiredPermissions().filter { permission ->
            context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            permissionLauncher.launch(missingPermissions.toTypedArray())
            return
        }

        if (mode == BridgeMode.TcpToRfcomm && selectedAddress.isBlank()) {
            BridgeStatus.error(context.getString(R.string.select_device_first))
            return
        }

        val intent = Intent(context, BridgeService::class.java).apply {
            action = BridgeService.ACTION_START
            putExtra(BridgeService.EXTRA_MODE, mode.name)
        }
        context.startForegroundService(intent)
        serviceRequested = true
    }

    fun stopBridge() {
        context.stopService(Intent(context, BridgeService::class.java))
        serviceRequested = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.mode_label), style = MaterialTheme.typography.titleMedium)

                ModeOption(
                    selected = mode == BridgeMode.TcpToRfcomm,
                    label = stringResource(R.string.mode_tcp_to_rfcomm),
                    onClick = {
                        mode = BridgeMode.TcpToRfcomm
                        preferences.edit().putString(BridgePreferences.KEY_MODE, mode.name).apply()
                    },
                )
                ModeOption(
                    selected = mode == BridgeMode.RfcommToTcp,
                    label = stringResource(R.string.mode_rfcomm_to_tcp),
                    onClick = {
                        mode = BridgeMode.RfcommToTcp
                        preferences.edit().putString(BridgePreferences.KEY_MODE, mode.name).apply()
                    },
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.device_select), style = MaterialTheme.typography.titleMedium)

                if (!hasBluetoothPermissions(context)) {
                    Text(
                        text = stringResource(R.string.device_no_permission),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(
                        onClick = {
                            permissionLauncher.launch(requiredPermissions())
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.permission_request))
                    }
                }

                Button(
                    onClick = { deviceMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (selectedName.isNotBlank() || selectedAddress.isNotBlank()) {
                            listOf(selectedName, selectedAddress)
                                .filter { it.isNotBlank() }
                                .joinToString("\n")
                        } else {
                            stringResource(R.string.device_select)
                        },
                    )
                }

                DropdownMenu(
                    expanded = deviceMenuExpanded,
                    onDismissRequest = { deviceMenuExpanded = false },
                ) {
                    if (devices.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.device_none)) },
                            onClick = { deviceMenuExpanded = false },
                            enabled = false,
                        )
                    } else {
                        devices.forEach { device ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        listOf(device.name, device.address)
                                            .filter { it.isNotBlank() }
                                            .joinToString("\n"),
                                    )
                                },
                                onClick = {
                                    selectedAddress = device.address
                                    selectedName = device.name
                                    preferences.edit()
                                        .putString(BridgePreferences.KEY_DEVICE_ADDRESS, device.address)
                                        .putString(BridgePreferences.KEY_DEVICE_NAME, device.name)
                                        .apply()
                                    deviceMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { refreshPairedDevices() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.device_refresh))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { startBridge() },
                enabled = !serviceRequested,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.start))
            }
            OutlinedButton(
                onClick = { stopBridge() },
                enabled = serviceRequested,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.stop))
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.status_heading), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${bridgeStatus.state}: $statusMessage",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "127.0.0.1:3390 · SPP ${BridgeConfig.SPP_UUID}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ModeOption(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

private fun readPairedDevices(context: Context): List<PairedDevice> {
    if (!hasBluetoothPermissions(context)) return emptyList()
    val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    val adapter = bluetoothManager?.adapter ?: return emptyList()

    return try {
        adapter.bondedDevices.orEmpty().map { device ->
            val name = try {
                device.name.orEmpty()
            } catch (_: SecurityException) {
                ""
            }
            PairedDevice(
                name = name.ifBlank { device.address },
                address = device.address,
            )
        }.sortedBy { it.name.lowercase() }
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: Exception) {
        emptyList()
    }
}

fun hasBluetoothPermissions(context: Context): Boolean {
    return requiredBluetoothPermissions().all { permission ->
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }
}

fun requiredPermissions(): Array<String> {
    val permissions = requiredBluetoothPermissions().toMutableList()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissions += Manifest.permission.POST_NOTIFICATIONS
    }
    return permissions.distinct().toTypedArray()
}

private fun requiredBluetoothPermissions(): List<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
        )
    } else {
        emptyList()
    }
}

@Composable
fun WingRDPassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
