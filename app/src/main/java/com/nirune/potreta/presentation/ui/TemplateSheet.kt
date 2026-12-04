package com.nirune.potreta.presentation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nirune.potreta.R
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.StampTemplate
import com.nirune.potreta.stamp.localized
import java.util.Calendar

private const val TEMPLATES_PER_ROW = 3
private const val PREVIEW_WIDTH = 480
private const val PREVIEW_HEIGHT = 360

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateSheet(
    selected: StampTemplate,
    watermark: Boolean,
    onWatermarkChange: (Boolean) -> Unit,
    onSelect: (StampTemplate) -> Unit,
    onEditPlacement: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.common_template),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.common_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Three cards per row so previews stay readable as templates are added.
            StampTemplate.entries.chunked(TEMPLATES_PER_ROW).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { item ->
                        TemplateCard(
                            template = item,
                            selected = selected == item,
                            watermark = watermark,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(TEMPLATES_PER_ROW - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditPlacement)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.place_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        if (AppSettings.placement == null) R.string.place_default else R.string.place_custom
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.template_watermark_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.template_watermark_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = watermark, onCheckedChange = onWatermarkChange)
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: StampTemplate,
    selected: Boolean,
    watermark: Boolean,
    onSelect: (StampTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    // Rendered once per template and cached for this composition.
    val context = LocalContext.current
    val preview = remember(template, watermark) { renderTemplatePreview(template, watermark, context) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onSelect(template) }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            bitmap = preview,
            contentDescription = stringResource(R.string.template_preview_desc, template.label),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )
        Text(
            text = template.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun renderTemplatePreview(
    template: StampTemplate,
    watermark: Boolean,
    context: android.content.Context
): androidx.compose.ui.graphics.ImageBitmap {
    val bitmap = Bitmap.createBitmap(PREVIEW_WIDTH, PREVIEW_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawRect(
        0f,
        0f,
        PREVIEW_WIDTH.toFloat(),
        PREVIEW_HEIGHT.toFloat(),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                PREVIEW_WIDTH.toFloat(),
                PREVIEW_HEIGHT.toFloat(),
                0xFF1C1C1E.toInt(),
                0xFF3A3A3C.toInt(),
                Shader.TileMode.CLAMP
            )
        }
    )
    val sampleTime = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.NOVEMBER, 30, 9, 30)
    }.timeInMillis
    OverlayRenderer.draw(
        canvas = canvas,
        width = PREVIEW_WIDTH,
        height = PREVIEW_HEIGHT,
        time = "09:30",
        date = context.localized().getString(R.string.template_preview_date),
        address = context.localized().getString(R.string.template_preview_address),
        code = "ABCDEFGHJK1234",
        template = template,
        stampTimeMillis = sampleTime,
        iconContext = context,
        watermark = watermark
    )
    return bitmap.asImageBitmap()
}
