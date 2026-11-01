package io.github.sharadritu.flashstrip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FlashstripApp(model: FlashstripViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val storage = remember { PhotoStorage(context.applicationContext) }
    val renderer = remember { PhotoRenderer(context.applicationContext) }
    val preferences = remember { context.getSharedPreferences("camera", 0) }
    var options by remember {
        mutableStateOf(
            EditOptions(
                look =
                    Look.entries.firstOrNull { it.name == preferences.getString("look", null) }
                        ?: Look.Digicam,
                timestamp = preferences.getBoolean("timestamp", false),
                strength = preferences.getFloat("strength", 1f).coerceIn(0f, 1f),
                ratio =
                    PhotoRatio.entries.firstOrNull {
                        it.name == preferences.getString("ratio", null)
                    } ?: PhotoRatio.Portrait,
            ),
        )
    }
    var busy by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<Draft?>(null) }
    var favorites by remember {
        mutableStateOf(
            Look.entries
                .filter {
                    it.name in preferences.getStringSet("favoriteLooks", emptySet()).orEmpty()
                }
                .toSet(),
        )
    }
    fun favorite(look: Look) {
        favorites = if (look in favorites) favorites - look else favorites + look
        preferences.edit().putStringSet("favoriteLooks", favorites.map { it.name }.toSet()).apply()
    }

    fun message(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }
    fun goBack() {
        snackbar.currentSnackbarData?.dismiss()
        model.back()
    }
    fun rememberOptions(value: EditOptions) {
        if (value.copy(caption = "") != options) {
            options = value.copy(caption = "")
            preferences
                .edit()
                .putString("look", value.look.name)
                .putBoolean("timestamp", value.timestamp)
                .putFloat("strength", value.strength)
                .putString("ratio", value.ratio.name)
                .apply()
        }
    }
    fun export(draft: Draft, share: Boolean) {
        busy = true
        scope.launch {
            var outcome: String? = null
            try {
                val bitmap = withContext(Dispatchers.Default) { renderer.render(draft) }
                try {
                    if (share) {
                        val intent = withContext(Dispatchers.IO) { storage.shareIntent(bitmap) }
                        context.startActivity(Intent.createChooser(intent, "Share photo"))
                    } else {
                        withContext(Dispatchers.IO) { storage.save(bitmap) }
                        outcome = "Saved to your gallery."
                    }
                } finally {
                    bitmap.recycle()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                outcome =
                    if (share) "The photo could not be shared. Try again."
                    else "The photo could not be saved. Check your storage and try again."
            } finally {
                busy = false
            }
            outcome?.let { snackbar.showSnackbar(it) }
        }
    }
    val savePermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val draft = pendingSave
            pendingSave = null
            if (granted && draft != null) export(draft, false)
            else message("Allow storage access to save a photo. You can still share it.")
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                busy = true
                scope.launch {
                    try {
                        val file = withContext(Dispatchers.IO) { storage.importPhoto(uri) }
                        model.open(SinglePhoto(file), options)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message("That photo could not be opened. Choose another image.")
                    } finally {
                        busy = false
                    }
                }
            }
        }
    BackHandler(enabled = model.screen != Screen.Camera) { if (!busy) goBack() }

    Box(Modifier.fillMaxSize()) {
        when (val screen = model.screen) {
            Screen.Camera ->
                CameraScreen(
                    options = options,
                    renderer = renderer,
                    storage = storage,
                    busy = busy,
                    mode = model.captureMode,
                    onMode = { model.captureMode = it },
                    favorites = favorites,
                    onFavorite = ::favorite,
                    lastSource = model.lastDraft?.photos?.sources?.first(),
                    onOptions = { rememberOptions(it) },
                    onCaptured = { model.accept(it, options) },
                    onImport = {
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    },
                    onMessage = ::message,
                    onLastPhoto = if (model.lastDraft != null) ({ model.reopen() }) else null,
                )
            is Screen.Retake -> {
                val frame = boothComposition(screen.options.layout, 1000).frames.first()
                CameraScreen(
                    options = screen.options,
                    renderer = renderer,
                    storage = storage,
                    busy = busy,
                    mode = CaptureMode.Photo,
                    onMode = {},
                    favorites = favorites,
                    onFavorite = ::favorite,
                    onOptions = {},
                    onCaptured = { model.accept(it, screen.options) },
                    onImport = {},
                    onMessage = ::message,
                    onCancelRetake = ::goBack,
                    retakeAspect = frame.width / frame.height,
                )
            }
            is Screen.Review ->
                ReviewScreen(
                    draft = screen.draft,
                    renderer = renderer,
                    busy = busy,
                    favorites = favorites,
                    onFavorite = ::favorite,
                    onOptions = {
                        model.update(it)
                        rememberOptions(it)
                    },
                    onBack = ::goBack,
                    onRetake = model::retake,
                    onSave = {
                        if (
                            Build.VERSION.SDK_INT <= 28 &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                                ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            pendingSave = screen.draft
                            savePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else export(screen.draft, false)
                    },
                    onShare = { export(screen.draft, true) },
                )
        }
        SnackbarHost(
            snackbar,
            Modifier.align(
                    if (model.screen is Screen.Review) Alignment.BottomCenter
                    else Alignment.TopCenter,
                )
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = if (model.screen is Screen.Review) 76.dp else 0.dp,
                    top = if (model.screen is Screen.Review) 0.dp else 62.dp,
                ),
        )
    }
}
