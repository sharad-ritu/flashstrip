package io.github.sharadritu.flashstrip

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun StickerControls(
    stickers: List<PlacedSticker>,
    selectedId: StickerId?,
    renderer: PhotoRenderer,
    enabled: Boolean,
    onAdd: () -> Unit,
    onSelect: (StickerId?) -> Unit,
    onChange: (List<PlacedSticker>) -> Unit,
    onTransform: (StickerId, StickerTransform) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val selectedSticker = stickers.firstOrNull { it.id == selectedId }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onAdd,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.testTag("add-stickers"),
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("Add")
            }
            if (stickers.isEmpty())
                Text(
                    "${StickerDesign.entries.size} illustrated stickers",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            else
                LazyRow(
                    Modifier.weight(1f).height(44.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    itemsIndexed(stickers, key = { _, sticker -> sticker.id.value }) {
                        index,
                        sticker ->
                        val art = rememberStickerThumbnail(sticker.design, renderer)
                        Box(
                            Modifier.size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (sticker.id == selectedId) Paper else Color.Transparent,
                                )
                                .border(
                                    if (sticker.id == selectedId) 2.dp else 1.dp,
                                    if (sticker.id == selectedId) Cherry else Rim,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(enabled = enabled) { onSelect(sticker.id) }
                                .semantics {
                                    selected = sticker.id == selectedId
                                    contentDescription =
                                        "Select sticker ${index + 1}: ${sticker.design.label}"
                                }
                                .testTag("sticker-layer-${sticker.id.value}")
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (art) {
                                is StickerThumbnailState.Ready ->
                                    Image(
                                        art.bitmap.asImageBitmap(),
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit,
                                    )
                                StickerThumbnailState.Loading ->
                                    CircularProgressIndicator(
                                        Modifier.size(12.dp),
                                        strokeWidth = 1.dp,
                                    )
                                StickerThumbnailState.Failed ->
                                    Icon(Icons.Outlined.BrokenImage, null, tint = Muted)
                            }
                        }
                    }
                }
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled && stickers.isNotEmpty()) {
                    Icon(Icons.Outlined.MoreHoriz, "More sticker actions")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Clear all stickers") },
                        onClick = {
                            onChange(emptyList())
                            onSelect(null)
                            menu = false
                        },
                        leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                        modifier = Modifier.testTag("clear-stickers"),
                    )
                }
            }
        }
        if (selectedSticker == null) {
            Text(
                if (stickers.isEmpty()) "Choose a sticker, then drag it anywhere on your photo."
                else "Tap a sticker above or on your photo to edit it.",
                Modifier.padding(top = 8.dp, bottom = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selectedSticker.design.label,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { onSelect(null) },
                    enabled = enabled,
                    modifier = Modifier.testTag("sticker-done"),
                ) {
                    Text("Done")
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Size",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
                Text(
                    "${(selectedSticker.transform.size * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = Cherry,
                    modifier = Modifier.testTag("sticker-size-percent"),
                )
                TextButton(
                    onClick = {
                        onTransform(
                            selectedSticker.id,
                            selectedSticker.transform.copy(size = StickerSizing.Default),
                        )
                    },
                    enabled = enabled && selectedSticker.transform.size != StickerSizing.Default,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text("Reset", fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        onTransform(
                            selectedSticker.id,
                            selectedSticker.transform.copy(
                                size =
                                    (selectedSticker.transform.size - .05f).coerceAtLeast(
                                        StickerSizing.Min,
                                    ),
                            ),
                        )
                    },
                    enabled = enabled && selectedSticker.transform.size > StickerSizing.Min,
                ) {
                    Icon(Icons.Outlined.Remove, "Make sticker smaller")
                }
                Slider(
                    value = selectedSticker.transform.size,
                    onValueChange = { value ->
                        onTransform(
                            selectedSticker.id,
                            selectedSticker.transform.copy(
                                size = value.coerceIn(StickerSizing.Min, StickerSizing.Max),
                            ),
                        )
                    },
                    valueRange = 0f..StickerSizing.Max,
                    enabled = enabled,
                    modifier =
                        Modifier.weight(1f).testTag("sticker-size").semantics {
                            contentDescription = "Sticker size"
                        },
                )
                IconButton(
                    onClick = {
                        onTransform(
                            selectedSticker.id,
                            selectedSticker.transform.copy(
                                size =
                                    (selectedSticker.transform.size + .05f).coerceAtMost(
                                        StickerSizing.Max,
                                    ),
                            ),
                        )
                    },
                    enabled = enabled && selectedSticker.transform.size < StickerSizing.Max,
                ) {
                    Icon(Icons.Outlined.Add, "Make sticker bigger")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val copy =
                            selectedSticker.copy(
                                id = StickerId.create(),
                                transform =
                                    selectedSticker.transform.copy(
                                        x = (selectedSticker.transform.x + .06f).coerceAtMost(1f),
                                        y = (selectedSticker.transform.y + .06f).coerceAtMost(1f),
                                    ),
                            )
                        onChange(stickers + copy)
                        onSelect(copy.id)
                    },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).testTag("duplicate-sticker"),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicate", fontSize = 11.sp)
                }
                TextButton(
                    onClick = {
                        onChange(
                            stickers.filterNot { it.id == selectedSticker.id } + selectedSticker,
                        )
                    },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).testTag("sticker-front"),
                ) {
                    Icon(Icons.Outlined.FlipToFront, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("To front", fontSize = 11.sp)
                }
                TextButton(
                    onClick = {
                        onChange(stickers.filterNot { it.id == selectedSticker.id })
                        onSelect(null)
                    },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.weight(1f).testTag("delete-sticker"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", fontSize = 11.sp)
                }
            }
        }
    }
}
