package ru.shlyahten.cvt

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlin.math.abs
import ru.shlyahten.cvt.data.AppSettings
import ru.shlyahten.cvt.ui.CvtTempFormula
import ru.shlyahten.cvt.ui.MainViewModel
import ru.shlyahten.cvt.ui.PermissionsScreen
import ru.shlyahten.cvt.ui.PermissionsState
import ru.shlyahten.cvt.ui.UiState
import ru.shlyahten.cvt.ui.theme.AutoAmber
import ru.shlyahten.cvt.ui.theme.AutoCyan
import ru.shlyahten.cvt.ui.theme.AutoEmerald
import ru.shlyahten.cvt.ui.theme.AutoRed
import ru.shlyahten.cvt.ui.theme.CVTTheme

private val MANUAL_MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$")
private val OVERLAY_SCALE_PRESETS = listOf(0.75f to "75%", 1.0f to "100%", 1.25f to "125%", 1.5f to "150%")

class MainActivity : ComponentActivity() {
    private lateinit var vm: MainViewModel
    private lateinit var settings: AppSettings

    private val permissionsState = mutableStateOf(PermissionsState())
    private val showPermissionsScreen = mutableStateOf(false)

    private val requestBluetoothPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            updatePermissionsState()
            val btGranted = permissionsState.value.bluetoothGranted
            vm.setHasConnectPermission(btGranted)
            if (btGranted) vm.refreshBondedDevices(this)
        }

    private val requestPostNotificationsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            updatePermissionsState()
        }

    private val requestAllPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            updatePermissionsState()
            val btGranted = permissionsState.value.bluetoothGranted
            vm.setHasConnectPermission(btGranted)
            if (btGranted) vm.refreshBondedDevices(this)
        }

    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                vm.refreshBondedDevices(this)
            }
        }

    private fun requestEnableBluetooth() {
        vm.enableBluetooth(this) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            runCatching {
                enableBluetoothLauncher.launch(enableBtIntent)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings.getInstance(this)
        vm = ViewModelProvider(this)[MainViewModel::class.java]
        vm.initialize(this)

        updatePermissionsState()

        val needsOnboarding = !settings.isOnboardingCompleted() || !permissionsState.value.bluetoothGranted
        showPermissionsScreen.value = needsOnboarding

        enableEdgeToEdge()
        setContent {
            CVTTheme {
                val currentPermState by permissionsState
                val isShowingPerms by showPermissionsScreen

                if (isShowingPerms) {
                    BackHandler(enabled = currentPermState.canProceed && settings.isOnboardingCompleted()) {
                        showPermissionsScreen.value = false
                    }
                    PermissionsScreen(
                        state = currentPermState,
                        onRequestBluetooth = ::requestBluetooth,
                        onRequestNotifications = ::requestNotifications,
                        onRequestOverlay = ::requestOverlay,
                        onRequestAll = ::requestAllNeededPermissions,
                        onContinue = {
                            settings.setOnboardingCompleted(true)
                            showPermissionsScreen.value = false
                            vm.refreshBondedDevices(this@MainActivity)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    MainScreen(
                        modifier = Modifier.fillMaxSize(),
                        requestBtPermission = ::requestBluetooth,
                        requestEnableBluetooth = ::requestEnableBluetooth,
                        requestOverlayPermission = ::requestOverlay,
                        onOpenPermissions = { showPermissionsScreen.value = true },
                        vm = vm
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionsState()
        if (permissionsState.value.bluetoothGranted) {
            val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bluetoothManager?.adapter ?: BluetoothAdapter.getDefaultAdapter()
            if (adapter?.isEnabled == false && settings.isAutoEnableBluetoothEnabled()) {
                requestEnableBluetooth()
            } else {
                vm.refreshBondedDevices(this)
            }
        }
    }

    private fun computePermissionsState(): PermissionsState {
        val btGranted = if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        val notifGranted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val overlayGranted = Settings.canDrawOverlays(this)
        return PermissionsState(
            bluetoothGranted = btGranted,
            notificationsGranted = notifGranted,
            overlayGranted = overlayGranted,
        )
    }

    private fun updatePermissionsState() {
        val state = computePermissionsState()
        permissionsState.value = state
        vm.setHasConnectPermission(state.bluetoothGranted)
    }

    private fun requestBluetooth() {
        if (Build.VERSION.SDK_INT >= 31) {
            requestBluetoothPermissions.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                )
            )
        } else {
            requestBluetoothPermissions.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPostNotificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestOverlay() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        startActivity(intent)
    }

    private fun requestAllNeededPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isNotEmpty()) {
            requestAllPermissionsLauncher.launch(perms.toTypedArray())
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
fun MainScreen(
    modifier: Modifier = Modifier,
    requestBtPermission: () -> Unit = {},
    requestEnableBluetooth: () -> Unit = {},
    requestOverlayPermission: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    vm: MainViewModel = viewModel(),
) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier.background(colors.background),
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.screen_main_top_bar_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        val (badgeColor, badgeText) = when {
                            state.isDemoMode -> AutoCyan to stringResource(R.string.badge_demo_mode)
                            state.isServiceRunning -> AutoEmerald to stringResource(R.string.badge_service_running)
                            else -> colors.onSurfaceVariant to stringResource(R.string.badge_stopped)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.18f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = onOpenPermissions,
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permissions_topbar_button),
                            color = colors.primary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainerLow,
                    titleContentColor = colors.onSurface,
                )
            )
        },
    ) { inner ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .padding(12.dp)
        ) {
            val isLandscape = maxWidth >= 600.dp

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TemperatureDashboardCard(
                            state = state,
                            onConnect = { vm.connect(ctx) },
                            onDisconnect = { vm.disconnect(ctx) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ControlsAndSettingsSection(
                            state = state,
                            vm = vm,
                            requestBtPermission = requestBtPermission,
                            requestEnableBluetooth = requestEnableBluetooth,
                            requestOverlayPermission = requestOverlayPermission
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TemperatureDashboardCard(
                        state = state,
                        onConnect = { vm.connect(ctx) },
                        onDisconnect = { vm.disconnect(ctx) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ControlsAndSettingsSection(
                        state = state,
                        vm = vm,
                        requestBtPermission = requestBtPermission,
                        requestEnableBluetooth = requestEnableBluetooth,
                        requestOverlayPermission = requestOverlayPermission
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TemperatureDashboardCard(
    state: UiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val temp = state.cvtTempC
    val formula = state.cvtTempFormula

    val zoneColor by animateColorAsState(
        targetValue = when {
            temp == null -> colors.onSurfaceVariant
            formula == CvtTempFormula.RawCount -> AutoCyan
            temp < 50.0 -> AutoCyan
            temp in 50.0..89.9 -> AutoEmerald
            temp in 90.0..99.9 -> AutoAmber
            else -> AutoRed
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "zoneColor"
    )

    val zoneLabel = when {
        temp == null -> "—"
        formula == CvtTempFormula.RawCount -> stringResource(R.string.screen_main_zone_raw_data)
        temp < 50.0 -> stringResource(R.string.screen_main_temp_zone_cold)
        temp in 50.0..89.9 -> stringResource(R.string.screen_main_temp_zone_normal)
        temp in 90.0..99.9 -> stringResource(R.string.screen_main_temp_zone_warm)
        else -> stringResource(R.string.screen_main_temp_zone_hot)
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.5.dp, zoneColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.screen_main_cvt_fluid_temp_header),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 1.sp
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(zoneColor.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = zoneLabel,
                        color = zoneColor,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val tempText = when {
                    temp == null -> "--.-"
                    formula == CvtTempFormula.RawCount -> "${temp.toInt()}"
                    else -> String.format(Locale.US, "%.1f", temp)
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tempText,
                        color = zoneColor,
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (formula == CvtTempFormula.RawCount) "cnt" else "°C",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                state.cvtTempCount?.let { count ->
                    Text(
                        text = stringResource(R.string.screen_main_raw_count_display, count),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val targetDotColor = when {
                        state.isDemoMode -> AutoCyan
                        state.isConnected -> AutoEmerald
                        state.isServiceRunning -> AutoAmber
                        else -> colors.onSurfaceVariant
                    }
                    val statusDotColor by animateColorAsState(
                        targetValue = targetDotColor,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "statusDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.status.isBlank() || state.status.equals("Idle", ignoreCase = true)) {
                            stringResource(R.string.status_idle)
                        } else {
                            state.status
                        },
                        color = colors.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${stringResource(R.string.screen_main_conn_latency_label)}: ",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        val latencyText = when {
                            state.connectionLatencyMs != null -> "${state.connectionLatencyMs} ${stringResource(R.string.screen_main_conn_latency_unit)}"
                            state.isDemoMode -> "~12 ${stringResource(R.string.screen_main_conn_latency_unit)}"
                            else -> "—"
                        }
                        val latencyColor = when {
                            state.connectionLatencyMs != null -> {
                                val lat = state.connectionLatencyMs
                                if (lat < 100) AutoEmerald else if (lat < 300) AutoAmber else AutoRed
                            }
                            state.isDemoMode -> AutoCyan
                            else -> colors.onSurfaceVariant
                        }
                        Text(
                            text = latencyText,
                            color = latencyColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${stringResource(R.string.screen_main_conn_errors_label)}: ",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        val errColor = if (state.errorCount > 0) AutoRed else AutoEmerald
                        Text(
                            text = "${state.errorCount}",
                            color = errColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                if (state.errorCount > 0 && !state.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.screen_main_conn_last_error_label, state.lastError),
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!state.isServiceRunning) {
                    Button(
                        onClick = onConnect,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.screen_main_button_start_monitor),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Button(
                        onClick = onDisconnect,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onError,
                        ),
                    ) {
                        Text(
                            text = if (state.isDemoMode) {
                                stringResource(R.string.screen_main_button_stop_demo)
                            } else {
                                stringResource(R.string.screen_main_button_stop_monitor)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = description,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceContainerHighest,
                uncheckedBorderColor = colors.outline,
            )
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ControlsAndSettingsSection(
    state: UiState,
    vm: MainViewModel,
    requestBtPermission: () -> Unit,
    requestEnableBluetooth: () -> Unit,
    requestOverlayPermission: () -> Unit
) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    var isDeviceSectionCollapsed by rememberSaveable { mutableStateOf(state.isConnected) }

    LaunchedEffect(state.isConnected) {
        if (state.isConnected) {
            isDeviceSectionCollapsed = true
        }
    }

    if (!state.isBluetoothEnabled) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.errorContainer.copy(alpha = 0.45f)),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, colors.error)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colors.error)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.screen_main_bt_disabled_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.error,
                    )
                }
                Text(
                    text = stringResource(R.string.screen_main_bt_disabled_desc),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(
                    onClick = requestEnableBluetooth,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(
                        text = if (state.isBluetoothEnabling) {
                            stringResource(R.string.screen_main_button_enabling_bt)
                        } else {
                            stringResource(R.string.screen_main_button_enable_bt)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (Build.VERSION.SDK_INT >= 31 && !state.hasConnectPermission) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer.copy(alpha = 0.4f)),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, colors.tertiary)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.screen_main_permission_message),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = requestBtPermission,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tertiary,
                        contentColor = colors.onTertiary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.screen_main_permission_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    var showManualMacDialog by rememberSaveable { mutableStateOf(false) }
    var manualMacInput by rememberSaveable { mutableStateOf("") }
    var manualNameInput by rememberSaveable { mutableStateOf("") }
    var manualMacError by rememberSaveable { mutableStateOf(false) }

    if (showManualMacDialog) {
        AlertDialog(
            onDismissRequest = {
                showManualMacDialog = false
                manualMacError = false
            },
            title = {
                Text(
                    text = stringResource(R.string.screen_main_dialog_mac_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.screen_main_dialog_mac_desc),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = manualMacInput,
                        onValueChange = {
                            manualMacInput = it.uppercase()
                            manualMacError = false
                        },
                        label = { Text(stringResource(R.string.screen_main_dialog_mac_label)) },
                        placeholder = { Text("00:1D:A5:68:98:8B") },
                        isError = manualMacError,
                        supportingText = if (manualMacError) {
                            { Text(stringResource(R.string.screen_main_dialog_mac_error), color = colors.error) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    )
                    OutlinedTextField(
                        value = manualNameInput,
                        onValueChange = { manualNameInput = it },
                        label = { Text(stringResource(R.string.screen_main_dialog_mac_name_label)) },
                        placeholder = { Text("OBDII") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mac = manualMacInput.trim()
                        if (MANUAL_MAC_REGEX.matches(mac)) {
                            vm.addManualDevice(ctx, mac, manualNameInput.takeIf { it.isNotBlank() })
                            showManualMacDialog = false
                            manualMacError = false
                            manualMacInput = ""
                            manualNameInput = ""
                        } else {
                            manualMacError = true
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.screen_main_dialog_mac_add),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showManualMacDialog = false
                        manualMacError = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.screen_main_dialog_mac_cancel), color = colors.onSurfaceVariant)
                }
            },
            containerColor = colors.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
        )
    }

    // OBD Adapter Selection (Collapsible after connection)
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable { isDeviceSectionCollapsed = !isDeviceSectionCollapsed }
                        .padding(vertical = 4.dp)
                ) {
                    if (state.isConnected) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AutoEmerald)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.screen_main_device_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isDeviceSectionCollapsed) {
                        OutlinedButton(
                            onClick = { vm.refreshBondedDevices(ctx) },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, colors.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.screen_main_button_refresh),
                                color = colors.primary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { isDeviceSectionCollapsed = !isDeviceSectionCollapsed },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        val label = if (isDeviceSectionCollapsed) {
                            if (state.isConnected) stringResource(R.string.screen_main_device_button_change)
                            else stringResource(R.string.screen_main_device_button_expand)
                        } else {
                            stringResource(R.string.screen_main_device_button_hide)
                        }
                        val arrow = if (isDeviceSectionCollapsed) "▼" else "▲"
                        Text(
                            text = "$label $arrow",
                            color = colors.primary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isDeviceSectionCollapsed,
                enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
                exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
            ) {
                val selectedDevice = state.bondedDevices.find { it.address == state.selectedDeviceAddress }
                val customDev = state.customDevices.find { it.first.equals(state.selectedDeviceAddress, ignoreCase = true) }
                val devDefault = stringResource(R.string.device_default_name)
                val devName = selectedDevice?.name ?: customDev?.second ?: devDefault
                val devAddr = selectedDevice?.address ?: state.selectedDeviceAddress ?: ""
                val prefix = if (state.isConnected) {
                    stringResource(R.string.screen_main_device_connected_prefix)
                } else {
                    stringResource(R.string.screen_main_device_selected_prefix)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { isDeviceSectionCollapsed = false },
                    color = colors.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (devAddr.isNotBlank()) "$prefix $devName ($devAddr)" else stringResource(R.string.screen_main_no_paired_devices),
                            color = if (state.isConnected) AutoEmerald else colors.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isDeviceSectionCollapsed,
                enter = expandVertically(spatialSpec) + fadeIn(fadeSpec),
                exit = shrinkVertically(spatialSpec) + fadeOut(fadeSpec),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (state.isScanning) vm.stopDiscovery(ctx) else vm.startDiscovery(ctx)
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, if (state.isScanning) colors.tertiary else colors.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (state.isScanning) colors.tertiaryContainer.copy(alpha = 0.35f) else Color.Transparent
                            )
                        ) {
                            Text(
                                text = if (state.isScanning) {
                                    stringResource(R.string.screen_main_button_scanning)
                                } else {
                                    stringResource(R.string.screen_main_button_scan)
                                },
                                color = if (state.isScanning) colors.tertiary else colors.primary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        OutlinedButton(
                            onClick = { showManualMacDialog = true },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, colors.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.screen_main_button_add_mac),
                                color = colors.primary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    ctx.startActivity(intent)
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, colors.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.screen_main_button_bt_settings),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (state.isScanning) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primary,
                            trackColor = colors.surfaceContainerHighest,
                        )
                    }

                    if (state.bondedDevices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.screen_main_no_paired_devices),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.bondedDevices.forEach { dev ->
                                val selected = dev.address == state.selectedDeviceAddress
                                val customDev = state.customDevices.find { it.first.equals(dev.address, ignoreCase = true) }
                                val devDefault = stringResource(R.string.device_default_name)
                                val displayName = dev.name ?: customDev?.second ?: devDefault
                                val isCustom = customDev != null

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.selectDevice(dev.address) },
                                        shape = MaterialTheme.shapes.small,
                                        label = {
                                            Text(
                                                text = "$displayName (${dev.address})${if (isCustom) " ★" else ""}",
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.primary,
                                            selectedLabelColor = colors.onPrimary,
                                            containerColor = colors.surfaceContainerHigh,
                                            labelColor = colors.onSurface,
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (isCustom) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        TextButton(
                                            onClick = { vm.removeCustomDevice(ctx, dev.address) },
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Text("✕", color = colors.onSurfaceVariant, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.discoveredDevices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.screen_main_discovered_devices_title),
                            color = colors.primary,
                            style = MaterialTheme.typography.titleSmall,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.discoveredDevices.forEach { disc ->
                                val isAlreadySelected = disc.address == state.selectedDeviceAddress
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .background(colors.surfaceContainerHigh)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = disc.name ?: stringResource(R.string.device_unknown_name),
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = "${disc.address}${disc.rssi?.let { " ($it dBm)" } ?: ""}",
                                            color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!disc.isBonded) {
                                            OutlinedButton(
                                                onClick = { vm.pairDevice(ctx, disc.device) },
                                                shapes = ButtonDefaults.shapes(),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.screen_main_pair_device_action),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.primary,
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = { vm.addManualDevice(ctx, disc.address, disc.name) },
                                            shapes = ButtonDefaults.shapes(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isAlreadySelected) AutoEmerald else colors.primary,
                                                contentColor = colors.onPrimary,
                                            ),
                                        ) {
                                            Text(
                                                text = if (isAlreadySelected) "✓" else stringResource(R.string.screen_main_device_select_action),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Formula Selection
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.screen_main_cvt_temp_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.secondary,
                    selectedLabelColor = colors.onSecondary,
                    containerColor = colors.surfaceContainerHigh,
                    labelColor = colors.onSurface,
                )
                FilterChip(
                    selected = state.cvtTempFormula == CvtTempFormula.Temp1,
                    onClick = { vm.setFormula(CvtTempFormula.Temp1) },
                    label = { Text(stringResource(R.string.screen_main_cvt_temp_chip_1)) },
                    shape = CircleShape,
                    colors = chipColors,
                )
                FilterChip(
                    selected = state.cvtTempFormula == CvtTempFormula.Temp2,
                    onClick = { vm.setFormula(CvtTempFormula.Temp2) },
                    label = { Text(stringResource(R.string.screen_main_cvt_temp_chip_2)) },
                    shape = CircleShape,
                    colors = chipColors,
                )
                FilterChip(
                    selected = state.cvtTempFormula == CvtTempFormula.RawCount,
                    onClick = { vm.setFormula(CvtTempFormula.RawCount) },
                    label = { Text(stringResource(R.string.screen_main_cvt_temp_chip_3)) },
                    shape = CircleShape,
                    colors = chipColors,
                )
            }
        }
    }

    // Connection & Speed Optimization
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.screen_main_connection_opt_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )

            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_fast_timing_title),
                description = stringResource(R.string.screen_main_fast_timing_desc),
                checked = state.fastTimingDesired,
                onCheckedChange = vm::setFastTimingDesired,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_cache_atsh_title),
                description = stringResource(R.string.screen_main_cache_atsh_desc),
                checked = state.cacheAtshDesired,
                onCheckedChange = vm::setCacheAtshDesired,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_can_filtering_title),
                description = stringResource(R.string.screen_main_can_filtering_desc),
                checked = state.canFilteringDesired,
                onCheckedChange = vm::setCanFilteringDesired,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_elm_compression_title),
                description = stringResource(R.string.screen_main_elm_compression_desc),
                checked = state.elmCompressionDesired,
                onCheckedChange = vm::setElmCompressionDesired,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_kline_optimization_title),
                description = stringResource(R.string.screen_main_kline_optimization_desc),
                checked = state.klineOptimizationDesired,
                onCheckedChange = vm::setKlineOptimizationDesired,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_kline_long_messages_title),
                description = stringResource(R.string.screen_main_kline_long_messages_desc),
                checked = state.klineLongMessagesDesired,
                onCheckedChange = vm::setKlineLongMessagesDesired,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.screen_main_poll_interval_title),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fastLabel = stringResource(R.string.screen_main_poll_interval_fast)
                    val normalLabel = stringResource(R.string.screen_main_poll_interval_normal)
                    val ecoLabel = stringResource(R.string.screen_main_poll_interval_eco)
                    listOf(500L to fastLabel, 1000L to normalLabel, 2000L to ecoLabel).forEach { (ms, label) ->
                        FilterChip(
                            selected = state.pollIntervalMs == ms,
                            onClick = { vm.setPollIntervalMs(ms) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primary,
                                selectedLabelColor = colors.onPrimary,
                                containerColor = colors.surfaceContainerHigh,
                                labelColor = colors.onSurface,
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    // Floating Widget & Teyes Autostart Settings
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.screen_main_teyes_settings_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )

            val hasOverlayPermission = Settings.canDrawOverlays(ctx)
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_floating_widget_title),
                description = stringResource(R.string.screen_main_floating_widget_label),
                checked = state.floatingOverlayDesired,
                onCheckedChange = { enabled ->
                    if (enabled && !hasOverlayPermission) {
                        requestOverlayPermission()
                    } else {
                        vm.setFloatingOverlayDesired(ctx, enabled)
                    }
                },
            )

            if (state.floatingOverlayDesired && !hasOverlayPermission) {
                OutlinedButton(
                    onClick = requestOverlayPermission,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.tertiary),
                    border = BorderStroke(1.dp, colors.tertiary),
                ) {
                    Text(stringResource(R.string.screen_main_grant_overlay_permission))
                }
            }

            if (state.floatingOverlayDesired) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.screen_main_widget_size_title),
                            color = colors.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${(state.overlayScale * 100).toInt()}%",
                            color = colors.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Slider(
                        value = state.overlayScale,
                        onValueChange = vm::setOverlayScale,
                        valueRange = 0.7f..1.5f,
                        steps = 7,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.primary,
                            activeTrackColor = colors.primary,
                            inactiveTrackColor = colors.surfaceContainerHighest,
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OVERLAY_SCALE_PRESETS.forEach { (sc, label) ->
                            val isSelected = abs(state.overlayScale - sc) < 0.05f
                            FilterChip(
                                selected = isSelected,
                                onClick = { vm.setOverlayScale(sc) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary,
                                    selectedLabelColor = colors.onPrimary,
                                    containerColor = colors.surfaceContainerHigh,
                                    labelColor = colors.onSurface,
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.screen_main_widget_transparency_title),
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.screen_main_widget_transparency_hint),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = "${state.overlayTransparency}%",
                            color = colors.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Slider(
                        value = state.overlayTransparency.toFloat(),
                        onValueChange = { vm.setOverlayTransparency(it.toInt()) },
                        valueRange = 0f..100f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.primary,
                            activeTrackColor = colors.primary,
                            inactiveTrackColor = colors.surfaceContainerHighest,
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val solidLabel = stringResource(R.string.screen_main_widget_transparency_solid)
                        val transparentLabel = stringResource(R.string.screen_main_widget_transparency_transparent)
                        listOf(0 to solidLabel, 25 to "25%", 50 to "50%", 100 to transparentLabel).forEach { (tr, label) ->
                            val isSelected = abs(state.overlayTransparency - tr) <= 5
                            FilterChip(
                                selected = isSelected,
                                onClick = { vm.setOverlayTransparency(tr) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary,
                                    selectedLabelColor = colors.onPrimary,
                                    containerColor = colors.surfaceContainerHigh,
                                    labelColor = colors.onSurface,
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_autostart_title),
                description = stringResource(R.string.screen_main_autostart_label),
                checked = state.autostartDesired,
                onCheckedChange = vm::setAutostartDesired,
                accentColor = colors.secondary,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_keep_alive_title),
                description = stringResource(R.string.screen_main_keep_alive_label),
                checked = state.keepAliveDesired,
                onCheckedChange = vm::setKeepAliveDesired,
                accentColor = colors.secondary,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_persistent_notification_title),
                description = stringResource(R.string.screen_main_persistent_notification_label),
                checked = state.persistentNotificationDesired,
                onCheckedChange = vm::setPersistentNotificationDesired,
                accentColor = colors.secondary,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_autoconnect_title),
                description = stringResource(R.string.screen_main_autoconnect_label),
                checked = state.autoconnectDesired,
                onCheckedChange = vm::setAutoconnectDesired,
                accentColor = colors.secondary,
            )
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_auto_enable_bt_title),
                description = stringResource(R.string.screen_main_auto_enable_bt_label),
                checked = state.autoEnableBluetoothDesired,
                onCheckedChange = vm::setAutoEnableBluetoothDesired,
                accentColor = colors.primary,
            )
        }
    }

    // Widget Demo Mode Card
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, if (state.isDemoMode) colors.primary else colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExpressiveSettingSwitchRow(
                title = stringResource(R.string.screen_main_demo_title),
                description = stringResource(R.string.screen_main_demo_desc),
                checked = state.isDemoMode,
                onCheckedChange = { active ->
                    val hasOverlayPermission = Settings.canDrawOverlays(ctx)
                    if (active) {
                        if (!hasOverlayPermission) {
                            requestOverlayPermission()
                        }
                        vm.startDemoMode(ctx, cycle = true)
                    } else {
                        vm.stopDemoMode(ctx)
                    }
                },
            )

            if (state.isDemoMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.demoCycleActive,
                        onClick = { vm.setDemoCycle(ctx) },
                        label = { Text(stringResource(R.string.screen_main_demo_cycle)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutoCyan,
                            selectedLabelColor = colors.onPrimary,
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurface,
                        )
                    )
                    FilterChip(
                        selected = !state.demoCycleActive && state.demoPresetTemp == 40.0,
                        onClick = { vm.setDemoPresetTemp(ctx, 40.0) },
                        label = { Text(stringResource(R.string.screen_main_demo_preset_cold)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutoCyan,
                            selectedLabelColor = colors.onPrimary,
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurface,
                        )
                    )
                    FilterChip(
                        selected = !state.demoCycleActive && state.demoPresetTemp == 75.0,
                        onClick = { vm.setDemoPresetTemp(ctx, 75.0) },
                        label = { Text(stringResource(R.string.screen_main_demo_preset_normal)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutoEmerald,
                            selectedLabelColor = colors.onSecondary,
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurface,
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !state.demoCycleActive && state.demoPresetTemp == 94.0,
                        onClick = { vm.setDemoPresetTemp(ctx, 94.0) },
                        label = { Text(stringResource(R.string.screen_main_demo_preset_warm)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutoAmber,
                            selectedLabelColor = colors.onTertiary,
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurface,
                        )
                    )
                    FilterChip(
                        selected = !state.demoCycleActive && state.demoPresetTemp == 106.0,
                        onClick = { vm.setDemoPresetTemp(ctx, 106.0) },
                        label = { Text(stringResource(R.string.screen_main_demo_preset_hot)) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutoRed,
                            selectedLabelColor = Color.White,
                            containerColor = colors.surfaceContainerHigh,
                            labelColor = colors.onSurface,
                        )
                    )
                }
            }
        }
    }

    // Oil Degradation (PID 2110)
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.screen_main_oil_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = state.isConnected,
                    onClick = { vm.readOilDegradationOnce(ctx) },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.surfaceContainerHigh,
                        disabledContentColor = colors.onSurfaceVariant,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.screen_main_oil_button_read),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.oilDegradation?.let { "$it degr" }
                                ?: stringResource(R.string.screen_main_oil_no_data),
                            color = colors.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace
                        )
                        if (state.oilDegradation != null) {
                            val diff = state.oilDegradationWeeklyDiff ?: 0L
                            val diffText = if (diff > 0) " (+$diff)" else " ($diff)"
                            val diffColor = if (diff > 50) AutoAmber else AutoEmerald
                            Text(
                                text = diffText,
                                color = diffColor,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    if (state.oilDegradation != null) {
                        Text(
                            text = "${stringResource(R.string.screen_main_oil_weekly_subtitle)} +${state.oilDegradationWeeklyDiff ?: 0}",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    // Diagnostic Log Card
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.screen_main_journal_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val logText = state.logEntries.joinToString("\n")
                            if (logText.isNotEmpty()) {
                                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText(
                                        ctx.getString(R.string.screen_main_journal_clipboard_label),
                                        logText
                                    )
                                )
                            }
                        },
                        enabled = state.logEntries.isNotEmpty(),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.screen_main_journal_button_copy), color = colors.primary)
                    }

                    OutlinedButton(
                        onClick = vm::clearLogPublic,
                        enabled = state.logEntries.isNotEmpty(),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.screen_main_journal_button_clear), color = colors.onSurfaceVariant)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.surfaceContainerLowest)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    items = state.logEntries,
                    key = { index, entry -> "$index:$entry" },
                ) { _, entry ->
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    GitHubFooter()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GitHubFooter(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/shlyahten/CVT/")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    ctx.startActivity(intent)
                } catch (_: Exception) {
                }
            },
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(
                text = stringResource(R.string.screen_main_github_link),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                textDecoration = TextDecoration.Underline
            )
        }
    }
}
