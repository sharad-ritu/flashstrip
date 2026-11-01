package io.github.sharadritu.flashstrip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.provider.Settings
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

@Composable
fun CameraScreen(
    options: EditOptions,
    storage: PhotoStorage,
    busy: Boolean,
    onOptions: (EditOptions) -> Unit,
    onCaptured: (PhotoSession) -> Unit,
    onImport: () -> Unit,
    onMessage: (String) -> Unit,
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
    var zoom by remember { mutableFloatStateOf(1f) }
    var retry by remember { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(CaptureMode.Photo) }
    var timer by rememberSaveable { mutableIntStateOf(0) }
    var about by remember { mutableStateOf(false) }
    var captureJob by remember { mutableStateOf<Job?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    var shot by remember { mutableIntStateOf(0) }
    var exposing by remember { mutableStateOf(false) }
    val capturing = captureJob != null
    val blocked = capturing || busy
    val isBooth = mode == CaptureMode.Booth && onCancelRetake == null

    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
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
        if (granted) {
            try {
                controller.cameraSelector =
                    if (front) CameraSelector.DEFAULT_FRONT_CAMERA
                    else CameraSelector.DEFAULT_BACK_CAMERA
                controller.bindToLifecycle(owner)
                val initialization = controller.initializationFuture
                initialization.addListener(
                    {
                        if (active) {
                            try {
                                initialization.get()
                            } catch (_: Exception) {
                                cameraError =
                                    "The camera could not open. Try again, or import a photo."
                            }
                        }
                    },
                    executor,
                )
            } catch (_: Exception) {
                cameraError = "This camera is unavailable. Try the other camera or import a photo."
            }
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
                repeat(if (isBooth) 4 else 1) { index ->
                    shot = index + 1
                    for (second in (if (isBooth) 3 else timer) downTo 1) {
                        countdown = second
                        delay(1000)
                    }
                    countdown = 0
                    exposing = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    files += controller.capture(storage.newSourceFile(), front, executor)
                    exposing = false
                }
                val photos =
                    if (isBooth) BoothPhotos(files[0], files[1], files[2], files[3], createdAt)
                    else SinglePhoto(files.single(), createdAt)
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
                exposing = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancelRetake != null)
                IconButton(onClick = onCancelRetake, enabled = !blocked) {
                    Icon(Icons.Outlined.Close, "Cancel retake")
                }
            Icon(Icons.Outlined.AutoAwesome, null, tint = Violet, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (onCancelRetake == null) "Flashstrip" else "Retake photo",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onCancelRetake == null)
                IconButton(onClick = { about = true }, enabled = !blocked) {
                    Icon(Icons.Outlined.Info, "About Flashstrip")
                }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { flash = !flash },
                enabled = ready && !blocked && controller.cameraInfo?.hasFlashUnit() == true,
            ) {
                Icon(
                    if (flash) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                    if (flash) "Turn flash off" else "Turn flash on",
                    tint = if (flash) Violet else LocalContentColor.current,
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
                enabled = !blocked && !isBooth,
            ) {
                Icon(Icons.Outlined.Timer, null, Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isBooth) "3s" else if (timer == 0) "Off" else "${timer}s")
            }
            TextButton(
                onClick = { onOptions(options.copy(timestamp = !options.timestamp)) },
                enabled = !blocked && onCancelRetake == null,
            ) {
                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (options.timestamp) "Date on" else "Date off")
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.aspectRatio(retakeAspect ?: if (isBooth) 4f / 3 else 3f / 4)
                    .border(5.dp, Color(0xFFC7C1D6), RoundedCornerShape(24.dp))
                    .padding(6.dp)
                    .clip(RoundedCornerShape(18.dp))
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
                                    colorFilter = ColorMatrixColorFilter(options.look.matrix)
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
                } else {
                    Column(
                        Modifier.align(Alignment.Center).padding(22.dp),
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
                }
                if (ready)
                    Text(
                        options.look.label,
                        Modifier.align(Alignment.TopStart)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = .5f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                if (exposing) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = .6f)))
                if (countdown > 0)
                    Text(
                        "$countdown",
                        Modifier.align(Alignment.Center).testTag("countdown"),
                        color = Color.White,
                        fontSize = 88.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                if (capturing && isBooth)
                    Text(
                        "Photo $shot of 4",
                        Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                if (ready && !blocked)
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
                        modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                        colors =
                            ButtonDefaults.textButtonColors(
                                containerColor = Color.Black.copy(alpha = .45f),
                                contentColor = Color.White,
                            ),
                    ) {
                        Text(if (zoom == 1f) "1×" else "${zoom.toInt()}×")
                    }
            }
        }
        if (isBooth && !capturing)
            Text(
                "Four photos. Three seconds for each pose.",
                Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        LookSelector(options.look, !blocked && onCancelRetake == null) {
            onOptions(options.copy(look = it))
        }
        if (onCancelRetake == null)
            SingleChoiceSegmentedButtonRow(
                Modifier.align(Alignment.CenterHorizontally)
                    .widthIn(min = 260.dp)
                    .padding(vertical = 4.dp),
            ) {
                CaptureMode.entries.forEachIndexed { index, value ->
                    SegmentedButton(
                        selected = mode == value,
                        onClick = {
                            if (mode != value) {
                                ready = false
                                mode = value
                            }
                        },
                        enabled = !blocked,
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                        icon = {},
                    ) {
                        Text(
                            if (value == CaptureMode.Photo) "Photo" else "Photo booth",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancelRetake == null)
                FilledTonalIconButton(onClick = onImport, enabled = !blocked) {
                    Icon(Icons.Outlined.AddPhotoAlternate, "Import a photo")
                }
            else Spacer(Modifier.width(48.dp))
            FilledIconButton(
                onClick = { if (capturing) captureJob?.cancel() else shoot() },
                enabled = ready && !busy,
                modifier =
                    Modifier.size(82.dp).testTag(if (capturing) "cancel-capture" else "shutter"),
                shape = CircleShape,
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = Paper,
                        contentColor = Violet,
                    ),
            ) {
                Icon(
                    if (capturing) Icons.Outlined.Close
                    else if (isBooth) Icons.Outlined.PhotoLibrary else Icons.Outlined.CameraAlt,
                    if (capturing) "Cancel capture"
                    else if (isBooth) "Start photo booth" else "Take photo",
                    Modifier.size(35.dp),
                )
            }
            FilledTonalIconButton(onClick = { front = !front }, enabled = granted && !blocked) {
                Icon(Icons.Outlined.Cameraswitch, "Switch camera")
            }
        }
        if (onLastPhoto != null)
            TextButton(
                onClick = onLastPhoto,
                enabled = !blocked,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Last photo")
            }
    }
    if (about)
        AlertDialog(
            onDismissRequest = { about = false },
            title = { Text("Made for the memories") },
            text = {
                Text(
                    "Take a retro photo or squeeze into a four-shot booth.\n\nThe camera previews the color look. Grain, shading, and date stamps appear in the finished photo.\n\nPhotos stay on your phone. Save keeps a copy in your gallery. Unsaved sessions are temporary.\n\nFlashstrip 0.1.0",
                )
            },
            confirmButton = { TextButton(onClick = { about = false }) { Text("Got it") } },
        )
}

private suspend fun LifecycleCameraController.capture(
    file: File,
    front: Boolean,
    executor: Executor,
): File = suspendCancellableCoroutine { continuation ->
    val metadata = ImageCapture.Metadata().apply { isReversedHorizontal = front }
    val output = ImageCapture.OutputFileOptions.Builder(file).setMetadata(metadata).build()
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
fun LookSelector(selected: Look, enabled: Boolean, onLook: (Look) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Look.entries.size) { index ->
            val look = Look.entries[index]
            FilterChip(
                selected = selected == look,
                onClick = { onLook(look) },
                enabled = enabled,
                modifier = Modifier.testTag("look-${look.name}"),
                label = { Text(look.label) },
                leadingIcon = {
                    Box(Modifier.size(16.dp).background(Color(look.swatch), CircleShape))
                },
                shape = CircleShape,
                border = BorderStroke(0.dp, Color.Transparent),
                colors =
                    FilterChipDefaults.filterChipColors(
                        containerColor = Paper,
                        selectedContainerColor = Violet,
                        selectedLabelColor = Color.White,
                    ),
            )
        }
    }
}
