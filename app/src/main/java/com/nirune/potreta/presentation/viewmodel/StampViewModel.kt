package com.nirune.potreta.presentation.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nirune.potreta.R
import com.nirune.potreta.presentation.ui.PlacementSource
import com.nirune.potreta.presentation.ui.placementSampleBackground
import com.nirune.potreta.stamp.AddressResolver
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.BitmapLoader
import com.nirune.potreta.stamp.CropRect
import com.nirune.potreta.stamp.copyOf
import com.nirune.potreta.stamp.LocationProvider
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.PhotoFilter
import com.nirune.potreta.stamp.PhotoCode
import com.nirune.potreta.stamp.PhotoMeta
import com.nirune.potreta.stamp.PhotoUris
import com.nirune.potreta.stamp.StampPlacement
import com.nirune.potreta.stamp.StampSaver
import com.nirune.potreta.stamp.StampTemplate
import com.nirune.potreta.stamp.localized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StampTimeSource { PHOTO, NOW, MANUAL }

enum class StampAddressSource { PHOTO, LIVE, MANUAL }

/** What the address line under the cards should say about the active photo. */
enum class AddressUiState { OK, LOADING, NO_GPS, GEOCODE_FAILED, LIVE_PENDING, LIVE_FAILED }

class StampViewModel(application: Application) : AndroidViewModel(application) {

    data class PreparedPhoto(val code: String, val takenAt: Long, val gps: DoubleArray?)
    data class Progress(val done: Int, val total: Int)

    /**
     * Settings pinned to one photo (keyed by Uri). A null field falls back to the
     * batch default, so a photo only differs where the user changed it.
     */
    private data class PhotoOverride(
        val addressSource: StampAddressSource? = null,
        val manualAddress: String? = null,
        val timeSource: StampTimeSource? = null,
        val manualTime: Long? = null
    )

    var selectedCount by mutableStateOf(0)
        private set
    var showAddress by mutableStateOf(true)
        private set
    var preview by mutableStateOf<ImageBitmap?>(null)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var progress by mutableStateOf<Progress?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var useLiveLocation by mutableStateOf(false)
        private set
    var liveAddress by mutableStateOf<String?>(null)
        private set
    var liveStatus by mutableStateOf<String?>(null)
        private set
    var previewIndex by mutableStateOf(0)
        private set
    var previewUri by mutableStateOf<Uri?>(null)
        private set
    var lastSavedUris by mutableStateOf<List<Uri>>(emptyList())
        private set
    var timeSource by mutableStateOf(StampTimeSource.PHOTO)
        private set
    var manualTime by mutableStateOf(0L)
        private set
    var manualAddress by mutableStateOf("")
        private set
    var clockMillis by mutableStateOf(System.currentTimeMillis())
        private set
    var addressState by mutableStateOf(AddressUiState.OK)
        private set
    var template by mutableStateOf(StampTemplate.load(application))
        private set
    val watermark: Boolean get() = AppSettings.watermark
    var filter by mutableStateOf(PhotoFilter.load(application))
        private set
    /** True while the user holds the compare gesture: preview shows the photo without a filter. */
    var compareOriginal by mutableStateOf(false)
        private set

    private var overrides by mutableStateOf<Map<Uri, PhotoOverride>>(emptyMap())

    /** Crop frame per photo; a photo without an entry is saved whole. */
    private var crops by mutableStateOf<Map<Uri, CropRect>>(emptyMap())

    private var liveJob: Job? = null

    private var selected: List<Uri> = emptyList()
    private val thumbnails = mutableMapOf<Uri, ImageBitmap>()
    var thumbnailVersion by mutableStateOf(0)
        private set
    private var prepared: PreparedPhoto? = null

    /** EXIF GPS of the active photo, or null when it has none. */
    val activePhotoGps: DoubleArray? get() = prepared?.gps
    private var previewBase: Bitmap? = null
    private var previewJob: Job? = null
    private val geocodeCache = HashMap<String, String?>()
    /** Present means resolution was attempted; the value may be null (failed). */
    private val autoAddresses = mutableMapOf<Uri, String?>()

    // Batch defaults, used by any photo without its own override.
    private val defaultAddressSource: StampAddressSource
        get() = when {
            useLiveLocation -> StampAddressSource.LIVE
            manualAddress.isNotBlank() -> StampAddressSource.MANUAL
            else -> StampAddressSource.PHOTO
        }

    fun addressSourceFor(uri: Uri?): StampAddressSource =
        uri?.let { overrides[it]?.addressSource } ?: defaultAddressSource

    fun manualAddressFor(uri: Uri?): String =
        if (addressSourceFor(uri) == StampAddressSource.MANUAL) {
            uri?.let { overrides[it]?.manualAddress } ?: manualAddress
        } else {
            ""
        }

    fun timeSourceFor(uri: Uri?): StampTimeSource =
        uri?.let { overrides[it]?.timeSource } ?: timeSource

    fun manualTimeFor(uri: Uri?): Long =
        uri?.let { overrides[it]?.manualTime } ?: manualTime

    // Values of the active photo, as shown in the cards and the sheets.
    val addressSourceMode: StampAddressSource get() = addressSourceFor(previewUri)
    val effectiveManualAddress: String get() = manualAddressFor(previewUri)
    val activeTimeSource: StampTimeSource get() = timeSourceFor(previewUri)
    val effectiveManualTime: Long
        get() {
            val base = manualTimeFor(previewUri)
            if (base > 0L) return base
            return prepared?.takenAt ?: System.currentTimeMillis()
        }

    /** Error/status line under the cards, derived from the active photo only. */
    val addressMessage: String?
        get() {
            if (!showAddress) return null
            return when (addressState) {
                AddressUiState.NO_GPS ->
                    getApplication<Application>().localized().getString(R.string.gallery_no_gps)
                AddressUiState.GEOCODE_FAILED ->
                    getApplication<Application>().localized()
                        .getString(R.string.gallery_geocode_failed)
                AddressUiState.LOADING ->
                    getApplication<Application>().localized()
                        .getString(R.string.gallery_geocode_loading)
                else -> null
            }
        }

    /** Crop frame of the active photo. */
    val activeCrop: CropRect get() = previewUri?.let { crops[it] } ?: CropRect.FULL

    /** The active photo without crop, filter or stamp, for the crop editor. */
    fun cropSource(): ImageBitmap? = previewBase?.asImageBitmap()

    fun onCropChanged(value: CropRect) {
        val uri = previewUri ?: return
        crops = if (value.isFull) crops - uri else crops + (uri to value)
        refreshPreview()
    }

    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>()
        uris.forEach { PhotoUris.persistReadPermission(context, it) }
        selected = uris
        selectedCount = uris.size
        previewIndex = 0
        previewUri = uris.first()
        overrides = emptyMap()
        crops = emptyMap()
        autoAddresses.clear()
        thumbnails.clear()
        thumbnailVersion++
        status = null
        lastSavedUris = emptyList()
        timeSource = StampTimeSource.PHOTO
        manualTime = 0L
        viewModelScope.launch { loadPreview(uris.first()) }
        loadThumbnails(uris)
    }

    /**
     * Appends newly picked photos to the existing selection without touching the
     * current order or per-photo overrides. Duplicates are skipped. The active
     * photo becomes the first newly added one; new photos use the defaults.
     */
    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty() || isSaving) return
        val existing = selected.toSet()
        val fresh = uris.distinct().filter { it !in existing }
        if (fresh.isEmpty()) return
        val context = getApplication<Application>()
        fresh.forEach { PhotoUris.persistReadPermission(context, it) }
        val startIndex = selected.size
        selected = selected + fresh
        selectedCount = selected.size
        loadThumbnails(fresh)
        thumbnailVersion++
        previewIndex = startIndex
        previewUri = fresh.first()
        viewModelScope.launch { loadPreview(fresh.first()) }
    }

    fun selectPreview(index: Int) {
        if (index == previewIndex || index !in selected.indices || isSaving) return
        previewIndex = index
        previewUri = selected[index]
        viewModelScope.launch { loadPreview(selected[index]) }
    }

    fun thumbnailAt(index: Int): ImageBitmap? = selected.getOrNull(index)?.let { thumbnails[it] }

    fun uriAt(index: Int): Uri? = selected.getOrNull(index)

    /**
     * Drops one photo from the in-app selection. The file itself is untouched.
     * Active-photo tracking stays Uri-based so the index shift never picks the
     * wrong preview. Removing the last photo returns the screen to its initial
     * empty state.
     */
    fun removePhoto(uri: Uri) {
        if (isSaving) return
        val index = selected.indexOf(uri)
        if (index < 0) return
        val wasActive = uri == previewUri
        val remaining = selected.toMutableList().also { it.removeAt(index) }
        overrides = overrides - uri
        crops = crops - uri
        autoAddresses.remove(uri)
        thumbnails.remove(uri)
        thumbnailVersion++
        if (remaining.isEmpty()) {
            clearSelection()
            return
        }
        selected = remaining
        selectedCount = remaining.size
        if (wasActive) {
            // Prefer the right neighbour; fall back to the last photo when the
            // removed one was the end of the list.
            val nextIndex = index.coerceAtMost(remaining.lastIndex)
            previewIndex = nextIndex
            previewUri = remaining[nextIndex]
            viewModelScope.launch { loadPreview(remaining[nextIndex]) }
        } else {
            previewIndex = remaining.indexOf(previewUri)
        }
    }

    private fun clearSelection() {
        previewJob?.cancel()
        selected = emptyList()
        selectedCount = 0
        previewIndex = 0
        previewUri = null
        preview = null
        previewBase = null
        prepared = null
        thumbnails.clear()
        overrides = emptyMap()
        crops = emptyMap()
        autoAddresses.clear()
        addressState = AddressUiState.OK
        thumbnailVersion++
        status = null
        lastSavedUris = emptyList()
        timeSource = StampTimeSource.PHOTO
        manualTime = 0L
        onUseLiveLocation(false)
    }

    private fun loadThumbnails(uris: List<Uri>) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            uris.forEach { uri ->
                val image = withContext(Dispatchers.IO) {
                    runCatching {
                        BitmapLoader.decodePreview(context, uri, 240).asImageBitmap()
                    }.getOrNull()
                }
                if (image != null && uri in selected) {
                    thumbnails[uri] = image
                    thumbnailVersion++
                }
            }
        }
    }

    fun onShowAddressChanged(value: Boolean) {
        if (showAddress == value) return
        showAddress = value
        refreshAddressState()
        refreshPreview()
    }

    fun onTemplateChanged(value: StampTemplate) {
        template = value
        StampTemplate.save(getApplication(), value)
        refreshPreview()
    }

    fun onFilterChanged(value: PhotoFilter) {
        filter = value
        PhotoFilter.save(getApplication(), value)
        refreshPreview()
    }

    fun onCompareChanged(value: Boolean) {
        if (compareOriginal == value) return
        compareOriginal = value
        refreshPreview()
    }

    fun onPlacementChanged(value: StampPlacement?) {
        AppSettings.setPlacement(getApplication(), value)
        refreshPreview()
    }

    /** The active photo as it will be saved but without the stamp, plus the stamp block itself. */
    fun placementSource(): PlacementSource {
        val base = previewBase
        val info = prepared
        val context = getApplication<Application>()
        val background = if (base == null) {
            placementSampleBackground()
        } else {
            val crop = activeCrop
            val copy = if (crop.isFull) base.copy(Bitmap.Config.ARGB_8888, true) else crop.copyOf(base)
            filter.applyInPlace(copy)
            copy
        }
        val stampTime = info?.let { stampTimeFor(it, clockMillis, previewUri) } ?: clockMillis
        val address = if (!showAddress) {
            null
        } else {
            addressFor(previewUri)
                ?: context.localized().getString(R.string.template_preview_address)
        }
        val layer = OverlayRenderer.layer(
            width = background.width,
            height = background.height,
            time = PhotoMeta.timeText(stampTime),
            date = PhotoMeta.dateText(stampTime),
            address = address,
            code = info?.code ?: "ABCDEFGHJK1234",
            template = template,
            stampTimeMillis = stampTime,
            iconContext = context
        )
        return PlacementSource(background, layer)
    }

    fun onNoteChanged(value: String) {
        AppSettings.setNote(getApplication(), value)
        refreshPreview()
    }

    fun onWatermarkChanged(value: Boolean) {
        AppSettings.setWatermark(getApplication(), value)
        refreshPreview()
    }

    fun tickClock() {
        clockMillis = System.currentTimeMillis()
        if (timeSourceFor(previewUri) == StampTimeSource.NOW) refreshPreview()
    }

    fun onUseLiveLocation(enabled: Boolean) {
        if (useLiveLocation == enabled) return
        useLiveLocation = enabled
        if (!enabled) {
            liveJob?.cancel()
            liveAddress = null
            liveStatus = null
            refreshAddressState()
            refreshPreview()
            return
        }
        val context = getApplication<Application>()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startLiveLocationFetch()
        } else {
            liveStatus = getApplication<Application>().localized()
                .getString(R.string.gallery_live_waiting_permission)
        }
    }

    fun onLiveLocationPermissionResult(granted: Boolean) {
        if (!useLiveLocation) return
        if (granted) {
            startLiveLocationFetch()
        } else {
            liveStatus = getApplication<Application>().localized()
                .getString(R.string.gallery_live_denied)
        }
    }

    private fun startLiveLocationFetch() {
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            liveStatus = getApplication<Application>().localized()
                .getString(R.string.gallery_live_fetching)
            val address = fetchLiveAddress()
            liveAddress = address
            liveStatus = if (address.isNullOrBlank()) {
                getApplication<Application>().localized()
                    .getString(R.string.gallery_live_failed)
            } else {
                null
            }
            refreshAddressState()
            refreshPreview()
        }
    }

    private suspend fun fetchLiveAddress(): String? {
        val context = getApplication<Application>()
        val coordinates = withContext(Dispatchers.IO) {
            runCatching { LocationProvider.currentLocation(context) }.getOrNull()
        } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                AddressResolver.resolve(context, coordinates[0], coordinates[1])
            }.getOrNull()
        }
    }

    /**
     * Re-evaluates the address state of the active photo and resolves its GPS
     * address lazily. Cached results are reused; a failed resolve is retried the
     * next time the photo is shown or saved.
     */
    private fun refreshAddressState() {
        val uri = previewUri ?: run {
            addressState = AddressUiState.OK
            return
        }
        when (addressSourceFor(uri)) {
            StampAddressSource.MANUAL -> addressState = AddressUiState.OK
            StampAddressSource.LIVE -> addressState = when {
                liveAddress != null -> AddressUiState.OK
                liveStatus != null -> AddressUiState.LIVE_FAILED
                else -> {
                    // Never attempted for this batch; fetch once now.
                    addressState = AddressUiState.LIVE_PENDING
                    startLiveLocationFetch()
                    AddressUiState.LIVE_PENDING
                }
            }
            StampAddressSource.PHOTO -> {
                val info = prepared
                if (info == null) {
                    addressState = AddressUiState.LOADING
                } else if (info.gps == null) {
                    addressState = AddressUiState.NO_GPS
                } else if (autoAddresses[uri] != null) {
                    addressState = AddressUiState.OK
                } else {
                    addressState = AddressUiState.LOADING
                    val coords = info.gps
                    viewModelScope.launch {
                        val resolved = withContext(Dispatchers.IO) {
                            runCatching {
                                AddressResolver.resolve(getApplication(), coords[0], coords[1])
                            }.getOrNull()
                        }
                        autoAddresses[uri] = resolved
                        if (previewUri == uri) {
                            addressState = if (resolved != null) {
                                AddressUiState.OK
                            } else {
                                AddressUiState.GEOCODE_FAILED
                            }
                            refreshPreview()
                        }
                    }
                }
            }
        }
    }

    fun refreshPreview() {
        val base = previewBase
        val info = prepared
        if (base == null || info == null) return
        val stampTime = stampTimeFor(info, clockMillis, previewUri)
        val crop = activeCrop
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            val image = withContext(Dispatchers.Default) {
                runCatching {
                    val copy = if (crop.isFull) {
                        base.copy(Bitmap.Config.ARGB_8888, true)
                    } else {
                        crop.copyOf(base)
                    }
                    drawStamp(copy, info, stampTime)
                    copy.asImageBitmap()
                }.getOrNull()
            }
            if (image != null) preview = image
        }
    }

    /** Saves every selected photo, or only those at [indices] when given. */
    fun save(indices: Set<Int>? = null) {
        if (isSaving || selected.isEmpty()) return
        val context = getApplication<Application>()
        val targets = if (indices == null) {
            selected
        } else {
            selected.filterIndexed { index, _ -> index in indices }
        }
        if (targets.isEmpty()) return
        val batchNow = System.currentTimeMillis()
        isSaving = true
        status = null
        viewModelScope.launch {
            var saved = 0
            var failed = 0
            val savedUris = mutableListOf<Uri>()
            for ((index, uri) in targets.withIndex()) {
                progress = Progress(index + 1, targets.size)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        val info = preparePhoto(context, uri)
                        val address = resolveAddressForSave(context, uri, info)
                        val stampTime = stampTimeFor(info, batchNow, uri)
                        val localizedContext = context.localized()
                        val sourceLabel = when (timeSourceFor(uri)) {
                            StampTimeSource.PHOTO ->
                                localizedContext.getString(R.string.gallery_source_photo)
                            StampTimeSource.NOW ->
                                localizedContext.getString(R.string.gallery_source_now)
                            StampTimeSource.MANUAL ->
                                localizedContext.getString(R.string.gallery_source_manual)
                        }
                        val bitmap = decodeCropped(context, uri)
                        try {
                            filter.applyInPlace(bitmap)
                            OverlayRenderer.draw(
                                canvas = Canvas(bitmap),
                                width = bitmap.width,
                                height = bitmap.height,
                                time = PhotoMeta.timeText(stampTime),
                                date = PhotoMeta.dateText(stampTime),
                                address = if (showAddress) address else null,
                                code = info.code,
                                template = template,
                                stampTimeMillis = stampTime,
                                sourceBitmap = bitmap,
                                iconContext = context,
                                watermark = watermark,
                                note = AppSettings.note,
                                placement = AppSettings.placement
                            )
                            StampSaver.save(
                                context = context,
                                bitmap = bitmap,
                                takenAt = info.takenAt,
                                code = info.code,
                                userComment = localizedContext.getString(
                                    R.string.gallery_exif_comment,
                                    sourceLabel
                                )
                            )
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
                if (outcome.isSuccess) {
                    saved++
                    outcome.getOrNull()?.let { savedUris.add(it) }
                } else {
                    failed++
                }
            }
            isSaving = false
            progress = null
            lastSavedUris = savedUris.toList()
            status = if (failed == 0 && saved > 0) {
                null
            } else {
                buildString {
                    append(
                        getApplication<Application>().localized()
                            .getString(R.string.gallery_status_saved, saved)
                    )
                    if (failed > 0) {
                        append(
                            getApplication<Application>().localized()
                                .getString(R.string.gallery_status_failed, failed)
                        )
                    }
                }
            }
        }
    }

    private fun decodeCropped(context: Application, uri: Uri): Bitmap {
        val full = BitmapLoader.decodeFull(context, uri)
        val crop = crops[uri] ?: return full
        return try {
            crop.copyOf(full)
        } finally {
            full.recycle()
        }
    }

    fun consumeSavedUri() {
        lastSavedUris = emptyList()
    }

    /**
     * Effective address for one photo. GPS addresses resolve sequentially here,
     * so a batch never hits Nominatim in parallel.
     */
    private suspend fun resolveAddressForSave(
        context: Application,
        uri: Uri,
        info: PreparedPhoto
    ): String? {
        return when (addressSourceFor(uri)) {
            StampAddressSource.MANUAL -> manualAddressFor(uri).trim().ifBlank { null }
            StampAddressSource.LIVE -> {
                var address = liveAddress
                if (address == null) address = fetchLiveAddress()
                address?.takeIf { it.isNotBlank() }
            }
            StampAddressSource.PHOTO -> {
                val gps = info.gps ?: return null
                autoAddresses[uri]?.let { return it.ifBlank { null } }
                val resolved = withContext(Dispatchers.IO) {
                    runCatching { AddressResolver.resolve(context, gps[0], gps[1]) }.getOrNull()
                }
                autoAddresses[uri] = resolved
                resolved?.takeIf { it.isNotBlank() }
            }
        }
    }

    private suspend fun loadPreview(uri: Uri) {
        val context = getApplication<Application>()
        previewJob?.cancel()
        previewBase?.let { runCatching { it.recycle() } }
        previewBase = null
        prepared = null
        preview = null
        addressState = AddressUiState.LOADING
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val info = preparePhoto(context, uri)
                val bitmap = BitmapLoader.decodePreview(context, uri, 1600)
                info to bitmap
            }
        }
        result.onSuccess { (info, bitmap) ->
            prepared = info
            previewBase = bitmap
            refreshPreview()
            refreshAddressState()
        }.onFailure {
            status = it.message?.takeIf { message -> message.isNotBlank() }
                ?: getApplication<Application>().localized()
                    .getString(R.string.gallery_read_failed)
        }
    }

    private fun drawStamp(bitmap: Bitmap, info: PreparedPhoto, stampTime: Long) {
        val address = addressFor(previewUri)
        if (!compareOriginal) filter.applyInPlace(bitmap)
        OverlayRenderer.draw(
            canvas = Canvas(bitmap),
            width = bitmap.width,
            height = bitmap.height,
            time = PhotoMeta.timeText(stampTime),
            date = PhotoMeta.dateText(stampTime),
            address = if (showAddress) address else null,
            code = info.code,
            template = template,
            stampTimeMillis = stampTime,
            sourceBitmap = bitmap,
            iconContext = getApplication(),
            watermark = watermark,
            note = AppSettings.note,
            placement = AppSettings.placement
        )
    }

    private fun stampTimeFor(info: PreparedPhoto, now: Long, uri: Uri?): Long =
        when (timeSourceFor(uri)) {
            StampTimeSource.PHOTO -> info.takenAt
            StampTimeSource.NOW -> now
            StampTimeSource.MANUAL -> manualTimeFor(uri).takeIf { it > 0L } ?: info.takenAt
        }

    private fun addressFor(uri: Uri?): String? =
        when (addressSourceFor(uri)) {
            StampAddressSource.MANUAL -> manualAddressFor(uri).trim().ifBlank { null }
            StampAddressSource.LIVE -> liveAddress?.takeIf { it.isNotBlank() }
            StampAddressSource.PHOTO -> autoAddresses[uri]?.takeIf { it.isNotBlank() }
        }

    /**
     * Reads metadata and GPS coordinates only; geocoding happens lazily per photo
     * so Nominatim is not hit for photos nobody looks at.
     */
    private suspend fun preparePhoto(context: Application, uri: Uri): PreparedPhoto {
        val code = PhotoCode.of(context, uri)
        val takenAt = PhotoMeta.takenAt(context, uri)
        val gps = PhotoMeta.location(context, uri)
        return PreparedPhoto(code, takenAt, gps)
    }

    fun onAddressSheetConfirm(
        source: StampAddressSource,
        text: String,
        applyToAll: Boolean
    ) {
        val uri = previewUri
        if (applyToAll || selected.size <= 1 || uri == null) {
            // Becomes the batch default; per-photo address settings are dropped.
            when (source) {
                StampAddressSource.LIVE -> {
                    manualAddress = ""
                    onUseLiveLocation(true)
                }
                StampAddressSource.MANUAL -> {
                    onUseLiveLocation(false)
                    manualAddress = text
                }
                StampAddressSource.PHOTO -> {
                    onUseLiveLocation(false)
                    manualAddress = ""
                }
            }
            overrides = overrides.mapValues { (_, value) ->
                value.copy(addressSource = null, manualAddress = null)
            }
        } else {
            overrides = overrides + (uri to (overrides[uri] ?: PhotoOverride()).copy(
                addressSource = source,
                manualAddress = if (source == StampAddressSource.MANUAL) text else null
            ))
        }
        refreshAddressState()
        refreshPreview()
    }

    fun onTimeSheetConfirm(source: StampTimeSource, millis: Long, applyToAll: Boolean) {
        val uri = previewUri
        if (applyToAll || selected.size <= 1 || uri == null) {
            timeSource = source
            manualTime = if (source == StampTimeSource.MANUAL) millis else 0L
            if (source == StampTimeSource.NOW) clockMillis = System.currentTimeMillis()
            overrides = overrides.mapValues { (_, value) ->
                value.copy(timeSource = null, manualTime = null)
            }
        } else {
            overrides = overrides + (uri to (overrides[uri] ?: PhotoOverride()).copy(
                timeSource = source,
                manualTime = if (source == StampTimeSource.MANUAL) millis else null
            ))
        }
        refreshPreview()
    }
}
