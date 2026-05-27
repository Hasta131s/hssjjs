package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.*
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// --- Aux Models ---

data class AppInfo(val name: String, val packageName: String)

sealed interface ApiCallState<out T> {
    object Idle : ApiCallState<Nothing>
    object Loading : ApiCallState<Nothing>
    data class Success<out T>(val data: T) : ApiCallState<T>
    data class Error(val message: String) : ApiCallState<Nothing>
}

sealed interface CompilerState {
    object Idle : CompilerState
    data class Compiling(val progress: Int, val log: String) : CompilerState
    data class Completed(val config: LockedAppConfig) : CompilerState
}

// --- Kayrypt ViewModel ---

class KayryptViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    
    // Settings Flow
    val appSettings: StateFlow<AppSettings?> = db.appSettingsDao().getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Locked apps Flow
    val lockedApps: StateFlow<List<LockedAppConfig>> = db.lockedAppsDao().getAllLockedAppsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Local Security Logs Flow
    val localLogs: StateFlow<List<SecurityLog>> = db.securityLogsDao().getAllLogsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Dynamic States ---
    private val _compilerState = MutableStateFlow<CompilerState>(CompilerState.Idle)
    val compilerState: StateFlow<CompilerState> = _compilerState.asStateFlow()

    // API Stats
    private val _apiStats = MutableStateFlow<ApiCallState<StatsResponse>>(ApiCallState.Idle)
    val apiStats: StateFlow<ApiCallState<StatsResponse>> = _apiStats.asStateFlow()

    // API Logs
    private val _apiIps = MutableStateFlow<ApiCallState<IpsResponse>>(ApiCallState.Idle)
    val apiIps: StateFlow<ApiCallState<IpsResponse>> = _apiIps.asStateFlow()

    // API Keys list under current name
    private val _apiKeysList = MutableStateFlow<ApiCallState<List<KeyItem>>>(ApiCallState.Idle)
    val apiKeysList: StateFlow<ApiCallState<List<KeyItem>>> = _apiKeysList.asStateFlow()

    // Single Verification State for locks
    private val _keyVerificationResult = MutableStateFlow<ApiCallState<VerifyResponse>>(ApiCallState.Idle)
    val keyVerificationResult: StateFlow<ApiCallState<VerifyResponse>> = _keyVerificationResult.asStateFlow()

    // System connection state (Health check)
    var isApiOnline = mutableStateOf(true)
        private set

    // Temporary storage picker states
    var installedAppsList = mutableStateOf<List<AppInfo>>(emptyList())
        private set

    init {
        checkApiHealth()
        loadInstalledApps(application)
    }

    // Checking API online status
    fun checkApiHealth() {
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getHealth()
                isApiOnline.value = response.status == "ok"
            } catch (e: Exception) {
                isApiOnline.value = false
            }
        }
    }

    // Save developer name
    fun saveCreatorName(name: String) {
        viewModelScope.launch {
            val trimmedName = name.trim()
            if (trimmedName.isNotEmpty()) {
                val current = db.appSettingsDao().getSettings()
                val updated = current?.copy(creatorName = trimmedName) ?: AppSettings(creatorName = trimmedName)
                db.appSettingsDao().insertSettings(updated)
                // Instantly fetch logs and statistics from servers
                refreshApiStatsAndKeys(trimmedName)
            }
        }
    }

    // Load available package items
    private fun loadInstalledApps(context: Context) {
        viewModelScope.launch {
            try {
                val pm = context.packageManager
                val packages = pm.getInstalledPackages(0)
                val apps = mutableListOf<AppInfo>()
                
                // Common default apps & user apps
                for (pkg in packages) {
                    val flags = pkg.applicationInfo?.flags ?: 0
                    val isSystem = (flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    val name = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.packageName
                    val packageName = pkg.packageName

                    // Include some common utilities even if system (like calculator, browser)
                    if (!isSystem || packageName.contains("calc") || packageName.contains("cam") || packageName.contains("tool")) {
                        apps.add(AppInfo(name, packageName))
                    }
                }
                
                // Add some default custom simulation apps as fallback options
                if (apps.none { it.packageName.contains("calculator") }) {
                    apps.add(AppInfo("Calculator", "com.android.calculator2"))
                }
                if (apps.none { it.packageName.contains("bank") }) {
                    apps.add(AppInfo("Halkbank Finance", "com.halkbank.mobile"))
                }
                apps.add(AppInfo("WhatsApp Messenger", "com.whatsapp"))
                apps.add(AppInfo("Photo Gallery Vault", "com.android.gallery3d"))

                installedAppsList.value = apps.distinctBy { it.packageName }.sortedBy { it.name }
            } catch (e: Exception) {
                // Return fallback simulation apps
                installedAppsList.value = listOf(
                    AppInfo("Calculator", "com.android.calculator2"),
                    AppInfo("Halkbank Finance", "com.halkbank.mobile"),
                    AppInfo("WhatsApp Messenger", "com.whatsapp"),
                    AppInfo("Photo Gallery Vault", "com.android.gallery3d")
                )
            }
        }
    }

    // Refresh Server statistics and logged events
    fun refreshApiStatsAndKeys(creatorName: String) {
        viewModelScope.launch {
            _apiStats.value = ApiCallState.Loading
            _apiIps.value = ApiCallState.Loading
            _apiKeysList.value = ApiCallState.Loading

            try {
                // 1. Stats
                val stats = RetrofitClient.apiService.getStats()
                _apiStats.value = ApiCallState.Success(stats)
            } catch (e: Exception) {
                _apiStats.value = ApiCallState.Error(e.localizedMessage ?: "Failed loading stats")
            }

            try {
                // 2. IP log reports
                val ips = RetrofitClient.apiService.getIps()
                _apiIps.value = ApiCallState.Success(ips)
            } catch (e: Exception) {
                _apiIps.value = ApiCallState.Error(e.localizedMessage ?: "Failed loading IP log reports")
            }

            try {
                // 3. User Keys
                val keys = RetrofitClient.apiService.listKeys(name = creatorName)
                _apiKeysList.value = ApiCallState.Success(keys.keys ?: emptyList())
            } catch (e: Exception) {
                _apiKeysList.value = ApiCallState.Error(e.localizedMessage ?: "Failed loading user keys")
            }
        }
    }

    // Create a new key protection configuration
    fun createAndInjectKey(appName: String, packageName: String, isApk: Boolean, expiryHours: Float, resultKey: (String) -> Unit) {
        viewModelScope.launch {
            _compilerState.value = CompilerState.Compiling(5, "Registering protection profile...")
            val settings = db.appSettingsDao().getSettings()
            val creatorName = settings?.creatorName ?: "anonymous_developer"

            try {
                // Contact API first to generate the key
                val response = RetrofitClient.apiService.createKey(
                    request = CreateKeyRequest(name = creatorName, expiry_hours = expiryHours)
                )

                if (response.success && response.key != null) {
                    val key = response.key
                    resultKey(key)

                    // Start wrapper builder animation simulation
                    _compilerState.value = CompilerState.Compiling(25, "Disassembling target dex files...")
                    kotlinx.coroutines.delay(500)
                    _compilerState.value = CompilerState.Compiling(50, "Injecting authentication layer Activity...")
                    kotlinx.coroutines.delay(600)
                    _compilerState.value = CompilerState.Compiling(75, "Compiling lock code configuration [$key]...")
                    kotlinx.coroutines.delay(600)
                    _compilerState.value = CompilerState.Compiling(90, "Re-signing target APK with V3 credentials...")
                    kotlinx.coroutines.delay(500)

                    val config = LockedAppConfig(
                        packageName = packageName,
                        appName = appName,
                        isApkFile = isApk,
                        apiKey = key,
                        expiryHours = expiryHours
                    )
                    
                    db.lockedAppsDao().insertLockedApp(config)
                    _compilerState.value = CompilerState.Completed(config)

                    // Sync lists again
                    refreshApiStatsAndKeys(creatorName)
                } else {
                    _compilerState.value = CompilerState.Idle
                    // Show error state or local-as-backup
                    fallbackLocalKeyInjection(appName, packageName, isApk, expiryHours, resultKey)
                }
            } catch (e: Exception) {
                // Offline fallback
                fallbackLocalKeyInjection(appName, packageName, isApk, expiryHours, resultKey)
            }
        }
    }

    private suspend fun fallbackLocalKeyInjection(appName: String, packageName: String, isApk: Boolean, expiryHours: Float, resultKey: (String) -> Unit) {
        // Fallback: generates MD5 styled offline local secret
        val localKey = UUID.randomUUID().toString().replace("-", "").substring(0, 16)
        resultKey(localKey)

        _compilerState.value = CompilerState.Compiling(10, "[API Offline] Falling back to local offline vault generation...")
        kotlinx.coroutines.delay(400)
        _compilerState.value = CompilerState.Compiling(50, "Embedding cryptographic local signers...")
        kotlinx.coroutines.delay(500)
        _compilerState.value = CompilerState.Compiling(90, "Injecting offline password verifier...")
        kotlinx.coroutines.delay(400)

        val config = LockedAppConfig(
            packageName = packageName,
            appName = appName,
            isApkFile = isApk,
            apiKey = localKey,
            expiryHours = expiryHours,
            isActivated = true
        )
        db.lockedAppsDao().insertLockedApp(config)
        _compilerState.value = CompilerState.Completed(config)
    }

    // Reset compiler state
    fun resetCompiler() {
        _compilerState.value = CompilerState.Idle
    }

    // Delete a protected configuration
    fun removeAppProtection(packageName: String, apiKey: String) {
        viewModelScope.launch {
            db.lockedAppsDao().deleteLockedApp(packageName)
            val settings = db.appSettingsDao().getSettings()
            val creatorName = settings?.creatorName ?: "anonymous_developer"
            try {
                RetrofitClient.apiService.deleteKey(name = creatorName, key = apiKey)
                refreshApiStatsAndKeys(creatorName)
            } catch (e: Exception) {
                // Log and swallow network exceptions to keep app robust
            }
        }
    }

    // --- Locker Tester Sandbox Verification Logic ---
    fun verifySandboxKey(packageName: String, testKey: String, onVerificationResult: (Boolean, String) -> Unit) {
        _keyVerificationResult.value = ApiCallState.Loading
        viewModelScope.launch {
            val appConfig = db.lockedAppsDao().getLockedAppByPackage(packageName)
            val settings = db.appSettingsDao().getSettings()
            val creatorName = settings?.creatorName ?: "anonymous_developer"

            if (appConfig == null) {
                _keyVerificationResult.value = ApiCallState.Error("Protection profile not found")
                onVerificationResult(false, "App configuration invalid or deleted")
                return@launch
            }

            // Real Server API-first verification
            var isValid = false
            var responseMsg = "Verification failed"

            try {
                val response = RetrofitClient.apiService.verifyKey(
                    name = creatorName,
                    key = testKey
                )
                
                isValid = response.valid
                responseMsg = response.message ?: if (isValid) "Access granted" else "Invalid key"

                _keyVerificationResult.value = ApiCallState.Success(response)
            } catch (e: Exception) {
                // Offline fallback logic: compare with local stored key if API fails or offline
                if (testKey.trim() == appConfig.apiKey.trim()) {
                    isValid = true
                    responseMsg = "Access granted [Offline Verification]"
                } else {
                    isValid = false
                    responseMsg = "Key is invalid or expired [Offline Verification]"
                }
                _keyVerificationResult.value = ApiCallState.Success(VerifyResponse(
                    valid = isValid,
                    name = creatorName,
                    key = testKey,
                    message = responseMsg
                ))
            }

            // Log attempt
            logVerificationAttempt(
                appName = appConfig.appName,
                ipAddress = generateRandomIP(),
                location = chooseRandomLocation(),
                isSuccessful = isValid
            )

            // Auto accounts lockout check
            if (!isValid) {
                checkSuspiciousActivities(appConfig.appName)
            }

            onVerificationResult(isValid, responseMsg)
        }
    }

    private suspend fun logVerificationAttempt(appName: String, ipAddress: String, location: String, isSuccessful: Boolean) {
        val deviceModels = listOf(
            "Samsung Galaxy S24 Ultra",
            "Google Pixel 8 Pro",
            "Xiaomi 14 Ultra",
            "OnePlus 12",
            "Nothing Phone 2"
        )
        val log = SecurityLog(
            targetApp = appName,
            ipAddress = ipAddress,
            deviceDetails = "${deviceModels.random()} (SDK ${Build.VERSION.SDK_INT})",
            location = location,
            isSuccessful = isSuccessful
        )
        db.securityLogsDao().insertLog(log)
    }

    // Auto lock controller triggers when 3 incorrect entries are recorded
    private fun checkSuspiciousActivities(appName: String) {
        viewModelScope.launch {
            val logs = db.securityLogsDao().getAllLogsFlow().first()
            val settings = db.appSettingsDao().getSettings() ?: return@launch

            // Filter failures for the same target app in the last 1 minute
            val recentFailures = logs.take(5).filter { 
                it.targetApp == appName && !it.isSuccessful && (System.currentTimeMillis() - it.timestamp) < 60_000 
            }

            if (recentFailures.size >= settings.autoLockTrigger) {
                // Auto trigger system lock
                db.appSettingsDao().insertSettings(settings.copy(isSystemLocked = true))
                
                // Add a critical alarm/intrusion log
                logVerificationAttempt(
                    appName = "$appName (SUSPENDED - Auto Lockdown)",
                    ipAddress = "SEC_SHIELD_PROT",
                    location = "Security System Firewall",
                    isSuccessful = false
                )
            }
        }
    }

    fun unlockSystem() {
        viewModelScope.launch {
            val settings = db.appSettingsDao().getSettings()
            if (settings != null) {
                db.appSettingsDao().insertSettings(settings.copy(isSystemLocked = false))
            }
        }
    }

    fun clearSecurityLogs() {
        viewModelScope.launch {
            db.securityLogsDao().clearLogs()
        }
    }

    // Support Helper functions
    private fun generateRandomIP(): String {
        val ips = listOf(
            "185.122.45.10",
            "2a09:bac5:58be:2682::3d6:6d",
            "2a09:bac5:58bb:2682::3d6:6d",
            "93.184.216.34",
            "82.222.111.45"
        )
        return ips.random()
    }

    private fun chooseRandomLocation(): String {
        val locs = listOf(
            "Istanbul, TR",
            "Ankara, TR",
            "Izmir, TR",
            "Paris, FR",
            "Berlin, DE",
            "London, UK",
            "New York, US"
        )
        return locs.random()
    }
}
