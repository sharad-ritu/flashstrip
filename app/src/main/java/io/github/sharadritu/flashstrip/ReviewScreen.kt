package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed interface PreviewState {
    data class Rendering(val previous: Bitmap?) : PreviewState

    data class Ready(val bitmap: Bitmap) : PreviewState

    data object Failed : PreviewState
}

private enum class EditTab {
    Looks,
    Frame,
    Stickers,
    Finish,
}

@Composable
fun ReviewScreen(
    draft: Draft,
    renderer: PhotoRenderer,
    busy: Boolean,
    onOptions: (EditOptions) -> Unit,
    onStickerTransform: (StickerId, StickerTransform) -> Unit,
    onBack: () -> Unit,
    onRetake: (Pose) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val sequence = draft.photos is PhotoSequence
    val focus = LocalFocusManager.current
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var original by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(EditTab.Looks) }
    val tabs = EditTab.entries
    val activeTab = tab
    var stickerPicker by remember { mutableStateOf(false) }
    var selectedStickerId by remember { mutableStateOf<StickerId?>(null) }
    var styles by remember { mutableStateOf(false) }
    val options = draft.options
    val selectedSticker = options.stickers.firstOrNull { it.id == selectedStickerId }
    // Gesture updates only redraw overlays; the expensive photo treatment has a stable key.
    val renderDraft = draft.copy(options = options.copy(stickers = emptyList()))
    val preview by
        produceState<PreviewState>(PreviewState.Rendering(null), renderDraft, original, retry) {
            val prior =
                when (val current = value) {
                    is PreviewState.Ready -> current.bitmap
                    is PreviewState.Rendering -> current.previous
                    PreviewState.Failed -> null
                }
            value = PreviewState.Rendering(prior)
            delay(150)
            value =
                try {
                    val effective =
                        if (original)
                            renderDraft.copy(
                                options =
                                    renderDraft.options.copy(
                                        look = Look.Original,
                                        strength = 1f,
                                    ),
                            )
                        else renderDraft
                    PreviewState.Ready(
                        withContext(Dispatchers.Default) { renderer.render(effective, 1100) },
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    PreviewState.Failed
                }
        }
    val bitmap =
        when (val current = preview) {
            is PreviewState.Ready -> current.bitmap
            is PreviewState.Rendering -> current.previous
            PreviewState.Failed -> null
        }
    fun update(value: EditOptions) {
        original = false
        onOptions(value)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !busy) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to camera")
            }
            val title = if (sequence) "Your photo booth" else "Your photo"
            Text(
                title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = {
                    update(EditOptions())
                    selectedStickerId = null
                    tab = EditTab.Looks
                    focus.clearFocus()
                },
                enabled = !busy,
                modifier = Modifier.testTag("reset-edits"),
            ) {
                Icon(Icons.Outlined.RestartAlt, "Reset edits")
            }
            TextButton(
                onClick = { original = !original },
                enabled = !busy,
                modifier = Modifier.testTag("compare-photo"),
            ) {
                Icon(Icons.Outlined.Compare, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (original) "Show edit" else "Compare", fontSize = 12.sp)
            }
        }
        if (!keyboard)
            Box(
                Modifier.weight(1.1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null)
                    StickerPreview(
                        bitmap = bitmap,
                        stickers = options.stickers,
                        renderer = renderer,
                        modifier = Modifier.fillMaxSize().testTag("photo-preview"),
                        description = if (original) "Original colors" else "Finished photo",
                        editable =
                            activeTab == EditTab.Stickers &&
                                !original &&
                                !busy &&
                                preview is PreviewState.Ready,
                        selected = selectedStickerId,
                        onSelect = { selectedStickerId = it },
                        onTransform = onStickerTransform,
                        onTap =
                            if (activeTab != EditTab.Stickers && !busy) ({ zoom = true }) else null,
                    )
                if (preview == PreviewState.Failed)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.BrokenImage, null, Modifier.size(32.dp))
                        Text("This photo could not be opened.", Modifier.padding(12.dp))
                        TextButton(onClick = { retry++ }) { Text("Retry") }
                    }
                if (preview is PreviewState.Rendering || busy)
                    CircularProgressIndicator(
                        Modifier.align(
                                if (bitmap == null) Alignment.Center else Alignment.BottomEnd,
                            )
                            .background(Paper.copy(alpha = .9f), CircleShape)
                            .padding(10.dp)
                            .size(22.dp),
                        strokeWidth = 2.dp,
                    )
                if (original)
                    Text(
                        "Original colors",
                        Modifier.align(Alignment.BottomCenter)
                            .background(Paper, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink,
                    )
                else if (bitmap != null && !busy && activeTab != EditTab.Stickers)
                    Icon(
                        Icons.Outlined.ZoomIn,
                        "Enlarge photo",
                        Modifier.align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Paper.copy(alpha = .88f), CircleShape)
                            .padding(6.dp)
                            .size(20.dp),
                        tint = Cherry,
                    )
            }
        ScrollableTabRow(
            selectedTabIndex = tabs.indexOf(activeTab),
            containerColor = Shell,
            contentColor = Cherry,
            edgePadding = 12.dp,
            divider = {},
        ) {
            tabs.forEach { value ->
                Tab(
                    selected = activeTab == value,
                    onClick = {
                        focus.clearFocus()
                        tab = value
                    },
                    enabled = !busy,
                    modifier = Modifier.testTag("edit-${value.name}"),
                    text = {
                        Text(if (value == EditTab.Looks) "Style" else value.name, fontSize = 13.sp)
                    },
                )
            }
        }
        key(activeTab) {
            LazyColumn(
                Modifier.weight(if (keyboard) 1f else .5f).fillMaxWidth().testTag("edit-panel"),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                when (activeTab) {
                    EditTab.Looks -> {
                        item {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        options.look.label,
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    TextButton(
                                        onClick = { styles = true },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("browse-looks"),
                                    ) {
                                        Text("Change camera")
                                    }
                                }
                                Text(
                                    options.look.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                        }
                        item {
                            StrengthControl("Filter strength", options.strength, !busy) {
                                update(options.copy(strength = it))
                            }
                        }
                    }
                    EditTab.Frame -> {
                        if (sequence) {
                            item { PanelLabel("Choose a layout") }
                            item {
                                ChoiceStrip(
                                    BoothFamily.entries,
                                    options.layout.family,
                                    { it.label },
                                    !busy,
                                    "family",
                                ) {
                                    val layout = options.layout.withFamily(it)
                                    update(
                                        options.copy(
                                            layout = layout,
                                            border =
                                                if (
                                                    layout.isFilm &&
                                                        options.border == FrameTone.Pearl
                                                )
                                                    FrameTone.Ink
                                                else options.border,
                                        ),
                                    )
                                }
                            }
                            if (options.layout.family.layouts.size > 1) {
                                item { PanelLabel("Orientation") }
                                item {
                                    ChoiceStrip(
                                        options.layout.family.layouts,
                                        options.layout,
                                        { it.orientation?.label ?: "Square" },
                                        !busy,
                                        "orientation",
                                    ) {
                                        update(options.copy(layout = it))
                                    }
                                }
                            }
                            item {
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                                    Text(
                                        "Tap a photo to retake it",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Muted,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Pose.entries.forEach { pose ->
                                            Box(
                                                Modifier.weight(1f)
                                                    .aspectRatio(4f / 3)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(enabled = !busy) { onRetake(pose) }
                                                    .testTag("retake-${pose.number}")
                                                    .semantics {
                                                        contentDescription =
                                                            "Retake photo ${pose.number}"
                                                    },
                                            ) {
                                                SourceThumbnail(
                                                    draft.photos.sources[pose.ordinal],
                                                    renderer,
                                                    Modifier.fillMaxSize(),
                                                )
                                                Icon(
                                                    Icons.Outlined.Refresh,
                                                    null,
                                                    Modifier.align(Alignment.BottomEnd)
                                                        .padding(3.dp)
                                                        .background(
                                                            Color.Black.copy(alpha = .4f),
                                                            CircleShape,
                                                        )
                                                        .size(18.dp),
                                                    tint = Color.White,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            item { PanelLabel("Photo shape") }
                            item {
                                ChoiceStrip(
                                    PhotoRatio.entries,
                                    options.ratio,
                                    { it.label },
                                    !busy && options.frame != PhotoFrame.Instant,
                                    "ratio",
                                ) {
                                    update(options.copy(ratio = it))
                                }
                            }
                            item { PanelLabel("Make it a print") }
                            item {
                                ChoiceStrip(
                                    PhotoFrame.entries,
                                    options.frame,
                                    { it.label },
                                    !busy,
                                    "frame",
                                ) {
                                    update(options.copy(frame = it))
                                }
                            }
                        }
                        if (sequence || options.frame != PhotoFrame.None) {
                            item { PanelLabel("Paper color · ${options.border.label}") }
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(FrameTone.entries.size) { index ->
                                        val tone = FrameTone.entries[index]
                                        Box(
                                            Modifier.size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color(tone.argb))
                                                .border(
                                                    if (options.border == tone) 2.dp else 1.dp,
                                                    if (options.border == tone) Cherry else Rim,
                                                    CircleShape,
                                                )
                                                .clickable(enabled = !busy) {
                                                    update(options.copy(border = tone))
                                                }
                                                .testTag("border-${tone.name}")
                                                .semantics {
                                                    selected = options.border == tone
                                                    contentDescription = "${tone.label} border"
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (options.border == tone)
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    null,
                                                    tint = if (tone.dark) Color.White else Ink,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    EditTab.Stickers -> {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Make it yours",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                TextButton(
                                    onClick = {
                                        update(options.copy(stickers = emptyList()))
                                        selectedStickerId = null
                                    },
                                    enabled = !busy && options.stickers.isNotEmpty(),
                                    modifier = Modifier.testTag("clear-stickers"),
                                ) {
                                    Text("Clear all")
                                }
                            }
                            Button(
                                onClick = { stickerPicker = true },
                                enabled = !busy,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                        .testTag("add-stickers"),
                            ) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Browse ${StickerDesign.entries.size} stickers")
                            }
                            Text(
                                "Drag to move. Pinch or use the corner handle to resize and rotate.",
                                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        if (selectedSticker != null) {
                            item {
                                Row(
                                    Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        selectedSticker.design.label,
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(
                                        onClick = {
                                            update(
                                                options.copy(
                                                    stickers =
                                                        options.stickers.filterNot {
                                                            it.id == selectedSticker.id
                                                        } + selectedSticker,
                                                ),
                                            )
                                        },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("sticker-front"),
                                    ) {
                                        Icon(Icons.Outlined.FlipToFront, "Bring sticker to front")
                                    }
                                    IconButton(
                                        onClick = {
                                            val copy =
                                                selectedSticker.copy(
                                                    id = StickerId.create(),
                                                    transform =
                                                        selectedSticker.transform.copy(
                                                            x =
                                                                (selectedSticker.transform.x + .06f)
                                                                    .coerceAtMost(1f),
                                                            y =
                                                                (selectedSticker.transform.y + .06f)
                                                                    .coerceAtMost(1f),
                                                        ),
                                                )
                                            update(options.copy(stickers = options.stickers + copy))
                                            selectedStickerId = copy.id
                                        },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("duplicate-sticker"),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, "Duplicate sticker")
                                    }
                                    IconButton(
                                        onClick = {
                                            update(
                                                options.copy(
                                                    stickers =
                                                        options.stickers.filterNot {
                                                            it.id == selectedSticker.id
                                                        },
                                                ),
                                            )
                                            selectedStickerId = null
                                        },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("delete-sticker"),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, "Delete sticker")
                                    }
                                }
                            }
                            item {
                                Column(Modifier.padding(horizontal = 22.dp)) {
                                    Text(
                                        "Size",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Muted,
                                    )
                                    Slider(
                                        value = selectedSticker.transform.size,
                                        onValueChange = { value ->
                                            update(
                                                options.copy(
                                                    stickers =
                                                        options.stickers.map {
                                                            if (it.id == selectedSticker.id)
                                                                it.copy(
                                                                    transform =
                                                                        it.transform.copy(
                                                                            size = value,
                                                                        ),
                                                                )
                                                            else it
                                                        },
                                                ),
                                            )
                                        },
                                        valueRange = .06f..4f,
                                        enabled = !busy,
                                        modifier =
                                            Modifier.testTag("sticker-size").semantics {
                                                contentDescription = "Sticker size"
                                            },
                                    )
                                }
                            }
                        } else if (options.stickers.isNotEmpty()) {
                            item {
                                Text(
                                    "Tap a sticker on your photo to edit it.",
                                    Modifier.padding(horizontal = 20.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                        }
                    }
                    EditTab.Finish -> {
                        if (sequence || options.frame == PhotoFrame.Instant)
                            item {
                                OutlinedTextField(
                                    value = options.caption,
                                    onValueChange = {
                                        update(options.copy(caption = shortCaption(it)))
                                    },
                                    enabled = !busy,
                                    singleLine = true,
                                    label = { Text("Add a caption") },
                                    placeholder = { Text("Saturday with the girls") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions =
                                        KeyboardActions(onDone = { focus.clearFocus() }),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                            .testTag("caption"),
                                )
                            }
                        item { PanelLabel("Export size") }
                        item {
                            ChoiceStrip(
                                ExportSize.entries,
                                options.size,
                                { "${it.label} · ${it.longEdge}px" },
                                !busy,
                                "size",
                            ) {
                                update(options.copy(size = it))
                            }
                        }
                        item {
                            Text(
                                "PNG with your chosen look, frame, and decorations. Original files stay untouched.",
                                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = {
                    focus.clearFocus()
                    onSave()
                },
                enabled = !busy && preview is PreviewState.Ready,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("save-photo"),
            ) {
                Icon(Icons.Outlined.FileDownload, null, Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    if (busy) "Working…"
                    else if (sequence)
                        "Save ${if(options.layout.family==BoothFamily.Strip||options.layout.isFilm)"strip"else"collage"}"
                    else "Save photo",
                )
            }
            OutlinedButton(
                onClick = {
                    focus.clearFocus()
                    onShare()
                },
                enabled = !busy && preview is PreviewState.Ready,
                modifier = Modifier.heightIn(min = 50.dp).testTag("share-photo"),
            ) {
                Icon(Icons.Outlined.Share, null, Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text("Share")
            }
        }
    }
    if (styles)
        CameraStyleSheet(
            options.look,
            renderer,
            draft.photos.sources.first(),
            { update(options.copy(look = it, strength = 1f)) },
            { styles = false },
        )
    if (stickerPicker)
        StickerPicker(
            renderer,
            { design ->
                val sticker = PlacedSticker(design)
                update(options.copy(stickers = options.stickers + sticker))
                selectedStickerId = sticker.id
            },
            { stickerPicker = false },
        )
    if (zoom && bitmap != null) ZoomPhoto(bitmap, options.stickers, renderer) { zoom = false }
}

@Composable
private fun PanelLabel(text: String) {
    Text(
        text,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 5.dp),
        style = MaterialTheme.typography.labelLarge,
        color = Muted,
    )
}

@Composable
private fun StrengthControl(
    label: String,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                "${(value*100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = Cherry,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
fun <T : Enum<T>> ChoiceStrip(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean,
    tag: String,
    onSelect: (T) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(values.size) { index ->
            val value = values[index]
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                enabled = enabled,
                label = { Text(label(value)) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("$tag-${value.name}"),
            )
        }
    }
}

@Composable
private fun ZoomPhoto(
    bitmap: Bitmap,
    stickers: List<PlacedSticker>,
    renderer: PhotoRenderer,
    onClose: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Ink).clipToBounds().pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 4f)
                    offset =
                        if (scale <= 1f) Offset.Zero
                        else
                            Offset(
                                (offset.x + pan.x).coerceIn(
                                    -size.width * (scale - 1) / 2,
                                    size.width * (scale - 1) / 2,
                                ),
                                (offset.y + pan.y).coerceIn(
                                    -size.height * (scale - 1) / 2,
                                    size.height * (scale - 1) / 2,
                                ),
                            )
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            StickerPreview(
                bitmap = bitmap,
                stickers = stickers,
                renderer = renderer,
                description = "Enlarged photo",
                modifier =
                    Modifier.fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                        ),
            )
            IconButton(
                onClick = onClose,
                modifier =
                    Modifier.align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = .35f), CircleShape),
            ) {
                Icon(Icons.Outlined.Close, "Close enlarged photo", tint = Color.White)
            }
            Text(
                "Pinch to zoom",
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp),
                color = Color.White.copy(alpha = .7f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
