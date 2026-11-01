package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun rememberLookSamples(renderer: PhotoRenderer, source: File?): Map<Look, Bitmap> {
    val samples by
        produceState<Map<Look, Bitmap>>(emptyMap(), renderer, source) {
            delay(150)
            value =
                withContext(Dispatchers.Default) {
                    try {
                        renderer.samples(source)
                    } catch (_: Exception) {
                        renderer.samples()
                    }
                }
        }
    return samples
}

@Composable
fun LookDock(
    options: EditOptions,
    renderer: PhotoRenderer,
    source: File?,
    favorites: Set<Look>,
    enabled: Boolean,
    onOptions: (EditOptions) -> Unit,
    onFavorite: (Look) -> Unit,
) {
    var browser by remember { mutableStateOf(false) }
    val samples = rememberLookSamples(renderer, source)
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${options.look.family.label} looks",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
            )
            IconButton(
                onClick = { onFavorite(options.look) },
                enabled = enabled,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    if (options.look in favorites) Icons.Outlined.Favorite
                    else Icons.Outlined.FavoriteBorder,
                    if (options.look in favorites) "Remove favorite look" else "Favorite this look",
                    tint = Cherry,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = {
                    onOptions(
                        options.copy(look = Look.entries.filter { it != options.look }.random()),
                    )
                },
                enabled = enabled,
                modifier = Modifier.size(38.dp).testTag("shuffle-look"),
            ) {
                Icon(Icons.Outlined.Shuffle, "Surprise me", Modifier.size(20.dp), tint = Cherry)
            }
            TextButton(
                onClick = { browser = true },
                enabled = enabled,
                modifier = Modifier.testTag("browse-looks"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            ) {
                Text("All ${Look.entries.size}", fontSize = 12.sp)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val looks = Look.entries.filter { it.family == options.look.family }
            items(looks.size) { index ->
                val look = looks[index]
                Column(
                    Modifier.width(66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { onOptions(options.copy(look = look)) }
                        .testTag("look-${look.name}")
                        .semantics {
                            selected = look == options.look
                            contentDescription = "${look.label}, ${look.description}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .height(55.dp)
                            .border(
                                if (look == options.look) 2.dp else 0.dp,
                                if (look == options.look) Cherry else Color.Transparent,
                                RoundedCornerShape(10.dp),
                            )
                            .padding(3.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(look.swatch)),
                    ) {
                        samples[look]?.let {
                            Image(
                                it.asImageBitmap(),
                                null,
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        if (look == options.look)
                            Icon(
                                Icons.Outlined.Check,
                                null,
                                Modifier.align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(15.dp)
                                    .background(Cherry, CircleShape),
                                tint = Color.White,
                            )
                    }
                    Text(
                        look.label,
                        Modifier.padding(top = 4.dp, bottom = 3.dp),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (look == options.look) Cherry else Muted,
                    )
                }
            }
        }
    }
    if (browser)
        LookBrowser(
            options.look,
            samples,
            source != null,
            favorites,
            onFavorite,
            {
                onOptions(options.copy(look = it))
                browser = false
            },
            { browser = false },
        )
}

private sealed interface LookShelf {
    data object All : LookShelf

    data object Favorites : LookShelf

    data class Family(val value: LookFamily) : LookShelf
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookBrowser(
    current: Look,
    samples: Map<Look, Bitmap>,
    fromPhoto: Boolean,
    favorites: Set<Look>,
    onFavorite: (Look) -> Unit,
    onSelect: (Look) -> Unit,
    onClose: () -> Unit,
) {
    var shelf by remember { mutableStateOf<LookShelf>(LookShelf.All) }
    var query by rememberSaveable { mutableStateOf("") }
    val looks =
        Look.entries.filter { look ->
            val matches =
                when (val selectedShelf = shelf) {
                    LookShelf.All -> true
                    LookShelf.Favorites -> look in favorites
                    is LookShelf.Family -> look.family == selectedShelf.value
                }
            matches && (look.label.contains(query, true) || look.description.contains(query, true))
        }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.91f)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Find your look", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${Look.entries.size} ways to make it yours",
                        color = Muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close looks") }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search looks") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                shape = RoundedCornerShape(18.dp),
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("search-looks"),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = shelf == LookShelf.All,
                        onClick = { shelf = LookShelf.All },
                        label = { Text("All") },
                    )
                }
                item {
                    FilterChip(
                        selected = shelf == LookShelf.Favorites,
                        onClick = { shelf = LookShelf.Favorites },
                        label = { Text("Favorites") },
                        leadingIcon = {
                            Icon(Icons.Outlined.FavoriteBorder, null, Modifier.size(17.dp))
                        },
                    )
                }
                items(LookFamily.entries.size) { index ->
                    val family = LookFamily.entries[index]
                    FilterChip(
                        selected = shelf == LookShelf.Family(family),
                        onClick = { shelf = LookShelf.Family(family) },
                        label = { Text(family.label) },
                    )
                }
            }
            if (looks.isEmpty())
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        if (shelf == LookShelf.Favorites) "Tap a heart to save your favorite looks."
                        else "No looks match that search.",
                        Modifier.padding(24.dp),
                        color = Muted,
                    )
                }
            else
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f).testTag("look-catalog"),
                    contentPadding = PaddingValues(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(looks, key = { it.name }) { look ->
                        Column(
                            Modifier.clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(look) }
                                .testTag("catalog-${look.name}")
                                .semantics { selected = look == current },
                        ) {
                            Box(
                                Modifier.fillMaxWidth()
                                    .aspectRatio(.8f)
                                    .border(
                                        if (look == current) 2.dp else 0.dp,
                                        if (look == current) Cherry else Color.Transparent,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(look.swatch)),
                            ) {
                                samples[look]?.let {
                                    Image(
                                        it.asImageBitmap(),
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                                IconButton(
                                    onClick = { onFavorite(look) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(40.dp),
                                ) {
                                    Icon(
                                        if (look in favorites) Icons.Outlined.Favorite
                                        else Icons.Outlined.FavoriteBorder,
                                        "Favorite ${look.label}",
                                        Modifier.size(21.dp),
                                        tint = if (look in favorites) Cherry else Color.White,
                                    )
                                }
                                if (look == current)
                                    Icon(
                                        Icons.Outlined.Check,
                                        null,
                                        Modifier.align(Alignment.BottomEnd)
                                            .padding(7.dp)
                                            .size(20.dp)
                                            .background(Cherry, CircleShape),
                                        tint = Color.White,
                                    )
                            }
                            Text(
                                look.label,
                                Modifier.padding(top = 5.dp),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Ink,
                            )
                            Text(
                                look.family.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    }
                }
            Text(
                if (fromPhoto) "Samples use your photo. Tap a look to apply it."
                else "Illustrated color samples. Tap a look to try it on the camera.",
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}
