package io.github.sharadritu.flashstrip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.provider.Settings
import android.util.Size
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(
    options: EditOptions,
    renderer: PhotoRenderer,
    storage: PhotoStorage,
    busy: Boolean,
    mode: CaptureMode,
    onMode: (CaptureMode) -> Unit,
    timers: CaptureTimers,
    onTimers: (CaptureTimers) -> Unit,
    onOptions: (EditOptions) -> Unit,
    onCaptured: (PhotoSession) -> Unit,
    onMessage: (String) -> Unit,
    lastSource: File? = null,
    onLastPhoto: (() -> Unit)? = null,
    onCancelRetake: (() -> Unit)? = null,
    retakeAspect: Float? = null,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember { ContextCompat.getMainExecutor(context) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val windowSize = LocalWindowInfo.current.containerSize
    val minimumViewfinderAspect =
        (minOf(windowSize.width, windowSize.height).toFloat() /
                maxOf(1, windowSize.width, windowSize.height))
            .coerceIn(.2f, .75f)
    val captureSize =
        remember(mode, onCancelRetake != null, minimumViewfinderAspect) {
            captureResolution(
                mode == CaptureMode.Booth || onCancelRetake != null,
                minimumViewfinderAspect,
            )
        }
    val captureSelector =
        remember(captureSize) {
            val strategy =
                captureSize?.let {
                    ResolutionStrategy(
                        Size(it.width, it.height),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    )
                } ?: ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
            ResolutionSelector.Builder().setResolutionStrategy(strategy).build()
        }
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }
    }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            this.controller = controller
        }
    }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            granted = it
        }
    var ready by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var front by rememberSaveable { mutableStateOf(false) }
    var flash by rememberSaveable { mutableStateOf(false) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var retry by remember { mutableIntStateOf(0) }
    var tools by remember { mutableStateOf(false) }
    var styles by remember { mutableStateOf(false) }
    var captureJob by remember { mutableStateOf<Job?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    var shot by remember { mutableIntStateOf(0) }
    var shutterPulse by remember { mutableIntStateOf(0) }
    val shutterFade = remember { Animatable(0f) }
    LaunchedEffect(shutterPulse) {
        if (shutterPulse > 0) {
            shutterFade.snapTo(.35f)
            shutterFade.animateTo(0f, tween(160))
        }
    }
    val capturing = captureJob != null
    val blocked = capturing || busy
    val sequence = mode == CaptureMode.Booth && onCancelRetake == null
    val aspect =
        retakeAspect
            ?: if (sequence)
                boothComposition(options.layout, 1000).frames.first().let { it.width / it.height }
            else singleFrameRatio(options)
    // CameraX owns frame delivery. Only recolor the view; process texture after capture.
    val previewPaint =
        remember(options.look, options.strength) {
            if (options.look == Look.Original || options.strength == 0f) null
            else
                Paint().apply {
                    colorFilter =
                        ColorMatrixColorFilter(options.look.color.matrix(options.strength))
                }
        }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
    BackHandler(enabled = capturing) { captureJob?.cancel() }
    DisposableEffect(previewView, owner) {
        val observer =
            Observer<PreviewView.StreamState> { ready = it == PreviewView.StreamState.STREAMING }
        previewView.previewStreamState.observe(owner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME)
                granted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
            if (event == Lifecycle.Event.ON_PAUSE) captureJob?.cancel()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(front, retry) {
        flash = false
        zoom = 1f
        onDispose {}
    }
    DisposableEffect(owner, granted, front, retry, captureSize) {
        var active = true
        ready = false
        cameraError = null
        if (granted)
            try {
                controller.imageCaptureResolutionSelector = captureSelector
                controller.cameraSelector =
                    if (front) CameraSelector.DEFAULT_FRONT_CAMERA
                    else CameraSelector.DEFAULT_BACK_CAMERA
                controller.bindToLifecycle(owner)
                val initialization = controller.initializationFuture
                initialization.addListener(
                    {
                        if (active)
                            try {
                                initialization.get()
                            } catch (_: Exception) {
                                cameraError = "The camera could not open. Try again."
                            }
                    },
                    executor,
                )
            } catch (_: Exception) {
                cameraError = "This camera is unavailable. Try the other camera."
            }
        onDispose {
            active = false
            controller.unbind()
        }
    }
    LaunchedEffect(flash, ready) {
        if (ready)
            controller.imageCaptureFlashMode =
                if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }
    LaunchedEffect(ready) {
        if (ready) controller.setZoomRatio(zoom)
    }
    fun changeZoom(value: Float) {
        val future = controller.setZoomRatio(value)
        future.addListener(
            {
                try {
                    future.get()
                    zoom = value
                } catch (_: Exception) {
                    onMessage("Zoom is unavailable on this camera.")
                }
            },
            executor,
        )
    }
    fun reset() {
        onOptions(EditOptions())
        onMode(CaptureMode.Photo)
        onTimers(CaptureTimers())
        flash = false
        grid = false
        tools = false
        if (ready) changeZoom(1f)
    }
    fun shoot() {
        captureJob = scope.launch {
            val files = mutableListOf<File>()
            var delivered = false
            try {
                captureSteps(
                        if (onCancelRetake != null) CaptureMode.Photo else mode,
                        if (sequence) timers.booth else timers.photo,
                    )
                    .forEachIndexed { index, seconds ->
                        shot = index + 1
                        for (second in seconds downTo 1) {
                            countdown = second
                            delay(1000)
                        }
                        countdown = 0
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        files +=
                            controller.capture(storage.newSourceFile(), front, executor) {
                                shutterPulse++
                            }
                    }
                val photos =
                    if (sequence) PhotoSequence(files[0], files[1], files[2], files[3])
                    else SinglePhoto(files.single())
                onCaptured(photos)
                delivered = true
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                onMessage("That photo could not be taken. Please try again.")
            } finally {
                if (!delivered) files.forEach { it.delete() }
                captureJob = null
                countdown = 0
                shot = 0
            }
        }
    }
    Column(Modifier.fillMaxSize().testTag("camera-screen")) {
        Box(
            Modifier.weight(1f).fillMaxWidth().background(Ink).testTag("viewfinder"),
            contentAlignment = Alignment.Center,
        ) {
            if (granted && cameraError == null) {
                AndroidView(
                    factory = { previewView },
                    update = { view ->
                        view.setLayerType(
                            if (previewPaint == null) View.LAYER_TYPE_NONE
                            else View.LAYER_TYPE_HARDWARE,
                            previewPaint,
                        )
                    },
                    modifier =
                        Modifier.fillMaxSize().testTag("live-style-preview").semantics {
                            contentDescription = "Live ${options.look.label} color preview"
                        },
                )
                Canvas(Modifier.fillMaxSize()) {
                    val w = minOf(size.width, size.height * aspect)
                    val h = w / aspect
                    val x = (size.width - w) / 2
                    val y = (size.height - h) / 2
                    val shade = Color.Black.copy(alpha = .55f)
                    drawRect(shade, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, y))
                    drawRect(
                        shade,
                        Offset(0f, y + h),
                        androidx.compose.ui.geometry.Size(size.width, y),
                    )
                    drawRect(shade, Offset(0f, y), androidx.compose.ui.geometry.Size(x, h))
                    drawRect(shade, Offset(x + w, y), androidx.compose.ui.geometry.Size(x, h))
                }
                if (!ready)
                    CircularProgressIndicator(
                        Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                if (grid)
                    Canvas(Modifier.aspectRatio(aspect)) {
                        for (index in 1..2) {
                            drawLine(
                                Color.White.copy(alpha = .4f),
                                Offset(size.width * index / 3, 0f),
                                Offset(size.width * index / 3, size.height),
                                strokeWidth = 1f,
                            )
                            drawLine(
                                Color.White.copy(alpha = .4f),
                                Offset(0f, size.height * index / 3),
                                Offset(size.width, size.height * index / 3),
                                strokeWidth = 1f,
                            )
                        }
                    }
            } else
                Column(
                    Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        cameraError ?: "Allow camera access to take photos.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = {
                            if (granted) retry++ else permission.launch(Manifest.permission.CAMERA)
                        },
                    ) {
                        Text(if (granted) "Retry" else "Enable camera", color = Color.White)
                    }
                    if (!granted)
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            },
                        ) {
                            Text("Open settings", color = Color.White)
                        }
                }
            if (shutterFade.value > 0f)
                Box(
                    Modifier.matchParentSize()
                        .background(Color.White.copy(alpha = shutterFade.value)),
                )
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onCancelRetake != null)
                    ViewfinderButton(
                        "Cancel retake",
                        Icons.Outlined.Close,
                        !blocked,
                        onCancelRetake,
                    )
                else
                    ViewfinderButton(
                        if (flash) "Turn flash off" else "Turn flash on",
                        if (flash) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                        ready && !blocked && controller.cameraInfo?.hasFlashUnit() == true,
                        { flash = !flash },
                    )
                Spacer(Modifier.weight(1f))
                if (onCancelRetake == null)
                    TextButton(
                        onClick = ::reset,
                        enabled = !blocked,
                        modifier =
                            Modifier.background(Color.Black.copy(alpha = .4f), CircleShape)
                                .testTag("reset-camera"),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                Spacer(Modifier.width(6.dp))
                ViewfinderButton(
                    "Camera tools",
                    Icons.Outlined.Tune,
                    !blocked,
                    { tools = true },
                    "camera-tools",
                )
            }
            if (!capturing && onCancelRetake == null) {
                FilledTonalButton(
                    onClick = { styles = true },
                    enabled = !busy,
                    modifier =
                        Modifier.align(Alignment.BottomStart)
                            .padding(12.dp)
                            .testTag("browse-looks"),
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.Black.copy(alpha = .55f),
                            contentColor = Color.White,
                        ),
                ) {
                    Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(options.look.label)
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp))
                }
            }
            if (ready && !blocked)
                TextButton(
                    onClick = {
                        changeZoom(
                            if (zoom > 1f) 1f
                            else minOf(2f, controller.zoomState.value?.maxZoomRatio ?: 1f),
                        )
                    },
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = .45f), CircleShape),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                ) {
                    Text(if (zoom == 1f) "1×" else "2×")
                }
            if (countdown > 0)
                Text(
                    "$countdown",
                    Modifier.testTag("countdown"),
                    color = Color.White,
                    fontSize = 88.sp,
                )
            if (capturing && sequence)
                Text(
                    "Photo $shot of 4",
                    Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    color = Color.White,
                )
        }
        if (onCancelRetake == null)
            Row(
                Modifier.align(Alignment.CenterHorizontally).height(36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                CaptureMode.entries.forEach { value ->
                    Text(
                        value.label,
                        Modifier.clip(CircleShape)
                            .clickable(enabled = !blocked) { onMode(value) }
                            .testTag("mode-${value.name}")
                            .semantics { selected = mode == value }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        color = if (mode == value) Cherry else Muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        Row(
            Modifier.fillMaxWidth().height(94.dp).padding(horizontal = 30.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancelRetake != null) Spacer(Modifier.size(48.dp))
            else if (lastSource != null && onLastPhoto != null)
                IconButton(
                    onClick = onLastPhoto,
                    enabled = !blocked,
                    modifier = Modifier.size(48.dp).testTag("last-photo"),
                ) {
                    SourceThumbnail(
                        lastSource,
                        renderer,
                        Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
                    )
                }
            else Spacer(Modifier.size(48.dp))
            Box(Modifier.size(76.dp).border(2.dp, Cherry, CircleShape).padding(6.dp)) {
                FilledIconButton(
                    onClick = { if (capturing) captureJob?.cancel() else shoot() },
                    enabled = ready && !busy,
                    modifier =
                        Modifier.fillMaxSize()
                            .testTag(if (capturing) "cancel-capture" else "shutter"),
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = Cherry,
                            contentColor = Color.White,
                        ),
                ) {
                    Icon(
                        if (capturing) Icons.Outlined.Close else Icons.Outlined.CameraAlt,
                        if (capturing) "Cancel capture" else "Take photo",
                        Modifier.size(29.dp),
                    )
                }
            }
            IconButton(onClick = { front = !front }, enabled = granted && !blocked) {
                Icon(Icons.Outlined.Cameraswitch, "Switch camera", tint = Cherry)
            }
        }
    }
    if (styles)
        CameraStyleSheet(
            options.look,
            renderer,
            lastSource,
            { onOptions(options.copy(look = it, strength = 1f)) },
            { styles = false },
        )
    if (tools)
        ModalBottomSheet(onDismissRequest = { tools = false }, containerColor = Paper) {
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    "Camera tools",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    if (sequence) "Time before each booth photo" else "Timer",
                    Modifier.padding(20.dp),
                    color = Muted,
                )
                ChoiceStrip(
                    ShotTimer.entries,
                    if (sequence) timers.booth else timers.photo,
                    { it.label },
                    true,
                    "timer",
                ) {
                    onTimers(if (sequence) timers.copy(booth = it) else timers.copy(photo = it))
                }
                if (!sequence && onCancelRetake == null) {
                    Text("Photo shape", Modifier.padding(20.dp), color = Muted)
                    ChoiceStrip(PhotoRatio.entries, options.ratio, { it.label }, true, "ratio") {
                        onOptions(options.copy(ratio = it, frame = PhotoFrame.None))
                    }
                }
                Row(
                    Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Framing grid", Modifier.weight(1f))
                    Switch(checked = grid, onCheckedChange = { grid = it })
                }
                Text(
                    "${BuildConfig.VERSION_NAME}",
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
}

@Composable
private fun ViewfinderButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String = label,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.background(Color.Black.copy(alpha = .4f), CircleShape).testTag(tag),
    ) {
        Icon(icon, label, tint = Color.White.copy(alpha = if (enabled) 1f else .4f))
    }
}

private suspend fun LifecycleCameraController.capture(
    file: File,
    front: Boolean,
    executor: Executor,
    onStarted: () -> Unit,
): File = suspendCancellableCoroutine { continuation ->
    val output =
        ImageCapture.OutputFileOptions.Builder(file)
            .setMetadata(ImageCapture.Metadata().apply { isReversedHorizontal = front })
            .build()
    try {
        takePicture(
            output,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onCaptureStarted() {
                    if (continuation.isActive) onStarted()
                }

                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    if (continuation.isActive) continuation.resume(file) else file.delete()
                }

                override fun onError(error: ImageCaptureException) {
                    file.delete()
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            },
        )
    } catch (error: Exception) {
        file.delete()
        if (continuation.isActive) continuation.resumeWithException(error)
    }
}

@Composable
fun SourceThumbnail(file: File?, renderer: PhotoRenderer, modifier: Modifier = Modifier) {
    val bitmap by
        produceState<Bitmap?>(null, file) {
            value =
                if (file == null) null
                else
                    withContext(Dispatchers.Default) {
                        try {
                            renderer.decode(file, 200)
                        } catch (_: Exception) {
                            null
                        }
                    }
        }
    Box(modifier.background(Paper), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null)
            Image(
                image.asImageBitmap(),
                null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        else Icon(Icons.Outlined.PhotoLibrary, null, tint = Muted)
    }
}
