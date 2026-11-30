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
import com.nirune.potreta.stamp.AddressResolver
import com.nirune.potreta.stamp.BitmapLoader
import com.nirune.potreta.stamp.LocationProvider
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.PhotoCode
import com.nirune.potreta.stamp.PhotoMeta
import com.nirune.potreta.stamp.PhotoUris
import com.nirune.potreta.stamp.StampSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StampTimeSource { PHOTO, NOW, MANUAL }

class StampViewModel(application: Application) : AndroidViewModel(application) {

    data class PreparedPhoto(val code: String, val takenAt: Long, val autoAddress: String?)
    data class Progress(val done: Int, val total: Int)

    var selectedCount by mutableStateOf(0)
        private set
    var showAddress by mutableStateOf(true)
        private set
    var manualAddress by mutableStateOf("")
        private set
    var preview by mutableStateOf<ImageBitmap?>(null)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var progress by mutableStateOf<Progress?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var addressUnavailable by mutableStateOf(false)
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
    var lastSavedUri by mutableStateOf<Uri?>(null)
        private set
    var timeSource by mutableStateOf(StampTimeSource.PHOTO)
        private set
    var manualTime by mutableStateOf(0L)
        private set
    var clockMillis by mutableStateOf(System.currentTimeMillis())
        private set

    private var timeOverrides by mutableStateOf<Map<Uri, Long>>(emptyMap())
    private var addressOverrides by mutableStateOf<Map<Uri, String>>(emptyMap())

    val currentTimeOverride: Long? get() = previewUri?.let { timeOverrides[it] }
    val currentAddressOverride: String? get() = previewUri?.let { addressOverrides[it] }

    val effectiveManualTime: Long
        get() {
            val base = if (timeSource == StampTimeSource.MANUAL) {
                currentTimeOverride ?: manualTime
            } else {
                manualTime
            }
            if (base > 0L) return base
            return prepared?.takenAt ?: System.currentTimeMillis()
        }

    val effectiveManualAddress: String
        get() = currentAddressOverride ?: manualAddress

    val addressSourceMode: String
        get() = when {
            useLiveLocation -> "live"
            effectiveManualAddress.isNotBlank() -> "manual"
            else -> "photo"
        }

    private var liveJob: Job? = null

    private var selected: List<Uri> = emptyList()
    private val thumbnails = mutableMapOf<Int, ImageBitmap>()
    var thumbnailVersion by mutableStateOf(0)
        private set
    private var prepared: PreparedPhoto? = null
    private var previewBase: Bitmap? = null
    private var previewJob: Job? = null
    private val geocodeCache = HashMap<String, String?>()

    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>()
        uris.forEach { PhotoUris.persistReadPermission(context, it) }
        val keep = uris.toSet()
        timeOverrides = timeOverrides.filterKeys { it in keep }
        addressOverrides = addressOverrides.filterKeys { it in keep }
        selected = uris
        selectedCount = uris.size
        previewIndex = 0
        previewUri = uris.first()
        thumbnails.clear()
        thumbnailVersion++
        status = null
        lastSavedUri = null
        timeSource = StampTimeSource.PHOTO
        manualTime = 0L
        viewModelScope.launch { loadPreview(uris.first()) }
        loadThumbnails(uris)
    }

    fun selectPreview(index: Int) {
        if (index == previewIndex || index !in selected.indices || isSaving) return
        previewIndex = index
        previewUri = selected[index]
        viewModelScope.launch { loadPreview(selected[index]) }
    }

    fun thumbnailAt(index: Int): ImageBitmap? = thumbnails[index]

    private fun loadThumbnails(uris: List<Uri>) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            uris.forEachIndexed { index, uri ->
                val image = withContext(Dispatchers.IO) {
                    runCatching {
                        BitmapLoader.decodePreview(context, uri, 240).asImageBitmap()
                    }.getOrNull()
                }
                if (image != null && selected.getOrNull(index) == uri) {
                    thumbnails[index] = image
                    thumbnailVersion++
                }
            }
        }
    }

    fun onShowAddressChanged(value: Boolean) {
        if (showAddress == value) return
        showAddress = value
        addressUnavailable = value && prepared?.autoAddress == null
        refreshPreview()
    }

    fun onManualAddressChanged(value: String) {
        manualAddress = value
    }

    fun onTimeSheetOpened() {
        if (timeSource != StampTimeSource.MANUAL) {
            manualTime = prepared?.takenAt ?: System.currentTimeMillis()
        }
    }

    fun onTimeSourceChanged(source: StampTimeSource) {
        if (timeSource == source) return
        timeSource = source
        if (source == StampTimeSource.NOW) clockMillis = System.currentTimeMillis()
        refreshPreview()
    }

    fun onManualTimeChanged(millis: Long) {
        manualTime = millis
        if (timeSource == StampTimeSource.MANUAL) refreshPreview()
    }

    fun onTimeSheetConfirm(source: StampTimeSource, millis: Long, applyToAll: Boolean) {
        timeSource = source
        if (source == StampTimeSource.MANUAL) {
            if (applyToAll || selected.size <= 1 || previewUri == null) {
                manualTime = millis
                timeOverrides = emptyMap()
            } else {
                previewUri?.let { timeOverrides = timeOverrides + (it to millis) }
            }
        } else {
            timeOverrides = emptyMap()
            if (source == StampTimeSource.NOW) clockMillis = System.currentTimeMillis()
        }
        refreshPreview()
    }

    fun onAddressSheetConfirm(source: String, text: String, applyToAll: Boolean) {
        when (source) {
            "live" -> {
                manualAddress = ""
                addressOverrides = emptyMap()
                onUseLiveLocation(true)
            }
            "manual" -> {
                onUseLiveLocation(false)
                if (applyToAll || selected.size <= 1 || previewUri == null) {
                    manualAddress = text
                    addressOverrides = emptyMap()
                } else {
                    previewUri?.let { addressOverrides = addressOverrides + (it to text) }
                }
            }
            else -> {
                manualAddress = ""
                addressOverrides = emptyMap()
                onUseLiveLocation(false)
            }
        }
        addressUnavailable = showAddress &&
            prepared?.autoAddress == null &&
            liveAddress.isNullOrBlank() &&
            effectiveManualAddress.isBlank()
        refreshPreview()
    }

    fun tickClock() {
        clockMillis = System.currentTimeMillis()
        if (timeSource == StampTimeSource.NOW) refreshPreview()
    }

    fun onUseLiveLocation(enabled: Boolean) {
        if (useLiveLocation == enabled) return
        useLiveLocation = enabled
        if (!enabled) {
            liveJob?.cancel()
            liveAddress = null
            liveStatus = null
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
            liveStatus = "Menunggu izin lokasi..."
        }
    }

    fun onLiveLocationPermissionResult(granted: Boolean) {
        if (!useLiveLocation) return
        if (granted) {
            startLiveLocationFetch()
        } else {
            liveStatus = "Izin lokasi ditolak. Pakai GPS foto atau isi alamat manual."
        }
    }

    private fun startLiveLocationFetch() {
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            val context = getApplication<Application>()
            liveStatus = "Mengambil lokasi perangkat..."
            val coordinates = withContext(Dispatchers.IO) {
                runCatching { LocationProvider.currentLocation(context) }.getOrNull()
            }
            if (coordinates == null) {
                liveStatus = "Lokasi perangkat gagal diambil. Isi alamat manual."
                return@launch
            }
            val address = withContext(Dispatchers.IO) {
                runCatching {
                    AddressResolver.resolve(context, coordinates[0], coordinates[1])
                }.getOrNull()
            }
            liveAddress = address
            liveStatus = if (address.isNullOrBlank()) {
                "Alamat dari lokasi tidak tersedia. Isi alamat manual."
            } else {
                null
            }
            refreshPreview()
        }
    }

    fun refreshPreview() {
        val base = previewBase
        val info = prepared
        if (base == null || info == null) return
        val stampTime = stampTimeFor(info, clockMillis)
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            val image = withContext(Dispatchers.Default) {
                runCatching {
                    val copy = base.copy(Bitmap.Config.ARGB_8888, true)
                    drawStamp(copy, info, stampTime)
                    copy.asImageBitmap()
                }.getOrNull()
            }
            if (image != null) preview = image
        }
    }

    fun save() {
        if (isSaving || selected.isEmpty()) return
        val context = getApplication<Application>()
        val targets = selected
        // Snapshot the time choice so one batch always uses one instant.
        val source = timeSource
        val batchNow = System.currentTimeMillis()
        val sourceLabel = when (source) {
            StampTimeSource.PHOTO -> "foto"
            StampTimeSource.NOW -> "sekarang"
            StampTimeSource.MANUAL -> "manual"
        }
        val userComment = "Stamped manually by Potreta; stamp time source: $sourceLabel"
        isSaving = true
        status = null
        viewModelScope.launch {
            var saved = 0
            var failed = 0
            var lastUri: Uri? = null
            for ((index, uri) in targets.withIndex()) {
                progress = Progress(index + 1, targets.size)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        val info = preparePhoto(context, uri)
                        val address = addressFor(info, uri)
                        val stampTime = stampTimeFor(info, batchNow, uri, source)
                        val bitmap = BitmapLoader.decodeFull(context, uri)
                        try {
                            OverlayRenderer.draw(
                                canvas = Canvas(bitmap),
                                width = bitmap.width,
                                height = bitmap.height,
                                time = PhotoMeta.timeText(stampTime),
                                date = PhotoMeta.dateText(stampTime),
                                address = if (showAddress) address else null,
                                code = info.code
                            )
                            StampSaver.save(
                                context = context,
                                bitmap = bitmap,
                                takenAt = info.takenAt,
                                code = info.code,
                                userComment = userComment
                            )
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
                if (outcome.isSuccess) {
                    saved++
                    lastUri = outcome.getOrNull()
                } else {
                    failed++
                }
            }
            isSaving = false
            progress = null
            lastSavedUri = lastUri
            status = if (failed == 0 && saved > 0) {
                null
            } else {
                buildString {
                    append("$saved foto disimpan ke Pictures/Potreta")
                    if (failed > 0) append(", $failed gagal")
                }
            }
        }
    }

    fun consumeSavedUri() {
        lastSavedUri = null
    }

    private suspend fun loadPreview(uri: Uri) {
        val context = getApplication<Application>()
        previewJob?.cancel()
        previewBase?.let { runCatching { it.recycle() } }
        previewBase = null
        prepared = null
        preview = null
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
            addressUnavailable = showAddress && info.autoAddress == null && liveAddress.isNullOrBlank()
            refreshPreview()
        }.onFailure {
            status = it.message?.takeIf { message -> message.isNotBlank() }
                ?: "Gagal membaca foto"
        }
    }

    private fun drawStamp(bitmap: Bitmap, info: PreparedPhoto, stampTime: Long) {
        val address = addressFor(info, previewUri)
        OverlayRenderer.draw(
            canvas = Canvas(bitmap),
            width = bitmap.width,
            height = bitmap.height,
            time = PhotoMeta.timeText(stampTime),
            date = PhotoMeta.dateText(stampTime),
            address = if (showAddress) address else null,
            code = info.code
        )
    }

    private fun stampTimeFor(
        info: PreparedPhoto,
        now: Long,
        uri: Uri? = previewUri,
        source: StampTimeSource = timeSource
    ): Long = when (source) {
        StampTimeSource.PHOTO -> info.takenAt
        StampTimeSource.NOW -> now
        StampTimeSource.MANUAL -> {
            val manual = uri?.let { timeOverrides[it] } ?: manualTime
            manual.takeIf { it > 0L } ?: info.takenAt
        }
    }

    private fun addressFor(info: PreparedPhoto, uri: Uri? = previewUri): String? {
        val manual = (uri?.let { addressOverrides[it] } ?: manualAddress).trim()
        if (manual.isNotEmpty()) return manual
        if (useLiveLocation) {
            liveAddress?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return info.autoAddress?.takeIf { it.isNotBlank() }
    }

    private suspend fun preparePhoto(context: Application, uri: Uri): PreparedPhoto {
        val code = PhotoCode.of(context, uri)
        val takenAt = PhotoMeta.takenAt(context, uri)
        val autoAddress = PhotoMeta.location(context, uri)?.let { coordinates ->
            val key = "%.5f,%.5f".format(coordinates[0], coordinates[1])
            if (geocodeCache.containsKey(key)) {
                geocodeCache[key]
            } else {
                val resolved = AddressResolver.resolve(context, coordinates[0], coordinates[1])
                geocodeCache[key] = resolved
                resolved
            }
        }
        return PreparedPhoto(code, takenAt, autoAddress)
    }
}