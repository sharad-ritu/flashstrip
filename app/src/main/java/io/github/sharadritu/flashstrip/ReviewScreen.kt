package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed interface PreviewState {
    data object Loading : PreviewState

    data class Ready(val bitmap: Bitmap) : PreviewState

    data object Failed : PreviewState
}

@Composable
fun ReviewScreen(
    draft: Draft,
    renderer: PhotoRenderer,
    busy: Boolean,
    onOptions: (EditOptions) -> Unit,
    onBack: () -> Unit,
    onRetake: (Pose) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val booth = draft.photos is BoothPhotos
    val focus = LocalFocusManager.current
    val previewHeight =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } *
            if (booth) .40f else .42f
    var original by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var sizesOpen by remember { mutableStateOf(false) }
    val preview by
        produceState<PreviewState>(PreviewState.Loading, draft, original, retry) {
            value = PreviewState.Loading
            delay(100)
            value =
                try {
                    val bitmap =
                        withContext(Dispatchers.Default) {
                            if (original) renderer.decode(draft.photos.sources.single(), 1400)
                            else renderer.render(draft, 1000)
                        }
                    PreviewState.Ready(bitmap)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    PreviewState.Failed
                }
        }
    fun update(options: EditOptions) {
        original = false
        onOptions(options)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !busy) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to camera")
            }
            Text(
                if (booth) "Your photo booth" else "Your photo",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!booth)
                TextButton(onClick = { original = !original }, enabled = !busy) {
                    Text(if (original) "Show edit" else "Original")
                }
        }
        LazyColumn(
            Modifier.weight(1f).testTag("review-controls"),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item {
                Box(
                    Modifier.fillMaxWidth()
                        .height(previewHeight)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val image = preview) {
                        PreviewState.Loading -> CircularProgressIndicator()
                        PreviewState.Failed ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.BrokenImage, null, Modifier.size(36.dp))
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "This photo could not be opened. Try another photo.",
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = { retry++ }) { Text("Retry") }
                            }
                        is PreviewState.Ready ->
                            Image(
                                image.bitmap.asImageBitmap(),
                                if (original) "Original photo" else "Finished photo",
                                Modifier.fillMaxSize().testTag("photo-preview"),
                                contentScale = ContentScale.Fit,
                            )
                    }
                    if (busy)
                        CircularProgressIndicator(
                            Modifier.background(Paper, CircleShape).padding(12.dp),
                        )
                    if (original)
                        SuggestionChip(
                            onClick = { original = false },
                            label = { Text("Original photo") },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                }
            }
            if (booth)
                item {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Text(
                            "Tap a photo to retake it",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pose.entries.forEach { pose ->
                                Box(
                                    Modifier.weight(1f)
                                        .aspectRatio(4f / 3)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Paper)
                                        .clickable(enabled = !busy) { onRetake(pose) }
                                        .testTag("retake-${pose.number}")
                                        .semantics {
                                            contentDescription = "Retake photo ${pose.number}"
                                        },
                                ) {
                                    Thumbnail(draft.photos.sources[pose.ordinal], renderer)
                                    Icon(
                                        Icons.Outlined.Refresh,
                                        null,
                                        Modifier.align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .size(19.dp)
                                            .background(Color.Black.copy(alpha = .4f), CircleShape),
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            item {
                LookSelector(draft.options.look, !busy) { update(draft.options.copy(look = it)) }
            }
            if (booth) {
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            BoothLayout.entries.forEachIndexed { index, layout ->
                                SegmentedButton(
                                    selected = draft.options.layout == layout,
                                    onClick = { update(draft.options.copy(layout = layout)) },
                                    enabled = !busy,
                                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                                    icon = {},
                                ) {
                                    Text(layout.label)
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Border", Modifier.weight(1f))
                        FrameTone.entries.forEach { tone ->
                            IconButton(
                                onClick = { update(draft.options.copy(border = tone)) },
                                enabled = !busy,
                                modifier =
                                    Modifier.padding(start = 8.dp)
                                        .size(48.dp)
                                        .background(Color(tone.argb), CircleShape)
                                        .border(
                                            if (draft.options.border == tone) 2.dp else 1.dp,
                                            if (draft.options.border == tone) Violet
                                            else Color.Black.copy(alpha = .15f),
                                            CircleShape,
                                        )
                                        .testTag("border-${tone.name}")
                                        .semantics {
                                            selected = draft.options.border == tone
                                            contentDescription = "${tone.label} border"
                                        },
                            ) {
                                if (draft.options.border == tone)
                                    Icon(Icons.Outlined.Check, null, tint = Ink)
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        value = draft.options.caption,
                        onValueChange = { update(draft.options.copy(caption = it.take(36))) },
                        enabled = !busy,
                        singleLine = true,
                        label = { Text("Add a caption") },
                        placeholder = { Text("Saturday with the girls") },
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp).testTag("caption"),
                    )
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Date stamp", Modifier.weight(1f))
                    Switch(
                        checked = draft.options.timestamp,
                        onCheckedChange = { update(draft.options.copy(timestamp = it)) },
                        enabled = !busy,
                        modifier = Modifier.semantics { contentDescription = "Date stamp" },
                    )
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Photo size", Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { sizesOpen = true }, enabled = !busy) {
                            Text("${draft.options.size.label} · ${draft.options.size.longEdge}px")
                        }
                        DropdownMenu(
                            expanded = sizesOpen,
                            onDismissRequest = { sizesOpen = false },
                        ) {
                            ExportSize.entries.forEach { size ->
                                DropdownMenuItem(
                                    text = { Text("${size.label} · ${size.longEdge}px") },
                                    onClick = {
                                        sizesOpen = false
                                        update(draft.options.copy(size = size))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onSave,
                enabled = !busy && preview is PreviewState.Ready,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("save-photo"),
            ) {
                Icon(Icons.Outlined.FileDownload, null, Modifier.size(21.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "Working…" else "Save photo")
            }
            OutlinedButton(
                onClick = onShare,
                enabled = !busy && preview is PreviewState.Ready,
                modifier = Modifier.heightIn(min = 50.dp).testTag("share-photo"),
            ) {
                Icon(Icons.Outlined.Share, null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }
    }
}

@Composable
private fun Thumbnail(file: File, renderer: PhotoRenderer) {
    val bitmap by
        produceState<Bitmap?>(null, file) {
            value =
                withContext(Dispatchers.Default) {
                    try {
                        renderer.decode(file, 200)
                    } catch (_: Exception) {
                        null
                    }
                }
        }
    bitmap?.let {
        Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
