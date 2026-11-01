package io.github.sharadritu.flashstrip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.provider.Settings
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.*

private data class PendingExposure(val file: File, val preview: Bitmap, val createdAt: Long)

@Composable
fun CameraScreen(
    options: EditOptions,
    renderer: PhotoRenderer,
    storage: PhotoStorage,
    busy: Boolean,
    mode: CaptureMode,
    onMode: (CaptureMode) -> Unit,
    favorites: Set<Look>,
    onFavorite: (Look) -> Unit,
    onOptions: (EditOptions) -> Unit,
    onCaptured: (PhotoSession) -> Unit,
    onImport: () -> Unit,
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
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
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
    var timer by rememberSaveable { mutableIntStateOf(0) }
    var about by remember { mutableStateOf(false) }
    var captureJob by remember { mutableStateOf<Job?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    var shot by remember { mutableIntStateOf(0) }
    var exposing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingExposure?>(null) }
    val capturing = captureJob != null
    val blocked = capturing || busy
    val sequence =
        (mode == CaptureMode.Booth || mode == CaptureMode.Burst) && onCancelRetake == null
    fun aspectFor(value: CaptureMode): Float =
        if (value == CaptureMode.Booth || value == CaptureMode.Burst) {
            val frame = boothComposition(options.layout, 1000).frames.first()
            frame.width / frame.height
        } else singleFrameRatio(options)
    val aspect = retakeAspect ?: aspectFor(mode)
    fun discardExposure() {
        pending?.file?.delete()
        pending = null
    }

    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
    DisposableEffect(Unit) { onDispose { pending?.file?.delete() } }
    BackHandler(enabled = capturing || pending != null) {
        if (capturing) captureJob?.cancel() else discardExposure()
    }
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
    DisposableEffect(owner, granted, front, retry) {
        var active = true
        ready = false
        cameraError = null
        flash = false
        zoom = 1f
        if (granted)
            try {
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
                                cameraError =
                                    "The camera could not open. Try again, or import a photo."
                            }
                    },
                    executor,
                )
            } catch (_: Exception) {
                cameraError = "This camera is unavailable. Try the other camera or import a photo."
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

    fun shoot() {
        captureJob = scope.launch {
            val files = mutableListOf<File>()
            var delivered = false
            val createdAt = System.currentTimeMillis()
            try {
                val steps =
                    captureSteps(if (onCancelRetake != null) CaptureMode.Photo else mode, timer)
                steps.forEachIndexed { index, step ->
                    shot = index + 1
                    if (step.pauseMillis > 0) delay(step.pauseMillis)
                    for (second in step.countdownSeconds downTo 1) {
                        countdown = second
                        delay(1000)
                    }
                    countdown = 0
                    exposing = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    files += controller.capture(storage.newSourceFile(), front, executor)
                    exposing = false
                }
                when {
                    mode == CaptureMode.Double && onCancelRetake == null -> {
                        val first = pending
                        if (first == null) {
                            val image =
                                withContext(Dispatchers.Default) {
                                    renderer.decode(files.single(), 700)
                                }
                            pending = PendingExposure(files.single(), image, createdAt)
                        } else {
                            val photos = DoubleExposure(first.file, files.single(), first.createdAt)
                            pending = null
                            onCaptured(photos)
                        }
                    }
                    sequence ->
                        onCaptured(
                            PhotoSequence(
                                files[0],
                                files[1],
                                files[2],
                                files[3],
                                createdAt,
                                if (mode == CaptureMode.Burst) SequenceKind.Burst
                                else SequenceKind.Booth,
                            ),
                        )
                    else -> onCaptured(SinglePhoto(files.single(), createdAt))
                }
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
                exposing = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 18.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancelRetake != null)
                IconButton(onClick = onCancelRetake, enabled = !blocked) {
                    Icon(Icons.Outlined.Close, "Cancel retake")
                }
            Icon(Icons.Outlined.CameraAlt, null, tint = Cherry, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                if (onCancelRetake == null) "Flashstrip" else "Retake photo",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onCancelRetake == null) {
                IconButton(
                    onClick = onImport,
                    enabled = !blocked,
                    modifier = Modifier.testTag("import-photo"),
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, "Import a photo", tint = Cherry)
                }
                IconButton(onClick = { about = true }, enabled = !blocked) {
                    Icon(Icons.Outlined.MoreHoriz, "About Flashstrip", tint = Muted)
                }
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.aspectRatio(aspect)
                    .border(2.dp, Rim, RoundedCornerShape(26.dp))
                    .padding(4.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Ink)
                    .testTag("viewfinder"),
            ) {
                if (granted && cameraError == null) {
                    AndroidView(
                        factory = { previewView },
                        update = { view ->
                            view.setLayerType(
                                View.LAYER_TYPE_HARDWARE,
                                Paint().apply {
                                    colorFilter =
                                        ColorMatrixColorFilter(
                                            options.look.color.matrix(options.strength),
                                        )
                                },
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (!ready)
                        CircularProgressIndicator(
                            Modifier.align(Alignment.Center),
                            color = Color.White,
                        )
                } else
                    Column(
                        Modifier.align(Alignment.Center)
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Outlined.NoPhotography,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            cameraError
                                ?: "Allow camera access to take photos. You can still import a photo.",
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        TextButton(
                            onClick = {
                                if (granted) retry++
                                else permission.launch(Manifest.permission.CAMERA)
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
                pending?.let { first ->
                    Image(
                        first.preview.asImageBitmap(),
                        "First exposure overlay",
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        colorFilter =
                            androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                                androidx.compose.ui.graphics.ColorMatrix(
                                    options.look.color.matrix(options.strength),
                                ),
                            ),
                        alpha = .28f,
                    )
                }
                if (grid && ready)
                    Canvas(Modifier.fillMaxSize()) {
                        for (index in 1..2) {
                            drawLine(
                                Color.White.copy(alpha = .35f),
                                Offset(size.width * index / 3, 0f),
                                Offset(size.width * index / 3, size.height),
                                strokeWidth = 1f,
                            )
                            drawLine(
                                Color.White.copy(alpha = .35f),
                                Offset(0f, size.height * index / 3),
                                Offset(size.width, size.height * index / 3),
                                strokeWidth = 1f,
                            )
                        }
                    }
                if (!capturing)
                    Row(
                        Modifier.align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = .35f), RoundedCornerShape(16.dp)),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { flash = !flash },
                            enabled =
                                ready && !blocked && controller.cameraInfo?.hasFlashUnit() == true,
                        ) {
                            Icon(
                                if (flash) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                if (flash) "Turn flash off" else "Turn flash on",
                                tint =
                                    if (flash) Color(0xFFF7D29A)
                                    else
                                        Color.White.copy(
                                            alpha =
                                                if (
                                                    ready &&
                                                        controller.cameraInfo?.hasFlashUnit() ==
                                                            true
                                                )
                                                    1f
                                                else .4f,
                                        ),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        TextButton(
                            onClick = {
                                timer =
                                    when (timer) {
                                        0 -> 3
                                        3 -> 10
                                        else -> 0
                                    }
                            },
                            enabled = !blocked && mode != CaptureMode.Booth,
                            contentPadding = PaddingValues(horizontal = 7.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Timer,
                                null,
                                Modifier.size(18.dp),
                                tint = Color.White,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (mode == CaptureMode.Booth) "3s"
                                else if (timer == 0) "Off" else "${timer}s",
                                color = Color.White,
                                fontSize = 12.sp,
                            )
                        }
                        TextButton(
                            onClick = { onOptions(options.copy(timestamp = !options.timestamp)) },
                            enabled = !blocked && onCancelRetake == null,
                            contentPadding = PaddingValues(horizontal = 7.dp),
                        ) {
                            Icon(
                                Icons.Outlined.CalendarMonth,
                                null,
                                Modifier.size(18.dp),
                                tint = if (options.timestamp) Color(0xFFF7D29A) else Color.White,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Date", color = Color.White, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = {
                                val next =
                                    PhotoRatio.entries[
                                            (options.ratio.ordinal + 1) % PhotoRatio.entries.size]
                                if (next.ratio != aspect) ready = false
                                onOptions(options.copy(ratio = next, frame = PhotoFrame.None))
                            },
                            enabled =
                                !blocked && !sequence && pending == null && onCancelRetake == null,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                        ) {
                            Text(
                                if (sequence) "4 shots"
                                else if (options.frame == PhotoFrame.Instant) "1:1"
                                else options.ratio.label,
                                color = Color.White,
                                fontSize = 12.sp,
                            )
                        }
                        IconButton(onClick = { grid = !grid }, enabled = !blocked) {
                            Icon(
                                Icons.Outlined.GridOn,
                                if (grid) "Hide framing grid" else "Show framing grid",
                                tint = Color.White.copy(alpha = if (grid) 1f else .65f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                if (ready && !capturing) {
                    Column(
                        Modifier.align(Alignment.BottomStart)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = .4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            options.look.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (pending != null)
                            Text(
                                "First shot ready",
                                color = Color(0xFFFFD4DF),
                                fontSize = 11.sp,
                                modifier = Modifier.testTag("first-exposure-ready"),
                            )
                        else
                            Text(
                                "${options.look.family.label} · ${(options.strength*100).roundToInt()}%",
                                color = Color.White.copy(alpha = .75f),
                                fontSize = 10.sp,
                            )
                    }
                    if (pending != null)
                        IconButton(
                            onClick = { discardExposure() },
                            modifier =
                                Modifier.align(Alignment.CenterEnd)
                                    .padding(10.dp)
                                    .background(Color.Black.copy(alpha = .45f), CircleShape)
                                    .testTag("double-reset"),
                        ) {
                            Icon(
                                Icons.Outlined.RestartAlt,
                                "Restart double exposure",
                                tint = Color.White,
                            )
                        }
                    TextButton(
                        onClick = {
                            val target =
                                if (zoom == 1f)
                                    min(2f, controller.zoomState.value?.maxZoomRatio ?: 1f)
                                else 1f
                            val future = controller.setZoomRatio(target)
                            future.addListener(
                                {
                                    try {
                                        future.get()
                                        zoom = target
                                    } catch (_: Exception) {
                                        onMessage("Zoom is unavailable on this camera.")
                                    }
                                },
                                executor,
                            )
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                        colors =
                            ButtonDefaults.textButtonColors(
                                containerColor = Color.Black.copy(alpha = .4f),
                                contentColor = Color.White,
                            ),
                    ) {
                        Text(if (zoom == 1f) "1×" else "${zoom.toInt()}×", fontSize = 12.sp)
                    }
                }
                if (exposing) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = .6f)))
                if (countdown > 0)
                    Text(
                        "$countdown",
                        Modifier.align(Alignment.Center).testTag("countdown"),
                        color = Color.White,
                        fontSize = 88.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                if (capturing && sequence)
                    Text(
                        if (mode == CaptureMode.Burst) "Frame $shot of 4" else "Photo $shot of 4",
                        Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
            }
        }
        if (onCancelRetake == null) {
            LookDock(options, renderer, lastSource, favorites, !blocked, onOptions, onFavorite)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                CaptureMode.entries.forEach { value ->
                    Box(
                        Modifier.weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(CircleShape)
                            .background(if (mode == value) Cherry else Color.Transparent)
                            .clickable(enabled = !blocked) {
                                if (mode != value) {
                                    if (aspectFor(value) != aspect) ready = false
                                    discardExposure()
                                    onMode(value)
                                }
                            }
                            .testTag("mode-${value.name}")
                            .semantics { selected = mode == value },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            value.label,
                            Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
                            color = if (mode == value) Color.White else Muted,
                            fontSize = 13.sp,
                            fontWeight =
                                if (mode == value) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                if (mode == CaptureMode.Double && pending != null)
                    "Reframe, then take your second exposure"
                else mode.description,
                Modifier.align(Alignment.CenterHorizontally).padding(bottom = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancelRetake != null) Spacer(Modifier.width(48.dp))
            else if (onLastPhoto != null)
                Column(
                    Modifier.width(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !blocked, onClick = onLastPhoto)
                        .semantics { contentDescription = "Last edit" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SourceThumbnail(
                        lastSource,
                        renderer,
                        Modifier.size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, Rim, RoundedCornerShape(10.dp)),
                    )
                    Text(
                        "Last edit",
                        fontSize = 10.sp,
                        color = Muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            else
                FilledTonalIconButton(onClick = onImport, enabled = !blocked) {
                    Icon(Icons.Outlined.PhotoLibrary, "Import a photo")
                }
            Box(
                Modifier.size(82.dp)
                    .border(2.dp, Cherry.copy(alpha = .5f), CircleShape)
                    .padding(6.dp),
            ) {
                FilledIconButton(
                    onClick = { if (capturing) captureJob?.cancel() else shoot() },
                    enabled = ready && !busy,
                    modifier =
                        Modifier.fillMaxSize()
                            .testTag(if (capturing) "cancel-capture" else "shutter"),
                    shape = CircleShape,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = Cherry,
                            contentColor = Color.White,
                        ),
                ) {
                    Icon(
                        if (capturing) Icons.Outlined.Close
                        else if (mode == CaptureMode.Double && onCancelRetake == null)
                            Icons.Outlined.Layers
                        else if (sequence) Icons.Outlined.PhotoLibrary
                        else Icons.Outlined.CameraAlt,
                        if (capturing) "Cancel capture"
                        else if (mode == CaptureMode.Double && onCancelRetake == null)
                            if (pending == null) "Take first exposure" else "Take second exposure"
                        else if (sequence) "Start ${mode.label.lowercase()}" else "Take photo",
                        Modifier.size(29.dp),
                    )
                }
            }
            FilledTonalIconButton(onClick = { front = !front }, enabled = granted && !blocked) {
                Icon(Icons.Outlined.Cameraswitch, "Switch camera")
            }
        }
    }
    if (about)
        AlertDialog(
            onDismissRequest = { about = false },
            title = { Text("Your little camera collection") },
            text = {
                Text(
                    "${Look.entries.size} looks, four shooting modes, and plenty of ways to make a memory.\n\nBooth gives you three seconds for each pose. Burst takes four quick shots. Double exposure lets you reframe between two photos.\n\nThe camera shows the color look. Texture, glow, and light leaks appear in the finished photo. Everything is processed on your phone.\n\nFlashstrip ${BuildConfig.VERSION_NAME}",
                )
            },
            confirmButton = { TextButton(onClick = { about = false }) { Text("Let's shoot") } },
        )
}

private suspend fun LifecycleCameraController.capture(
    file: File,
    front: Boolean,
    executor: Executor,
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
