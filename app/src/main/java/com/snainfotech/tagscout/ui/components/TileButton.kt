package com.snainfotech.tagscout.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snainfotech.tagscout.ui.theme.BorderGray
import com.snainfotech.tagscout.ui.theme.DarkText
import com.snainfotech.tagscout.ui.theme.MediumGray
import com.snainfotech.tagscout.ui.theme.Primary

/**
 * A square Home tile: icon above, title below.
 *
 * Home uses these two to a row so around six fit on one screen. The wider
 * row-style [FeatureButton] stays as it is for the menus inside each module,
 * where there is room for a line of description.
 */
@Composable
fun TileButton(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String = "",
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .aspectRatio(1.15f)
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            // fillMaxSize, or the column hugs its content at the top of the
            // card and the centring below does nothing.
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = title,
                    tint = Primary,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = title,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp)
            )

            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MediumGray,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/** A [TileButton] that shows the upgrade prompt when the feature is off. */
@Composable
fun GatedTileButton(
    available: Boolean,
    @DrawableRes icon: Int,
    title: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onUpgrade: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (available) {
        TileButton(icon = icon, title = title, enabled = enabled, onClick = onClick, modifier = modifier)
    } else {
        TileButton(
            icon = icon,
            title = title,
            subtitle = "🔒 Tap to upgrade",
            enabled = true,
            onClick = { onUpgrade(title) },
            modifier = modifier.alpha(0.6f)
        )
    }
}

/**
 * One Home tile.
 *
 * Plain data, so the list can be assembled with ordinary Kotlin and rendered
 * by [TileGrid]. [available] false draws the locked "tap to upgrade" tile.
 */
data class HomeTile(
    @DrawableRes val icon: Int,
    val title: String,
    val available: Boolean = true,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * A smaller tile for the set-up shortcuts under the main modules: same card,
 * three to a row, so they read as secondary without hiding them in a menu.
 */
@Composable
fun SmallTileButton(
    @DrawableRes icon: Int,
    title: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .aspectRatio(1.05f)
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = title,
                    tint = Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = DarkText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

/** The small tiles, three to a row, with gaps keeping the last row aligned. */
@Composable
fun SmallTileGrid(
    tiles: List<HomeTile>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in tiles.chunked(3)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (tile in row) {
                    SmallTileButton(
                        icon = tile.icon,
                        title = tile.title,
                        enabled = tile.enabled,
                        onClick = tile.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - row.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** Lays tiles out two to a row, keeping a half-width gap for an odd last one. */
@Composable
fun TileGrid(
    tiles: List<HomeTile>,
    onUpgrade: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (pair in tiles.chunked(2)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (tile in pair) {
                    GatedTileButton(
                        available = tile.available,
                        icon = tile.icon,
                        title = tile.title,
                        enabled = tile.enabled,
                        onClick = tile.onClick,
                        onUpgrade = onUpgrade,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Box(modifier = Modifier.weight(1f))
            }
        }
    }
}
