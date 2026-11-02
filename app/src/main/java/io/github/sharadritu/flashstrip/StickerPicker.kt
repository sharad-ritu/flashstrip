package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface StickerThumbnailState {
    data object Loading : StickerThumbnailState

    data class Ready(val bitmap: Bitmap) : StickerThumbnailState

    data object Failed : StickerThumbnailState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StickerPicker(
    renderer: PhotoRenderer,
    onSelect: (StickerDesign) -> Unit,
    onClose: () -> Unit,
) {
    var pack by rememberSaveable { mutableStateOf(StickerPack.Cuties) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sticker studio", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${StickerDesign.entries.size} stickers in ${StickerPack.entries.size} collections",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close stickers") }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(StickerPack.entries.size) { index ->
                val value = StickerPack.entries[index]
                FilterChip(
                    selected = pack == value,
                    onClick = { pack = value },
                    label = { Text(value.label) },
                    modifier = Modifier.testTag("sticker-pack-${value.name}"),
                )
            }
        }
        key(pack) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier =
                    Modifier.fillMaxWidth().heightIn(max = 560.dp).testTag("sticker-catalog"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(StickerDesign.entries.filter { it.pack == pack }, key = { it.name }) { design
                    ->
                    val state by
                        produceState<StickerThumbnailState>(StickerThumbnailState.Loading, design) {
                            value =
                                try {
                                    StickerThumbnailState.Ready(
                                        withContext(Dispatchers.IO) {
                                            renderer.stickerBitmap(design)
                                        },
                                    )
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    StickerThumbnailState.Failed
                                }
                        }
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = state is StickerThumbnailState.Ready) {
                                onSelect(design)
                                onClose()
                            }
                            .testTag("sticker-${design.name}")
                            .semantics { contentDescription = "Add ${design.label}" }
                            .padding(5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (val current = state) {
                                is StickerThumbnailState.Ready ->
                                    Image(
                                        current.bitmap.asImageBitmap(),
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit,
                                    )
                                StickerThumbnailState.Loading ->
                                    CircularProgressIndicator(
                                        Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                StickerThumbnailState.Failed ->
                                    Icon(
                                        Icons.Outlined.BrokenImage,
                                        "Sticker unavailable",
                                        tint = Muted,
                                    )
                            }
                        }
                        Text(
                            design.label,
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
