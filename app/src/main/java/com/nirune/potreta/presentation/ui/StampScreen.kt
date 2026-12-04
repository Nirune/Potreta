package com.nirune.potreta.presentation.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.nirune.potreta.R
import com.nirune.potreta.presentation.viewmodel.StampAddressSource
import com.nirune.potreta.presentation.viewmodel.StampTimeSource
import com.nirune.potreta.presentation.viewmodel.StampViewModel
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.PhotoMeta
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampScreen(
    viewModel: StampViewModel,
    onOpenCamera: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAddressSheet by rememberSaveable { mutableStateOf(false) }
    var showTimeSheet by rememberSaveable { mutableStateOf(false) }
    var showTemplateSheet by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showSaveSheet by rememberSaveable { mutableStateOf(false) }
    var showNoteDialog by rememberSaveable { mutableStateOf(false) }
    var showCrop by rememberSaveable { mutableStateOf(false) }
    var showPlacement by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.onPicked(uris) }

    // Same contract as the change button (multi-select SAF), but appends to the selection.
    val addPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.addPhotos(uris) }

    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onLiveLocationPermissionResult(granted) }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionRequest.launch(arrayOf(Manifest.permission.ACCESS_MEDIA_LOCATION))
        }
    }

    LaunchedEffect(viewModel.useLiveLocation) {
        if (viewModel.useLiveLocation &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    LaunchedEffect(
        viewModel.previewUri,
        viewModel.showAddress,
        viewModel.effectiveManualAddress,
        viewModel.effectiveManualTime,
        viewModel.addressSourceMode,
        viewModel.activeTimeSource,
        viewModel.template
    ) {
        delay(300)
        viewModel.refreshPreview()
    }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            delay(60_000L - (now % 60_000L))
            viewModel.tickClock()
        }
    }

    LaunchedEffect(viewModel.lastSavedUris) {
        if (viewModel.lastSavedUris.isEmpty()) return@LaunchedEffect
        // Long enough to reach for Share; a new save replaces the banner.
        delay(5_000L)
        viewModel.consumeSavedUri()
    }

    if (showCrop) {
        val source = remember(viewModel.previewUri) { viewModel.cropSource() }
        if (source != null) {
            CropScreen(
                image = source,
                initial = viewModel.activeCrop,
                onConfirm = {
                    viewModel.onCropChanged(it)
                    showCrop = false
                },
                onDismiss = { showCrop = false }
            )
            return
        }
        showCrop = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.gallery_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = { StampelBottomBar(selected = "gallery", onSelectCamera = onOpenCamera) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewArea(
                    viewModel = viewModel,
                    onPick = { picker.launch(arrayOf("image/*")) },
                    onAddPhotos = { addPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp)
                )
                ControlPanel(
                    viewModel = viewModel,
                    onEditAddress = { showAddressSheet = true },
                    onEditTime = {
                        showTimeSheet = true
                    },
                    onEditTemplate = { showTemplateSheet = true },
                    onEditFilter = { showFilterSheet = true },
                    onEditNote = { showNoteDialog = true },
                    onEditCrop = { showCrop = true },
                    onSave = {
                        // A batch asks which photos to keep; a single photo saves straight away.
                        if (viewModel.selectedCount > 1) showSaveSheet = true else viewModel.save()
                    }
                )
            }
            // Floating above the content, below the top bar, so the save button
            // and controls stay tappable while the message is visible.
            if (viewModel.lastSavedUris.isNotEmpty()) {
                SavedBanner(
                    message = stringResource(R.string.gallery_saved),
                    uris = viewModel.lastSavedUris,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    if (showAddressSheet) {
        AddressSheet(
            showAddress = viewModel.showAddress,
            initialSource = viewModel.addressSourceMode,
            manualAddress = viewModel.effectiveManualAddress,
            canApplyToAll = viewModel.selectedCount > 1,
            photoGps = viewModel.activePhotoGps,
            onShowAddressChanged = viewModel::onShowAddressChanged,
            onConfirm = { source, text, applyToAll ->
                viewModel.onAddressSheetConfirm(source, text, applyToAll)
                showAddressSheet = false
            },
            onDismiss = { showAddressSheet = false }
        )
    }

    if (showTimeSheet) {
        TimeSheet(
            source = viewModel.activeTimeSource,
            manualTime = viewModel.effectiveManualTime,
            canApplyToAll = viewModel.selectedCount > 1,
            onConfirm = { source, millis, applyToAll ->
                viewModel.onTimeSheetConfirm(source, millis, applyToAll)
                showTimeSheet = false
            },
            onDismiss = { showTimeSheet = false }
        )
    }

    if (showNoteDialog) {
        NoteDialog(
            initial = AppSettings.note,
            onConfirm = {
                viewModel.onNoteChanged(it)
                showNoteDialog = false
            },
            onDismiss = { showNoteDialog = false }
        )
    }

    if (showSaveSheet) {
        // Reading the version keeps late thumbnails showing up while the sheet is open.
        val version = viewModel.thumbnailVersion
        SaveSelectionSheet(
            count = viewModel.selectedCount,
            thumbnail = { index -> if (version >= 0) viewModel.thumbnailAt(index) else null },
            onConfirm = { indices ->
                showSaveSheet = false
                viewModel.save(indices)
            },
            onDismiss = { showSaveSheet = false }
        )
    }

    if (showFilterSheet) {
        FilterSheet(
            selected = viewModel.filter,
            onSelect = viewModel::onFilterChanged,
            onCompare = viewModel::onCompareChanged,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showPlacement) {
        PlacementDialog(
            initial = AppSettings.placement,
            load = { viewModel.placementSource() },
            onConfirm = {
                viewModel.onPlacementChanged(it)
                showPlacement = false
            },
            onDismiss = { showPlacement = false }
        )
    }

    if (showTemplateSheet) {
        TemplateSheet(
            selected = viewModel.template,
            watermark = viewModel.watermark,
            onWatermarkChange = viewModel::onWatermarkChanged,
            onEditPlacement = {
                showTemplateSheet = false
                showPlacement = true
            },
            onSelect = { template ->
                viewModel.onTemplateChanged(template)
                showTemplateSheet = false
            },
            onDismiss = { showTemplateSheet = false }
        )
    }
}

@Composable
private fun PreviewArea(
    viewModel: StampViewModel,
    onPick: () -> Unit,
    onAddPhotos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = viewModel.preview
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = preview == null) { onPick() },
            contentAlignment = Alignment.Center
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = stringResource(R.string.gallery_preview_desc),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                TextButton(
                    onClick = onPick,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    Text(text = stringResource(R.string.gallery_change), color = MaterialTheme.colorScheme.primary)
                }
            } else if (viewModel.selectedCount > 0) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        imageVector = galleryIcon(),
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = stringResource(R.string.gallery_tap_to_pick),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (viewModel.selectedCount > 0) {
            ThumbnailStrip(
                viewModel = viewModel,
                onAdd = onAddPhotos
            )
        }
    }
}

@Composable
private fun ThumbnailStrip(viewModel: StampViewModel, onAdd: () -> Unit) {
    val version = viewModel.thumbnailVersion
    val listState = rememberLazyListState()
    // Keep the active thumbnail visible whenever the active photo changes.
    LaunchedEffect(viewModel.previewIndex) {
        if (viewModel.previewIndex >= 0) listState.animateScrollToItem(viewModel.previewIndex + 1)
    }
    LazyRow(
        state = listState,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Text(
                text = "${viewModel.previewIndex + 1}/${viewModel.selectedCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        items(
            count = viewModel.selectedCount,
            key = { index -> viewModel.uriAt(index) ?: index }
        ) { index ->
            val uri = viewModel.uriAt(index) ?: return@items
            val thumb = if (version >= 0) viewModel.thumbnailAt(index) else null
            val selected = index == viewModel.previewIndex
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = if (selected) 2.dp else 0.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { viewModel.selectPreview(index) },
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = stringResource(R.string.gallery_photo_desc, index + 1),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(24.dp)
                        .clickable { viewModel.removePhoto(uri) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.gallery_remove_photo),
                            modifier = Modifier.size(12.dp),
                            tint = Color.White
                        )
                    }
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.gallery_add_photo),
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun addressCardValue(viewModel: StampViewModel): String =
    when {
        !viewModel.showAddress -> stringResource(R.string.gallery_address_off)
        viewModel.addressSourceMode == StampAddressSource.MANUAL ->
            stringResource(R.string.common_manual)
        viewModel.addressSourceMode == StampAddressSource.LIVE ->
            stringResource(R.string.gallery_address_now)
        else -> stringResource(R.string.gallery_from_photo)
    }

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    onClick: () -> Unit,
    drawableRes: Int,
    enabled: Boolean
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clickable(enabled = enabled, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ControlPanel(
    viewModel: StampViewModel,
    onEditAddress: () -> Unit,
    onEditTime: () -> Unit,
    onEditTemplate: () -> Unit,
    onEditFilter: () -> Unit,
    onEditNote: () -> Unit,
    onEditCrop: () -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.common_address),
                value = addressCardValue(viewModel),
                onClick = onEditAddress,
                drawableRes = R.drawable.ic_location,
                enabled = !viewModel.isSaving
            )
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.common_time),
                value = when (viewModel.activeTimeSource) {
                    StampTimeSource.PHOTO -> stringResource(R.string.gallery_from_photo)
                    StampTimeSource.NOW -> stringResource(R.string.gallery_now)
                    StampTimeSource.MANUAL -> PhotoMeta.shortDateTimeText(
                        viewModel.effectiveManualTime
                    )
                },
                onClick = onEditTime,
                drawableRes = R.drawable.ic_date,
                enabled = !viewModel.isSaving
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.common_template),
                value = viewModel.template.label,
                onClick = onEditTemplate,
                drawableRes = R.drawable.ic_template,
                enabled = !viewModel.isSaving
            )
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.common_filter),
                value = stringResource(viewModel.filter.labelRes),
                onClick = onEditFilter,
                drawableRes = R.drawable.ic_filter,
                enabled = !viewModel.isSaving
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.note_title),
                value = AppSettings.note.ifEmpty { stringResource(R.string.note_none) },
                onClick = onEditNote,
                drawableRes = R.drawable.ic_note,
                enabled = !viewModel.isSaving
            )
            SettingsCard(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.crop_title),
                value = stringResource(
                    if (viewModel.activeCrop.isFull) R.string.crop_none else R.string.crop_applied
                ),
                onClick = onEditCrop,
                drawableRes = R.drawable.ic_crop,
                enabled = !viewModel.isSaving && viewModel.preview != null
            )
        }

        val addressNotFromPhoto = viewModel.showAddress &&
            viewModel.addressSourceMode != StampAddressSource.PHOTO
        val timeNotFromPhoto = viewModel.activeTimeSource != StampTimeSource.PHOTO
        val helperText = when {
            addressNotFromPhoto && timeNotFromPhoto ->
                stringResource(R.string.gallery_helper_both)
            addressNotFromPhoto -> stringResource(R.string.gallery_helper_address)
            timeNotFromPhoto -> stringResource(R.string.gallery_helper_time)
            else -> null
        }
        helperText?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        viewModel.liveStatus?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        viewModel.addressMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        viewModel.status?.let { message ->
            Text(text = message, style = MaterialTheme.typography.bodySmall)
        }

        val progress = viewModel.progress
        Button(
            onClick = onSave,
            enabled = viewModel.selectedCount > 0 && !viewModel.isSaving,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = when {
                    progress != null -> stringResource(
                        R.string.common_saving_progress,
                        progress.done,
                        progress.total
                    )
                    viewModel.isSaving -> stringResource(R.string.saving)
                    else -> stringResource(R.string.save)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddressSheet(
    showAddress: Boolean,
    initialSource: StampAddressSource,
    manualAddress: String,
    canApplyToAll: Boolean,
    photoGps: DoubleArray?,
    onShowAddressChanged: (Boolean) -> Unit,
    onConfirm: (source: StampAddressSource, manualText: String, applyToAll: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var addressSource by rememberSaveable { mutableStateOf(initialSource.name) }
    var manualDraft by rememberSaveable { mutableStateOf(manualAddress) }
    var applyAll by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val selectedSource = StampAddressSource.valueOf(addressSource)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickerModel = remember { AddressPickerModel(context.applicationContext, scope) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        ProvideTextToolbar {
            if (showPicker) {
                AddressPickerView(
                    model = pickerModel,
                    photoGps = photoGps,
                    cameraPoint = null,
                    cameraAccuracyMeters = null,
                    onPick = { text ->
                        manualDraft = text
                        addressSource = StampAddressSource.MANUAL.name
                        showPicker = false
                    },
                    onDismiss = { showPicker = false }
                )
            } else {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.common_address),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Switch(
                        checked = showAddress,
                        onCheckedChange = { onShowAddressChanged(it) },
                        enabled = true
                    )
                    Text(
                        text = stringResource(R.string.show_address),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Divider()

                AddressOptionRow(
                    label = stringResource(R.string.address_from_photo_gps),
                    helper = stringResource(R.string.gallery_address_gps_helper),
                    selected = selectedSource == StampAddressSource.PHOTO,
                    enabled = showAddress,
                    onClick = { addressSource = StampAddressSource.PHOTO.name }
                )
                AddressOptionRow(
                    label = stringResource(R.string.gallery_address_live_label),
                    helper = stringResource(R.string.gallery_address_live_helper),
                    selected = selectedSource == StampAddressSource.LIVE,
                    enabled = showAddress,
                    onClick = { addressSource = StampAddressSource.LIVE.name }
                )
                AddressOptionRow(
                    label = stringResource(R.string.common_manual),
                    helper = stringResource(R.string.gallery_address_manual_helper),
                    selected = selectedSource == StampAddressSource.MANUAL,
                    enabled = showAddress,
                    onClick = { addressSource = StampAddressSource.MANUAL.name }
                )
                if (selectedSource == StampAddressSource.MANUAL) {
                    OutlinedTextField(
                        value = manualDraft,
                        onValueChange = { manualDraft = it },
                        label = { Text(stringResource(R.string.common_address)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 1,
                        maxLines = 3
                    )
                    NearbyPickerEntry(onClick = { showPicker = true })
                    ManualAddressFavorites(
                        currentText = manualDraft,
                        onPick = { manualDraft = it }
                    )
                }
                if (canApplyToAll) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = applyAll,
                            onCheckedChange = { applyAll = it },
                            enabled = showAddress
                        )
                        Text(
                            text = stringResource(R.string.common_apply_to_all),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Button(
                    onClick = {
                        onConfirm(
                            selectedSource,
                            manualDraft,
                            if (canApplyToAll) applyAll else true
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.common_done))
                }
            }
            }
        }
    }
}

@Composable
private fun AddressOptionRow(
    label: String,
    helper: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled
        )
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeSheet(
    source: StampTimeSource,
    manualTime: Long,
    canApplyToAll: Boolean,
    onConfirm: (StampTimeSource, Long, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var draftSource by rememberSaveable { mutableStateOf(source.name) }
    var draftTime by rememberSaveable { mutableStateOf(manualTime) }
    var applyAll by rememberSaveable { mutableStateOf(false) }
    val selectedSource = StampTimeSource.valueOf(draftSource)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.gallery_time_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            TimeOptionRow(
                label = stringResource(R.string.gallery_time_photo),
                selected = selectedSource == StampTimeSource.PHOTO,
                onClick = { draftSource = StampTimeSource.PHOTO.name }
            )
            TimeOptionRow(
                label = stringResource(R.string.gallery_now),
                selected = selectedSource == StampTimeSource.NOW,
                onClick = { draftSource = StampTimeSource.NOW.name }
            )
            TimeOptionRow(
                label = stringResource(R.string.common_manual),
                selected = selectedSource == StampTimeSource.MANUAL,
                onClick = { draftSource = StampTimeSource.MANUAL.name }
            )
            if (selectedSource == StampTimeSource.MANUAL) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimeValueRow(
                        label = stringResource(R.string.common_date),
                        value = PhotoMeta.dateText(draftTime),
                        onClick = { showDatePicker = true }
                    )
                    TimeValueRow(
                        label = stringResource(R.string.common_hour),
                        value = PhotoMeta.timeText(draftTime),
                        onClick = { showTimePicker = true }
                    )
                }
            }
            if (canApplyToAll) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = applyAll,
                        onCheckedChange = { applyAll = it }
                    )
                    Text(
                        text = stringResource(R.string.common_apply_to_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Button(
                onClick = { onConfirm(selectedSource, draftTime, applyAll) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.common_done))
            }
        }
    }

    if (showDatePicker) {
        val initialUtc = remember(draftTime) { localDateAsUtcMidnight(draftTime) }
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { selected ->
                        draftTime = mergeLocalDate(draftTime, selected)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val initial = remember(draftTime) {
            Calendar.getInstance().apply { timeInMillis = draftTime }
        }
        val timeState = rememberTimePickerState(
            initialHour = initial.get(Calendar.HOUR_OF_DAY),
            initialMinute = initial.get(Calendar.MINUTE),
            is24Hour = true
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gallery_stamp_time_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    TimePicker(state = timeState)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePicker = false }) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        TextButton(onClick = {
                            val calendar = Calendar.getInstance().apply {
                                timeInMillis = draftTime
                            }
                            calendar.set(Calendar.HOUR_OF_DAY, timeState.hour)
                            calendar.set(Calendar.MINUTE, timeState.minute)
                            calendar.set(Calendar.SECOND, 0)
                            calendar.set(Calendar.MILLISECOND, 0)
                            draftTime = calendar.timeInMillis
                            showTimePicker = false
                        }) {
                            Text(stringResource(R.string.common_ok))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TimeValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

private fun localDateAsUtcMidnight(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}

private fun mergeLocalDate(localMillis: Long, utcDateMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcDateMillis
    }
    local.set(Calendar.YEAR, utc.get(Calendar.YEAR))
    local.set(Calendar.MONTH, utc.get(Calendar.MONTH))
    local.set(Calendar.DAY_OF_MONTH, utc.get(Calendar.DAY_OF_MONTH))
    return local.timeInMillis
}

@Composable
fun StampelBottomBar(selected: String, onSelectGallery: () -> Unit = {}, onSelectCamera: () -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = selected == "gallery",
            onClick = onSelectGallery,
            icon = { Image(imageVector = galleryIcon(), contentDescription = null) },
            label = { Text(stringResource(R.string.gallery_tab)) },
            colors = navigationColors()
        )
        NavigationBarItem(
            selected = selected == "camera",
            onClick = onSelectCamera,
            icon = { CameraIcon(active = selected == "camera") },
            label = { Text(stringResource(R.string.open_camera)) },
            colors = navigationColors()
        )
    }
}

@Composable
private fun navigationColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTextColor = MaterialTheme.colorScheme.tertiary,
    indicatorColor = MaterialTheme.colorScheme.primary,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun CameraIcon(active: Boolean) {
    val tint = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .width(24.dp)
            .aspectRatio(1.4f)
            .border(
                width = 2.dp,
                color = tint,
                shape = RoundedCornerShape(4.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(tint)
        )
    }
}
private fun galleryIcon(): androidx.compose.ui.graphics.vector.ImageVector {
    val color = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color(0xFF44474E))
    return androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "Gallery",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser()
                .parsePathString("M4,4 L20,4 A2,2 0 0,1 22,6 L22,18 A2,2 0 0,1 20,20 L4,20 A2,2 0 0,1 2,18 L2,6 A2,2 0 0,1 4,4 z")
                .toNodes(),
            stroke = color,
            strokeLineWidth = 1.6f,
            fill = null
        )
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser()
                .parsePathString("M8,9 m-1.4,0 a1.4,1.4 0 1,0 2.8,0 a1.4,1.4 0 1,0 -2.8,0")
                .toNodes(),
            stroke = color,
            strokeLineWidth = 1.4f,
            fill = null
        )
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser()
                .parsePathString("M3,16 L8,11 L12,15 L15,12 L21,18")
                .toNodes(),
            stroke = color,
            strokeLineWidth = 1.6f,
            fill = null
        )
    }.build()
}
