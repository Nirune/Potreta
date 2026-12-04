package com.nirune.potreta.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nirune.potreta.R
import com.nirune.potreta.stamp.CropCorner
import com.nirune.potreta.stamp.CropRect
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropAspect(val label: String?, val value: Float?) {
    FREE(null, null),
    ORIGINAL(null, null),
    SQUARE("1:1", 1f),
    PORTRAIT_3_4("3:4", 3f / 4f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f)
}

/** Space around the photo, so corner handles stay clear of the system back gesture. */
private val FRAME_MARGIN = 28.dp

/** Full screen crop editor: drag the corners to resize, drag inside the frame to move it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
    image: ImageBitmap,
    initial: CropRect,
    onConfirm: (CropRect) -> Unit,
    onDismiss: () -> Unit
) {
    var frame by remember(image) { mutableStateOf(initial) }
    var aspect by remember(image) { mutableStateOf(CropAspect.FREE) }

    fun ratioOf(choice: CropAspect): Float? = when (choice) {
        CropAspect.FREE -> null
        CropAspect.ORIGINAL -> 1f
        else -> choice.value?.let { CropRect.normalizedRatio(it, image.width, image.height) }
    }

    BackHandler(onBack = onDismiss)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.crop_title)) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.crop_close))
                    }
                },
                actions = {
                    TextButton(onClick = {
                        aspect = CropAspect.FREE
                        frame = CropRect.FULL
                    }) {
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
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            val ratio = ratioOf(aspect)
            val accent = MaterialTheme.colorScheme.primary
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(image, ratio) {
                        val reach = 40.dp.toPx()
                        var corner: CropCorner? = null
                        var dragging = false
                        var start = frame
                        var total = Offset.Zero
                        var photo = Rect.Zero
                        detectDragGestures(
                            onDragStart = { position ->
                                photo = fitPhoto(size.width.toFloat(), size.height.toFloat(), image, FRAME_MARGIN.toPx())
                                start = frame
                                total = Offset.Zero
                                val shown = frame.on(photo)
                                corner = CropCorner.values()
                                    .map { it to (shown.cornerOf(it) - position).getDistance() }
                                    .filter { it.second <= reach }
                                    .minByOrNull { it.second }
                                    ?.first
                                dragging = corner != null || shown.contains(position)
                            },
                            onDrag = { change, amount ->
                                if (!dragging) return@detectDragGestures
                                change.consume()
                                total += amount
                                val dx = total.x / photo.width
                                val dy = total.y / photo.height
                                val active = corner
                                frame = if (active == null) {
                                    start.moved(dx, dy)
                                } else {
                                    start.resized(active, dx, dy, ratio)
                                }
                            }
                        )
                    }
            ) {
                val photo = fitPhoto(size.width, size.height, image, FRAME_MARGIN.toPx())
                drawImage(
                    image = image,
                    dstOffset = IntOffset(photo.left.roundToInt(), photo.top.roundToInt()),
                    dstSize = IntSize(photo.width.roundToInt(), photo.height.roundToInt())
                )
                val shown = frame.on(photo)
                val shade = Color.Black.copy(alpha = 0.6f)
                drawRect(shade, photo.topLeft, Size(photo.width, shown.top - photo.top))
                drawRect(shade, Offset(photo.left, shown.bottom), Size(photo.width, photo.bottom - shown.bottom))
                drawRect(shade, Offset(photo.left, shown.top), Size(shown.left - photo.left, shown.height))
                drawRect(shade, Offset(shown.right, shown.top), Size(photo.right - shown.right, shown.height))

                val thin = 1.dp.toPx()
                for (step in 1..2) {
                    val x = shown.left + shown.width * step / 3f
                    val y = shown.top + shown.height * step / 3f
                    drawLine(Color.White.copy(alpha = 0.4f), Offset(x, shown.top), Offset(x, shown.bottom), thin)
                    drawLine(Color.White.copy(alpha = 0.4f), Offset(shown.left, y), Offset(shown.right, y), thin)
                }
                drawRect(Color.White, shown.topLeft, shown.size, style = Stroke(width = thin * 1.5f))

                val arm = 22.dp.toPx()
                val thick = 4.dp.toPx()
                CropCorner.values().forEach { handle ->
                    val point = shown.cornerOf(handle)
                    val inX = if (handle.isLeft) arm else -arm
                    val inY = if (handle.isTop) arm else -arm
                    drawLine(accent, point, point + Offset(inX, 0f), thick, StrokeCap.Round)
                    drawLine(accent, point, point + Offset(0f, inY), thick, StrokeCap.Round)
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(CropAspect.values().toList()) { choice ->
                    FilterChip(
                        selected = choice == aspect,
                        onClick = {
                            aspect = choice
                            ratioOf(choice)?.let { frame = CropRect.centered(it) }
                        },
                        label = {
                            Text(
                                choice.label ?: stringResource(
                                    if (choice == CropAspect.FREE) R.string.crop_free
                                    else R.string.crop_original
                                )
                            )
                        }
                    )
                }
            }
            Button(
                onClick = { onConfirm(frame) },
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.crop_apply))
            }
        }
    }
}

/** Where the whole photo sits inside the canvas, scaled to fit and centered. */
private fun fitPhoto(width: Float, height: Float, image: ImageBitmap, margin: Float): Rect {
    val scale = min(
        (width - margin * 2).coerceAtLeast(1f) / image.width,
        (height - margin * 2).coerceAtLeast(1f) / image.height
    )
    val w = image.width * scale
    val h = image.height * scale
    return Rect(Offset((width - w) / 2f, (height - h) / 2f), Size(w, h))
}

private fun CropRect.on(photo: Rect): Rect = Rect(
    photo.left + left * photo.width,
    photo.top + top * photo.height,
    photo.left + right * photo.width,
    photo.top + bottom * photo.height
)

private fun Rect.cornerOf(corner: CropCorner): Offset =
    Offset(if (corner.isLeft) left else right, if (corner.isTop) top else bottom)
