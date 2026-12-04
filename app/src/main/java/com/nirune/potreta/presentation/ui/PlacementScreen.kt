package com.nirune.potreta.presentation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nirune.potreta.R
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.PlacedStamp
import com.nirune.potreta.stamp.StampPlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the position editor works on: a still picture and the stamp block rendered at its size. */
class PlacementSource(val background: Bitmap, val layer: OverlayRenderer.StampLayer?)

/** Neutral stand-in for when there is no photo to arrange the stamp on. */
fun placementSampleBackground(): Bitmap {
    val width = 1086
    val height = 1448
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawRect(
        0f, 0f, width.toFloat(), height.toFloat(),
        Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                0xFF4A4A4E.toInt(), 0xFF1C1C1E.toInt(), Shader.TileMode.CLAMP
            )
        }
    )
    return bitmap
}

/**
 * Full screen editor for where the stamp sits and how big it is: drag to move, pinch or use the
 * slider to resize, or jump to one of nine spots. Confirming null restores the template default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacementDialog(
    initial: StampPlacement?,
    load: suspend () -> PlacementSource,
    onConfirm: (StampPlacement?) -> Unit,
    onDismiss: () -> Unit
) {
    val source by produceState<PlacementSource?>(initialValue = null) {
        value = withContext(Dispatchers.Default) { load() }
    }
    var placement by remember { mutableStateOf(initial) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.place_title)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.place_close))
                        }
                    },
                    actions = {
                        TextButton(onClick = { placement = null }) {
                            Text(stringResource(R.string.crop_reset))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            val loaded = source
            if (loaded == null) {
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                PlacementEditor(
                    source = loaded,
                    placement = placement,
                    onChange = { placement = it },
                    onApply = { onConfirm(placement) },
                    modifier = Modifier.padding(padding).fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun PlacementEditor(
    source: PlacementSource,
    placement: StampPlacement?,
    onChange: (StampPlacement) -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = remember(source) { source.background.asImageBitmap() }
    val layer = source.layer
    val layerImage = remember(source) { layer?.bitmap?.asImageBitmap() }
    val width = source.background.width
    val height = source.background.height
    val boxWidth = layer?.bounds?.width() ?: 1f
    val boxHeight = layer?.bounds?.height() ?: 1f
    val largest = max(
        StampPlacement.MIN_SCALE + 0.01f,
        StampPlacement(0f, 0f, StampPlacement.MAX_SCALE).resolve(boxWidth, boxHeight, width, height).scale
    )

    fun placed(value: StampPlacement?): PlacedStamp =
        value?.resolve(boxWidth, boxHeight, width, height)
            ?: PlacedStamp(1f, layer?.bounds?.left ?: 0f, layer?.bounds?.top ?: 0f)

    /** Moves by a distance in photo pixels and resizes around the block's center. */
    fun adjusted(value: StampPlacement?, dx: Float, dy: Float, scale: Float): StampPlacement {
        val now = placed(value)
        val wanted = scale.coerceIn(StampPlacement.MIN_SCALE, largest)
        val centerX = now.left + boxWidth * now.scale / 2f + dx
        val centerY = now.top + boxHeight * now.scale / 2f + dy
        return StampPlacement.at(
            centerX - boxWidth * wanted / 2f,
            centerY - boxHeight * wanted / 2f,
            boxWidth, boxHeight, width, height, wanted
        )
    }

    val current by androidx.compose.runtime.rememberUpdatedState(placement)
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    val accent = MaterialTheme.colorScheme.primary

    Column(modifier = modifier) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .pointerInput(source) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val k = fitScale(size.width.toFloat(), size.height.toFloat(), width, height)
                        val scale = placed(current).scale * zoom
                        change(adjusted(current, pan.x / k, pan.y / k, scale))
                    }
                }
        ) {
            val k = fitScale(size.width, size.height, width, height)
            val photo = Rect(
                Offset((size.width - width * k) / 2f, (size.height - height * k) / 2f),
                Size(width * k, height * k)
            )
            drawImage(
                image = background,
                dstOffset = IntOffset(photo.left.roundToInt(), photo.top.roundToInt()),
                dstSize = IntSize(photo.width.roundToInt(), photo.height.roundToInt())
            )
            if (layer != null && layerImage != null) {
                val spot = placed(placement)
                val bounds = layer.bounds
                val srcLeft = bounds.left.toInt().coerceIn(0, width - 1)
                val srcTop = bounds.top.toInt().coerceIn(0, height - 1)
                val srcSize = IntSize(
                    bounds.width().roundToInt().coerceIn(1, width - srcLeft),
                    bounds.height().roundToInt().coerceIn(1, height - srcTop)
                )
                val topLeft = Offset(photo.left + spot.left * k, photo.top + spot.top * k)
                val shown = Size(boxWidth * spot.scale * k, boxHeight * spot.scale * k)
                drawImage(
                    image = layerImage,
                    srcOffset = IntOffset(srcLeft, srcTop),
                    srcSize = srcSize,
                    dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                    dstSize = IntSize(shown.width.roundToInt(), shown.height.roundToInt())
                )
                drawRect(
                    color = accent,
                    topLeft = topLeft,
                    size = shown,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
                    )
                )
            }
        }
        Text(
            text = stringResource(R.string.place_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SpotGrid(
                onPick = { x, y -> onChange(StampPlacement(x, y, placed(placement).scale)) }
            )
            Column(modifier = Modifier.weight(1f)) {
                val scale = placed(placement).scale
                Text(
                    text = stringResource(R.string.place_size, (scale * 100).roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Slider(
                    value = scale.coerceIn(StampPlacement.MIN_SCALE, largest),
                    onValueChange = { onChange(adjusted(placement, 0f, 0f, it)) },
                    valueRange = StampPlacement.MIN_SCALE..largest
                )
            }
        }
        Button(
            onClick = onApply,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(stringResource(R.string.crop_apply))
        }
    }
}

/** Three by three dots that jump the stamp to a corner, an edge or the center. */
@Composable
private fun SpotGrid(onPick: (Float, Float) -> Unit) {
    val spots = listOf(0f, 0.5f, 1f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        spots.forEach { y ->
            Row {
                spots.forEach { x ->
                    Box(
                        modifier = Modifier.width(36.dp).height(30.dp).clickable { onPick(x, y) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

private fun fitScale(width: Float, height: Float, photoWidth: Int, photoHeight: Int): Float =
    min(width / photoWidth, height / photoHeight)
