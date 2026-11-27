package com.snainfotech.tagscout.ui.screens.lookup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snainfotech.tagscout.ui.components.AntennaSlider
import com.snainfotech.tagscout.ui.components.AppHeader
import com.snainfotech.tagscout.ui.theme.Amber
import com.snainfotech.tagscout.ui.theme.BorderGray
import com.snainfotech.tagscout.ui.theme.DarkText
import com.snainfotech.tagscout.ui.theme.ErrorRed
import com.snainfotech.tagscout.ui.theme.LightGray
import com.snainfotech.tagscout.ui.theme.MediumGray
import com.snainfotech.tagscout.ui.theme.Primary
import com.snainfotech.tagscout.ui.theme.SuccessGreen
import com.snainfotech.tagscout.ui.theme.WarningBg

/**
 * Scan a tag and read the product's details straight from the customer's own
 * spreadsheet. A stop-gap for the pilot, so nothing here touches inventory.
 */
@Composable
fun ProductLookupScreen(
    state: ProductLookupState,
    deviceConnected: Boolean,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onStartScanning: () -> Unit,
    onStopScanning: () -> Unit,
    onAntennaChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LightGray)
    ) {
        AppHeader(
            title = "Product Lookup",
            showBackButton = true,
            onBackClick = onBackClick,
            showMenu = false
        )

        AntennaSlider(
            value = state.antennaStrength,
            enabled = !state.isScanning,
            onValueChange = onAntennaChange
        )

        // What's loaded for this company. No file to pick: SNA uploads the
        // product list, the customer only scans.
        if (state.productCount >= 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.productCount == 0) {
                        "No products loaded yet — contact SNA"
                    } else {
                        "${state.productCount} products available"
                    },
                    fontSize = 12.sp,
                    color = MediumGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (state.scanCount > 0) {
                    Text(
                        text = "${state.scanCount} scanned",
                        fontSize = 11.sp,
                        color = MediumGray
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (state.message.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(WarningBg)
                        .padding(12.dp)
                ) {
                    Text(text = state.message, fontSize = 12.sp, color = DarkText)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            val match = state.match
            when (state.result) {
                LookupResult.NONE -> WaitingState(isScanning = state.isScanning)
                LookupResult.LOADING -> LoadingCard(epc = state.lastEpc)
                LookupResult.FOUND -> if (match != null) {
                    DetailCard(epc = state.lastEpc, row = match)
                } else {
                    WaitingState(isScanning = state.isScanning)
                }
                LookupResult.NOT_LISTED -> UnknownCard(epc = state.lastEpc)
                LookupResult.FAILED -> FailedCard(epc = state.lastEpc, onRetry = onRetry)
            }
        }

        // Scan control
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(16.dp)
        ) {
            Button(
                onClick = { if (state.isScanning) onStopScanning() else onStartScanning() },
                enabled = deviceConnected,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isScanning) Amber else Primary
                )
            ) {
                Text(
                    text = when {
                        !deviceConnected -> "Connect a reader to scan"
                        state.isScanning -> "Stop"
                        else -> "Start scanning"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LoadingCard(epc: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Primary)
            Text(
                text = epc,
                fontSize = 12.sp,
                color = MediumGray,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
private fun FailedCard(epc: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Amber.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Couldn't check this tag", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DarkText)
            Text(
                text = "Check the internet connection and try again.",
                fontSize = 12.sp,
                color = MediumGray,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = epc,
                fontSize = 11.sp,
                color = MediumGray,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 8.dp)
            )
            OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 10.dp)) {
                Text("Try again", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun WaitingState(isScanning: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isScanning) "Point the reader at a tag" else "Start scanning, then point at a tag",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkText
            )
            Text(
                text = "The product's details appear here.",
                fontSize = 12.sp,
                color = MediumGray,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun DetailCard(epc: String, row: com.snainfotech.tagscout.data.lookup.LookupRow) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // The first column of the sheet is almost always the name, so it
            // leads; the rest follow in the sheet's own order.
            val headline = row.fields.firstOrNull()
            if (headline != null) {
                Text(
                    text = headline.second,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Text(
                    text = headline.first,
                    fontSize = 11.sp,
                    color = MediumGray
                )
            }

            Text(
                text = epc,
                fontSize = 11.sp,
                color = MediumGray,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 8.dp)
            )

            for ((label, value) in row.fields.drop(1)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        color = MediumGray,
                        modifier = Modifier.weight(0.42f)
                    )
                    Text(
                        text = value,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText,
                        modifier = Modifier.weight(0.58f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UnknownCard(epc: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Not in the file", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ErrorRed)
            Text(
                text = epc,
                fontSize = 12.sp,
                color = DarkText,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = "This tag isn't in the product list.",
                fontSize = 12.sp,
                color = MediumGray,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
