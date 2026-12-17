package com.snainfotech.tagscout.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snainfotech.tagscout.data.wms.DashboardSummary
import com.snainfotech.tagscout.data.wms.DayFlow
import com.snainfotech.tagscout.ui.theme.Amber
import com.snainfotech.tagscout.ui.theme.BorderGray
import com.snainfotech.tagscout.ui.theme.DarkText
import com.snainfotech.tagscout.ui.theme.MediumGray
import com.snainfotech.tagscout.ui.theme.Primary
import com.snainfotech.tagscout.ui.theme.Secondary
import com.snainfotech.tagscout.ui.theme.SuccessGreen
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Thousands separators in the Indian grouping, e.g. 1,24,500. */
private fun groupedNumber(value: Int): String =
    NumberFormat.getInstance(Locale("en", "IN")).format(value)

/** "just now", "4 min ago", "2 h ago" — enough to judge whether to refresh. */
private fun agoText(loadedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (loadedAtMillis <= 0L) return ""
    val minutes = TimeUnit.MILLISECONDS.toMinutes((nowMillis - loadedAtMillis).coerceAtLeast(0))
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        else -> "${minutes / 60} h ago"
    }
}

/**
 * The stock summary at the top of Home, showing the same figures as the web
 * Overview. Loaded once when the app signs in, and again whenever the person
 * taps refresh — never on a timer, so it costs nothing while the app sits open.
 */
@Composable
fun HomeDashboard(
    state: DashboardState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the full dashboard. Null leaves the card as a read-only summary. */
    onOpen: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable { onOpen() } else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(Primary, Secondary)))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.summary.loadedAtMillis > 0L) groupedNumber(state.summary.onHand) else "—",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "in stock right now",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onRefresh() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Refresh",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Stat("Sold", state.summary.sold, SuccessGreen, Modifier.weight(1f))
                Stat("In stock", state.summary.productsInStock, Primary, Modifier.weight(1f))
                Stat("In catalog", state.summary.productsInCatalog, Amber, Modifier.weight(1f))
            }

            // Where that stock sits, as a bar each so the split is visible
            // at a glance rather than read number by number.
            val biggest = state.summary.locations.maxOfOrNull { it.quantity } ?: 0
            if (state.summary.locations.isNotEmpty()) {
                Text(
                    text = "Stock by location",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MediumGray,
                    modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
                )
            }
            for (location in state.summary.locations.take(3)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = location.name,
                        fontSize = 12.sp,
                        color = DarkText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.38f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Primary.copy(alpha = 0.10f))
                    ) {
                        val share = if (biggest > 0) location.quantity.toFloat() / biggest else 0f
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(share.coerceIn(0.02f, 1f))
                                .clip(RoundedCornerShape(5.dp))
                                .background(Primary)
                        )
                    }
                    Text(
                        text = groupedNumber(location.quantity),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.17f)
                    )
                }
            }

            if (state.summary.flow.any { it.inward > 0 || it.outward > 0 }) {
                FlowChart(
                    days = state.summary.flow,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            val footer = when {
                state.error.isNotBlank() -> state.error
                state.summary.loadedAtMillis > 0L -> "Updated ${agoText(state.summary.loadedAtMillis)}"
                state.isLoading -> "Loading…"
                else -> ""
            }
            if (footer.isNotBlank()) {
                Text(
                    text = footer,
                    fontSize = 11.sp,
                    color = MediumGray,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = groupedNumber(value),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MediumGray,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Inward against outward for the last week, one pair of bars per day.
 *
 * Drawn from plain boxes rather than a charting library: seven days of two
 * values needs no axes, and the app carries no chart dependency.
 */
@Composable
private fun FlowChart(days: List<DayFlow>, modifier: Modifier = Modifier) {
    val tallest = days.maxOfOrNull { maxOf(it.inward, it.outward) }?.coerceAtLeast(1) ?: 1
    val maxBarHeight = 46.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Last 7 days",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MediumGray,
                modifier = Modifier.weight(1f)
            )
            Legend("In", SuccessGreen)
            Spacer(modifier = Modifier.size(10.dp))
            Legend("Out", Amber)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (day in days) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Bar(day.inward, tallest, maxBarHeight, SuccessGreen)
                        Bar(day.outward, tallest, maxBarHeight, Amber)
                    }
                    Text(
                        text = day.label,
                        fontSize = 9.sp,
                        color = MediumGray,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Bar(value: Int, tallest: Int, maxHeight: androidx.compose.ui.unit.Dp, colour: Color) {
    // A sliver still shows for a zero day, so the column reads as "nothing"
    // rather than as missing.
    val height = if (value <= 0) 2.dp else (maxHeight * (value.toFloat() / tallest)).coerceAtLeast(4.dp)
    Box(
        modifier = Modifier
            .size(width = 9.dp, height = height)
            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
            .background(if (value <= 0) colour.copy(alpha = 0.25f) else colour)
    )
}

@Composable
private fun Legend(text: String, colour: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colour)
        )
        Text(
            text = text,
            fontSize = 10.sp,
            color = MediumGray,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

/** What Home knows about the dashboard figures. */
data class DashboardState(
    val summary: DashboardSummary = DashboardSummary(),
    val isLoading: Boolean = false,
    val error: String = ""
)
