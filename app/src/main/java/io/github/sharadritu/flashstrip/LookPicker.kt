package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraStyleSheet(
    current: Look,
    renderer: PhotoRenderer,
    source: File?,
    onSelect: (Look) -> Unit,
    onClose: () -> Unit,
) {
    val samples by
        produceState<Map<Look, Bitmap>>(emptyMap(), source) {
            value =
                withContext(Dispatchers.Default) {
                    try {
                        renderer.samples(source)
                    } catch (_: Exception) {
                        renderer.samples()
                    }
                }
        }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Choose a camera",
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
            )
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close cameras") }
        }
        Text(
            "Preview shows colors. Full retro texture appears after capture.",
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp).testTag("camera-styles"),
            contentPadding = PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(Look.entries, key = { it.name }) { look ->
                Column(
                    Modifier.clickable {
                            onSelect(look)
                            onClose()
                        }
                        .testTag("catalog-${look.name}")
                        .semantics { selected = look == current },
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .aspectRatio(1.15f)
                            .border(
                                if (look == current) 2.dp else 0.dp,
                                Cherry,
                                RoundedCornerShape(12.dp),
                            )
                            .padding(3.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Shell),
                    ) {
                        samples[look]?.let {
                            Image(
                                it.asImageBitmap(),
                                null,
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        if (look == current)
                            Icon(
                                Icons.Outlined.Check,
                                null,
                                Modifier.align(Alignment.BottomEnd)
                                    .padding(7.dp)
                                    .background(Paper, RoundedCornerShape(8.dp))
                                    .padding(3.dp),
                                tint = Cherry,
                            )
                    }
                    Text(
                        look.label,
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        look.description,
                        Modifier.padding(top = 3.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
    }
}
