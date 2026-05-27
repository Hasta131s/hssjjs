package com.example.ui

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.ApiCallState
import com.example.viewmodel.CompilerState
import com.example.api.KeyItem
import com.example.api.StatsResponse
import com.example.api.IpsResponse
import com.example.data.LockedAppConfig
import com.example.data.SecurityLog
import com.example.data.AppSettings
import com.example.viewmodel.AppInfo
import com.example.viewmodel.KayryptViewModel
import java.text.SimpleDateFormat
import java.util.*

// --- Palette Colors corresponding to Sophisticated Dark Theme ---
val DarkBg = Color(0xFF1C1B1F)
val DarkSurface = Color(0xFF2B2930)
val DarkSurfaceVariant = Color(0xFF211F26)
val TextLight = Color(0xFFE6E1E5)
val TextMuted = Color(0xFF938F99)
val PrimaryPurple = Color(0xFFD0BCFF)
val DeepPurple = Color(0xFF4F378B)
val LightPurple = Color(0xFF381E72)
val OutlineGrey = Color(0xFF49454F)
val SafeGreen = Color(0xFFB6EEA1)
val AlertRed = Color(0xFFFFB4AB)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KayryptMainScreen(viewModel: KayryptViewModel) {
    val context = LocalContext.current
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val lockedApps by viewModel.lockedApps.collectAsStateWithLifecycle()
    val localLogs by viewModel.localLogs.collectAsStateWithLifecycle()
    val compilerState by viewModel.compilerState.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("home") } // "home", "keys", "reports", "admin"

    // Dialog & Simulation Triggers
    var showAppProtectionSelector by remember { mutableStateOf(false) }
    var selectedAppToProtect by remember { mutableStateOf<AppInfo?>(null) }
    var configuredDurationHours by remember { mutableStateOf("24") }
    
    // APK Picker States
    var selectedApkName by remember { mutableStateOf("") }
    var showApkProtectionDialog by remember { mutableStateOf(false) }

    // Sandbox Simulator States
    var appToSimulate by remember { mutableStateOf<LockedAppConfig?>(null) }
    var simulatorInputPasscode by remember { mutableStateOf("") }

    // Manual Key Creation (under Key tab)
    var showKeyCreatorDialog by remember { mutableStateOf(false) }
    var manualExpiryHours by remember { mutableStateOf("48") }

    // Floating overlay alerts
    var triggerVisualAlert by remember { mutableStateOf<String?>(null) }

    // Onboarding UI: Check if Administrator Name is already set
    if (appSettings == null || appSettings?.creatorName?.isEmpty() == true) {
        OnboardingScreen(onSave = { name -> viewModel.saveCreatorName(name) })
        return
    }

    val creatorName = appSettings?.creatorName ?: ""

    // Lockdown Screen Overlay
    if (appSettings?.isSystemLocked == true) {
        SystemLockdownScreen(
            onUnlock = { viewModel.unlockSystem() }
        )
        return
    }

    // Refresh telemetry logs and keys lists when tabs are clicked
    LaunchedEffect(activeTab, creatorName) {
        viewModel.refreshApiStatsAndKeys(creatorName)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DarkBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBg),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            color = PrimaryPurple,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Kayrypt Shield",
                                    tint = LightPurple,
                                    modifier = Modifier.size(20.dp)
                               )
                            }
                        }
                        Column {
                            Text(
                                text = "Kayrypt",
                                color = TextLight,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.SansSerif
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (viewModel.isApiOnline.value) SafeGreen else AlertRed)
                                )
                                Text(
                                    text = if (viewModel.isApiOnline.value) "API ONLINE" else "OFFLINE BACKUP",
                                    color = if (viewModel.isApiOnline.value) SafeGreen.copy(alpha = 0.82f) else AlertRed.copy(alpha = 0.82f),
                                    fontSize = 9.sp,
                                    letterSpacing = 1.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                actions = {
                    // Profile capsule representation
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .background(DarkSurface, shape = RoundedCornerShape(20.dp))
                            .border(1.dp, OutlineGrey, shape = RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(18.dp),
                            color = OutlineGrey,
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = creatorName.take(1).uppercase(Locale.ROOT),
                                    color = TextLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = creatorName,
                            color = TextLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 85.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            // Elegant navigation matching design instructions
            CustomBottomNavigation(
                activeTab = activeTab,
                onTabSelect = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(DarkBg)
        ) {
            // Toast / Visual Alerts popups trigger
            LaunchedEffect(triggerVisualAlert) {
                triggerVisualAlert?.let {
                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                    triggerVisualAlert = null
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "tab_animation"
            ) { targetTab ->
                when (targetTab) {
                    "home" -> HomeScreen(
                        viewModel = viewModel,
                        lockedApps = lockedApps,
                        localLogs = localLogs,
                        onProtectClick = { showAppProtectionSelector = true },
                        onLoadApkClick = {
                            selectedApkName = "finance_secure_wrapper.apk"
                            showApkProtectionDialog = true
                        },
                        onTestApp = { appToSimulate = it },
                        onDeleteApp = { app ->
                            viewModel.removeAppProtection(app.packageName, app.apiKey)
                            triggerVisualAlert = "App guard encryption uninstalled."
                        }
                    )
                    "keys" -> KeysScreen(
                        viewModel = viewModel,
                        creatorName = creatorName,
                        onCreateKeyClick = { showKeyCreatorDialog = true }
                    )
                    "reports" -> ReportsScreen(
                        viewModel = viewModel,
                        localLogs = localLogs
                    )
                    "admin" -> AdminScreen(
                        viewModel = viewModel,
                        creatorName = creatorName,
                        appSettings = appSettings
                    )
                }
            }
        }
    }

    // Modal Dialog: Local App Protector Picker
    if (showAppProtectionSelector) {
        Dialog(
            onDismissRequest = { showAppProtectionSelector = false }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                shape = RoundedCornerShape(28.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "Protect Installed App",
                        color = TextLight,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        text = "Choose an installed device package to wrap with security lock mechanism.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(viewModel.installedAppsList.value) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkSurfaceVariant, shape = RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedAppToProtect = app
                                        showAppProtectionSelector = false
                                        showApkProtectionDialog = true
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    color = PrimaryPurple.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = PrimaryPurple,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.name,
                                        color = TextLight,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = app.packageName,
                                        color = TextMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    TextButton(
                        onClick = { showAppProtectionSelector = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Cancel", color = PrimaryPurple)
                    }
                }
            }
        }
    }

    // Modal Dialogue: Configure Lock Specifications & Trigger Wrapping Progress
    if (showApkProtectionDialog) {
        val targetApp = selectedAppToProtect
        val defaultName = targetApp?.name ?: selectedApkName
        val defaultPack = targetApp?.packageName ?: "com.external.apk"

        Dialog(
            onDismissRequest = { showApkProtectionDialog = false },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Lock Security Integration",
                        color = TextLight,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Text(
                        text = "Inject guards into ${defaultName}",
                        color = TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    // Input Form
                    Text(text = "Expiry Duration (Hours)", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        value = configuredDurationHours,
                        onValueChange = { configuredDurationHours = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryPurple,
                            unfocusedBorderColor = OutlineGrey,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                showApkProtectionDialog = false
                                selectedAppToProtect = null
                            }
                        ) {
                            Text("Cancel", color = AlertRed)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                            onClick = {
                                val duration = configuredDurationHours.toFloatOrNull() ?: 24f
                                showApkProtectionDialog = false
                                viewModel.createAndInjectKey(
                                    appName = defaultName,
                                    packageName = defaultPack,
                                    isApk = targetApp == null,
                                    expiryHours = duration,
                                    resultKey = { key ->
                                        triggerVisualAlert = "Compiled! Guard registered on server. Key to unlock is: $key"
                                    }
                                )
                                selectedAppToProtect = null
                            }
                        ) {
                            Text("Compile & Inject", color = LightPurple)
                        }
                    }
                }
            }
        }
    }

    // Modal Overlay: Builder Sign Assembly Animation
    if (compilerState !is CompilerState.Idle) {
        Dialog(
            onDismissRequest = { },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = DarkSurfaceVariant,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (val state = compilerState) {
                        is CompilerState.Compiling -> {
                            CircularProgressIndicator(color = PrimaryPurple)
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "KayryptGuard Integration",
                                color = TextLight,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.progress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = PrimaryPurple,
                                trackColor = OutlineGrey,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = state.log,
                                color = TextMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is CompilerState.Completed -> {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Compiled Successfully",
                                tint = SafeGreen,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Compilation Complete!",
                                color = TextLight,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Success! Safeguard injected into '${state.config.appName}'. File saved as protected apk shell inside folder.",
                                color = TextMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
                                    border = BorderStroke(1.dp, OutlineGrey),
                                    onClick = { viewModel.resetCompiler() }
                                ) {
                                    Text("Dismiss")
                                }
                                Button(
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                    onClick = {
                                        viewModel.resetCompiler()
                                        triggerVisualAlert = "Sharing setup credentials ready!"
                                    }
                                ) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = LightPurple)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Install", color = LightPurple)
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    // Modal Overlay: SANDBOX LOCK TESTER Overlay Simulator Frame
    if (appToSimulate != null) {
        val app = appToSimulate!!
        val verificationState by viewModel.keyVerificationResult.collectAsStateWithLifecycle()

        Dialog(
            onDismissRequest = {
                appToSimulate = null
                simulatorInputPasscode = ""
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = DarkSurface,
                    border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // System Lock Indicator Top Icon
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(AlertRed.copy(alpha = 0.15f), shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Shield Locked",
                                tint = AlertRed,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "KAYRYPT ACTIVE GUARD",
                            color = AlertRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = app.appName,
                            color = TextLight,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Package: ${app.packageName}",
                            color = TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 20.dp)
                        )

                        Text(
                            text = "This application is guarded with Kayrypt API validation layer. To unblock access, enter your licensing transaction authentication key.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 20.dp)
                        )

                        // Passcode/Verification state
                        OutlinedTextField(
                            value = simulatorInputPasscode,
                            onValueChange = { simulatorInputPasscode = it },
                            placeholder = { Text("License Key (Passcode)", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryPurple,
                                unfocusedBorderColor = OutlineGrey,
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = TextMuted)
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Loader during call
                        if (verificationState is ApiCallState.Loading) {
                            CircularProgressIndicator(color = PrimaryPurple)
                        } else if (verificationState is ApiCallState.Success) {
                            val res = (verificationState as ApiCallState.Success).data
                            Text(
                                text = res.message ?: "",
                                color = if (res.valid) SafeGreen else AlertRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
                                border = BorderStroke(1.dp, OutlineGrey),
                                onClick = {
                                    appToSimulate = null
                                    simulatorInputPasscode = ""
                                }
                            ) {
                                Text("Close Sandbox")
                            }

                            Button(
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                onClick = {
                                    if (simulatorInputPasscode.trim().isNotEmpty()) {
                                        viewModel.verifySandboxKey(
                                            packageName = app.packageName,
                                            testKey = simulatorInputPasscode.trim(),
                                            onVerificationResult = { success, msg ->
                                                if (success) {
                                                    triggerVisualAlert = "Access validated successfully by remote server!"
                                                    appToSimulate = null
                                                    simulatorInputPasscode = ""
                                                } else {
                                                    viewModel.checkApiHealth()
                                                }
                                            }
                                        )
                                    } else {
                                        triggerVisualAlert = "Please type a key first."
                                    }
                                }
                            ) {
                                Text("Authenticate", color = LightPurple)
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog: Manual Key Generator (under Key list tab)
    if (showKeyCreatorDialog) {
        Dialog(
            onDismissRequest = { showKeyCreatorDialog = false }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Generate License Key",
                        color = TextLight,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Text(
                        text = "Directly register a new license on remote portal server endpoints.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Text(text = "Expiry Duration (Hours)", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        value = manualExpiryHours,
                        onValueChange = { manualExpiryHours = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryPurple,
                            unfocusedBorderColor = OutlineGrey,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showKeyCreatorDialog = false }) {
                            Text("Cancel", color = AlertRed)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                            onClick = {
                                val hrs = manualExpiryHours.toFloatOrNull() ?: 24f
                                showKeyCreatorDialog = false
                                viewModel.createAndInjectKey(
                                    appName = "Floating License",
                                    packageName = "floating.auth.${UUID.randomUUID().toString().take(4)}",
                                    isApk = false,
                                    expiryHours = hrs,
                                    resultKey = { key ->
                                        triggerVisualAlert = "Generated and saved on live portal server. Key: $key"
                                    }
                                )
                            }
                        ) {
                            Text("Generate Profile", color = LightPurple)
                        }
                    }
                }
            }
        }
    }
}

// --- Dynamic Subviews / Screens ---

@Composable
fun HomeScreen(
    viewModel: KayryptViewModel,
    lockedApps: List<LockedAppConfig>,
    localLogs: List<SecurityLog>,
    onProtectClick: () -> Unit,
    onLoadApkClick: () -> Unit,
    onTestApp: (LockedAppConfig) -> Unit,
    onDeleteApp: (LockedAppConfig) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        // Dynamic stats card from instructions
        item {
            val totalIntrusions = localLogs.count { !it.isSuccessful }
            
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(DeepPurple, LightPurple)
                            )
                        )
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SYSTEM DASHBOARD",
                            color = PrimaryPurple.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.3.sp
                        )
                        Text(
                            text = "v2.4.0",
                            color = PrimaryPurple.copy(alpha = 0.5f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = lockedApps.size.toString(),
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Light
                            )
                            Text(
                                text = "Encrypted Apps",
                                color = PrimaryPurple.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(50.dp)
                                .background(Color.White.copy(alpha = 0.15f))
                        )
                        Column {
                            Text(
                                text = totalIntrusions.toString(),
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Light
                            )
                            Text(
                                text = "Blocked Intrusions",
                                color = PrimaryPurple.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Grid (2 card elements in a row)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Button 1: Protect Apps
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onProtectClick() },
                    shape = RoundedCornerShape(24.dp),
                    color = DarkSurface,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(LightPurple, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = PrimaryPurple,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Protect Apps",
                            color = TextLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Button 2: Load APK File
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onLoadApkClick() },
                    shape = RoundedCornerShape(24.dp),
                    color = DarkSurface,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(LightPurple, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = PrimaryPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Load APK File",
                            color = TextLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Active Wrapped Configurations Header
        item {
            Text(
                text = "Protected Applications",
                color = TextLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
        }

        if (lockedApps.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = "No Protected Apps", color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Click 'Protect Apps' above to config a custom guard.", color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            items(lockedApps) { app ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = DarkSurface,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                color = TextLight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (app.isApkFile) "External APK File" else "System Package",
                                color = PrimaryPurple,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Key: ${app.apiKey}",
                                color = TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Buttons for test sandbox simulation
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Simulator Test Button
                            IconButton(
                                onClick = { onTestApp(app) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(DeepPurple, shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Test Locked APK",
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Revoke Shield Button
                            IconButton(
                                onClick = { onDeleteApp(app) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(AlertRed.copy(alpha = 0.15f), shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Remove Protection",
                                    tint = AlertRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live intrusion Logs Feed Header
        item {
            Text(
                text = "Live Threat Intrusion Logs",
                color = TextLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
        }

        val incorrectLogs = localLogs.filter { !it.isSuccessful }.take(3)
        if (incorrectLogs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Box(
                        modifier = Modifier.padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No unauthorized logs record yet.",
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                }
            }
        } else {
            items(incorrectLogs) { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, OutlineGrey)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AlertRed)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unauthorized Attempt: ${log.targetApp}",
                                color = TextLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "IP: ${log.ipAddress} | ${log.location}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "Just Now",
                            color = TextMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KeysScreen(viewModel: KayryptViewModel, creatorName: String, onCreateKeyClick: () -> Unit) {
    val apiKeysState by viewModel.apiKeysList.collectAsStateWithLifecycle()
    val apiStatsState by viewModel.apiStats.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Keys Synchronization Portal",
                    color = TextLight,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live developer profile licenses registry.",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            IconButton(
                onClick = { viewModel.refreshApiStatsAndKeys(creatorName) },
                modifier = Modifier
                    .background(DarkSurface, shape = CircleShape)
                    .border(1.dp, OutlineGrey, shape = CircleShape)
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Sync", tint = PrimaryPurple)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Live stats overview subcomponent
        if (apiStatsState is ApiCallState.Success) {
            val stats = (apiStatsState as ApiCallState.Success<StatsResponse>).data
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurfaceVariant,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Total Keys", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(text = stats.total_keys.toString(), color = TextLight, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Active Server", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(text = stats.active_keys.toString(), color = SafeGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Uniques IPs", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(text = stats.unique_ips.toString(), color = PrimaryPurple, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Active Server Licenses",
                color = TextLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp
            )
            Button(
                onClick = onCreateKeyClick,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = LightPurple, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Key", color = LightPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // API Key dynamic display
        when (val state = apiKeysState) {
            is ApiCallState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryPurple)
                }
            }
            is ApiCallState.Error -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AlertRed.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f)),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Failed reaching server database.\nUsing local encrypted configurations instead.\n\nDetails: ${state.message}",
                            color = AlertRed,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is ApiCallState.Success -> {
                val list = state.data
                if (list.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = "No key exists for developer '$creatorName'", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list) { keyItemInfo ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = DarkSurface,
                                border = BorderStroke(1.dp, OutlineGrey)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = keyItemInfo.key,
                                            color = TextLight,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Created: ${keyItemInfo.created_at}",
                                            color = TextMuted,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "Expires: ${keyItemInfo.expires_at}",
                                            color = TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    // Valid tag and Delete
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (keyItemInfo.is_valid) SafeGreen.copy(alpha = 0.15f) else AlertRed.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (keyItemInfo.is_valid) SafeGreen.copy(alpha = 0.4f) else AlertRed.copy(alpha = 0.4f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (keyItemInfo.is_valid) "Active" else "Expired",
                                                color = if (keyItemInfo.is_valid) SafeGreen else AlertRed,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.removeAppProtection(keyItemInfo.key, keyItemInfo.key) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Revoke", tint = AlertRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
fun ReportsScreen(viewModel: KayryptViewModel, localLogs: List<SecurityLog>) {
    val apiIpsState by viewModel.apiIps.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Intrusion Reports",
                    color = TextLight,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tracking login, location configurations and lockout triggers.",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            IconButton(
                onClick = { viewModel.clearSecurityLogs() },
                modifier = Modifier
                    .background(DarkSurface, shape = CircleShape)
                    .border(1.dp, OutlineGrey, shape = CircleShape)
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = "Clear logs", tint = AlertRed)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device telemetry metrics and geographic context
        Text(
            text = "Geographic & Telemetry Feed",
            color = TextLight,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        if (localLogs.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, OutlineGrey)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = "No recorded security events compiled.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(localLogs) { log ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = DarkSurface,
                        border = BorderStroke(1.dp, if (log.isSuccessful) SafeGreen.copy(alpha = 0.3f) else AlertRed.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (log.isSuccessful) SafeGreen else AlertRed)
                                    )
                                    Text(
                                        text = log.targetApp,
                                        color = TextLight,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (log.isSuccessful) SafeGreen.copy(alpha = 0.15f) else AlertRed.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (log.isSuccessful) "Success" else "Blocked",
                                        color = if (log.isSuccessful) SafeGreen else AlertRed,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row {
                                Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = log.deviceDetails, color = TextLight, fontSize = 11.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Row {
                                    Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "IP: ${log.ipAddress}", color = TextLight, fontSize = 11.sp)
                                }
                                Text(
                                    text = "Location: ${log.location}",
                                    color = PrimaryPurple,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminScreen(viewModel: KayryptViewModel, creatorName: String, appSettings: AppSettings?) {
    var updatedName by remember { mutableStateOf(creatorName) }
    var changeSuccess by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "Console Administration",
                color = TextLight,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Configure system properties & override credentials.",
                color = TextMuted,
                fontSize = 11.sp
            )
        }

        // Developer Profile Credentials Form
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, OutlineGrey)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "System Config Name",
                    color = TextLight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "This name regulates keys generated on the server so that your license entries match.",
                    color = TextMuted,
                    fontSize = 11.sp
                )

                OutlinedTextField(
                    value = updatedName,
                    onValueChange = { updatedName = it },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryPurple,
                        unfocusedBorderColor = OutlineGrey,
                        focusedTextColor = TextLight,
                        unfocusedTextColor = TextLight
                    )
                )

                Button(
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    onClick = {
                        if (updatedName.trim().isNotEmpty()) {
                            viewModel.saveCreatorName(updatedName.trim())
                            changeSuccess = true
                        }
                    }
                ) {
                    Text("Update Settings Name", color = LightPurple)
                }

                if (changeSuccess) {
                    Text(text = "Settings saved successfully!", color = SafeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Lockdown System Override Panel
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, OutlineGrey)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Security Auto-Lockdown",
                    color = TextLight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Protects your sandbox tester interface. Auto locks dashboard logs access after reaching 3 consecutive wrong passcodes.",
                    color = TextMuted,
                    fontSize = 11.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Trigger Limit: 3 Failures", color = PrimaryPurple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Status: Monitoring Secure", color = SafeGreen, fontSize = 11.sp)
                    }

                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        onClick = {
                            viewModel.unlockSystem()
                            changeSuccess = true
                        }
                    ) {
                        Text("Reset Firewall Auto-Lock", color = TextLight, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// --- Auxiliary / Scaffold Layout Nodes ---

@Composable
fun CustomBottomNavigation(
    activeTab: String,
    onTabSelect: (String) -> Unit
) {
    // Custom responsive bottom navigation matching exact spec design instructions
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, OutlineGrey)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                icon = Icons.Default.Home,
                label = "Home",
                isActive = activeTab == "home",
                onClick = { onTabSelect("home") }
            )
            BottomNavItem(
                icon = Icons.Default.Lock,
                label = "Keys",
                isActive = activeTab == "keys",
                onClick = { onTabSelect("keys") }
            )
            BottomNavItem(
                icon = Icons.Default.Warning,
                label = "Reports",
                isActive = activeTab == "reports",
                onClick = { onTabSelect("reports") }
            )
            BottomNavItem(
                icon = Icons.Default.Settings,
                label = "Admin",
                isActive = activeTab == "admin",
                onClick = { onTabSelect("admin") }
            )
        }
    }
}

@Composable
fun RowScope.BottomNavItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isActive) DeepPurple else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) PrimaryPurple else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                color = if (isActive) TextLight else TextMuted,
                fontSize = 10.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

// --- ONBOARDING / LOGIN SCREEN ---

@Composable
fun OnboardingScreen(onSave: (String) -> Unit) {
    var adminName by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, OutlineGrey)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(PrimaryPurple.copy(alpha = 0.15f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Welcome to Kayrypt",
                    color = TextLight,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Establish your license credential. Enter an administrator/creator name to synchronize configurations with portals.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = adminName,
                    onValueChange = { adminName = it },
                    placeholder = { Text("Developer/Admin Name", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryPurple,
                        unfocusedBorderColor = OutlineGrey,
                        focusedTextColor = TextLight,
                        unfocusedTextColor = TextLight
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    onClick = {
                        if (adminName.trim().isNotEmpty()) {
                            onSave(adminName.trim())
                        }
                    }
                ) {
                    Text("Initialize Server Config", color = LightPurple, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- LOCKDOWN BLOCK SCREEN ---

@Composable
fun SystemLockdownScreen(onUnlock: () -> Unit) {
    var adminToken by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, AlertRed)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(AlertRed.copy(alpha = 0.15f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = AlertRed,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SECURITY FIREWALL SUSPENSION",
                    color = AlertRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Suspicious intrusion activities or consecutive key verification failures triggered automatic console lockdown. Complete admin validation to authorize override.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = adminToken,
                    onValueChange = { adminToken = it },
                    placeholder = { Text("Enter Master Bypass PIN", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AlertRed,
                        unfocusedBorderColor = OutlineGrey,
                        focusedTextColor = TextLight,
                        unfocusedTextColor = TextLight
                    )
                )

                if (passwordError) {
                    Text(
                        text = "Invalid master credentials token key",
                        color = AlertRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    onClick = {
                        // Bypass master PIN can be 1234 or "admin"
                        if (adminToken.trim() == "1234" || adminToken.trim().lowercase(Locale.ROOT) == "admin") {
                            onUnlock()
                        } else {
                            passwordError = true
                        }
                    }
                ) {
                    Text("Bypass Suspension", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
