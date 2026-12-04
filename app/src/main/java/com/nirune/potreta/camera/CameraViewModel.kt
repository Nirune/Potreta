package com.nirune.potreta.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nirune.potreta.R
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.stamp.BitmapLoader
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.PhotoFilter
import com.nirune.potreta.stamp.PhotoCode
import com.nirune.potreta.stamp.PhotoMeta
import com.nirune.potreta.stamp.StampSaver
import com.nirune.potreta.stamp.StampTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val tracker = LocationTracker(application.applicationContext)
    private val geocodeCache = HashMap<String, String?>()
    private val saveMutex = Mutex()
    private var geocodeJob: Job? = null
    private var coordinates: DoubleArray? = null
    private var fixTimeMillis = 0L
    var fixAccuracyMeters by mutableStateOf<Int?>(null)
        private set

    /** Last known fix, for the nearby-address picker. */
    val currentFixPoint: DoubleArray? get() = coordinates?.copyOf()
    private var activeSaves = 0

    var manualAddress by mutableStateOf("")
        private set
    var timeMode by mutableStateOf(CameraTimeMode.AUTO)
        private set
    var manualTime by mutableStateOf(0L)
        private set
    var template by mutableStateOf(StampTemplate.load(application))
        private set
    val watermark: Boolean get() = AppSettings.watermark
    var filter by mutableStateOf(PhotoFilter.load(application))
        private set
    /** True while the user holds the compare gesture: the live preview drops the filter. */
    var compareOriginal by mutableStateOf(false)
        private set
    val saveCoordinatesInExif: Boolean get() = AppSettings.saveGpsInExif
    var isMockDetected by mutableStateOf(false)
        private set
    var addressText by mutableStateOf<String?>(null)
        private set
    var hasFreshFix by mutableStateOf(false)
        private set
    var searching by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set

    private val _toasts = MutableSharedFlow<Int>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val toasts: SharedFlow<Int> = _toasts.asSharedFlow()

    /** Photo saved by the last capture, shown with share and open actions until dismissed. */
    var savedUris by mutableStateOf<List<Uri>>(emptyList())
        private set

    fun consumeSavedPhoto() {
        savedUris = emptyList()
    }

    val overlayAddress: String?
        get() {
            val manual = manualAddress.trim()
            if (isMockDetected) return manual.ifBlank { null }
            if (manual.isNotEmpty()) return manual
            return if (hasFreshFix) addressText else null
        }

    fun startLocation() {
        tracker.start { location -> onFix(location) }
    }

    fun stopLocation() {
        tracker.stop()
    }

    fun tick() {
        val fresh = coordinates != null &&
            System.currentTimeMillis() - fixTimeMillis <= LocationTracker.FRESH_LIMIT_MS
        hasFreshFix = fresh && !isMockDetected
        searching = !hasFreshFix && !isMockDetected && hasLocationPermission()
    }

    private fun hasLocationPermission(): Boolean {
        val context = getApplication<Application>()
        return androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun onManualAddressChanged(value: String) {
        manualAddress = value
    }

    fun onStampTimeConfirm(mode: CameraTimeMode, millis: Long) {
        timeMode = mode
        if (mode == CameraTimeMode.MANUAL) manualTime = millis
    }

    fun onTemplateChanged(value: StampTemplate) {
        template = value
        StampTemplate.save(getApplication(), value)
    }

    fun onFilterChanged(value: PhotoFilter) {
        filter = value
        PhotoFilter.save(getApplication(), value)
    }

    fun onCompareChanged(value: Boolean) {
        compareOriginal = value
    }

    fun onWatermarkChanged(value: Boolean) {
        AppSettings.setWatermark(getApplication(), value)
    }

    /** Time drawn on the stamp. Manual mode is frozen until the mode changes again. */
    fun stampTime(now: Long): Long =
        if (timeMode == CameraTimeMode.MANUAL) manualTime else now

    fun onSaveCoordinatesChanged(value: Boolean) {
        AppSettings.setSaveGpsInExif(getApplication(), value)
    }

    fun onCaptureError(message: String?) {
        _toasts.tryEmit(R.string.camera_capture_failed)
    }

    fun captureAndSave(jpeg: ByteArray, takenAt: Long, stampTime: Long, targetAspect: Float) {
        val address = overlayAddress
        val gps = if (saveCoordinatesInExif && !isMockDetected && hasFreshFix) {
            coordinates?.copyOf()
        } else {
            null
        }
        viewModelScope.launch {
            saveMutex.withLock {
                activeSaves++
                saving = true
                val result = withContext(Dispatchers.IO) {
                    runCatching { stampAndSave(jpeg, takenAt, stampTime, address, gps, targetAspect) }
                }
                result.onSuccess { uri ->
                    savedUris = listOf(uri)
                }.onFailure {
                    _toasts.tryEmit(R.string.camera_save_failed)
                }
                activeSaves--
                saving = activeSaves > 0
            }
        }
    }

    private fun onFix(location: android.location.Location) {
        if (LocationTracker.isMock(location)) {
            isMockDetected = true
            hasFreshFix = false
            searching = false
            addressText = null
            return
        }
        isMockDetected = false
        val fresh = System.currentTimeMillis() - location.time <= LocationTracker.FRESH_LIMIT_MS
        coordinates = doubleArrayOf(location.latitude, location.longitude)
        fixTimeMillis = location.time
        fixAccuracyMeters = if (location.accuracy > 0f) location.accuracy.roundToInt() else null
        hasFreshFix = fresh
        searching = !fresh
        if (fresh) resolveAddress(location.latitude, location.longitude)
    }

    private fun resolveAddress(latitude: Double, longitude: Double) {
        val fallback = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        addressText = fallback
        val key = String.format(Locale.US, "%.5f,%.5f", latitude, longitude)
        if (geocodeCache.containsKey(key)) {
            addressText = geocodeCache[key] ?: fallback
            return
        }
        geocodeJob?.cancel()
        geocodeJob = viewModelScope.launch {
            val context = getApplication<Application>()
            val resolved = withContext(Dispatchers.IO) {
                runCatching { PhotoMeta.reverseGeocode(context, latitude, longitude) }.getOrNull()
            }
            geocodeCache[key] = resolved
            if (hasFreshFix) addressText = resolved ?: fallback
        }
    }

    private fun stampAndSave(
        jpeg: ByteArray,
        takenAt: Long,
        stampTime: Long,
        address: String?,
        gps: DoubleArray?,
        targetAspect: Float
    ): Uri {
        val code = PhotoCode.ofBytes(jpeg)
        val decoded = BitmapLoader.decodeJpegBytes(jpeg)
        val bitmap = cropToAspect(decoded, targetAspect)
        try {
            filter.applyInPlace(bitmap)
            OverlayRenderer.draw(
                canvas = Canvas(bitmap),
                width = bitmap.width,
                height = bitmap.height,
                time = PhotoMeta.timeText(stampTime),
                date = PhotoMeta.dateText(stampTime),
                address = address,
                code = code,
                template = template,
                stampTimeMillis = stampTime,
                sourceBitmap = bitmap,
                iconContext = getApplication(),
                watermark = watermark,
                note = AppSettings.note,
                placement = AppSettings.placement
            )
            return StampSaver.save(
                context = getApplication(),
                bitmap = bitmap,
                takenAt = takenAt,
                code = code,
                userComment = StampSaver.USER_COMMENT_CAMERA,
                gps = gps
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (bitmap !== decoded && !decoded.isRecycled) decoded.recycle()
        }
    }

    /**
     * Center-crops the decoded photo to the visible preview aspect so the saved
     * image matches the preview (WYSIWYG) on every device orientation. When the
     * aspect already matches, the source bitmap is returned unchanged.
     */
    private fun cropToAspect(source: Bitmap, targetAspect: Float): Bitmap {
        if (targetAspect <= 0f) return source
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return source
        val currentAspect = width.toFloat() / height.toFloat()
        if (abs(currentAspect - targetAspect) < 0.002f) return source
        val cropWidth: Int
        val cropHeight: Int
        if (currentAspect > targetAspect) {
            cropHeight = height
            cropWidth = (height * targetAspect).roundToInt()
        } else {
            cropWidth = width
            cropHeight = (width / targetAspect).roundToInt()
        }
        val safeWidth = min(cropWidth, width).coerceAtLeast(1)
        val safeHeight = min(cropHeight, height).coerceAtLeast(1)
        val x = ((width - safeWidth) / 2).coerceAtLeast(0)
        val y = ((height - safeHeight) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(source, x, y, safeWidth, safeHeight)
    }

}

enum class CameraTimeMode { AUTO, MANUAL }