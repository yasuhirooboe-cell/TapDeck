package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nfc.TagReaderManager
import com.example.shizuku.ShizukuManager
import com.example.ui.WalletViewModel
import com.example.ui.components.CardDetailBottomSheet
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.ScanCreateScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.TapDeckTheme

const val ROUTE_WALLET = "wallet"
const val ROUTE_SCAN = "scan"
const val ROUTE_DIAGNOSTICS = "diagnostics"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private lateinit var shizukuManager: ShizukuManager
    private val tagReaderManager = TagReaderManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as TapDeckApplication
        shizukuManager = ShizukuManager(applicationContext)
        shizukuManager.registerListeners()

        setContent {
            var isDarkTheme by rememberSaveable { mutableStateOf(true) }
            val vm: WalletViewModel = viewModel(
                factory = WalletViewModel.Factory(app.repository, shizukuManager)
            )
            TapDeckTheme(darkTheme = isDarkTheme) {
                TapDeckAppRoot(
                    viewModel = vm,
                    activity = this,
                    tagReaderManager = tagReaderManager,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::shizukuManager.isInitialized) {
            shizukuManager.refreshStatus()
        }
    }

    override fun onDestroy() {
        if (::shizukuManager.isInitialized) {
            shizukuManager.unregisterListeners()
        }
        super.onDestroy()
    }
}

@Composable
private fun TapDeckAppRoot(
    viewModel: WalletViewModel,
    activity: ComponentActivity,
    tagReaderManager: TagReaderManager,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_WALLET

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnosticsState.collectAsStateWithLifecycle()
    val apduLogs by viewModel.apduLogs.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Enable foreground NFC reader only while Scan screen is visible & activity is resumed
    DisposableEffect(lifecycleOwner, currentRoute, diagnostics.isNfcEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (currentRoute == ROUTE_SCAN && diagnostics.isNfcEnabled) {
                        tagReaderManager.enableReader(activity) { result ->
                            activity.runOnUiThread {
                                viewModel.onTagScanned(result)
                            }
                        }
                        viewModel.setReaderActive(true)
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    tagReaderManager.disableReader(activity)
                    viewModel.setReaderActive(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (currentRoute == ROUTE_SCAN && diagnostics.isNfcEnabled) {
            tagReaderManager.enableReader(activity) { result ->
                activity.runOnUiThread {
                    viewModel.onTagScanned(result)
                }
            }
            viewModel.setReaderActive(true)
        } else {
            tagReaderManager.disableReader(activity)
            viewModel.setReaderActive(false)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tagReaderManager.disableReader(activity)
            viewModel.setReaderActive(false)
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToastMessage()
        }
    }

    LaunchedEffect(diagnostics.lastActionMessage) {
        val msg = diagnostics.lastActionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val destinations = remember {
        listOf(
            NavDestinationItem(
                route = ROUTE_WALLET,
                labelRes = R.string.nav_wallet,
                selectedIcon = Icons.Filled.CreditCard,
                unselectedIcon = Icons.Outlined.CreditCard,
                testTag = "nav_wallet_tab"
            ),
            NavDestinationItem(
                route = ROUTE_SCAN,
                labelRes = R.string.nav_scan,
                selectedIcon = Icons.Filled.Nfc,
                unselectedIcon = Icons.Outlined.Nfc,
                testTag = "nav_scan_tab"
            ),
            NavDestinationItem(
                route = ROUTE_DIAGNOSTICS,
                labelRes = R.string.nav_shizuku,
                selectedIcon = Icons.Filled.Terminal,
                unselectedIcon = Icons.Outlined.Terminal,
                testTag = "nav_diagnostics_tab"
            )
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (currentRoute == ROUTE_WALLET) {
                        FloatingActionButton(
                            onClick = { navigateToTab(ROUTE_SCAN) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("wallet_add_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.wallet_add_card)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_WALLET,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ROUTE_WALLET) {
                        WalletScreen(
                            uiState = uiState,
                            diagnostics = diagnostics,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            onNavigateToScan = { navigateToTab(ROUTE_SCAN) },
                            onNavigateToDiagnostics = { navigateToTab(ROUTE_DIAGNOSTICS) },
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onFilterSelected = viewModel::updateFilter,
                            onActivateCard = viewModel::activateCard,
                            onDeactivateCard = viewModel::deactivateCurrentCard,
                            onOpenCardDetail = viewModel::openCardDetail
                        )
                    }

                    composable(ROUTE_SCAN) {
                        ScanCreateScreen(
                            diagnostics = diagnostics,
                            scannedTag = uiState.scannedTag,
                            onClearScannedTag = viewModel::clearScannedTag,
                            onSaveScannedCard = viewModel::saveScannedCard,
                            onCreateManualCard = { title, sub, uid, mode, ndefType, payload, aid, resp, color ->
                                viewModel.createManualCard(
                                    title = title,
                                    subtitle = sub,
                                    uidHexInput = uid,
                                    emulationMode = mode,
                                    ndefType = ndefType,
                                    ndefPayload = payload,
                                    customAidHex = aid,
                                    customResponseHex = resp,
                                    colorPreset = color
                                )
                            },
                            onCardCreatedNavigateWallet = { navigateToTab(ROUTE_WALLET) }
                        )
                    }

                    composable(ROUTE_DIAGNOSTICS) {
                        DiagnosticsScreen(
                            diagnostics = diagnostics,
                            apduLogs = apduLogs,
                            onRequestShizukuPermission = { viewModel.shizukuManager.requestShizukuPermission() },
                            onGrantSecureSettings = { viewModel.shizukuManager.grantWriteSecureSettings() },
                            onRefreshDiagnostics = {
                                viewModel.shizukuManager.refreshStatus()
                                viewModel.shizukuManager.refreshPrivilegedDiagnostics()
                            },
                            onClearLogs = viewModel::clearApduLogs
                        )
                    }
                }
            }
        }
    }

    val detailCard = uiState.selectedDetailCard
    if (detailCard != null) {
        CardDetailBottomSheet(
            card = detailCard,
            onDismiss = { viewModel.openCardDetail(null) },
            onSave = viewModel::updateExistingCard,
            onDelete = viewModel::deleteCard,
            onCopyUid = { uid ->
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("NFC UID", uid))
            }
        )
    }
}
