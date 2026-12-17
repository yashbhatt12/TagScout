package com.snainfotech.tagscout

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.snainfotech.tagscout.data.auth.AuthRepository
import com.snainfotech.tagscout.data.file.InventoryExcelParser
import com.snainfotech.tagscout.data.file.OrderPickingExcelParser
import com.snainfotech.tagscout.data.file.QuickScanExcelParser
import com.snainfotech.tagscout.data.manager.ManagerRepository
import com.snainfotech.tagscout.data.shop.ShopRepository
import com.snainfotech.tagscout.data.wms.WarehouseRepository
import com.snainfotech.tagscout.ui.components.AppMenu
import com.snainfotech.tagscout.ui.components.BluetoothPermissionDeniedDialog
import com.snainfotech.tagscout.ui.components.BluetoothPermissionRationaleDialog
import com.snainfotech.tagscout.ui.components.DeviceDisconnectedDialog
import com.snainfotech.tagscout.ui.components.ExitConfirmationDialog
import com.snainfotech.tagscout.ui.components.PreSaveWarningDialog
import com.snainfotech.tagscout.ui.components.SecureScreen
import com.snainfotech.tagscout.ui.screens.about.AboutScreen
import com.snainfotech.tagscout.ui.screens.auth.AuthViewModel
import com.snainfotech.tagscout.ui.screens.auth.AuthViewModelFactory
import com.snainfotech.tagscout.ui.screens.auth.EmailVerificationScreen
import com.snainfotech.tagscout.ui.screens.auth.LoginScreen
import com.snainfotech.tagscout.ui.screens.auth.MfaEnrollScreen
import com.snainfotech.tagscout.ui.screens.auth.MfaVerifyScreen
import com.snainfotech.tagscout.ui.screens.config.DeviceConfigScreen
import com.snainfotech.tagscout.ui.screens.config.DeviceConfigViewModel
import com.snainfotech.tagscout.ui.screens.config.OperationState
import com.snainfotech.tagscout.ui.screens.config.ResetConfirmationDialog
import com.snainfotech.tagscout.ui.screens.config.ResetProgressDialog
import com.snainfotech.tagscout.ui.screens.config.ResetSuccessDialog
import com.snainfotech.tagscout.ui.screens.connect.ConnectDeviceScreen
import com.snainfotech.tagscout.ui.screens.connect.ConnectDeviceViewModel
import com.snainfotech.tagscout.ui.screens.connect.DeleteDeviceConfirmationDialog
import com.snainfotech.tagscout.ui.screens.connect.DeviceLimitReachedDialog
import com.snainfotech.tagscout.ui.screens.home.HomeScreen
import com.snainfotech.tagscout.ui.screens.setup.CompanySetupScreen
import com.snainfotech.tagscout.ui.screens.home.HomeViewModel
import com.snainfotech.tagscout.ui.screens.inventory.InventoryScanScreen
import com.snainfotech.tagscout.ui.screens.inventory.InventoryScanViewModel
import com.snainfotech.tagscout.ui.screens.inventory.InventoryScanViewModelFactory
import com.snainfotech.tagscout.ui.screens.jewellery.JewelleryCheckoutScreen
import com.snainfotech.tagscout.ui.screens.jewellery.JewelleryCheckoutViewModel
import com.snainfotech.tagscout.ui.screens.jewellery.JewelleryCheckoutViewModelFactory
import com.snainfotech.tagscout.ui.screens.jewellery.JewelleryMenuScreen
import com.snainfotech.tagscout.ui.screens.locate.LocateTagScreen
import com.snainfotech.tagscout.ui.screens.locate.LocateTagViewModel
import com.snainfotech.tagscout.ui.screens.locate.LocateTagViewModelFactory
import com.snainfotech.tagscout.ui.screens.manager.ManagerAlertsScreen
import com.snainfotech.tagscout.ui.screens.manager.ManagerAlertsViewModel
import com.snainfotech.tagscout.ui.screens.manager.ManagerAlertsViewModelFactory
import com.snainfotech.tagscout.ui.screens.orderpicking.ClearOrderWarningDialog
import com.snainfotech.tagscout.ui.screens.orderpicking.ConfirmPickDialog
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderFileErrorDialog
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderPickingScreen
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderPickingViewModel
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderPickingViewModelFactory
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderSaveErrorDialog
import com.snainfotech.tagscout.ui.screens.orderpicking.OrderSaveSuccessDialog
import com.snainfotech.tagscout.ui.screens.pickorder.PickOrderScreen
import com.snainfotech.tagscout.ui.screens.pickorder.PickOrderViewModel
import com.snainfotech.tagscout.ui.screens.pickorder.PickOrderViewModelFactory
import com.snainfotech.tagscout.ui.screens.pickorder.generateMockFilename
import com.snainfotech.tagscout.ui.screens.pickorder.generateMockPickOrder
import com.snainfotech.tagscout.ui.screens.quickscan.ClearConfirmationDialog
import com.snainfotech.tagscout.ui.screens.quickscan.CriticalBatteryDialog
import com.snainfotech.tagscout.ui.screens.quickscan.LowBatteryDialog
import com.snainfotech.tagscout.ui.screens.quickscan.QuickScanScreen
import com.snainfotech.tagscout.ui.screens.lookup.ProductLookupScreen
import com.snainfotech.tagscout.ui.screens.lookup.ProductLookupViewModel
import com.snainfotech.tagscout.ui.screens.lookup.ProductLookupViewModelFactory
import com.snainfotech.tagscout.ui.screens.quickscan.QuickScanViewModel
import com.snainfotech.tagscout.ui.screens.quickscan.SaveScanDialog
import com.snainfotech.tagscout.ui.screens.quickscan.TimeWarningDialog
import com.snainfotech.tagscout.ui.screens.shop.CartScreen
import com.snainfotech.tagscout.ui.screens.shop.ProductCatalogScreen
import com.snainfotech.tagscout.ui.screens.shop.ShopViewModel
import com.snainfotech.tagscout.ui.screens.shop.ShopViewModelFactory
import com.snainfotech.tagscout.ui.screens.tagops.KillPhase
import com.snainfotech.tagscout.ui.screens.tagops.KillTagScreen
import com.snainfotech.tagscout.ui.screens.tagops.KillTagViewModel
import com.snainfotech.tagscout.ui.screens.tagops.KillTagViewModelFactory
import com.snainfotech.tagscout.ui.screens.tagops.TagOperationsMenuScreen
import com.snainfotech.tagscout.ui.screens.tagops.WritePhase
import com.snainfotech.tagscout.ui.screens.tagops.WriteTagScreen
import com.snainfotech.tagscout.ui.screens.tagops.WriteTagViewModel
import com.snainfotech.tagscout.ui.screens.tagops.WriteTagViewModelFactory
import com.snainfotech.tagscout.ui.screens.wms.CycleCountScreen
import com.snainfotech.tagscout.ui.screens.wms.CycleCountViewModel
import com.snainfotech.tagscout.ui.screens.wms.CycleCountViewModelFactory
import com.snainfotech.tagscout.ui.screens.wms.InwardScreen
import com.snainfotech.tagscout.ui.screens.wms.InwardViewModel
import com.snainfotech.tagscout.ui.screens.wms.InwardViewModelFactory
import com.snainfotech.tagscout.ui.screens.wms.WarehouseSetupScreen
import com.snainfotech.tagscout.ui.screens.wms.WarehouseSetupViewModel
import com.snainfotech.tagscout.ui.screens.wms.WarehouseSetupViewModelFactory
import com.snainfotech.tagscout.ui.screens.wms.WmsDashboardScreen
import com.snainfotech.tagscout.ui.screens.wms.WmsDashboardViewModel
import com.snainfotech.tagscout.ui.screens.wms.WmsDashboardViewModelFactory
import com.snainfotech.tagscout.ui.screens.wms.WmsMenuScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.snainfotech.tagscout.ui.screens.products.ProductFormScreen
import com.snainfotech.tagscout.ui.screens.products.ProductFormViewModel
import com.snainfotech.tagscout.ui.screens.products.ProductFormViewModelFactory
import com.snainfotech.tagscout.ui.screens.products.ProductListScreen
import com.snainfotech.tagscout.ui.screens.products.ProductListViewModel
import com.snainfotech.tagscout.ui.screens.products.ProductListViewModelFactory
import com.snainfotech.tagscout.ui.screens.products.CatalogLookupsScreen
import com.snainfotech.tagscout.ui.screens.products.CatalogLookupsViewModel
import com.snainfotech.tagscout.ui.screens.products.CatalogLookupsViewModelFactory
import com.snainfotech.tagscout.data.reader.ReaderAvailability
import com.snainfotech.tagscout.sdk.Dr90xState
import com.snainfotech.tagscout.ui.screens.enrollment.EnrollHubScreen
import com.snainfotech.tagscout.ui.screens.enrollment.EnrollPhase
import com.snainfotech.tagscout.ui.screens.enrollment.ReaderMode
import com.snainfotech.tagscout.ui.screens.wms.InwardStep
import com.snainfotech.tagscout.ui.screens.enrollment.UnitEnrollmentScreen
import com.snainfotech.tagscout.ui.screens.enrollment.UnitEnrollmentViewModel
import com.snainfotech.tagscout.ui.screens.enrollment.UnitEnrollmentViewModelFactory
import com.snainfotech.tagscout.ui.screens.units.UnitDetailScreen
import com.snainfotech.tagscout.ui.screens.units.UnitDetailViewModel
import com.snainfotech.tagscout.ui.screens.units.UnitDetailViewModelFactory
import com.snainfotech.tagscout.ui.screens.products.ProductImportScreen
import com.snainfotech.tagscout.ui.screens.products.ProductImportViewModel
import com.snainfotech.tagscout.ui.screens.products.ProductImportViewModelFactory
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


private const val LOW_BATTERY_THRESHOLD = 15
private const val CRITICAL_BATTERY_THRESHOLD = 5

// All possible screen routes (like URLs for each screen)
object Routes {
    const val AUTH_CHECK = "auth_check"
    const val LOGIN = "login"
    const val EMAIL_VERIFICATION = "email_verification"
    const val MFA_ENROLL = "mfa_enroll"
    const val MFA_VERIFY = "mfa_verify"
    const val HOME = "home"
    const val COMPANY_SETUP = "company_setup"
    const val QUICK_SCAN = "quick_scan"
    const val ABOUT = "about"
    const val CONNECT_DEVICE = "connect_device"
    // Battery threshold for showing low battery warning during scan
    const val DEVICE_CONFIG = "device_config"
    const val INVENTORY = "inventory"
    // Future routes (we'll add these later):
    // const val INVENTORY = "inventory"
    const val WRITE_TAG = "write_tag"
    const val KILL_TAG= "kill_tag"
    const val PICK_ORDER = "pick_order"
    const val ORDER_PICKING = "order_picking"
    const val LOCATE_TAG = "locate_tag"
    const val TAG_LOOKUP = "tag_lookup"
    const val SHOP = "shop"
    const val CART = "cart"

    // Warehouse Management System
    const val WMS_MENU = "wms_menu"
    const val WMS_WAREHOUSE_SETUP = "wms_warehouse_setup"
    const val WMS_DASHBOARD = "wms_dashboard"
    const val WMS_CYCLE_COUNT = "wms_cycle_count"
    const val WMS_INWARD = "wms_inward"

    const val TAG_OPERATIONS = "tag_operations"
    const val JEWELLERY_MENU = "jewellery_menu"
    const val JEWELLERY_CHECKOUT = "jewellery_checkout"

    // Manager Alerts (unsold-piece-at-portal notifications)
    const val MANAGER_ALERTS = "manager_alerts"

    // Products — shared by WMS and Retail, owned by neither
    const val PRODUCTS = "products"
    const val PRODUCT_NEW = "product_new"
    const val PRODUCT_EDIT = "product_edit"                 // full route: product_edit/{productId}
    fun productEdit(productId: String) = "$PRODUCT_EDIT/$productId"
    const val PRODUCT_LOOKUPS = "product_lookups"          // categories & brands
    const val PRODUCT_IMPORT = "product_import"            // Excel import          // categories & brands
    // Unit enrollment — shared by WMS and Retail

    const val UNIT_ENROLL = "unit_enroll"
    const val UNIT_DETAIL = "unit_detail"
}

@Composable
fun TagScoutNavGraph(
    navController: NavHostController = rememberNavController(),
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext as TagScoutApplication

    // Create a SHARED HomeViewModel that all screens can read
    val shopViewModel: ShopViewModel = viewModel(
        factory = ShopViewModelFactory(ShopRepository())
    )
    val sharedHomeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModelFactory(app.deviceRepository)
    )

    // Initialize device state ONCE at app startup

    // Closes any screen whose feature is disabled in settings/config.
    FeatureNavGuard(navController)

    NavHost(
        navController = navController,
        startDestination = Routes.AUTH_CHECK,
        modifier = modifier
    ) {
        // ============================================
        // HOME SCREEN
        // ============================================
        // ============================================
        // AUTH SCREENS
        // ============================================

        // Auth check — silent routing based on current Firebase state
        composable(Routes.AUTH_CHECK) {
            val authRepo = remember { AuthRepository() }

            LaunchedEffect(Unit) {
                val destination = when {
                    !authRepo.isLoggedIn -> Routes.LOGIN
                    !authRepo.isEmailVerified -> Routes.EMAIL_VERIFICATION
                    !authRepo.isSessionFresh -> {
                        app.rfidScanner.disconnect()
                        app.deviceRepository.clearAll()
                        authRepo.logout()
                        Routes.LOGIN
                    }
                    else -> Routes.HOME
                }
                navController.navigate(destination) {
                    popUpTo(Routes.AUTH_CHECK) { inclusive = true }
                }
            }
        }

        // Login screen
        composable(Routes.LOGIN) {
            SecureScreen()
            val authRepo = remember { AuthRepository() }
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModelFactory(authRepo)
            )
            val authState by authViewModel.state.collectAsState()
            val activity = LocalContext.current as android.app.Activity

            LaunchedEffect(authState.loginComplete) {
                if (authState.loginComplete) {
                    val dest = if (authRepo.isEmailVerified) Routes.HOME else Routes.EMAIL_VERIFICATION
                    navController.navigate(dest) { popUpTo(Routes.LOGIN) { inclusive = true } }
                }
            }
            LaunchedEffect(authState.mfaEnrollmentRequired) {
                if (authState.mfaEnrollmentRequired) { navController.navigate(Routes.MFA_ENROLL) }
            }
            LaunchedEffect(authState.mfaChallengeRequired) {
                if (authState.mfaChallengeRequired) { navController.navigate(Routes.MFA_VERIFY) }
            }

            LoginScreen(
                state = authState,
                onEmailChange = authViewModel::updateEmail,
                onPasswordChange = authViewModel::updatePassword,
                onLoginClick = { authViewModel.login(activity) },
                onForgotPasswordClick = authViewModel::sendPasswordReset
            )
        }

        // MFA Enrollment (first-time 2FA setup after login)
        composable(Routes.MFA_ENROLL) {
            SecureScreen()
            val authRepo = remember { AuthRepository() }
            val authViewModel: AuthViewModel = viewModel(factory = AuthViewModelFactory(authRepo))
            val authState by authViewModel.state.collectAsState()
            val activity = LocalContext.current as android.app.Activity

            LaunchedEffect(Unit) {
                authRepo.getUserProfile().onSuccess { profile ->
                    if (profile.mobile.isNotBlank()) {
                        val phone = if (profile.mobile.startsWith("+")) profile.mobile else "+91${profile.mobile}"
                        authViewModel.updateMfaPhoneNumber(phone)
                    }
                }
            }
            LaunchedEffect(authState.loginComplete) {
                if (authState.loginComplete) {
                    val dest = if (authRepo.isEmailVerified) Routes.HOME else Routes.EMAIL_VERIFICATION
                    navController.navigate(dest) { popUpTo(Routes.LOGIN) { inclusive = true } }
                }
            }

            MfaEnrollScreen(
                state = authState,
                onPhoneNumberChange = authViewModel::updateMfaPhoneNumber,
                onSmsCodeChange = authViewModel::updateMfaSmsCode,
                onSendCode = { authViewModel.startMfaEnrollment(activity) },
                onVerifyCode = authViewModel::completeMfaEnrollment,
                onSkip = authViewModel::skipMfaEnrollment
            )
        }

        // MFA Verify (SMS code entry during login challenge)
        composable(Routes.MFA_VERIFY) {
            SecureScreen()
            val scope = rememberCoroutineScope()
            val authRepo = remember { AuthRepository() }
            val authViewModel: AuthViewModel = viewModel(factory = AuthViewModelFactory(authRepo))
            val authState by authViewModel.state.collectAsState()

            LaunchedEffect(authState.loginComplete) {
                if (authState.loginComplete) {
                    val dest = if (authRepo.isEmailVerified) Routes.HOME else Routes.EMAIL_VERIFICATION
                    navController.navigate(dest) { popUpTo(Routes.LOGIN) { inclusive = true } }
                }
            }

            MfaVerifyScreen(
                state = authState,
                onSmsCodeChange = authViewModel::updateMfaSmsCode,
                onVerifyCode = authViewModel::completeMfaChallenge,
                onCancel = {
                    app.rfidScanner.disconnect()
                    scope.launch { app.deviceRepository.clearAll() }
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) { popUpTo(Routes.MFA_VERIFY) { inclusive = true } }
                }
            )
        }

        // Email verification screen
        composable(Routes.EMAIL_VERIFICATION) {
            SecureScreen()
            val scope = rememberCoroutineScope()
            val authRepo = remember { AuthRepository() }
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModelFactory(authRepo)
            )
            val authState by authViewModel.state.collectAsState()
            val userEmail = authRepo.currentUser?.email ?: ""

            // Navigate to Home when verified
            LaunchedEffect(authState.emailVerified) {
                if (authState.emailVerified) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.EMAIL_VERIFICATION) { inclusive = true }
                    }
                }
            }

            EmailVerificationScreen(
                state = authState,
                email = userEmail,
                onCheckVerified = authViewModel::checkEmailVerified,
                onResendEmail = authViewModel::resendVerificationEmail,
                onLogout = {
                    app.rfidScanner.disconnect()
                    scope.launch { app.deviceRepository.clearAll() }
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.EMAIL_VERIFICATION) { inclusive = true }
                    }
                }
            )
        }

        // ============================================
        // MAIN APP SCREENS (require auth)
        // ============================================

        composable(Routes.HOME) {
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            val scope = rememberCoroutineScope()
            var menuExpanded by rememberSaveable { mutableStateOf(false) }
            var showExitDialog by rememberSaveable { mutableStateOf(false) }
            val context = LocalContext.current
            val activity = context as? android.app.Activity

            // Fetch logged-in user's profile for the menu header
            val authRepo = remember { AuthRepository() }
            var userName by rememberSaveable { mutableStateOf("") }
            var userEmail by rememberSaveable { mutableStateOf(authRepo.currentUser?.email ?: "") }


            LaunchedEffect(Unit) {
                authRepo.getUserProfile().onSuccess { profile ->
                    userName = profile.name
                    userEmail = profile.email
                }
            }

            // The dashboard figures: fetched the first time Home appears after
            // sign-in, then only when the person taps Refresh.
            val dashboardState by sharedHomeViewModel.dashboard.collectAsState()
            LaunchedEffect(Unit) { sharedHomeViewModel.loadDashboard() }

            Box {
                HomeScreen(
                    deviceState = deviceState,
                    dashboard = dashboardState,
                    onRefreshDashboard = { sharedHomeViewModel.loadDashboard(force = true) },
                    onMenuClick = { menuExpanded = true },
                    onConnectDeviceClick = { navController.navigate(Routes.CONNECT_DEVICE) },
                    onQuickScanClick = { navController.navigate(Routes.QUICK_SCAN) },
                    onInventoryClick = { navController.navigate(Routes.INVENTORY) },
                    onPickOrderClick = { navController.navigate(Routes.PICK_ORDER) },
                    onOrderPickingClick = { navController.navigate(Routes.ORDER_PICKING) },
                    onWriteTagClick = { navController.navigate(Routes.WRITE_TAG) },
                    onKillTagClick = { navController.navigate(Routes.KILL_TAG) },
                    onLocateTagClick = { navController.navigate(Routes.LOCATE_TAG) },
                    onShopClick = { navController.navigate(Routes.SHOP) },
                    onWmsClick = { navController.navigate(Routes.WMS_MENU) },
                    onRetailClick = { navController.navigate(Routes.JEWELLERY_MENU) },
                    onCompanySetupClick = { navController.navigate(Routes.COMPANY_SETUP) },
                    onDeviceConfigClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                    onTagOperationsClick = { navController.navigate(Routes.TAG_OPERATIONS) },
                    onDashboardClick = { navController.navigate(Routes.WMS_DASHBOARD) }
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 50.dp, end = 10.dp)
                ) {
                    AppMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        userName = userName,
                        userEmail = userEmail,
                        onAboutClick = { navController.navigate(Routes.ABOUT) },
                        onLogoutClick = {
                            // The scanner lives on the Application, so without this
                            // the sled stays connected into the next login.
                            app.rfidScanner.disconnect()
                            scope.launch { app.deviceRepository.clearAll() }
                            AuthRepository().logout()
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onExitClick = { showExitDialog = true }
                    )
                }
            }

            if (showExitDialog) {
                ExitConfirmationDialog(
                    onDismiss = { showExitDialog = false },
                    onConfirm = {
                        showExitDialog = false
                        activity?.finish()
                    }
                )
            }
        }

        // ============================================
        // QUICK SCAN SCREEN
        // ============================================
        composable(Routes.QUICK_SCAN) {

            val quickScanViewModel: QuickScanViewModel = viewModel(
                factory = QuickScanViewModelFactory(app.quickScanRepository, app.rfidScanner, app.settingsRepository)
            )

            val scanState by quickScanViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            val context = LocalContext.current
            // Block system back button when scanning
            BackHandler(enabled = scanState.isScanning) {
                // Do nothing — user must pause first
            }

            // E7: Watch for device disconnection mid-scan
            LaunchedEffect(deviceState.isConnected) {
                if (!deviceState.isConnected && (scanState.isScanning || scanState.isPaused)) {
                    quickScanViewModel.handleDeviceDisconnected()
                }
            }

            // E8: Watch for low battery during scan (two-tier)
            LaunchedEffect(deviceState.batteryPercent, scanState.isScanning) {
                val battery = deviceState.batteryPercent

                // E16: Check for battery recovery FIRST (works even when paused/not scanning)
                if (deviceState.isConnected) {
                    quickScanViewModel.checkBatteryRecovery(battery)
                }

                // Rest of the checks only fire during active scanning
                if (!scanState.isScanning || !deviceState.isConnected) return@LaunchedEffect

                when {
                    battery in 1..CRITICAL_BATTERY_THRESHOLD -> {
                        quickScanViewModel.handleCriticalBattery()
                    }
                    battery in (CRITICAL_BATTERY_THRESHOLD + 1)..LOW_BATTERY_THRESHOLD &&
                            !scanState.lowBatteryWarningAcknowledged -> {
                        quickScanViewModel.handleLowBattery()
                    }
                }
            }

            var showSaveDialog by rememberSaveable { mutableStateOf(false) }
            var showClearDialog by rememberSaveable { mutableStateOf(false) }
            var showPreSaveWarning by rememberSaveable { mutableStateOf(false) }

            QuickScanScreen(
                state = scanState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO: Show menu */ },
                onDeviceStatusClick = {
                    if (!scanState.isScanning) navController.navigate(Routes.DEVICE_CONFIG)
                },
                onAntennaChange = { quickScanViewModel.setAntennaStrength(it) },
                onPlayPauseClick = {
                    when {
                        scanState.isScanning -> quickScanViewModel.pauseScanning()
                        scanState.isPaused -> quickScanViewModel.resumeScanning()
                        else -> quickScanViewModel.startScanning()
                    }
                },
                onSaveClick = { showPreSaveWarning = true },
                onClearClick = { showClearDialog = true }
            )
            if (showPreSaveWarning) {
                PreSaveWarningDialog(
                    onDismiss = { showPreSaveWarning = false },
                    onContinue = {
                        showPreSaveWarning = false
                        showSaveDialog = true   // Now show the actual save dialog
                    }
                )
            }
            // System file picker — launches on Save confirm. Writes the real
            // .xlsx of detected tags to the user's chosen location, then saves
            // a summary row to the local DB for the Quick Scan history, then
            // clears the in-memory scan. Mirrors the Inventory save flow.
            val quickScanSaveLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )
            ) { uri ->
                if (uri != null) {
                    val displayName = displayFileName(context, uri)
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            QuickScanExcelParser.write(output, scanState.detectedTags)
                        }
                        quickScanViewModel.saveScan(displayName)
                        quickScanViewModel.clearAllData()
                        android.widget.Toast.makeText(
                            context,
                            "Quick Scan saved",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "Could not save the file: ${e.message ?: e.javaClass.simpleName}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }

            if (showSaveDialog) {
                SaveScanDialog(
                    defaultPrefix = "quickscan",
                    onDismiss = { showSaveDialog = false },
                    onSave = { filename, _ ->
                        showSaveDialog = false
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
                            .format(Date())
                        val baseName = filename.ifBlank { "quickscan_$stamp" }
                        val fullName =
                            if (baseName.endsWith(".xlsx")) baseName else "$baseName.xlsx"
                        quickScanSaveLauncher.launch(fullName)
                    }
                )
            }

            if (showClearDialog) {
                ClearConfirmationDialog(
                    onDismiss = { showClearDialog = false },
                    onConfirm = {
                        quickScanViewModel.clearAllData()
                        showClearDialog = false
                    }
                )
            }

            if (scanState.showTimeWarning) {
                TimeWarningDialog(
                    onStopScan = {
                        // Stop means "I'm done" — pause the scan then jump
                        // directly into Save so the user can't accidentally
                        // Resume. If they wanted to continue they'd tap Extend.
                        quickScanViewModel.dismissTimeWarning()
                        quickScanViewModel.pauseScanning()
                        showPreSaveWarning = true
                    },
                    onExtend = { quickScanViewModel.extendTimer() }
                )
            }

            // E7: Device disconnected dialog
            if (scanState.showDeviceDisconnectedDialog) {
                DeviceDisconnectedDialog(
                    onDismiss = { quickScanViewModel.dismissDeviceDisconnectedDialog() }
                )
            }

            // E8: Low battery warning dialog
            if (scanState.showLowBatteryWarning) {
                LowBatteryDialog(
                    batteryPercent = deviceState.batteryPercent,
                    onContinue = { quickScanViewModel.continueScanningDespiteLowBattery() },
                    onStop = { quickScanViewModel.stopScanningDueToLowBattery() }
                )
            }
            // Critical battery dialog
            if (scanState.showCriticalBatteryDialog) {
                CriticalBatteryDialog(
                    batteryPercent = deviceState.batteryPercent,
                    onAcknowledge = { quickScanViewModel.dismissCriticalBatteryDialog() }
                )
            }
        }

        // ============================================
        // ABOUT SCREEN
        // ============================================
        composable(Routes.ABOUT) {
            AboutScreen(
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* No menu on About: AboutScreen passes showMenu = false */ }
            )
        }

        // ============================================
        // CONNECT DEVICE SCREEN
        // ============================================
        composable(Routes.CONNECT_DEVICE) {
            val connectViewModel: ConnectDeviceViewModel = viewModel(
                factory = ConnectDeviceViewModelFactory(app.deviceRepository, app.rfidScanner)
            )

            val connectState by connectViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            val context = LocalContext.current

            // Sync visual state with shared connected device
            LaunchedEffect(deviceState.deviceId, deviceState.isConnected) {
                val connectedId = if (deviceState.isConnected) deviceState.deviceId else null
                connectViewModel.syncWithConnectedDevice(connectedId)
            }

            // Android's permission request launcher
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                val allGranted = permissions.values.all { it }
                if (allGranted) {
                    // Permission granted — start searching!
                    connectViewModel.startSearch()
                } else {
                    // User denied — show denied dialog
                    connectViewModel.showPermissionDenied()
                }
            }

            ConnectDeviceScreen(
                state = connectState,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onSearchClick = {
                    if (PermissionHelper.hasBluetoothPermissions(context)) {
                        connectViewModel.startSearch()
                    } else {
                        connectViewModel.showPermissionRationale()
                    }
                },
                onSearchQueryChange = { connectViewModel.updateSearchQuery(it) },
                onDeviceClick = { device ->
                    // Use ConnectDeviceViewModel's own currentlyConnectedId
                    // (set from the device's BT address, not the fake "SN-"
                    // prefix we used to use). deviceState.serialNumber is now
                    // the real sled serial — a different value entirely.
                    val isAlreadyConnected =
                        deviceState.isConnected &&
                                connectState.currentlyConnectedId == device.id

                    if (isAlreadyConnected) {
                        navController.navigate(Routes.DEVICE_CONFIG)
                    } else {
                        connectViewModel.connectToDevice(device)
                        sharedHomeViewModel.startObservingConnection(app.rfidScanner)
                    }
                },
                onDeviceLongPress = { device ->
                    connectViewModel.showDeleteConfirmation(device)
                }
            )

            // Permission rationale dialog
            if (connectState.showPermissionRationale) {
                BluetoothPermissionRationaleDialog(
                    onDismiss = { connectViewModel.dismissPermissionRationale() },
                    onAllow = {
                        connectViewModel.dismissPermissionRationale()
                        // Actually request the permission from Android
                        permissionLauncher.launch(PermissionHelper.getRequiredBluetoothPermissions())
                    }
                )
            }

            // Permission denied dialog
            if (connectState.showPermissionDeniedDialog) {
                BluetoothPermissionDeniedDialog(
                    onDismiss = { connectViewModel.dismissPermissionDenied() },
                    onOpenSettings = {
                        connectViewModel.dismissPermissionDenied()
                        // Open the app's settings page so user can grant permission manually
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                )
            }
            // Delete device confirmation dialog
            val deviceToDelete = connectState.showDeleteConfirmation
            if (deviceToDelete != null) {
                DeleteDeviceConfirmationDialog(
                    deviceName = deviceToDelete.name,
                    isCurrentlyConnected = deviceToDelete.id == connectState.currentlyConnectedId,
                    onDismiss = { connectViewModel.dismissDeleteConfirmation() },
                    onConfirm = {
                        // If deleting the currently connected device, also disconnect
                        if (deviceToDelete.id == connectState.currentlyConnectedId) {
                            sharedHomeViewModel.stopObservingConnection()
                            connectViewModel.disconnectCurrentDevice()
                            sharedHomeViewModel.updateDeviceStatus(
                                isConnected = false,
                                deviceName = "",
                                serialNumber = "",
                                firmwareVersion = "",
                                batteryPercent = 0,
                                isCharging = false
                            )
                        }
                        connectViewModel.confirmDeleteDevice(deviceToDelete)
                    }
                )
            }

            // Device limit reached dialog
            if (connectState.showLimitReachedDialog) {
                DeviceLimitReachedDialog(
                    onDismiss = { connectViewModel.dismissLimitReachedDialog() }
                )
            }
        }

        // ============================================
        // DEVICE CONFIG SCREEN
        // ============================================
        composable(Routes.DEVICE_CONFIG) {
            val configViewModel: DeviceConfigViewModel = viewModel(
                factory = DeviceConfigViewModelFactory(app.settingsRepository, app.rfidScanner)
            )

            val configState by configViewModel.state.collectAsState()

            // Use the SHARED HomeViewModel from app scope
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            DeviceConfigScreen(
                state = configState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                batteryPercent = deviceState.batteryPercent,
                isConnected = deviceState.isConnected,
                firmwareVersion = deviceState.firmwareVersion,
                onBackClick = { navController.popBackStack() },
                onDisconnectClick = {
                    configViewModel.disconnect()
                    // Return to Home — status strip there will reflect the
                    // disconnect once ConnectionEvent.Disconnected arrives.
                    navController.popBackStack()
                },
                onMenuClick = { /* TODO */ },
                onBuzzerChange = { level -> configViewModel.setBuzzerLevel(level) },
                onSleepTimeoutChange = { timeout -> configViewModel.setSleepTimeout(timeout) },
                onResetClick = { configViewModel.startResetConfirmation() }
            )

            // === Reset dialogs ===
            when (configState.resetState) {
                OperationState.CONFIRMING -> ResetConfirmationDialog(
                    onDismiss = { configViewModel.dismissReset() },
                    onConfirm = { configViewModel.confirmReset() }
                )
                OperationState.IN_PROGRESS -> ResetProgressDialog(progress = configState.resetProgress)
                OperationState.SUCCESS -> ResetSuccessDialog(
                    onDismiss = { configViewModel.dismissReset() }
                )
                else -> { /* IDLE or UP_TO_DATE: nothing for reset */ }
            }

        }
        // Product Lookup — pilot stop-gap: scan a tag, read the customer's own
        // spreadsheet. Nothing here reads or writes TagScout inventory.
        composable(Routes.TAG_LOOKUP) {
            val lookupViewModel: ProductLookupViewModel = viewModel(
                factory = ProductLookupViewModelFactory(
                    app.lookupRepository,
                    app.rfidScanner,
                    app.settingsRepository
                )
            )
            val lookupState by lookupViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            ProductLookupScreen(
                state = lookupState,
                deviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onRetry = { lookupViewModel.retry() },
                onStartScanning = { lookupViewModel.startScanning() },
                onStopScanning = { lookupViewModel.stopScanning() },
                onAntennaChange = { lookupViewModel.setAntennaStrength(it) }
            )
        }

        composable(Routes.INVENTORY) {
            val inventoryViewModel: InventoryScanViewModel = viewModel(
                factory = InventoryScanViewModelFactory(
                    app.inventoryScanRepository,
                    app.rfidScanner,
                    app.settingsRepository
                )
            )

            val inventoryState by inventoryViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            var showSaveDialog by rememberSaveable { mutableStateOf(false) }
            var showPreSaveWarning by rememberSaveable { mutableStateOf(false) }
            val context = LocalContext.current

            // File picker — parses the chosen .xlsx into real inventory items
            val filePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val fileName = displayFileName(context, uri)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            when (val result = InventoryExcelParser.parse(input)) {
                                is InventoryExcelParser.ParseResult.Success ->
                                    inventoryViewModel.loadInventoryFile(result.items, fileName)
                                is InventoryExcelParser.ParseResult.Error ->
                                    android.widget.Toast.makeText(
                                        context, result.message, android.widget.Toast.LENGTH_LONG
                                    ).show()
                            }
                        }
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "Could not read the file: ${e.message ?: e.javaClass.simpleName}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }

            // Save launcher — writes the reconciliation result to a real .xlsx
            val saveFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )
            ) { uri ->
                if (uri != null) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            InventoryExcelParser.write(output, inventoryState.inventoryItems)
                        }
                        inventoryViewModel.saveScan(displayFileName(context, uri))
                        inventoryViewModel.clearAllData()
                        android.widget.Toast.makeText(
                            context, "Inventory saved", android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "Could not save the file: ${e.message ?: e.javaClass.simpleName}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            LaunchedEffect(deviceState.isConnected) {
                if (!deviceState.isConnected && (inventoryState.isScanning || inventoryState.isPaused)) {
                    inventoryViewModel.handleDeviceDisconnected()
                }
            }
            // Block back during scanning
            BackHandler(enabled = inventoryState.isScanning) {
                // Do nothing
            }

            InventoryScanScreen(
                state = inventoryState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                isDeviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onLoadFileClick = {
                    filePickerLauncher.launch(
                        arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    )
                },
                onAntennaChange = { inventoryViewModel.setAntennaStrength(it) },
                onTabSelect = { inventoryViewModel.selectTab(it) },
                onPlayPauseClick = {
                    when {
                        inventoryState.isScanning -> inventoryViewModel.pauseScanning()
                        inventoryState.isPaused -> inventoryViewModel.resumeScanning()
                        else -> inventoryViewModel.startScanning()
                    }
                },
                onSaveClick = { showPreSaveWarning = true },
                onClearClick = { inventoryViewModel.clearAllData() }
            )
            // Device disconnected dialog (E11)

            if (inventoryState.showDeviceDisconnectedDialog) {

                DeviceDisconnectedDialog(

                    onDismiss = { inventoryViewModel.dismissDeviceDisconnectedDialog() }

                )

            }

            // Session time warning at 30s remaining (previously never rendered —

            // the ViewModel set showTimeWarning but nothing displayed it, so

            // inventory scans auto-paused silently with no warning or extend option)

            if (inventoryState.showTimeWarning) {

                TimeWarningDialog(

                    onStopScan = {

                        inventoryViewModel.dismissTimeWarning()

                        inventoryViewModel.pauseScanning()

                    },

                    onExtend = { inventoryViewModel.extendTimer() }

                )

            }
            if (showPreSaveWarning) {
                PreSaveWarningDialog(
                    onDismiss = { showPreSaveWarning = false },
                    onContinue = {
                        showPreSaveWarning = false
                        showSaveDialog = true   // Now show the actual save dialog
                    }
                )
            }
            if (showSaveDialog) {
                SaveScanDialog(
                    defaultPrefix = "inventory",
                    onDismiss = { showSaveDialog = false },
                    onSave = { filename, _ ->
                        showSaveDialog = false
                        // Launch the system save dialog; actual .xlsx write, DB save,
                        // and clear all happen in the saveFileLauncher callback.
                        val name = if (filename.endsWith(".xlsx")) filename else "$filename.xlsx"
                        saveFileLauncher.launch(name)
                    }
                )
            }
        }
        composable(Routes.WRITE_TAG) {
            val writeTagViewModel: WriteTagViewModel = viewModel(
                factory = WriteTagViewModelFactory(
                    app.rfidScanner,
                    app.settingsRepository
                )
            )

            val writeTagState by writeTagViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            // Auto-handle device disconnect (E11)
            LaunchedEffect(deviceState.isConnected) {
                if (!deviceState.isConnected && writeTagState.phase != WritePhase.ENTER_TARGET) {
                    writeTagViewModel.handleDeviceDisconnected()
                }
            }
            // Block back during operations
            BackHandler(
                enabled = writeTagState.phase == WritePhase.SEARCHING ||
                        writeTagState.phase == WritePhase.WRITING
            ) {
                // Do nothing
            }

            WriteTagScreen(
                state = writeTagState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                isDeviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onAntennaChange = { writeTagViewModel.setAntennaStrength(it) },
                onTargetEpcChange = { writeTagViewModel.setTargetEpc(it) },
                onNewEpcChange = { writeTagViewModel.setNewEpc(it) },
                onPasswordChange = { writeTagViewModel.setAccessPassword(it) },
                onFindTag = { writeTagViewModel.findTag() },
                onWriteTag = { writeTagViewModel.writeTag() },
                onRetry = { writeTagViewModel.retrySearch() },
                onStartOver = { writeTagViewModel.startOver() },
                onWriteAnother = { writeTagViewModel.writeAnotherTag() },
                canFindTag = writeTagViewModel.canFindTag(),
                canWriteTag = writeTagViewModel.canWriteTag(),
                isTargetEpcValid = writeTagViewModel.isTargetEpcValid(),
                isNewEpcValid = writeTagViewModel.isNewEpcValid()
            )
            // Device disconnected dialog (E11)
            if (writeTagState.showDeviceDisconnectedDialog) {
                DeviceDisconnectedDialog(
                    onDismiss = { writeTagViewModel.dismissDeviceDisconnectedDialog() },
                    customMessage = "Your RFID reader has disconnected during the write operation."
                )
            }
        }
        composable(Routes.KILL_TAG) {
            val killTagViewModel: KillTagViewModel = viewModel(
                factory = KillTagViewModelFactory(
                    app.rfidScanner,
                    app.settingsRepository
                )
            )

            val killTagState by killTagViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()


            // Auto-handle device disconnect (E11)
            LaunchedEffect(deviceState.isConnected) {
                if (!deviceState.isConnected && killTagState.phase != KillPhase.ENTER_TARGET) {
                    killTagViewModel.handleDeviceDisconnected()
                }
            }
            // Block back during operations
            BackHandler(
                enabled = killTagState.phase == KillPhase.SEARCHING ||
                        killTagState.phase == KillPhase.KILLING
            ) {
                // Do nothing — let operation complete
            }

            KillTagScreen(
                state = killTagState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                isDeviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onAntennaChange = { killTagViewModel.setAntennaStrength(it) },
                onTargetEpcChange = { killTagViewModel.setTargetEpc(it) },
                onPasswordChange = { killTagViewModel.setKillPassword(it) },
                onFindTag = { killTagViewModel.findTag() },
                onKillTag = { killTagViewModel.killTag() },
                onConfirmIrreversibleChange = { killTagViewModel.setConfirmIrreversible(it) },
                onConfirmCorrectTagChange = { killTagViewModel.setConfirmCorrectTag(it) },
                onRetry = { killTagViewModel.retrySearch() },
                onStartOver = { killTagViewModel.startOver() },
                canFindTag = killTagViewModel.canFindTag(),
                canKillTag = killTagViewModel.canKillTag(),
                isTargetEpcValid = killTagViewModel.isTargetEpcValid()
            )
            // Device disconnected dialog (E11)
            if (killTagState.showDeviceDisconnectedDialog) {
                DeviceDisconnectedDialog(
                    onDismiss = { killTagViewModel.dismissDeviceDisconnectedDialog() },
                    customMessage = "Your RFID reader has disconnected. The kill operation was NOT completed — the tag is still active."
                )
            }
        }
        composable(Routes.PICK_ORDER) {
            val pickOrderViewModel: PickOrderViewModel = viewModel(
                factory = PickOrderViewModelFactory(
                    app.rfidScanner,
                    app.settingsRepository
                )
            )

            val pickOrderState by pickOrderViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            // Block back during active picking
            BackHandler(enabled = pickOrderState.isPicking) {
                // Do nothing
            }

            PickOrderScreen(
                state = pickOrderState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                isDeviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onLoadFileClick = {
                    // TEMPORARY: Skip file picker, load mock data
                    val mockItems = generateMockPickOrder()
                    pickOrderViewModel.loadPickOrder(mockItems, generateMockFilename())
                },
                onAntennaChange = { pickOrderViewModel.setAntennaStrength(it) },
                onTabSelect = { pickOrderViewModel.setSelectedTab(it) },
                onStartPicking = { pickOrderViewModel.startPicking() },
                onPausePicking = { pickOrderViewModel.pausePicking() },
                onResumePicking = { pickOrderViewModel.resumePicking() },
                onConfirmPick = { serialNo -> pickOrderViewModel.confirmPick(serialNo) },
                onLocateItem = { epc -> pickOrderViewModel.startLocateMode(epc) },
                onAddUnexpected = { epc -> pickOrderViewModel.addUnexpectedToOrder(epc) },
                onDismissSnackbar = { pickOrderViewModel.dismissWrongEpcSnackbar() },
                onCompleteOrder = { pickOrderViewModel.completeOrder() },
                onCancelOrder = { pickOrderViewModel.cancelOrder() },
                isItemReadyToConfirm = { item -> pickOrderViewModel.isItemReadyToConfirm(item) }
            )
        }
        composable(Routes.ORDER_PICKING) {
            val orderPickingViewModel: OrderPickingViewModel = viewModel(
                factory = OrderPickingViewModelFactory(
                    app.rfidScanner,
                    app.settingsRepository
                )
            )

            val orderState by orderPickingViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            val context = LocalContext.current

            // ============================================
            // FILE UPLOAD (User Story 1)
            // ============================================
            val openFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    orderPickingViewModel.beginFileParse()
                    val fileName = displayFileName(context, uri)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            when (val result = OrderPickingExcelParser.parse(input)) {
                                is OrderPickingExcelParser.ParseResult.Success ->
                                    orderPickingViewModel.onFileParsed(fileName, result.items)
                                is OrderPickingExcelParser.ParseResult.Error ->
                                    orderPickingViewModel.onFileParseFailed(result.message)
                            }
                        } ?: orderPickingViewModel.onFileParseFailed("Could not open the selected file.")
                    } catch (e: Exception) {
                        orderPickingViewModel.onFileParseFailed(
                            "Could not read the file: ${e.message ?: e.javaClass.simpleName}"
                        )
                    }
                }
            }

            // ============================================
            // SAVE RESULT FILE (User Story 5)
            // ============================================
            val saveFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )
            ) { uri ->
                if (uri != null) {
                    orderPickingViewModel.beginSave()
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            OrderPickingExcelParser.write(output, orderState.items)
                            orderPickingViewModel.onSaveSucceeded()
                        } ?: orderPickingViewModel.onSaveFailed("Could not create the output file.")
                    } catch (e: Exception) {
                        orderPickingViewModel.onSaveFailed(
                            "Could not save the file: ${e.message ?: e.javaClass.simpleName}"
                        )
                    }
                }
            }

            LaunchedEffect(deviceState.isConnected) {
                if (!deviceState.isConnected && (orderState.isScanning || orderState.isPaused)) {
                    orderPickingViewModel.handleDeviceDisconnected()
                }
            }

            // Block system back while actively scanning (User Story 4 — pause via the on-screen control instead)
            BackHandler(enabled = orderState.isScanning) {
                // Do nothing
            }

            OrderPickingScreen(
                state = orderState,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                isDeviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onMenuClick = { /* TODO */ },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onUploadFileClick = {
                    openFileLauncher.launch(
                        arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    )
                },
                onAntennaChange = { orderPickingViewModel.setAntennaStrength(it) },
                onPlayPauseClick = {
                    when {
                        orderState.isScanning -> orderPickingViewModel.pauseScanning()
                        orderState.isPaused -> orderPickingViewModel.resumeScanning()
                        else -> orderPickingViewModel.startScanning()
                    }
                },
                onSaveClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                    saveFileLauncher.launch("pick_result_$stamp.xlsx")
                },
                onClearClick = { orderPickingViewModel.requestClear() }
            )

            // Pick confirmation dialog (User Story 3)
            orderState.proximityCandidate?.let { candidate ->
                ConfirmPickDialog(
                    candidate = candidate,
                    onConfirmPick = { orderPickingViewModel.confirmPick() },
                    onNotNow = { orderPickingViewModel.dismissProximityCandidate() }
                )
            }

            // Clear warning dialog (User Story 6)
            if (orderState.showClearWarningDialog) {
                ClearOrderWarningDialog(
                    onDismiss = { orderPickingViewModel.cancelClearRequest() },
                    onConfirmClear = { orderPickingViewModel.confirmClear() }
                )
            }

            // File parse error
            orderState.fileError?.let { message ->
                OrderFileErrorDialog(
                    message = message,
                    onDismiss = { orderPickingViewModel.dismissFileError() }
                )
            }

            // Save error
            orderState.saveError?.let { message ->
                OrderSaveErrorDialog(
                    message = message,
                    onDismiss = { orderPickingViewModel.dismissSaveError() }
                )
            }

            // Save success
            if (orderState.saveCompleted) {
                OrderSaveSuccessDialog(
                    fileName = orderState.fileName,
                    onDismiss = { orderPickingViewModel.acknowledgeSaveCompleted() }
                )
            }

            // Device disconnected dialog
            if (orderState.showDeviceDisconnectedDialog) {
                DeviceDisconnectedDialog(
                    onDismiss = { orderPickingViewModel.dismissDeviceDisconnectedDialog() },
                    customMessage = "Your RFID reader has disconnected. Scanning has been paused."
                )
            }
        }
        // ============================================
        // LOCATE TAG
        // ============================================
        composable(Routes.LOCATE_TAG) {
            val locateViewModel: LocateTagViewModel = viewModel(
                factory = LocateTagViewModelFactory(app.rfidScanner)
            )
            val locateState by locateViewModel.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            LocateTagScreen(
                state = locateState,
                isDeviceConnected = deviceState.isConnected,
                deviceName = deviceState.deviceName,
                serialNumber = deviceState.serialNumber,
                firmwareVersion = deviceState.firmwareVersion,
                batteryPercent = deviceState.batteryPercent,
                onBackClick = { navController.popBackStack() },
                onDeviceStatusClick = { navController.navigate(Routes.DEVICE_CONFIG) },
                onTargetEpcChange = locateViewModel::updateTargetEpc,
                onStartLocate = locateViewModel::startLocating,
                onStopLocate = locateViewModel::stopLocating
            )
        }

        // ============================================
        // SHOP / PRODUCT CATALOG
        // ============================================
        composable(Routes.SHOP) {
            val shopState by shopViewModel.state.collectAsState()

            ProductCatalogScreen(
                state = shopState,
                onBackClick = { navController.popBackStack() },
                onCartClick = { navController.navigate(Routes.CART) },
                onAddToCart = { product, qty -> shopViewModel.addToCart(product, qty) },
                onDismissMessage = shopViewModel::clearMessage,
                isInCart = shopViewModel::isInCart,
                getCartQuantity = shopViewModel::getCartQuantity
            )
        }

        composable(Routes.CART) {
            val shopState by shopViewModel.state.collectAsState()
            val context = LocalContext.current

            // Fetch user profile for the checkout email
            val authRepo = remember { AuthRepository() }
            var userName by rememberSaveable { mutableStateOf("") }
            var userEmail by rememberSaveable { mutableStateOf(authRepo.currentUser?.email ?: "") }
            var companyName by rememberSaveable { mutableStateOf("") }

            LaunchedEffect(Unit) {
                authRepo.getUserProfile().onSuccess { profile ->
                    userName = profile.name
                    userEmail = profile.email
                    companyName = profile.companyName
                }
            }

            CartScreen(
                state = shopState,
                onBackClick = { navController.popBackStack() },
                onRemoveItem = shopViewModel::removeFromCart,
                onUpdateQuantity = shopViewModel::updateCartQuantity,
                onCheckout = {
                    shopViewModel.initiateCheckout(userName, userEmail, companyName)
                },
                onDismissMessage = shopViewModel::clearMessage
            )
        }

        composable(Routes.TAG_OPERATIONS) {
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            TagOperationsMenuScreen(
                deviceConnected = deviceState.isConnected,
                onBackClick = { navController.popBackStack() },
                onQuickScanClick = { navController.navigate(Routes.QUICK_SCAN) },
                onInventoryByFileClick = { navController.navigate(Routes.INVENTORY) },
                onProductLookupClick = { navController.navigate(Routes.TAG_LOOKUP) },
                onPickListClick = { navController.navigate(Routes.ORDER_PICKING) },
                onLocateTagClick = { navController.navigate(Routes.LOCATE_TAG) }
            )
        }
        // ============================================
        // WMS — Warehouse Management System
        // ============================================
        composable(Routes.COMPANY_SETUP) {
            CompanySetupScreen(
                onBackClick = { navController.popBackStack() },
                onLocationsClick = { navController.navigate(Routes.WMS_WAREHOUSE_SETUP) },
                onProductsClick = { navController.navigate(Routes.PRODUCTS) },
                onCategoriesClick = { navController.navigate(Routes.PRODUCT_LOOKUPS) },
                onCatalogExcelClick = { navController.navigate(Routes.PRODUCT_IMPORT) }
            )
        }

        composable(Routes.WMS_MENU) {
            WmsMenuScreen(
                onBackClick = { navController.popBackStack() },
                onDashboardClick = { navController.navigate(Routes.WMS_DASHBOARD) },
                onCycleCountClick = { navController.navigate(Routes.WMS_CYCLE_COUNT) },
                onInwardClick = { navController.navigate(Routes.WMS_INWARD) },
                onEnrollUnitsClick = { navController.navigate(Routes.UNIT_ENROLL) },
                onUnitDetailsClick = { navController.navigate(Routes.UNIT_DETAIL) },
                // The same Pick List screen as under Tag Operations.
                onPickListClick = { navController.navigate(Routes.ORDER_PICKING) },
                // Dispatch Verification remains a disabled placeholder.
            )
        }

        // ============================================
        // Unit enrollment — shared by WMS and Retail
        // ============================================
        composable(Routes.UNIT_ENROLL) {
            // One Enroll screen for WMS and Retail: Bulk (Excel) tab, always
            // available, and Unit tab, only with a desktop or fixed reader.
            // The sled is not used for enrollment, so it is never started here.
            val unitVm: UnitEnrollmentViewModel = viewModel(factory = UnitEnrollmentViewModelFactory())
            val unitState by unitVm.state.collectAsState()
            val inwardVm: InwardViewModel = viewModel(factory = InwardViewModelFactory())
            val inwardState by inwardVm.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            val unitReaderConnected by ReaderAvailability.unitReaderConnected.collectAsState()
            val ctx = LocalContext.current
            val bulkBusy = inwardState.step == InwardStep.VALIDATING || inwardState.step == InwardStep.COMMITTING

            // Desktop reader over USB serial. Reads only while the Unit tab waits for a
            // tag: leaving SCANNING (a piece read in single mode, Back) cancels the
            // collection, which stops the reader. When the session isn't Ready, the
            // screen's keyboard-mode capture is the fallback.
            val app = ctx.applicationContext as com.snainfotech.tagscout.TagScoutApplication
            val desktopState by app.desktopReader.state.collectAsState()
            val desktopReading = unitState.reader == ReaderMode.DESKTOP &&
                    unitState.isListening && desktopState is Dr90xState.Ready
            LaunchedEffect(desktopReading) {
                if (!desktopReading) return@LaunchedEffect
                try {
                    app.desktopReader.readTags(withTid = true).collect { tag ->
                        unitVm.onTagScanned(tag.epc, tag.tid)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("UnitEnroll", "Desktop reader read failed", e)
                }
            }

            EnrollHubScreen(
                unitReaderConnected = unitReaderConnected,
                bulkBusy = bulkBusy,
                tabsLocked = bulkBusy || unitState.phase != EnrollPhase.SETUP,
                bulkContent = {
                    InwardScreen(
                        state = inwardState,
                        onBackClick = { navController.popBackStack() },
                        onGrnReferenceChange = inwardVm::updateGrnReference,
                        onFilePicked = { uri, fileName -> inwardVm.onFilePicked(ctx, uri, fileName) },
                        onConfirm = inwardVm::confirmInward,
                        onReset = inwardVm::reset,
                        onDismissMessage = inwardVm::clearMessage,
                        onDownloadTemplate = inwardVm::writeTemplate,
                        showHeader = false
                    )
                },
                unitContent = {
                    UnitEnrollmentScreen(
                        viewModel = unitVm,
                        sledConnected = deviceState.isConnected,
                        onBack = { navController.popBackStack() },
                        onConnectSled = { navController.navigate(Routes.CONNECT_DEVICE) },
                        showHeader = false,
                        desktopState = desktopState,
                        onRetryDesktop = app.desktopReader::reconnect
                    )
                }
            )
        }

            composable(Routes.UNIT_DETAIL) {
                val app = LocalContext.current.applicationContext as com.snainfotech.tagscout.TagScoutApplication
                val vm: UnitDetailViewModel = viewModel(factory = UnitDetailViewModelFactory())
                val detailState by vm.state.collectAsState()
                val deviceState by sharedHomeViewModel.deviceState.collectAsState()
                val useSled = detailState.reader == ReaderMode.SLED
                val desktopState by app.desktopReader.state.collectAsState()
                val desktopReady = desktopState is Dr90xState.Ready

                // Desktop reader ready and no sled connected: start on the desktop reader.
                // Once per visit, so a reader the user picks by hand isn't overridden.
                var readerAutoPicked by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(desktopReady) {
                    if (desktopReady && !readerAutoPicked && useSled && !deviceState.isConnected) {
                        vm.setReader(ReaderMode.DESKTOP)
                        readerAutoPicked = true
                    }
                }

                // Desktop reader over USB serial: reads (EPC only) while the screen waits
                // for a tag; opening a unit cancels the collection, which stops the reader.
                // When it isn't Ready, the screen's keyboard-mode capture is the fallback.
                val desktopReading = detailState.reader == ReaderMode.DESKTOP &&
                        detailState.isListening && desktopReady
                LaunchedEffect(desktopReading) {
                    if (!desktopReading) return@LaunchedEffect
                    try {
                        app.desktopReader.readTags(withTid = false).collect { tag -> vm.onTagScanned(tag.epc) }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.e("UnitDetail", "Desktop reader read failed", e)
                    }
                }

                // Low power: look up the one piece in hand, not the tray beside it.
                LaunchedEffect(deviceState.isConnected, useSled) {
                    if (deviceState.isConnected && useSled) {
                        runCatching { app.rfidScanner.setAntennaPower(1) }
                            .onFailure { android.util.Log.e("UnitDetail", "setAntennaPower failed", it) }
                    }
                }

                // Sled runs only while the screen is waiting for a tag; it stops while a unit is open.
                LaunchedEffect(detailState.isListening, deviceState.isConnected, useSled) {
                    if (detailState.isListening && deviceState.isConnected && useSled) {
                        runCatching {
                            app.rfidScanner.startScanning().collect { tag -> vm.onTagScanned(tag.epc) }
                        }.onFailure {
                            android.util.Log.e("UnitDetail", "startScanning failed", it)
                        }
                    } else {
                        runCatching { app.rfidScanner.stopScanning() }
                    }
                }

                DisposableEffect(Unit) {
                    onDispose { runCatching { app.rfidScanner.stopScanning() } }
                }

                UnitDetailScreen(
                    viewModel = vm,
                    sledConnected = deviceState.isConnected,
                    onBack = { navController.popBackStack() },
                    onConnectSled = { navController.navigate(Routes.CONNECT_DEVICE) },
                    desktopState = desktopState,
                    onRetryDesktop = app.desktopReader::reconnect
                )
            }
        // ============================================
        // Jewellery — Retail module
        // ============================================
        composable(Routes.JEWELLERY_MENU) {
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()
            // Checkout works with the sled or the desktop reader (serial or keyboard mode).
            val desktopConnected by ReaderAvailability.desktopConnected.collectAsState()
            JewelleryMenuScreen(
                onBackClick = { navController.popBackStack() },
                isReaderConnected = deviceState.isConnected || desktopConnected,            onEnrollClick = { navController.navigate(Routes.UNIT_ENROLL) },
                onCheckoutClick = { navController.navigate(Routes.JEWELLERY_CHECKOUT) },
                onPieceDetailsClick = { navController.navigate(Routes.UNIT_DETAIL) },
                onManagerAlertsClick = { navController.navigate(Routes.MANAGER_ALERTS) },
                onCycleCountClick = { navController.navigate(Routes.WMS_CYCLE_COUNT) }
            )
        }

        composable(Routes.JEWELLERY_CHECKOUT) {
            val app = LocalContext.current.applicationContext as com.snainfotech.tagscout.TagScoutApplication
            val vm: JewelleryCheckoutViewModel = viewModel(factory = JewelleryCheckoutViewModelFactory())
            val checkoutState by vm.state.collectAsState()
            val deviceState by sharedHomeViewModel.deviceState.collectAsState()

            // Lower the antenna once a sled is actually connected. Doing this
            // without a connection crashes the Bluebird SDK — it tries to open
            // a Bluetooth session that doesn't exist. Also wrapped in try/catch
            // because the SDK can throw if the connection drops between the
            // isConnected read and this call.
            LaunchedEffect(deviceState.isConnected) {
                if (deviceState.isConnected) {
                    runCatching { app.rfidScanner.setAntennaPower(1) }
                        .onFailure { android.util.Log.e("JewelleryCheckout", "setAntennaPower failed", it) }
                }
            }

            // Keep the scanner running whenever the screen is waiting for a tag
            // AND a sled is connected. Flow collection auto-cancels when either
            // key flips, which also triggers the scanner's own cleanup.
            LaunchedEffect(checkoutState.isWaitingForTag, deviceState.isConnected) {
                if (checkoutState.isWaitingForTag && deviceState.isConnected) {
                    runCatching {
                        app.rfidScanner.startScanning().collect { tag ->
                            vm.onEpcScanned(tag.epc)
                        }
                    }.onFailure {
                        android.util.Log.e("JewelleryCheckout", "startScanning failed", it)
                    }
                } else if (deviceState.isConnected) {
                    // Only touch the sled SDK when a sled is connected: Checkout can
                    // now open with just the desktop reader.
                    runCatching { app.rfidScanner.stopScanning() }
                }
            }

            // Safety net on exit — stop the scanner regardless of what phase or
            // connection state we leave in. Swallows exceptions so an SDK error
            // never prevents screen teardown.
            DisposableEffect(Unit) {
                onDispose {
                    if (sharedHomeViewModel.deviceState.value.isConnected) {
                        runCatching { app.rfidScanner.stopScanning() }
                    }
                }
            }

            // Desktop reader over USB serial, alongside the sled: reads (EPC only)
            // while the screen waits for a tag. The first tag from either reader
            // moves the screen on, which cancels this and stops the reader.
            val desktopState by app.desktopReader.state.collectAsState()
            val desktopReading = checkoutState.isWaitingForTag && desktopState is Dr90xState.Ready
            LaunchedEffect(desktopReading) {
                if (!desktopReading) return@LaunchedEffect
                try {
                    app.desktopReader.readTags(withTid = false).collect { tag -> vm.onEpcScanned(tag.epc) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("JewelleryCheckout", "Desktop reader read failed", e)
                }
            }

            JewelleryCheckoutScreen(
                state = checkoutState,
                onBackClick = { navController.popBackStack() },
                onMarkSoldClick = { vm.confirmSold() },
                onScanAnotherClick = { vm.clearScan() },
                onMessageDismissed = { vm.dismissMessage() },
                desktopState = desktopState,
                onRetryDesktop = app.desktopReader::reconnect,
                onKeyboardTag = vm::onEpcScanned
            )
        }
        // ============================================
        // MANAGER ALERTS — unsold piece at portal
        // ============================================
        composable(Routes.MANAGER_ALERTS) {
            val vm: ManagerAlertsViewModel = viewModel(
                factory = ManagerAlertsViewModelFactory(ManagerRepository())
            )
            val s by vm.state.collectAsState()

            ManagerAlertsScreen(
                state = s,
                onBackClick = { navController.popBackStack() },
                onAlertClick = { alertId -> vm.markRead(alertId) },
                onClearAllClick = { vm.markAllRead() },
                onMessageDismissed = { vm.dismissMessage() }
            )
        }
        composable(Routes.WMS_WAREHOUSE_SETUP) {
            val vm: WarehouseSetupViewModel = viewModel(
                factory = WarehouseSetupViewModelFactory(WarehouseRepository())
            )
            val s by vm.state.collectAsState()
            WarehouseSetupScreen(
                state = s,
                onBackClick = { navController.popBackStack() },
                onSelectWarehouse = vm::selectWarehouse,
                onSelectRack = vm::selectRack,
                onCreateWarehouse = vm::createWarehouse,
                onCreateRack = vm::createRack,
                onCreateBin = vm::createBin,
                onUpdateWarehouse = vm::updateWarehouse,
                onDeleteWarehouse = vm::deleteWarehouse,
                onUpdateRack = vm::updateRack,
                onDeleteRack = vm::deleteRack,
                onUpdateBin = vm::updateBin,
                onDeleteBin = vm::deleteBin,
                onDismissMessage = vm::clearMessage
            )
        }


        composable(Routes.PRODUCTS) {
            val vm: ProductListViewModel = viewModel(factory = ProductListViewModelFactory())
            ProductListScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onAddProduct = { navController.navigate(Routes.PRODUCT_NEW) },
                onEditProduct = { id -> navController.navigate(Routes.productEdit(id)) }
            )
        }

        composable(Routes.PRODUCT_IMPORT) {
            val vm: ProductImportViewModel = viewModel(factory = ProductImportViewModelFactory())
            ProductImportScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PRODUCT_LOOKUPS) {
            val vm: CatalogLookupsViewModel = viewModel(factory = CatalogLookupsViewModelFactory())
            CatalogLookupsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
        // ============================================
        // PRODUCTS — shared create / edit form
        // ============================================
        composable(Routes.PRODUCT_NEW) {
            val vm: ProductFormViewModel = viewModel(
                factory = ProductFormViewModelFactory(productId = null)
            )
            ProductFormScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(
            route = "${Routes.PRODUCT_EDIT}/{productId}",
            arguments = listOf(navArgument("productId") { type = NavType.StringType })
        ) { entry ->
            val productId = entry.arguments?.getString("productId").orEmpty()
            val vm: ProductFormViewModel = viewModel(
                factory = ProductFormViewModelFactory(productId = productId)
            )
            ProductFormScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }
        composable(Routes.WMS_DASHBOARD) {
            val vm: WmsDashboardViewModel = viewModel(
                factory = WmsDashboardViewModelFactory()
            )
            val s by vm.state.collectAsState()
            WmsDashboardScreen(
                state = s,
                onBackClick = { navController.popBackStack() },
                onSwitchView = vm::switchView,
                onSelectWarehouse = vm::selectWarehouse,
                onSelectRack = vm::selectRack,
                onSelectBin = vm::selectBin,
                onDismissMessage = vm::clearMessage
            )
        }
        composable(Routes.WMS_CYCLE_COUNT) {
            val app = LocalContext.current.applicationContext as com.snainfotech.tagscout.TagScoutApplication
            val vm: CycleCountViewModel = viewModel(
                factory = CycleCountViewModelFactory(app.rfidScanner)
            )
            val s by vm.state.collectAsState()
            CycleCountScreen(
                state = s,
                onBackClick = { navController.popBackStack() },
                onUpdateReference = vm::updateReference,
                onProceedToPickBin = vm::proceedToPickBin,
                onSelectWarehouse = vm::selectWarehouse,
                onSelectRack = vm::selectRack,
                onSelectBin = vm::selectBin,
                onProceedToScanning = vm::proceedToScanning,
                onStartScanning = vm::startScanning,
                onPauseScanning = vm::pauseScanning,
                onStopAndReview = vm::stopAndReview,
                onSelectTab = vm::selectTab,
                onBackToPickBin = vm::backToPickBin,
                onCommit = vm::commitReconciliation,
                onExit = {
                    vm.reset()
                    navController.popBackStack()
                },
                onReset = vm::reset,
                onDismissMessage = vm::clearMessage
            )
        }
        composable(Routes.WMS_INWARD) {
            val vm: InwardViewModel = viewModel(factory = InwardViewModelFactory())
            val s by vm.state.collectAsState()
            val ctx = LocalContext.current
            InwardScreen(
                state = s,
                onBackClick = { navController.popBackStack() },
                onGrnReferenceChange = vm::updateGrnReference,
                onFilePicked = { uri, fileName -> vm.onFilePicked(ctx, uri, fileName) },
                onConfirm = vm::confirmInward,
                onReset = vm::reset,
                onDismissMessage = vm::clearMessage,
                onDownloadTemplate = vm::writeTemplate
            )
        }
    }
}
// Helper: extract a usable filename from a content URI
/**
 * The file's own name, as the person sees it in their file manager.
 *
 * Asking the provider is the only reliable way: a content URI's last segment
 * is an internal document id for Drive, Downloads and most cloud providers
 * ("msf:1000000042"), not a name. The URI is only a fallback.
 */
private fun displayFileName(context: android.content.Context, uri: android.net.Uri): String {
    val fromProvider = try {
        context.contentResolver
            .query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val column = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
    } catch (e: Exception) {
        null
    }
    if (!fromProvider.isNullOrBlank()) return fromProvider.take(60)

    val tail = uri.lastPathSegment.orEmpty()
        .substringAfterLast('/')
        .substringAfterLast(':')
        .replace("%20", " ")
    return tail.ifBlank { "Selected file" }.take(60)
}

// Helper: generate mock inventory items (used until Phase 2 parsing)
private fun generateMockInventoryItems(): List<com.snainfotech.tagscout.ui.screens.inventory.InventoryItem> {
    return listOf(
        // These match FakeRfidScanner — will become "matched"
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 1, epc = "3004A1B2C3D4E5F600000001", tid = "TID00000001", productName = "Widget Type A"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 2, epc = "3004A2B3C4D5E6F700000002", tid = "TID00000002", productName = "Widget Type B"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 3, epc = "3004A3B4C5D6E7F800000003", tid = "TID00000003", productName = "Gadget Mark 1"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 4, epc = "3004A4B5C6D7E8F900000004", tid = "TID00000004", productName = "Gadget Mark 2"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 5, epc = "3004A5B6C7D8E9F000000005", tid = "TID00000005", productName = "Sprocket S-100"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 6, epc = "3004A6B7C8D9E0F100000006", tid = "TID00000006", productName = "Sprocket S-200"
        ),
        // These do NOT match — will stay missing
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 7, epc = "3004FF00FF00FF00FF000001", tid = "TIDFF000001", productName = "Bolt B-1"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 8, epc = "3004FF11FF11FF11FF000002", tid = "TIDFF000002", productName = "Bolt B-2"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 9, epc = "3004FF22FF22FF22FF000003", tid = "TIDFF000003", productName = "Nut N-1"
        ),
        com.snainfotech.tagscout.ui.screens.inventory.InventoryItem(
            id = 10, epc = "3004FF33FF33FF33FF000004", tid = "TIDFF000004", productName = "Nut N-2"
        )
    )
}