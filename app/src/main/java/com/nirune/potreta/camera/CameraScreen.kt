package com.nirune.potreta.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.AudioManager
import android.media.MediaActionSound
import android.util.Rational
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraInfo
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nirune.potreta.R
import com.nirune.potreta.presentation.ui.AddressPickerModel
import com.nirune.potreta.presentation.ui.AddressPickerView
import com.nirune.potreta.presentation.ui.FilterSheet
import com.nirune.potreta.presentation.ui.ManualAddressFavorites
import com.nirune.potreta.presentation.ui.NearbyPickerEntry
import com.nirune.potreta.presentation.ui.NoteDialog
import com.nirune.potreta.presentation.ui.ProvideTextToolbar
import com.nirune.potreta.presentation.ui.SavedBanner
import com.nirune.potreta.presentation.ui.TemplateSheet
import com.nirune.potreta.stamp.AppSettings
import com.nirune.potreta.presentation.ui.PlacementDialog
import com.nirune.potreta.presentation.ui.PlacementSource
import com.nirune.potreta.presentation.ui.placementSampleBackground
import com.nirune.potreta.stamp.OverlayRenderer
import com.nirune.potreta.stamp.localized
import com.nirune.potreta.stamp.PhotoFilter
import com.nirune.potreta.stamp.PhotoMeta
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PREVIEW_CODE_PLACEHOLDER = "00000000000000"
private const val OVERLAY_LONG_SIDE = 1600

private enum class FlashUiMode(val labelRes: Int, val contentDescRes: Int) {
    OFF(R.string.camera_flash_off, R.string.camera_flash_off_desc),
    AUTO(R.string.camera_flash_auto, R.string.camera_flash_auto_desc),
    ON(R.string.camera_flash_on, R.string.camera_flash_on_desc),
    TORCH(R.string.camera_flash_torch, R.string.camera_flash_torch_desc);

    fun toImageCapture(): Int = when (this) {
        AUTO -> ImageCapture.FLASH_MODE_AUTO
        ON -> ImageCapture.FLASH_MODE_ON
        else -> ImageCapture.FLASH_MODE_OFF
    }
}

@Composable
fun CameraScreen(viewModel: CameraViewModel, onOpenGallery: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val deviceRotation = rememberDeviceRotationDegrees()
    // Single source of truth: the same angle drives the stamp overlay and every
    // rotating control, so the icons always read upright with the stamp.
    val uiRotation = overlayRotation(deviceRotation)

    var lastToast by remember { mutableStateOf<Toast?>(null) }
    LaunchedEffect(Unit) {
        viewModel.toasts.collect { message ->
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                lastToast?.cancel()
                lastToast = Toast.makeText(context, message, Toast.LENGTH_SHORT).also { it.show() }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { lastToast?.cancel() }
    }

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraGranted = granted }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> locationGranted = result.values.any { it } }

    LaunchedEffect(Unit) {
        if (!cameraGranted) cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        if (!locationGranted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.startLocation()
                Lifecycle.Event.ON_STOP -> viewModel.stopLocation()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.startLocation()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopLocation()
        }
    }

    LaunchedEffect(locationGranted) {
        if (locationGranted) viewModel.startLocation()
    }

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
            viewModel.tick()
        }
    }

    if (!cameraGranted) {
        CameraPermissionScreen(
            onRequest = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenGallery = onOpenGallery
        )
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // TextureView mode so a hardware layer paint can colour the live preview.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val activeFilter = if (viewModel.compareOriginal) PhotoFilter.ORIGINAL else viewModel.filter
    // Always keep a hardware layer on the preview, even with no filter: a bare TextureView
    // flashes black when it leaves the screen, a layered one holds its last frame.
    LaunchedEffect(activeFilter) {
        val matrix = activeFilter.colorMatrix()
        previewView.setLayerType(
            View.LAYER_TYPE_HARDWARE,
            Paint().apply { if (matrix != null) colorFilter = ColorMatrixColorFilter(matrix) }
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableStateOf(FlashUiMode.OFF) }
    var flashLabel by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var ratio by remember { mutableStateOf(CameraRatio.load(context)) }
    var previousRatio by remember { mutableStateOf(ratio) }
    var showRatioPicker by remember { mutableStateOf(false) }
    var showAddressSheet by remember { mutableStateOf(false) }
    var showTimeSheet by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showPlacement by remember { mutableStateOf(false) }
    /** Still frame of the preview, taken when the position editor opens. */
    var placementShot by remember { mutableStateOf<Bitmap?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewUseCase by remember { mutableStateOf<Preview?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var containerPx by remember { mutableStateOf(IntSize.Zero) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var reticle by remember { mutableStateOf<ReticleState?>(null) }
    var reticleCounter by remember { mutableIntStateOf(0) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var zoomRange by remember { mutableStateOf(1f to 1f) }
    val executor = remember { ContextCompat.getMainExecutor(context) }

    val flashAvailable = lensFacing == CameraSelector.LENS_FACING_BACK &&
        camera?.cameraInfo?.hasFlashUnit() == true

    fun updateRatio(newRatio: CameraRatio) {
        if (newRatio == ratio) return
        previousRatio = ratio
        ratio = newRatio
        CameraRatio.save(context, newRatio)
    }

    // Portrait-locked activity: the on-screen preview box never rotates, so the
    // viewport rotation is fixed. ImageCapture.targetRotation handles device tilt.
    val fullBleed = ratio.isFull || ratio == CameraRatio.R9_16
    val containerReady = containerPx.width > 0 && containerPx.height > 0

    LaunchedEffect(lensFacing, ratio, containerReady) {
        // Rebind only once the preview surface has a valid size. Runs on the main
        // thread (composition scope) so CameraX bind calls are main-thread safe.
        if (!containerReady) return@LaunchedEffect
        // Ratio or lens change invalidates the previous focus session and reticle.
        reticle = null
        // Front camera has no torch/flash; reset torch mode on flip to front.
        if (lensFacing == CameraSelector.LENS_FACING_FRONT && flashMode == FlashUiMode.TORCH) {
            flashMode = FlashUiMode.OFF
        }
        runCatching { camera?.cameraControl?.cancelFocusAndMetering() }
        runCatching {
            val provider = awaitCameraProvider(context)
            cameraProvider = provider
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            val use16 = ratio.isFull || ratio == CameraRatio.R9_16
            val resolution = ResolutionSelector.Builder()
                .setAspectRatioStrategy(
                    if (use16) {
                        AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                    } else {
                        AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                    }
                )
                .build()
            val preview = Preview.Builder()
                .setResolutionSelector(resolution)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val capture = ImageCapture.Builder()
                .setResolutionSelector(resolution)
                .setFlashMode(flashMode.toImageCapture())
                .setTargetRotation(surfaceRotation(deviceRotation))
                .build()
            val viewport = ViewPort.Builder(viewportAspect(ratio, containerPx), Surface.ROTATION_0)
                .setScaleType(ViewPort.FILL_CENTER)
                .build()
            val group = UseCaseGroup.Builder()
                .addUseCase(preview)
                .addUseCase(capture)
                .setViewPort(viewport)
                .build()
            provider.unbindAll()
            camera = provider.bindToLifecycle(lifecycleOwner, selector, group)
            previewUseCase = preview
            imageCapture = capture
            cameraError = null
        }.onFailure { error ->
            android.util.Log.e("StampelCamera", "Rebind ratio ${ratio.name} failed", error)
            if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                lensFacing = CameraSelector.LENS_FACING_BACK
            } else if (ratio != previousRatio) {
                // Ratio rebind failed: fall back to the last known-good ratio.
                val fallback = previousRatio
                ratio = fallback
                CameraRatio.save(context, fallback)
                Toast.makeText(
                    context,
                    context.getString(R.string.camera_ratio_unsupported),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                cameraError = error.message
                    ?: context.getString(R.string.camera_unavailable)
                imageCapture = null
            }
        }
    }

    LaunchedEffect(flashMode, camera) {
        val capture = imageCapture
        val cam = camera
        if (capture != null) {
            capture.flashMode = flashMode.toImageCapture()
        }
        val hasFlashUnit = cam?.cameraInfo?.hasFlashUnit() == true
        when (flashMode) {
            FlashUiMode.TORCH -> {
                if (cam == null || !hasFlashUnit) {
                    flashMode = FlashUiMode.OFF
                } else {
                    try {
                        val torchFuture = cam.cameraControl.enableTorch(true)
                        torchFuture.addListener({
                            try {
                                torchFuture.get()
                            } catch (t: Throwable) {
                                flashMode = FlashUiMode.OFF
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.camera_torch_failed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }, executor)
                    } catch (t: Throwable) {
                        flashMode = FlashUiMode.OFF
                        Toast.makeText(
                            context,
                            context.getString(R.string.camera_torch_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            else -> {
                if (cam != null && hasFlashUnit) {
                    runCatching { cam.cameraControl.enableTorch(false) }
                }
            }
        }
    }

    LaunchedEffect(deviceRotation) {
        imageCapture?.targetRotation = surfaceRotation(deviceRotation)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { camera?.cameraControl?.cancelFocusAndMetering() }
            reticle = null
            // Torch must never stay on when the camera screen is left.
            runCatching { camera?.cameraControl?.enableTorch(false) }
            runCatching { cameraProvider?.unbindAll() }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                runCatching { camera?.cameraControl?.cancelFocusAndMetering() }
                reticle = null
                flashMode = FlashUiMode.OFF
                runCatching { camera?.cameraControl?.enableTorch(false) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // System may kill the torch (low battery, heat). Mirror that in the UI mode.
    DisposableEffect(camera, lifecycleOwner) {
        val info = camera?.cameraInfo
        val torchObserver = androidx.lifecycle.Observer<Int> { state ->
            // CameraInfo.TORCH_STATE_OFF == 0 in this CameraX version.
            if (state == 0 && flashMode == FlashUiMode.TORCH) {
                flashMode = FlashUiMode.OFF
            }
        }
        info?.torchState?.observe(lifecycleOwner, torchObserver)
        onDispose { info?.torchState?.removeObserver(torchObserver) }
    }

    // Follow the camera's zoom limits; a rebind (lens or ratio change) starts again at its value.
    DisposableEffect(camera, lifecycleOwner) {
        val info = camera?.cameraInfo
        val observer = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { state ->
            zoomRange = state.minZoomRatio to state.maxZoomRatio
            zoomRatio = state.zoomRatio
        }
        info?.zoomState?.observe(lifecycleOwner, observer)
        onDispose { info?.zoomState?.removeObserver(observer) }
    }

    fun setZoom(value: Float) {
        val cam = camera ?: return
        val (min, max) = zoomRange
        if (max <= min) return
        val target = value.coerceIn(min, max)
        zoomRatio = target
        runCatching { cam.cameraControl.setZoomRatio(target) }
    }

    LaunchedEffect(viewModel.savedUris) {
        if (viewModel.savedUris.isEmpty()) return@LaunchedEffect
        delay(5_000L)
        viewModel.consumeSavedPhoto()
    }

    // Self timer. The holder always keeps the newest shutter action, so the shot uses the
    // rotation and settings that are current when the countdown ends.
    var countdown by remember { mutableIntStateOf(0) }
    val timedShot = remember { object { var run: () -> Unit = {} } }
    // System shutter click, silent when the phone is on vibrate or silent.
    val shutterClick = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }
    DisposableEffect(shutterClick) { onDispose { shutterClick.release() } }
    fun playShutter() {
        if (!AppSettings.shutterSound) return
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        shutterClick.play(MediaActionSound.SHUTTER_CLICK)
    }

    fun withTimer(shot: () -> Unit): () -> Unit {
        timedShot.run = shot
        return {
            when {
                countdown > 0 -> countdown = 0
                AppSettings.timerSeconds > 0 -> countdown = AppSettings.timerSeconds
                else -> shot()
            }
        }
    }
    LaunchedEffect(lensFacing, ratio) { countdown = 0 }
    LaunchedEffect(countdown) {
        if (countdown <= 0) return@LaunchedEffect
        delay(1_000L)
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            countdown = 0
        } else if (countdown == 1) {
            countdown = 0
            timedShot.run()
        } else {
            countdown -= 1
        }
    }

    fun triggerFocus(offset: Offset) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS).build()
        // Front/fixed-focus cameras reject metering; show nothing and stay silent.
        if (!cam.cameraInfo.isFocusMeteringSupported(action)) return
        val id = ++reticleCounter
        reticle = ReticleState(id, offset, ReticleStatus.PENDING)
        runCatching { cam.cameraControl.cancelFocusAndMetering() }
        val future = try {
            cam.cameraControl.startFocusAndMetering(action)
        } catch (t: Throwable) {
            if (reticle?.id == id) {
                reticle = reticle?.copy(status = ReticleStatus.FAIL)
            }
            return
        }
        future.addListener({
            try {
                val result = future.get()
                if (reticle?.id == id) {
                    reticle = reticle?.copy(
                        status = if (result.isFocusSuccessful) {
                            ReticleStatus.SUCCESS
                        } else {
                            ReticleStatus.FAIL
                        }
                    )
                }
            } catch (t: Throwable) {
                // OperationCanceledException on rebind/new tap: just settle this reticle.
                if (reticle?.id == id) {
                    reticle = reticle?.copy(status = ReticleStatus.FAIL)
                }
            }
        }, executor)
    }

    val address = viewModel.overlayAddress
    val stampTime = viewModel.stampTime(now)
    val minuteTick = stampTime / 60_000

    // Portrait-locked UI: the preview box is always portrait-oriented. The final
    // photo aspect (used for the stamp bitmap and the saved crop) swaps with tilt.
    val overlayLandscape = deviceRotation == 90 || deviceRotation == 270
    val boxAspect = photoAspectFor(ratio, landscape = false, containerPx)
    val photoAspect = photoAspectFor(ratio, overlayLandscape, containerPx)
    val overlayShortSide = (OVERLAY_LONG_SIDE * boxAspect).roundToInt().coerceAtLeast(1)
    val overlayWidth = (
        if (overlayLandscape) OVERLAY_LONG_SIDE else overlayShortSide
        ).coerceAtLeast(1)
    val overlayHeight = (
        if (overlayLandscape) overlayShortSide else OVERLAY_LONG_SIDE
        ).coerceAtLeast(1)

    val overlay by produceState<ImageBitmap?>(
        initialValue = null,
        overlayWidth,
        overlayHeight,
        minuteTick,
        address,
        viewModel.hasFreshFix,
        viewModel.isMockDetected,
        viewModel.timeMode,
        viewModel.manualTime,
        viewModel.template,
        viewModel.watermark,
        AppSettings.note,
        AppSettings.placement
    ) {
        value = withContext(Dispatchers.Default) {
            val bitmap = Bitmap.createBitmap(overlayWidth, overlayHeight, Bitmap.Config.ARGB_8888)
            OverlayRenderer.draw(
                canvas = Canvas(bitmap),
                width = overlayWidth,
                height = overlayHeight,
                time = PhotoMeta.timeText(stampTime),
                date = PhotoMeta.dateText(stampTime),
                address = address,
                code = PREVIEW_CODE_PLACEHOLDER,
                template = viewModel.template,
                stampTimeMillis = stampTime,
                iconContext = context,
                watermark = viewModel.watermark,
                note = AppSettings.note,
                placement = AppSettings.placement
            )
            bitmap.asImageBitmap()
        }
    }

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val flashAlpha = remember { Animatable(0f) }
    val triggerFlash: () -> Unit = {
        scope.launch {
            flashAlpha.snapTo(0f)
            flashAlpha.animateTo(0.6f, tween(durationMillis = 80))
            flashAlpha.animateTo(0f, tween(durationMillis = 120))
        }
    }

    Scaffold(
        bottomBar = {
            com.nirune.potreta.presentation.ui.StampelBottomBar(
                selected = "camera",
                onSelectGallery = onOpenGallery,
                onSelectCamera = {}
            )
        },
        containerColor = Color.Black
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { containerPx = it }
        ) {
            if (!fullBleed) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CameraTopBar(
                        flashMode = flashMode,
                        flashLabel = flashLabel,
                        flashAvailable = flashAvailable,
                        ratioLabel = stringResource(ratio.labelRes),
                        uiRotation = uiRotation,
                        onFlashClick = {
                            val next = when (flashMode) {
                                FlashUiMode.OFF -> FlashUiMode.AUTO
                                FlashUiMode.AUTO -> FlashUiMode.ON
                                FlashUiMode.ON -> FlashUiMode.TORCH
                                else -> FlashUiMode.OFF
                            }
                            flashLabel = System.currentTimeMillis() to next.labelRes
                            flashMode = next
                        },
                        onTemplateClick = { showTemplateSheet = true },
                        filterActive = viewModel.filter != PhotoFilter.ORIGINAL,
                        onFilterClick = { showFilterSheet = true },
                        onRatioClick = { showRatioPicker = true },
                        onSwitchCamera = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val boxHeight = minOf(maxHeight, maxWidth / boxAspect)
                            val boxWidth = boxHeight * boxAspect
                            Box(
                                modifier = Modifier
                                    .width(boxWidth)
                                    .height(boxHeight)
                                    .clip(RoundedCornerShape(16.dp))
                            ) {
                                PreviewContent(
                                    previewView = previewView,
                                    flashAlpha = flashAlpha.value,
                                    overlay = overlay,
                                    deviceRotation = deviceRotation,
                                    reticle = reticle,
                                    onReticleFinished = { reticle = null },
                                    onTap = ::triggerFocus,
                                    zoomRatio = zoomRatio,
                                    zoomRange = zoomRange,
                                    onZoomBy = { factor -> setZoom(zoomRatio * factor) },
                                    onZoomSelect = ::setZoom,
                                    savedUris = viewModel.savedUris,
                                    countdown = countdown
                                )
                            }
                        }
                    }
                    CameraBottomZone(
                        viewModel = viewModel,
                        cameraError = cameraError,
                        uiRotation = uiRotation,
                        showAddressSheet = {
                            showTimeSheet = false
                            showAddressSheet = true
                        },
                        showTimeSheet = {
                            showAddressSheet = false
                            showTimeSheet = true
                        },
                        onManualTime = viewModel.timeMode == CameraTimeMode.MANUAL,
                        onShutter = withTimer {
                            val capture = imageCapture ?: return@withTimer
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            playShutter()
                            triggerFlash()
                            capture.targetRotation = surfaceRotation(deviceRotation)
                            val takenAt = System.currentTimeMillis()
                            capture.takePicture(
                                executor,
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val buffer = image.planes[0].buffer
                                            val bytes = ByteArray(buffer.remaining())
                                            buffer.get(bytes)
                                            viewModel.captureAndSave(
                                                bytes,
                                                takenAt,
                                                viewModel.stampTime(takenAt),
                                                photoAspect
                                            )
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        viewModel.onCaptureError(exception.message)
                                    }
                                }
                            )
                        }
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    PreviewContent(
                        previewView = previewView,
                        flashAlpha = flashAlpha.value,
                        overlay = overlay,
                        deviceRotation = deviceRotation,
                        reticle = reticle,
                        onReticleFinished = { reticle = null },
                        onTap = ::triggerFocus,
                        zoomRatio = zoomRatio,
                        zoomRange = zoomRange,
                        onZoomBy = { factor -> setZoom(zoomRatio * factor) },
                        onZoomSelect = ::setZoom,
                        savedUris = viewModel.savedUris,
                        countdown = countdown
                    )
                    CameraTopBar(
                        flashMode = flashMode,
                        flashLabel = flashLabel,
                        flashAvailable = flashAvailable,
                        ratioLabel = stringResource(ratio.labelRes),
                        uiRotation = uiRotation,
                        onFlashClick = {
                            val next = when (flashMode) {
                                FlashUiMode.OFF -> FlashUiMode.AUTO
                                FlashUiMode.AUTO -> FlashUiMode.ON
                                FlashUiMode.ON -> FlashUiMode.TORCH
                                else -> FlashUiMode.OFF
                            }
                            flashLabel = System.currentTimeMillis() to next.labelRes
                            flashMode = next
                        },
                        onTemplateClick = { showTemplateSheet = true },
                        filterActive = viewModel.filter != PhotoFilter.ORIGINAL,
                        onFilterClick = { showFilterSheet = true },
                        onRatioClick = { showRatioPicker = true },
                        onSwitchCamera = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                    )
                    CameraBottomZone(
                        viewModel = viewModel,
                        cameraError = cameraError,
                        uiRotation = uiRotation,
                        showAddressSheet = {
                            showTimeSheet = false
                            showAddressSheet = true
                        },
                        showTimeSheet = {
                            showAddressSheet = false
                            showTimeSheet = true
                        },
                        onManualTime = viewModel.timeMode == CameraTimeMode.MANUAL,
                        onShutter = withTimer {
                            val capture = imageCapture ?: return@withTimer
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            playShutter()
                            triggerFlash()
                            capture.targetRotation = surfaceRotation(deviceRotation)
                            val takenAt = System.currentTimeMillis()
                            capture.takePicture(
                                executor,
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val buffer = image.planes[0].buffer
                                            val bytes = ByteArray(buffer.remaining())
                                            buffer.get(bytes)
                                            viewModel.captureAndSave(
                                                bytes,
                                                takenAt,
                                                viewModel.stampTime(takenAt),
                                                photoAspect
                                            )
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        viewModel.onCaptureError(exception.message)
                                    }
                                }
                            )
                        },
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
            }

            if (showRatioPicker) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { showRatioPicker = false }
                )
                RatioPill(
                    selected = ratio,
                    onSelect = { picked ->
                        updateRatio(picked)
                        scope.launch {
                            delay(250)
                            showRatioPicker = false
                        }
                    },
                    uiRotation = uiRotation,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
                )
            }
        }
    }

    if (showAddressSheet) {
        CameraAddressSheet(
            manualAddress = viewModel.manualAddress,
            saveCoordinates = viewModel.saveCoordinatesInExif,
            nearbyPoint = viewModel.currentFixPoint,
            nearbyAccuracyMeters = viewModel.fixAccuracyMeters,
            onManualAddressChanged = viewModel::onManualAddressChanged,
            onSaveCoordinatesChanged = viewModel::onSaveCoordinatesChanged,
            onDismiss = { showAddressSheet = false }
        )
    }

    if (showTimeSheet) {
        CameraTimeSheet(
            mode = viewModel.timeMode,
            manualTime = viewModel.manualTime,
            onConfirm = { mode, millis ->
                viewModel.onStampTimeConfirm(mode, millis)
                showTimeSheet = false
            },
            onDismiss = { showTimeSheet = false }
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
            load = {
                val background = placementShot ?: placementSampleBackground()
                val layer = OverlayRenderer.layer(
                    width = background.width,
                    height = background.height,
                    time = PhotoMeta.timeText(stampTime),
                    date = PhotoMeta.dateText(stampTime),
                    address = address ?: context.localized().getString(R.string.template_preview_address),
                    code = PREVIEW_CODE_PLACEHOLDER,
                    template = viewModel.template,
                    stampTimeMillis = stampTime,
                    iconContext = context
                )
                PlacementSource(background, layer)
            },
            onConfirm = {
                AppSettings.setPlacement(context, it)
                showPlacement = false
            },
            onDismiss = {
                showPlacement = false
            }
        )
    }

    if (showTemplateSheet) {
        TemplateSheet(
            selected = viewModel.template,
            watermark = viewModel.watermark,
            onWatermarkChange = viewModel::onWatermarkChanged,
            onEditPlacement = {
                placementShot = previewView.bitmap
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
private fun PreviewContent(
    previewView: PreviewView,
    flashAlpha: Float,
    overlay: ImageBitmap?,
    deviceRotation: Int,
    reticle: ReticleState?,
    onReticleFinished: () -> Unit,
    onTap: (Offset) -> Unit,
    zoomRatio: Float,
    zoomRange: Pair<Float, Float>,
    onZoomBy: (Float) -> Unit,
    onZoomSelect: (Float) -> Unit,
    savedUris: List<android.net.Uri>,
    countdown: Int
) {
    val zoomBy by rememberUpdatedState(onZoomBy)
    Box(modifier = Modifier.fillMaxSize()) {
        // Detach from any previous holder before this node re-attaches the view.
        // Ratio switches between the normal and full-bleed layouts recreate this
        // AndroidView node, and reusing the same PreviewView instance would crash
        // with "child already has a parent" without this guard.
        AndroidView(
            factory = {
                (previewView.parent as? ViewGroup)?.removeView(previewView)
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = flashAlpha }
                .background(Color.Black)
        )
        overlay?.let { image ->
            RotatingOverlay(
                bitmap = image,
                rotationDegrees = overlayRotation(deviceRotation),
                modifier = Modifier.fillMaxSize()
            )
        }
        // Composition guide on the preview only; it is never drawn into the saved photo.
        if (AppSettings.showGrid) GridLines(modifier = Modifier.fillMaxSize())
        // Focus reticle sits above the stamp overlay and below the controls.
        FocusReticle(reticle = reticle, onFinished = onReticleFinished)
        // Transparent surface: consumes taps only inside the preview area, so the
        // stamp overlay never intercepts them and taps outside never reach here.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset -> onTap(offset) }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) zoomBy(zoom) }
                }
        )
        // Controls sit above the gesture surface so their taps are not treated as focus taps.
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GridToggle()
            NoteButton()
            TimerButton()
        }
        ZoomControls(
            ratio = zoomRatio,
            minRatio = zoomRange.first,
            maxRatio = zoomRange.second,
            rotationDegrees = overlayRotation(deviceRotation),
            onSelect = onZoomSelect,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        )
        if (countdown > 0) {
            Text(
                text = countdown.toString(),
                color = Color.White,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Bold,
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.6f),
                        blurRadius = 24f
                    )
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .rotate(overlayRotation(deviceRotation).toFloat())
            )
        }
        if (savedUris.isNotEmpty()) {
            SavedBanner(
                message = stringResource(R.string.camera_saved),
                uris = savedUris,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp)
            )
        }
    }
}

/** Turns the 3x3 guide on or off from the preview; yellow while on, same setting as in Settings. */
@Composable
private fun GridToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val on = AppSettings.showGrid
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { AppSettings.setShowGrid(context, !on) },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_grid),
            contentDescription = stringResource(R.string.settings_grid),
            modifier = Modifier.size(22.dp),
            colorFilter = ColorFilter.tint(if (on) Color(0xFFF5B800) else Color.White)
        )
    }
}

/** Opens the stamp note editor; yellow while a note is set. */
@Composable
private fun NoteButton() {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { editing = true },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_note),
            contentDescription = stringResource(R.string.note_title),
            modifier = Modifier.size(22.dp),
            colorFilter = ColorFilter.tint(
                if (AppSettings.note.isNotEmpty()) Color(0xFFF5B800) else Color.White
            )
        )
    }
    if (editing) {
        NoteDialog(
            initial = AppSettings.note,
            onConfirm = {
                AppSettings.setNote(context, it)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}

/** Cycles the self timer; shows the seconds in yellow while it is on. */
@Composable
private fun TimerButton() {
    val context = LocalContext.current
    val seconds = AppSettings.timerSeconds
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { AppSettings.cycleTimer(context) },
        contentAlignment = Alignment.Center
    ) {
        if (seconds == 0) {
            Image(
                painter = painterResource(id = R.drawable.ic_timer),
                contentDescription = stringResource(R.string.camera_timer),
                modifier = Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(Color.White)
            )
        } else {
            Text(
                text = "${seconds}s",
                color = Color(0xFFF5B800),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Rule of thirds: two vertical and two horizontal hairlines. */
@Composable
private fun GridLines(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val stroke = 1.dp.toPx()
        for (i in 1..2) {
            val x = size.width * i / 3f
            val y = size.height * i / 3f
            // A faint dark edge under the white line keeps it visible on bright scenes.
            drawLine(Color.Black.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, size.height), stroke * 2f)
            drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), stroke * 2f)
            drawLine(Color.White.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, size.height), stroke)
            drawLine(Color.White.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), stroke)
        }
    }
}

private enum class ReticleStatus { PENDING, SUCCESS, FAIL }

private data class ReticleState(
    val id: Int,
    val position: Offset,
    val status: ReticleStatus
)

@Composable
private fun FocusReticle(reticle: ReticleState?, onFinished: () -> Unit) {
    if (reticle == null) return
    val density = LocalDensity.current
    val reticleSizePx = with(density) { 72.dp.toPx() }
    val cornerPx = with(density) { 18.dp.toPx() }
    val strokePx = with(density) { 2.dp.toPx() }
    val scale = remember { Animatable(1.3f) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(reticle.id) {
        scale.snapTo(1.3f)
        alpha.snapTo(1f)
        scale.animateTo(1.0f, tween(durationMillis = 150))
    }
    LaunchedEffect(reticle.id, reticle.status) {
        when (reticle.status) {
            ReticleStatus.PENDING -> Unit
            ReticleStatus.SUCCESS -> {
                delay(1000)
                alpha.animateTo(0f, tween(durationMillis = 200))
                onFinished()
            }
            ReticleStatus.FAIL -> {
                alpha.animateTo(0f, tween(durationMillis = 150))
                onFinished()
            }
        }
    }
    val color = if (reticle.status == ReticleStatus.SUCCESS) {
        Color(0xFFF5B800)
    } else {
        Color.White
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val half = reticleSizePx / 2f
        // Clamp so the bracket never leaves the preview bounds.
        val cx = reticle.position.x.coerceIn(half, size.width - half)
        val cy = reticle.position.y.coerceIn(half, size.height - half)
        val drawColor = color.copy(alpha = color.alpha * alpha.value)
        val strokeStyle = Stroke(width = strokePx)
        scale(scale = scale.value, pivot = Offset(cx, cy)) {
            val left = cx - half
            val top = cy - half
            val right = cx + half
            val bottom = cy + half
            val topLeft = Path().apply {
                moveTo(left, top + cornerPx)
                lineTo(left, top)
                lineTo(left + cornerPx, top)
            }
            val topRight = Path().apply {
                moveTo(right - cornerPx, top)
                lineTo(right, top)
                lineTo(right, top + cornerPx)
            }
            val bottomLeft = Path().apply {
                moveTo(left, bottom - cornerPx)
                lineTo(left, bottom)
                lineTo(left + cornerPx, bottom)
            }
            val bottomRight = Path().apply {
                moveTo(right - cornerPx, bottom)
                lineTo(right, bottom)
                lineTo(right, bottom - cornerPx)
            }
            listOf(topLeft, topRight, bottomLeft, bottomRight).forEach { path ->
                drawPath(path = path, color = drawColor, style = strokeStyle)
            }
        }
    }
}

@Composable
private fun CameraTopBar(
    flashMode: FlashUiMode,
    flashLabel: Pair<Long, Int>?,
    flashAvailable: Boolean,
    ratioLabel: String,
    uiRotation: Int,
    onFlashClick: () -> Unit,
    onTemplateClick: () -> Unit,
    filterActive: Boolean,
    onFilterClick: () -> Unit,
    onRatioClick: () -> Unit,
    onSwitchCamera: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OrientationRotator(degrees = uiRotation) {
            Box {
                FlashIconButton(
                    flashMode = flashMode,
                    available = flashAvailable,
                    onClick = onFlashClick
                )
                if (flashLabel != null) {
                    FlashModeLabel(
                        text = stringResource(flashLabel.second),
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        OrientationRotator(degrees = uiRotation) {
            IconCircleButton(
                drawableRes = R.drawable.ic_template,
                contentDescription = stringResource(R.string.common_template),
                enabled = true,
                onClick = onTemplateClick
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        OrientationRotator(degrees = uiRotation) {
            IconCircleButton(
                drawableRes = R.drawable.ic_filter,
                contentDescription = stringResource(R.string.common_filter),
                enabled = true,
                tint = if (filterActive) Color(0xFFF5B800) else Color.White,
                onClick = onFilterClick
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        OrientationRotator(degrees = uiRotation) {
            RatioChip(label = ratioLabel, onClick = onRatioClick)
        }
        Spacer(modifier = Modifier.weight(1f))
        OrientationRotator(degrees = uiRotation) {
            IconCircleButton(
                drawableRes = R.drawable.ic_switch_camera,
                contentDescription = stringResource(R.string.camera_switch_lens),
                enabled = true,
                onClick = onSwitchCamera
            )
        }
    }
}

@Composable
private fun FlashIconButton(
    flashMode: FlashUiMode,
    available: Boolean,
    onClick: () -> Unit
) {
    val drawableRes = when (flashMode) {
        FlashUiMode.OFF -> R.drawable.ic_flash_off
        FlashUiMode.TORCH -> R.drawable.ic_torch
        else -> R.drawable.ic_flash_on
    }
    val tint = if (flashMode == FlashUiMode.TORCH) {
        Color(0xFFF5B800)
    } else {
        Color.White
    }
    Box(contentAlignment = Alignment.Center) {
        IconCircleButton(
            drawableRes = drawableRes,
            contentDescription = stringResource(flashMode.contentDescRes),
            enabled = available,
            alpha = if (available) 1f else 0.4f,
            tint = tint,
            onClick = onClick
        )
        if (available && flashMode == FlashUiMode.AUTO) {
            Text(
                text = "A",
                color = Color(0xFFF5B800),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 2.dp)
            )
        }
    }
}

@Composable
private fun FlashModeLabel(text: String, modifier: Modifier = Modifier) {
    val labelAlpha = remember { Animatable(0f) }
    LaunchedEffect(text) {
        labelAlpha.snapTo(1f)
        delay(1000)
        labelAlpha.animateTo(0f, tween(durationMillis = 300))
    }
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .offset(y = 46.dp)
            .graphicsLayer { alpha = labelAlpha.value }
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun IconCircleButton(
    drawableRes: Int,
    contentDescription: String,
    enabled: Boolean,
    alpha: Float = 1f,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Color.Black.copy(alpha = 0.30f), CircleShape)
        )
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(28.dp),
            colorFilter = ColorFilter.tint(tint.copy(alpha = alpha))
        )
    }
}

@Composable
private fun RatioChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.30f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.6f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f
                )
            )
        )
    }
}

@Composable
private fun RatioPill(
    selected: CameraRatio,
    onSelect: (CameraRatio) -> Unit,
    uiRotation: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xCC1A1A1A))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraRatio.entries.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                OrientationRotator(degrees = uiRotation) {
                    Text(
                        text = stringResource(option.labelRes),
                        color = if (active) Color.White else Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun OrientationRotator(degrees: Int, content: @Composable () -> Unit) {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(degrees) {
        val current = ((target % 360f) + 360f) % 360f
        val delta = ((degrees - current + 540f) % 360f) - 180f
        target += delta
    }
    val angle by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 200),
        label = "orientation"
    )
    Box(modifier = Modifier.graphicsLayer { rotationZ = angle }) {
        content()
    }
}

@Composable
private fun CameraBottomZone(
    viewModel: CameraViewModel,
    cameraError: String?,
    uiRotation: Int,
    showAddressSheet: () -> Unit,
    showTimeSheet: () -> Unit,
    onManualTime: Boolean,
    onShutter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (viewModel.isMockDetected) {
            StatusText(
                text = stringResource(R.string.camera_fake_location),
                color = Color(0xFFFFD54F)
            )
        } else if (viewModel.searching) {
            StatusText(
                text = stringResource(R.string.camera_searching_location),
                color = Color.White
            )
        }
        if (cameraError != null) {
            StatusText(text = cameraError, color = Color(0xFFFF8A80))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OrientationRotator(degrees = uiRotation) {
                LocationButton(
                    hasManual = viewModel.manualAddress.isNotBlank(),
                    onClick = showAddressSheet
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            ShutterButton(onClick = onShutter, showProgress = viewModel.saving)
            Spacer(modifier = Modifier.weight(1f))
            OrientationRotator(degrees = uiRotation) {
                ClockButton(hasManual = onManualTime, onClick = showTimeSheet)
            }
        }
    }
}

@Composable
private fun LocationButton(hasManual: Boolean, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.30f), CircleShape)
            )
            Image(
                painter = painterResource(id = R.drawable.ic_location),
                contentDescription = stringResource(R.string.camera_address_options),
                modifier = Modifier.size(28.dp),
                colorFilter = ColorFilter.tint(Color.White)
            )
        }
        if (hasManual) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .align(Alignment.TopEnd)
                    .background(Color(0xFFF5B800), CircleShape)
            )
        }
    }
}

@Composable
private fun ClockButton(hasManual: Boolean, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color.Black.copy(alpha = 0.30f), CircleShape)
            )
            Image(
                painter = painterResource(id = R.drawable.ic_clock),
                contentDescription = stringResource(R.string.camera_stamp_time),
                modifier = Modifier.size(28.dp),
                colorFilter = ColorFilter.tint(Color.White)
            )
        }
        if (hasManual) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .align(Alignment.TopEnd)
                    .background(Color(0xFFF5B800), CircleShape)
            )
        }
    }
}

@Composable
private fun StatusText(text: String, color: Color) {
    Text(text = text, color = color, style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraAddressSheet(
    manualAddress: String,
    saveCoordinates: Boolean,
    nearbyPoint: DoubleArray?,
    nearbyAccuracyMeters: Int?,
    onManualAddressChanged: (String) -> Unit,
    onSaveCoordinatesChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickerModel = remember { AddressPickerModel(context.applicationContext, scope) }
    var showPicker by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        ),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        ProvideTextToolbar {
            if (showPicker) {
                AddressPickerView(
                    model = pickerModel,
                    photoGps = null,
                    cameraPoint = nearbyPoint,
                    cameraAccuracyMeters = nearbyAccuracyMeters,
                    onPick = { text ->
                        onManualAddressChanged(text)
                        showPicker = false
                    },
                    onDismiss = { showPicker = false }
                )
            } else {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.camera_address_options),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = manualAddress,
                    onValueChange = onManualAddressChanged,
                    label = { Text(stringResource(R.string.manual_address_hint)) },
                    supportingText = { Text(stringResource(R.string.camera_address_helper)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = 3
                )
                NearbyPickerEntry(onClick = { showPicker = true })
                ManualAddressFavorites(
                    currentText = manualAddress,
                    onPick = onManualAddressChanged
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.camera_save_exif),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = saveCoordinates,
                        onCheckedChange = onSaveCoordinatesChanged
                    )
                }
                Button(
                    onClick = onDismiss,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraTimeSheet(
    mode: CameraTimeMode,
    manualTime: Long,
    onConfirm: (CameraTimeMode, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var draftMode by rememberSaveable { mutableStateOf(mode.name) }
    var draftTime by rememberSaveable {
        mutableStateOf(
            if (mode == CameraTimeMode.MANUAL && manualTime > 0L) manualTime
            else System.currentTimeMillis()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val selectedMode = CameraTimeMode.valueOf(draftMode)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        ),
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
                text = stringResource(R.string.camera_stamp_time),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            CameraTimeOptionRow(
                label = stringResource(R.string.camera_time_auto),
                selected = selectedMode == CameraTimeMode.AUTO,
                onClick = { draftMode = CameraTimeMode.AUTO.name }
            )
            CameraTimeOptionRow(
                label = stringResource(R.string.common_manual),
                selected = selectedMode == CameraTimeMode.MANUAL,
                onClick = {
                    if (draftMode != CameraTimeMode.MANUAL.name) {
                        draftTime = System.currentTimeMillis()
                    }
                    draftMode = CameraTimeMode.MANUAL.name
                }
            )
            if (selectedMode == CameraTimeMode.MANUAL) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CameraTimeValueRow(
                        label = stringResource(R.string.common_date),
                        value = PhotoMeta.dateText(draftTime),
                        onClick = { showDatePicker = true }
                    )
                    CameraTimeValueRow(
                        label = stringResource(R.string.common_hour),
                        value = PhotoMeta.timeText(draftTime),
                        onClick = { showTimePicker = true }
                    )
                }
            }
            Button(
                onClick = { onConfirm(selectedMode, draftTime) },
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
                        text = stringResource(R.string.common_hour),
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
private fun CameraTimeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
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
private fun CameraTimeValueRow(label: String, value: String, onClick: () -> Unit) {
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
            color = MaterialTheme.colorScheme.onSurface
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

private fun viewportAspect(ratio: CameraRatio, container: IntSize): Rational {
    val safe: (Int, Int) -> Rational = { w, h ->
        if (w > 0 && h > 0) Rational(w, h) else Rational(9, 16)
    }
    return when (ratio) {
        CameraRatio.R1_1 -> Rational(1, 1)
        CameraRatio.R3_4 -> Rational(3, 4)
        CameraRatio.R9_16 -> Rational(9, 16)
        CameraRatio.FULL -> safe(container.width, container.height)
    }
}

private fun photoAspectFor(ratio: CameraRatio, landscape: Boolean, container: IntSize): Float {
    val containerAspect = if (container.width > 0 && container.height > 0) {
        container.width.toFloat() / container.height
    } else {
        9f / 16f
    }
    val portrait = when (ratio) {
        CameraRatio.R1_1 -> 1f
        CameraRatio.R3_4 -> 3f / 4f
        CameraRatio.R9_16 -> 9f / 16f
        CameraRatio.FULL -> containerAspect
    }.coerceAtLeast(1f / 100f)
    return if (landscape) 1f / portrait else portrait
}

/** Rotates the physical device into a Surface rotation used by CameraX. */
private fun surfaceRotation(degrees: Int): Int = when (((degrees % 360) + 360) % 360) {
    90 -> Surface.ROTATION_270
    180 -> Surface.ROTATION_180
    270 -> Surface.ROTATION_90
    else -> Surface.ROTATION_0
}

/** Preview is portrait-locked, so the stamp bitmap is rotated the opposite way. */
private fun overlayRotation(degrees: Int): Int = ((360 - (degrees % 360)) % 360)

/**
 * Tracks the physical device rotation while the camera screen is started.
 * Quantized to 0/90/180/270 with a 15 degree hysteresis around every boundary so
 * the value does not flicker near 45/135/225/315. ORIENTATION_UNKNOWN keeps the
 * last value (phone lying flat).
 */
@Composable
private fun rememberDeviceRotationDegrees(): Int {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var rotation by remember { mutableIntStateOf(0) }
    val listener = remember(context) {
        object : OrientationEventListener(context) {
            private var bucket = 0
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val delta = ((orientation - bucket + 540) % 360) - 180
                if (abs(delta) >= 60) {
                    bucket = ((orientation + 45) / 90 * 90) % 360
                    rotation = bucket
                }
            }
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> listener.enable()
                Lifecycle.Event.ON_STOP -> listener.disable()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            listener.enable()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            listener.disable()
        }
    }
    return rotation
}

/**
 * Draws the stamp bitmap rotated to the physical device rotation, scaled to cover
 * the preview box without distortion. The rotation is animated over 200 ms.
 */
@Composable
private fun RotatingOverlay(
    bitmap: ImageBitmap,
    rotationDegrees: Int,
    modifier: Modifier = Modifier
) {
    var continuousTarget by remember { mutableStateOf(0f) }
    LaunchedEffect(rotationDegrees) {
        val current = ((continuousTarget % 360f) + 360f) % 360f
        val delta = ((rotationDegrees - current + 540f) % 360f) - 180f
        continuousTarget += delta
    }
    val angle by animateFloatAsState(
        targetValue = continuousTarget,
        animationSpec = tween(durationMillis = 200),
        label = "stampRotation"
    )
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val radians = Math.toRadians(angle.toDouble())
        val cosValue = abs(cos(radians)).toFloat()
        val sinValue = abs(sin(radians)).toFloat()
        val bitmapWidth = bitmap.width.toFloat()
        val bitmapHeight = bitmap.height.toFloat()
        val scale = max(
            size.width / (bitmapWidth * cosValue + bitmapHeight * sinValue),
            size.height / (bitmapWidth * sinValue + bitmapHeight * cosValue)
        )
        val drawWidth = bitmapWidth * scale
        val drawHeight = bitmapHeight * scale
        rotate(degrees = angle, pivot = center) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset(
                    ((size.width - drawWidth) / 2f).roundToInt(),
                    ((size.height - drawHeight) / 2f).roundToInt()
                ),
                dstSize = IntSize(drawWidth.roundToInt(), drawHeight.roundToInt()),
                filterQuality = FilterQuality.Low
            )
        }
    }
}

@Composable
private fun ShutterButton(onClick: () -> Unit, showProgress: Boolean) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val innerScale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutterScale"
    )
    Box(
        modifier = Modifier
            .size(76.dp)
            .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(CircleShape)
            .border(width = 4.dp, color = Color.White, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .graphicsLayer {
                    scaleX = innerScale
                    scaleY = innerScale
                }
                .clip(CircleShape)
                .background(Color.White)
        )
        if (showProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(66.dp),
                strokeWidth = 2.dp,
                color = Color(0xFFF5B800)
            )
        }
    }
}

@Composable
private fun CameraPermissionScreen(onRequest: () -> Unit, onOpenGallery: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.camera_permission_needed),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge
        )
        Row(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = onRequest) { Text(stringResource(R.string.camera_request_permission)) }
            TextButton(onClick = onOpenGallery) {
                Text(text = stringResource(R.string.camera_open_gallery), color = Color.White)
            }
        }
    }
}

private suspend fun awaitCameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    continuation.resume(future.get())
                } catch (t: Throwable) {
                    continuation.cancel(t)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }
