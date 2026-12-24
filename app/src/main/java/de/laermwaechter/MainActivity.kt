package de.laermwaechter

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.laermwaechter.core.Settings
import de.laermwaechter.core.SettingsStore
import de.laermwaechter.ui.AppTheme
import de.laermwaechter.ui.MainScreen
import de.laermwaechter.ui.SystemStatus
import de.laermwaechter.ui.UpdateActions
import de.laermwaechter.ui.UpdateStatus

class MainActivity : ComponentActivity() {

    private lateinit var store: SettingsStore
    private var settings by mutableStateOf(Settings())
    private var status by mutableStateOf(SystemStatus())
    private var micDenied by mutableStateOf(false)
    private var update by mutableStateOf(UpdateStatus())
    private var updateUrl: String? = null
    private lateinit var updater: Updater

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasMicPermission()) {
                MonitorService.start(this)
            } else {
                micDenied = true
            }
            refreshStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = SettingsStore(this)
        settings = store.load()
        Notifications.createChannels(this)
        updater = Updater(this, ::onUpdateStatus)
        updater.logCrashes()
        updater.register()
        update = UpdateStatus(version = updater.version(), hasLog = updater.readLog().isNotEmpty())

        setContent {
            val snapshot by MonitorState.snapshot.collectAsState()
            AppTheme {
                MainScreen(
                    snapshot = snapshot,
                    settings = settings,
                    status = status.copy(micDenied = micDenied),
                    onToggle = { if (snapshot.running) MonitorService.stop(this) else startMonitoring() },
                    onSettingsChange = {
                        settings = it
                        store.save(it)
                    },
                    onOpenAppSettings = ::openAppSettings,
                    onAllowBackground = ::requestBatteryExemption,
                    onAllowExactAlarms = ::requestExactAlarms,
                    update = update,
                    updateActions = UpdateActions(
                        onCheck = { checkUpdate(manual = true) },
                        onInstall = {
                            update = update.copy(busy = true, message = getString(R.string.update_starting))
                            updater.installUpdate(updateUrl)
                        },
                        onBrowser = { openReleases() },
                        onCopyLog = ::copyLog,
                    ),
                )
            }
        }
        handleAutostart(intent)
        checkUpdate(manual = false)
    }

    override fun onDestroy() {
        updater.unregister()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAutostart(intent)
    }

    override fun onStart() {
        super.onStart()
        MonitorState.uiVisible = true
        MonitorService.instance?.wakeUpAndMeasure()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onStop() {
        MonitorState.uiVisible = false
        super.onStop()
    }

    /** Set by the "tap to restart" notification after a reboot. */
    private fun handleAutostart(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_AUTOSTART, false) == true) {
            intent.removeExtra(EXTRA_AUTOSTART)
            if (StartToken.isOurs(this, intent) && !MonitorState.snapshot.value.running) startMonitoring()
        }
    }

    private fun startMonitoring() {
        val missing = buildList {
            if (!hasMicPermission()) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isEmpty()) MonitorService.start(this) else permissionRequest.launch(missing.toTypedArray())
    }

    private fun hasMicPermission() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun refreshStatus() {
        if (hasMicPermission()) micDenied = false
        status = SystemStatus(
            exactAlarmsAllowed = MonitorService.canUseExactAlarms(this),
            batteryOptimized = !getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(packageName),
        )
    }

    /** Asks GitHub for the newest release. Automatic checks stay silent unless there is something new. */
    private fun checkUpdate(manual: Boolean) {
        if (manual) update = update.copy(checking = true, message = getString(R.string.update_checking))
        updater.check { version, url, message ->
            updateUrl = url
            update = update.copy(
                checking = false,
                available = version != null,
                canInstall = url != null,
                message = if (manual || version != null) message else update.message,
            )
        }
    }

    private fun onUpdateStatus(state: String, message: String) {
        update = update.copy(
            message = message,
            busy = state == "progress" || state == "confirm",
            available = update.available && state != "done",
            failed = state == "error",
            hasLog = updater.readLog().isNotEmpty(),
        )
    }

    private fun openReleases() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.RELEASES)))
        } catch (_: Exception) {
            update = update.copy(message = getString(R.string.update_no_browser))
        }
    }

    private fun copyLog() {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), updater.readLog()))
        update = update.copy(message = getString(R.string.update_log_copied))
    }

    private fun openAppSettings() = open(
        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
    )

    // Sideloaded personal tool that has to wake up on time; Play Store rules on this do not apply.
    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() = open(
        Intent(
            SystemSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.fromParts("package", packageName, null),
        ),
    )

    private fun requestExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            open(
                Intent(
                    SystemSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", packageName, null),
                ),
            )
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Some manufacturers leave these settings screens out; fall back to the app's page.
            try {
                startActivity(
                    Intent(
                        SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null),
                    ),
                )
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val EXTRA_AUTOSTART = "autostart"
    }
}
