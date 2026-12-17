package com.snainfotech.tagscout.ui.screens.home
import com.snainfotech.tagscout.R
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snainfotech.tagscout.data.config.CompanyConfig
import com.snainfotech.tagscout.data.config.ConfigRepository
import com.snainfotech.tagscout.data.auth.MembershipRepository
import com.snainfotech.tagscout.data.config.Feature
import com.snainfotech.tagscout.ui.components.AppHeader
import com.snainfotech.tagscout.ui.components.DeviceStatusComponent
import com.snainfotech.tagscout.ui.components.HomeTile
import com.snainfotech.tagscout.ui.components.SmallTileGrid
import com.snainfotech.tagscout.ui.components.TileGrid
import com.snainfotech.tagscout.ui.components.UpgradeDialog
import com.snainfotech.tagscout.ui.theme.DarkText
import com.snainfotech.tagscout.ui.theme.InfoBg
import com.snainfotech.tagscout.ui.theme.InfoBlue
import com.snainfotech.tagscout.ui.theme.InfoText
import com.snainfotech.tagscout.ui.theme.MediumGray
import com.snainfotech.tagscout.ui.theme.LightGray
import com.snainfotech.tagscout.ui.theme.WarningBg
import com.snainfotech.tagscout.ui.theme.WarningOrange
import com.snainfotech.tagscout.ui.theme.WarningText

@Composable
fun HomeScreen(
    deviceState: DeviceState,
    dashboard: DashboardState = DashboardState(),
    onRefreshDashboard: () -> Unit = {},
    modifier: Modifier = Modifier,
    onMenuClick: () -> Unit = {},
    onConnectDeviceClick: () -> Unit = {},
    onQuickScanClick: () -> Unit = {},
    onInventoryClick: () -> Unit = {},
    onOrderPickingClick: () -> Unit = {},
    onPickOrderClick: () -> Unit = {},
    onWriteTagClick: () -> Unit = {},
    onKillTagClick: () -> Unit = {},
    onLocateTagClick: () -> Unit = {},
    onShopClick: () -> Unit = {},
    onWmsClick: () -> Unit = {},
    onRetailClick: () -> Unit = {},
    onCompanySetupClick: () -> Unit = {},
    onTagOperationsClick: () -> Unit = {},
    onDeviceConfigClick: () -> Unit = {},
    onDashboardClick: () -> Unit = {}
) {
    // Live company config. Previews can't start Firebase, so they use defaults.
    val config: CompanyConfig = if (LocalInspectionMode.current) {
        CompanyConfig.DEFAULT
    } else {
        ConfigRepository.config.collectAsState().value
    }
    // Staff don't set up the company. Previews (and the moment before the
    // role loads) show everything.
    val canSetUp: Boolean = if (LocalInspectionMode.current) {
        true
    } else {
        MembershipRepository.membership.collectAsState().value?.role?.canSetUp ?: true
    }

    // Title of the feature whose "upgrade" tile was tapped; null = no dialog.
    var upgradeFor by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LightGray)
    ) {
        // 1. Header
        AppHeader(
            title = "TagScout",
            onMenuClick = onMenuClick
        )

        // 2. Device Status
        DeviceStatusComponent(
            isConnected = deviceState.isConnected,
            deviceName = deviceState.deviceName,
            serialNumber = deviceState.serialNumber,
            firmwareVersion = deviceState.firmwareVersion,
            batteryPercent = deviceState.batteryPercent,
            connectionStatus = deviceState.connectionStatus,
            onClick = onDeviceConfigClick
        )

        // 3. Main content area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Show banner based on state
            when (deviceState.connectionStatus) {
                ConnectionStatus.DISCONNECTED -> {
                    InfoBanner(
                        text = "💡 Connect a Device to Start."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                ConnectionStatus.LOW_BATTERY -> {
                    WarningBanner(
                        text = "⚠️ Low Battery — Battery is at ${deviceState.batteryPercent}%. Device may shut down during scanning. Please charge soon."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                else -> { /* no banner for Connected or Charging */ }
            }

            // The stock figures, loaded once at sign-in and on demand after.
            HomeDashboard(
                state = dashboard,
                onRefresh = onRefreshDashboard,
                // Tapping the figures opens the full dashboard, where the same
                // stock can be read by product and by location.
                onOpen = if (config.isEnabled(Feature.WMS)) onDashboardClick else null
            )

            Spacer(modifier = Modifier.height(12.dp))

            // The day's work comes first, two to a row: the modules people
            // open all day. Each follows settings/config — enabled draws a
            // normal tile, disabled the "upgrade" tile.
            val modules = buildList {
                add(
                    HomeTile(
                        icon = R.drawable.ic_inventory,
                        title = "Inventory Management",
                        available = config.isEnabled(Feature.WMS),
                        onClick = onWmsClick
                    )
                )
                add(
                    HomeTile(
                        icon = R.drawable.ic_jewellery,
                        title = "Retail Management",
                        available = config.isEnabled(Feature.RETAIL),
                        // Always open: the menu disables its reader-only actions
                        // itself, and Manager Alerts needs no reader.
                        onClick = onRetailClick
                    )
                )
                add(
                    HomeTile(
                        icon = R.drawable.ic_rfid_tag,
                        title = "Tag Operations",
                        available = config.anyTagOperationEnabled(),
                        onClick = onTagOperationsClick
                    )
                )
                add(
                    HomeTile(
                        icon = R.drawable.ic_shop,
                        title = "Order Supplies",
                        available = config.isEnabled(Feature.SHOP),
                        onClick = onShopClick
                    )
                )
            }

            TileGrid(tiles = modules, onUpgrade = { upgradeFor = it })

            // Set-up and hardware: needed now and then, never feature-gated,
            // so they sit below in smaller tiles. Company Set Up is hidden
            // from staff, who don't set the company up.
            val configuration = buildList {
                add(
                    HomeTile(
                        icon = R.drawable.ic_connect,
                        title = "Connect Device",
                        onClick = onConnectDeviceClick
                    )
                )
                if (canSetUp) {
                    add(
                        HomeTile(
                            icon = R.drawable.ic_config,
                            title = "Company Set Up",
                            onClick = onCompanySetupClick
                        )
                    )
                }
                add(
                    HomeTile(
                        icon = R.drawable.ic_config,
                        title = "Device Configuration",
                        enabled = deviceState.isConnected,
                        onClick = onDeviceConfigClick
                    )
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "CONFIGURATIONS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MediumGray,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            SmallTileGrid(tiles = configuration)
        }
    }

    upgradeFor?.let { title ->
        UpgradeDialog(featureTitle = title, onDismiss = { upgradeFor = null })
    }
}

// Info banner (blue) - shown when disconnected
@Composable
private fun InfoBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(InfoBg)
            .padding(12.dp)
    ) {
        Text(
            text = text,
            color = InfoText,
            fontSize = 12.sp
        )
    }
}

// Warning banner (orange) - shown for low battery
@Composable
private fun WarningBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(WarningBg)
            .padding(12.dp)
    ) {
        Text(
            text = text,
            color = WarningText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// ============================================
// PREVIEWS - All 4 states
// ============================================

@Preview(showBackground = true, heightDp = 700)
@Composable
fun HomeScreenConnectedPreview() {
    HomeScreen(
        deviceState = DeviceState(
            isConnected = true,
            deviceName = "RFR-900",
            serialNumber = "SN-123456",
            firmwareVersion = "v5.90.00.02",
            batteryPercent = 85,
            connectionStatus = ConnectionStatus.CONNECTED
        )
    )
}

@Preview(showBackground = true, heightDp = 700)
@Composable
fun HomeScreenDisconnectedPreview() {
    HomeScreen(
        deviceState = DeviceState(
            isConnected = false,
            connectionStatus = ConnectionStatus.DISCONNECTED
        )
    )
}

@Preview(showBackground = true, heightDp = 700)
@Composable
fun HomeScreenLowBatteryPreview() {
    HomeScreen(
        deviceState = DeviceState(
            isConnected = true,
            deviceName = "RFR-900",
            serialNumber = "SN-123456",
            firmwareVersion = "v5.90.00.02",
            batteryPercent = 12,
            connectionStatus = ConnectionStatus.LOW_BATTERY
        )
    )
}

@Preview(showBackground = true, heightDp = 700)
@Composable
fun HomeScreenChargingPreview() {
    HomeScreen(
        deviceState = DeviceState(
            isConnected = true,
            deviceName = "RFR-900",
            serialNumber = "SN-123456",
            firmwareVersion = "v5.90.00.02",
            batteryPercent = 45,
            connectionStatus = ConnectionStatus.CHARGING
        )
    )
}