package com.nirune.potreta.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

private val SelectedColor = Color(0xFFF5B800)

/**
 * Quick zoom buttons that follow the limits the phone reports: the widest lens when there is one,
 * then 1x, 2x, 5x, 10x up to the maximum, plus the maximum itself when it goes clearly further.
 * The highest button at or below the current ratio is highlighted and shows the exact value.
 */
@Composable
fun ZoomControls(
    ratio: Float,
    minRatio: Float,
    maxRatio: Float,
    rotationDegrees: Int,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (maxRatio <= minRatio) return
    val presets = zoomPresets(minRatio, maxRatio)
    val active = presets.lastOrNull { it <= ratio + 0.05f } ?: presets.firstOrNull()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        presets.asReversed().forEach { preset ->
            val selected = preset == active
            Box(
                modifier = Modifier
                    .size(if (selected) 48.dp else 38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { onSelect(preset) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selected) formatRatio(ratio) + "x" else formatRatio(preset),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) SelectedColor else Color.White,
                    modifier = Modifier.rotate(rotationDegrees.toFloat())
                )
            }
        }
    }
}

private val StandardSteps = listOf(1f, 2f, 5f, 10f)

private fun zoomPresets(minRatio: Float, maxRatio: Float): List<Float> {
    val presets = buildList {
        if (minRatio < 0.95f) add(minRatio)
        addAll(StandardSteps.filter { it in minRatio..(maxRatio + 0.05f) })
    }
    val last = presets.lastOrNull() ?: return listOf(minRatio, maxRatio)
    return if (maxRatio > last * 1.4f) presets + maxRatio else presets
}

private fun formatRatio(value: Float): String {
    val text = String.format(Locale.US, "%.1f", value)
    return text.removeSuffix(".0").removePrefix("0")
}
