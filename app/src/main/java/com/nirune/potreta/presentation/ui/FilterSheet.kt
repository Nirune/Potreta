package com.nirune.potreta.presentation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nirune.potreta.R
import com.nirune.potreta.stamp.PhotoFilter

private const val THUMB_SIZE = 160

/**
 * Filter picker. Choosing a filter keeps the sheet open so the preview behind it can be judged;
 * holding the compare gesture shows the photo without a filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    selected: PhotoFilter,
    onSelect: (PhotoFilter) -> Unit,
    onCompare: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    // One sample scene, filtered per preset once for this composition.
    val sample = remember { buildSampleScene() }
    val thumbs = remember {
        PhotoFilter.entries.associateWith { filter ->
            val copy = sample.copy(Bitmap.Config.ARGB_8888, true)
            filter.applyInPlace(copy)
            copy.asImageBitmap()
        }
    }
    ModalBottomSheet(
        onDismissRequest = {
            onCompare(false)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.common_filter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                )
                IconButton(
                    onClick = {
                        onCompare(false)
                        onDismiss()
                    },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.common_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(R.string.filter_hold_to_compare),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onCompare(true)
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        onCompare(false)
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(PhotoFilter.entries.toList()) { filter ->
                    FilterItem(
                        filter = filter,
                        selected = filter == selected,
                        thumb = thumbs.getValue(filter),
                        onClick = { onSelect(filter) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterItem(
    filter: PhotoFilter,
    selected: Boolean,
    thumb: androidx.compose.ui.graphics.ImageBitmap,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                bitmap = thumb,
                contentDescription = stringResource(filter.labelRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color(0xB3121316)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
        Text(
            text = stringResource(filter.labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/** Small colourful scene (sky, sun, hills, skin tone, bright stripes) so every preset is visible. */
private fun buildSampleScene(): Bitmap {
    val bitmap = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val size = THUMB_SIZE.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(
        0f, 0f, 0f, size * 0.65f,
        Color.rgb(96, 160, 232), Color.rgb(246, 214, 170), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, size, size, paint)
    paint.shader = null
    paint.color = Color.rgb(255, 224, 120)
    canvas.drawCircle(size * 0.74f, size * 0.26f, size * 0.12f, paint)
    paint.color = Color.rgb(64, 138, 72)
    canvas.drawCircle(size * 0.28f, size * 1.0f, size * 0.52f, paint)
    paint.color = Color.rgb(36, 98, 64)
    canvas.drawCircle(size * 0.86f, size * 1.05f, size * 0.46f, paint)
    paint.color = Color.rgb(222, 160, 128)
    canvas.drawCircle(size * 0.5f, size * 0.58f, size * 0.12f, paint)
    paint.color = Color.rgb(214, 56, 64)
    canvas.drawRect(size * 0.08f, size * 0.74f, size * 0.2f, size * 0.9f, paint)
    paint.color = Color.rgb(250, 250, 250)
    canvas.drawRect(size * 0.2f, size * 0.74f, size * 0.32f, size * 0.9f, paint)
    paint.color = Color.rgb(40, 40, 46)
    canvas.drawRect(size * 0.32f, size * 0.74f, size * 0.44f, size * 0.9f, paint)
    return bitmap
}

