package com.shielddns.adblock

import android.Manifest
import android.app.UiModeManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shielddns.adblock.core.AppLanguage
import com.shielddns.adblock.core.VpnStatus
import com.shielddns.adblock.ui.ShieldViewModel
import com.shielddns.adblock.ui.components.DockItem
import com.shielddns.adblock.ui.components.FloatingPillBottomBar
import com.shielddns.adblock.ui.components.FloatingTvSideDock
import com.shielddns.adblock.ui.screens.AppsScreen
import com.shielddns.adblock.ui.screens.HomeScreen
import com.shielddns.adblock.ui.screens.ListsScreen
import com.shielddns.adblock.ui.screens.LogScreen
import com.shielddns.adblock.ui.screens.SettingsScreen
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.OledBlack
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.ShieldDNSTheme
import com.shielddns.adblock.ui.theme.SurfaceElevated
import com.shielddns.adblock.vpn.ShieldVpnService

private enum class ShieldTab(val labelRes: Int, val icon: ImageVector) {
    HOME(R.string.tab_shield, Icons.Rounded.Shield),
    LOG(R.string.tab_log, Icons.Rounded.History),
    APPS(R.string.tab_apps, Icons.Rounded.Apps),
    LISTS(R.string.tab_filters, Icons.Rounded.Layers),
    SETTINGS(R.string.tab_settings, Icons.Rounded.Settings),
}

class MainActivity : ComponentActivity() {
    private val viewModel: ShieldViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrapContext(newBase))
    }

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            ShieldVpnService.start(this)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShieldDnsApp.from(this).ensureInitialized()

        // Force crisp white status/nav bar icons over pure OLED #000000 canvas
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        maybeRequestNotificationPermission()

        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val isTvDevice = uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val currentLanguage = AppLanguage.fromTag(AppLanguage.getSavedTag(this))

        setContent {
            ShieldDNSTheme {
                ShieldRoot(
                    viewModel = viewModel,
                    isTvDevice = isTvDevice,
                    currentLanguage = currentLanguage,
                    onSelectLanguage = { lang ->
                        AppLanguage.saveTag(this, lang.tag)
                        recreate()
                    },
                    onToggleMain = { handleMainToggle() },
                    onOpenAlwaysOnVpn = { openAlwaysOnVpnSettings() },
                    onOpenPrivateDns = { openPrivateDnsSettings() },
                    onCopyText = { label, text -> copyToClipboard(label, text) },
                    onOpenBatterySettings = { requestBatteryExemption() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPrivateDnsState()
    }

    private fun handleMainToggle() {
        val status = viewModel.vpnStatus.value
        when (status) {
            VpnStatus.ACTIVE, VpnStatus.STARTING -> ShieldVpnService.stop(this)
            VpnStatus.PAUSED -> ShieldVpnService.resume(this)
            VpnStatus.STOPPED, VpnStatus.ERROR -> {
                val prepareIntent = VpnService.prepare(this)
                if (prepareIntent != null) {
                    vpnPermissionLauncher.launch(prepareIntent)
                } else {
                    ShieldVpnService.start(this)
                }
            }
        }
    }

    private fun openAlwaysOnVpnSettings() {
        val opened = tryStartActivity(Intent(Settings.ACTION_VPN_SETTINGS)) ||
            tryStartActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) ||
            tryStartActivity(Intent(Settings.ACTION_SETTINGS))
        if (!opened) {
            Toast.makeText(
                this,
                getString(R.string.toast_open_vpn_hint),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun openPrivateDnsSettings() {
        val opened = tryStartActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) ||
            tryStartActivity(Intent(Settings.ACTION_SETTINGS))
        if (!opened) {
            Toast.makeText(
                this,
                getString(R.string.toast_open_pdns_hint),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        viewModel.showToast(getString(R.string.toast_copied_fmt, label))
    }

    private fun requestBatteryExemption() {
        val opened = tryStartActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) ||
            tryStartActivity(Intent(Settings.ACTION_SETTINGS))
        if (!opened) {
            Toast.makeText(
                this,
                getString(R.string.toast_open_battery_hint),
                Toast.LENGTH_LONG,
            ).show()
        } else {
            Toast.makeText(
                this,
                getString(R.string.toast_battery_select),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun tryStartActivity(intent: Intent): Boolean {
        return try {
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun ShieldRoot(
    viewModel: ShieldViewModel,
    isTvDevice: Boolean,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleMain: () -> Unit,
    onOpenAlwaysOnVpn: () -> Unit,
    onOpenPrivateDns: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    val vpnStatus by viewModel.vpnStatus.collectAsState()
    val statusError by viewModel.statusError.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val stallAlert by viewModel.stallAlert.collectAsState()
    val filterLists by viewModel.filterLists.collectAsState()
    val activeRuleCount by viewModel.activeRuleCount.collectAsState()
    val isUpdatingLists by viewModel.isUpdatingLists.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val privateDnsState by viewModel.privateDnsState.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    var currentTab by remember { mutableStateOf(ShieldTab.HOME) }
    val config = LocalConfiguration.current
    val isWideLayout = isTvDevice || config.screenWidthDp >= 720
    val dockItems = ShieldTab.entries.map { DockItem(stringResource(it.labelRes), it.icon) }

    val screenContent: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod
                .fillMaxSize()
                .background(OledBlack),
        ) {
            when (currentTab) {
                ShieldTab.HOME -> HomeScreen(
                    vpnStatus = vpnStatus,
                    statusError = statusError,
                    settings = settings,
                    stats = stats,
                    stallAlert = stallAlert,
                    activeRuleCount = activeRuleCount,
                    privateDnsState = privateDnsState,
                    isWideLayout = isWideLayout,
                    isTvDevice = isTvDevice,
                    onToggleMain = onToggleMain,
                    onSelectProfile = { viewModel.setBlockingProfile(it) },
                    onAllowStalledDomain = { viewModel.allowStalledDomain(it) },
                    onDismissStallAlert = { viewModel.dismissStallAlert() },
                    onPause5Min = { viewModel.pauseFor5Minutes() },
                    onResume = { viewModel.resumeProtection() },
                    onStop = { viewModel.stopProtection() },
                    onOpenAlwaysOnVpn = onOpenAlwaysOnVpn,
                    onOpenPrivateDns = onOpenPrivateDns,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenApps = { currentTab = ShieldTab.APPS },
                )

                ShieldTab.LOG -> LogScreen(
                    logs = logs,
                    isWideLayout = isWideLayout,
                    onAllowDomain = { viewModel.addAllowDomain(it) },
                    onBlockDomain = { viewModel.addBlockDomain(it) },
                    onClearLogs = { viewModel.clearLogs() },
                )

                ShieldTab.APPS -> AppsScreen(
                    apps = installedApps,
                    isLoading = isLoadingApps,
                    isWideLayout = isWideLayout,
                    loadIcon = { viewModel.getAppIconBitmap(it) },
                    onToggleBypass = { viewModel.toggleAppBypass(it) },
                    onRefresh = { viewModel.loadInstalledApps() },
                )

                ShieldTab.LISTS -> ListsScreen(
                    filterLists = filterLists,
                    settings = settings,
                    activeRuleCount = activeRuleCount,
                    isUpdating = isUpdatingLists,
                    isWideLayout = isWideLayout,
                    onToggleList = { id, en -> viewModel.toggleFilterList(id, en) },
                    onUpdateAll = { viewModel.updateAllFilterLists() },
                    onAddCustomList = { name, url -> viewModel.addCustomFilterList(name, url) },
                    onRemoveCustomList = { viewModel.removeCustomFilterList(it) },
                    onAddAllow = { viewModel.addAllowDomain(it) },
                    onRemoveAllow = { viewModel.removeAllowDomain(it) },
                    onAddBlock = { viewModel.addBlockDomain(it) },
                    onRemoveBlock = { viewModel.removeBlockDomain(it) },
                )

                ShieldTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    privateDnsState = privateDnsState,
                    currentLanguage = currentLanguage,
                    isWideLayout = isWideLayout,
                    onSelectLanguage = onSelectLanguage,
                    onSelectProfile = { viewModel.setBlockingProfile(it) },
                    onSelectResponseMode = { viewModel.setResponseMode(it) },
                    onSelectUpstream = { viewModel.setUpstreamPreset(it) },
                    onSaveCustomUpstream = { viewModel.setCustomUpstream(it) },
                    onToggleAutoStart = { viewModel.setAutoStartOnBoot(it) },
                    onToggleCache = { viewModel.setEnableCache(it) },
                    onToggleAutoUpdate = { viewModel.setAutoUpdateLists(it) },
                    onToggleOttCoreGuard = { viewModel.setProtectOttCore(it) },
                    onToggleAutoBypassOttApps = { viewModel.setAutoBypassOttApps(it) },
                    onToggleShowStallAlerts = { viewModel.setShowStallAlertsOnHome(it) },
                    onToggleNotifCount = { viewModel.setShowNotificationCount(it) },
                    onOpenAlwaysOnVpn = onOpenAlwaysOnVpn,
                    onOpenPrivateDns = onOpenPrivateDns,
                    onCopyText = onCopyText,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onResetStats = { viewModel.resetStats() },
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                FloatingTvSideDock(
                    items = dockItems,
                    selectedIndex = ShieldTab.entries.indexOf(currentTab),
                    onSelect = { currentTab = ShieldTab.entries[it] },
                    modifier = Modifier.fillMaxHeight(),
                )
                screenContent(Modifier.weight(1f))
            }
        } else {
            screenContent(Modifier.fillMaxSize())

            // Subtle pure-black bottom vignette so scrolling cards glide behind the floating dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, OledBlack.copy(alpha = 0.88f), OledBlack)
                        )
                    )
            )

            FloatingPillBottomBar(
                items = dockItems,
                selectedIndex = ShieldTab.entries.indexOf(currentTab),
                onSelect = { currentTab = ShieldTab.entries[it] },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isWideLayout) 28.dp else 92.dp, start = 20.dp, end = 20.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = SurfaceElevated,
                contentColor = PureWhite,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            )
        }
    }
}

@Suppress("unused")
private val unusedHairline = HairlineMedium
