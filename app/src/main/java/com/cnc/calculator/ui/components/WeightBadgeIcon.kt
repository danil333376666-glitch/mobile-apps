package com.cnc.calculator.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.cnc.calculator.logic.WeightBadgeTier

@Composable
fun WeightBadgeIcon(
    tier: WeightBadgeTier,
    tint: Color,
    accent: Color,
    modifier: Modifier = Modifier.size(72.dp)
) {
    Image(
        painter = painterResource(id = tier.imageRes),
        contentDescription = tier.label,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}
