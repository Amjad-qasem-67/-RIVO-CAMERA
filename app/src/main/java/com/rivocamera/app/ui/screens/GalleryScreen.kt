package com.rivocamera.app.ui.screens

import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.rivocamera.app.R
import com.rivocamera.app.camera.ImageProcessor
import com.rivocamera.app.data.FilterPreset
import com.rivocamera.app.data.ImageEditParams
import com.rivocamera.app.data.MediaDateGroup
import com.rivocamera.app.data.MediaItem
import com.rivocamera.app.data.SaveLocationOption
import com.rivocamera.app.gallery.MediaRepository
import com.rivocamera.app.ui.components.GlassIconButton
import com.rivocamera.app.ui.components.PurpleLoadingSpinner
import com.rivocamera.app.ui.theme.RivoColors
import com.rivocamera.app.ui.theme.rivoGlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class GallerySubState { GRID, VIEWER, EDITOR }

@Composable
fun GalleryScreen(
    saveLocation: SaveLocationOption,
    glassIntensity: Float,
    onBackToCamera: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { MediaRepository(context) }

    var groups by remember { mutableStateOf<List<MediaDateGroup>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var subState by remember { mutableStateOf(GallerySubState.GRID) }
    var selectedItem by remember { mutableStateOf<MediaItem?>(null) }

    val flatItems = remember(groups) { groups.flatMap { it.items } }

    fun reload() {
        scope.launch {
            isLoading = true
            groups = repo.loadMediaGrouped()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            subState = GallerySubState.GRID
            selectedItem = null
            reload()
        }
    }

    AnimatedContent(
        targetState = subState,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "gallery_state"
    ) { state ->
        when (state) {
            GallerySubState.GRID -> {
                GalleryGridView(
                    groups = groups,
                    isLoading = isLoading,
                    glassIntensity = glassIntensity,
                    onBack = onBackToCamera,
                    onItemClick = { item ->
                        selectedItem = item
                        subState = GallerySubState.VIEWER
                    }
                )
            }
            GallerySubState.VIEWER -> {
                val startIdx = flatItems.indexOfFirst { it.id == selectedItem?.id }.coerceAtLeast(0)
                if (flatItems.isEmpty()) {
                    subState = GallerySubState.GRID
                } else {
                    GalleryFullscreenViewer(
                        items = flatItems,
                        initialIndex = startIdx,
                        glassIntensity = glassIntensity,
                        onBack = { subState = GallerySubState.GRID },
                        onShare = { repo.shareMedia(it) },
                        onEdit = { item ->
                            selectedItem = item
                            subState = GallerySubState.EDITOR
                        },
                        onDelete = { item ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val pi = repo.buildDeletePendingIntent(listOf(item.uri))
                                if (pi != null) {
                                    deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                                }
                            } else {
                                scope.launch {
                                    if (repo.deleteLegacy(item.uri)) {
                                        subState = GallerySubState.GRID
                                        reload()
                                    }
                                }
                            }
                        }
                    )
                }
            }
            GallerySubState.EDITOR -> {
                val item = selectedItem
                if (item == null || item.isVideo) {
                    subState = GallerySubState.VIEWER
                } else {
                    PhotoEditorView(
                        item = item,
                        saveLocation = saveLocation,
                        glassIntensity = glassIntensity,
                        onBack = { subState = GallerySubState.VIEWER },
                        onSaved = {
                            Toast.makeText(
                                context,
                                context.getString(R.string.editor_saved),
                                Toast.LENGTH_SHORT
                            ).show()
                            subState = GallerySubState.GRID
                            reload()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryGridView(
    groups: List<MediaDateGroup>,
    isLoading: Boolean,
    glassIntensity: Float,
    onBack: () -> Unit,
    onItemClick: (MediaItem) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(RivoColors.DeepBlack, RivoColors.DeepPurple.copy(alpha = 0.28f), RivoColors.DeepBlack)
                )
            )
            .systemBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    glassIntensity = glassIntensity
                )
                Text(
                    text = stringResource(R.string.gallery_title),
                    color = RivoColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PurpleLoadingSpinner()
                }
            } else if (groups.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.gallery_empty),
                        color = RivoColors.TextSecondary,
                        fontSize = 15.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groups.forEach { group ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = group.label,
                                color = RivoColors.LavenderGlow,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(group.items, key = { "${it.isVideo}_${it.id}" }) { item ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RivoColors.Obsidian)
                                    .clickable { onItemClick(item) }
                            ) {
                                AsyncImage(
                                    model = item.uri,
                                    contentDescription = item.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (item.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.68f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = RivoColors.LavenderGlow,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = formatDuration(item.durationMs),
                                                color = Color.White,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryFullscreenViewer(
    items: List<MediaItem>,
    initialIndex: Int,
    glassIntensity: Float,
    onBack: () -> Unit,
    onShare: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    val currentItem = items.getOrNull(pagerState.currentPage) ?: return
    var showInfoDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RivoColors.DeepBlack)
            .systemBarsPadding()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            if (item.isVideo) {
                VideoPlayerBox(uri = item.uri)
            } else {
                ZoomablePhotoBox(uri = item.uri)
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                glassIntensity = glassIntensity
            )
            GlassIconButton(
                icon = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.gallery_info),
                onClick = { showInfoDialog = true },
                glassIntensity = glassIntensity
            )
        }

        // Bottom Actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .rivoGlassSurface(shape = CircleShape, intensity = glassIntensity)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.gallery_share),
                onClick = { onShare(currentItem) },
                glassIntensity = glassIntensity
            )
            if (!currentItem.isVideo) {
                GlassIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.gallery_edit),
                    onClick = { onEdit(currentItem) },
                    glassIntensity = glassIntensity
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.gallery_delete),
                onClick = { onDelete(currentItem) },
                tint = RivoColors.RecordRed,
                glassIntensity = glassIntensity
            )
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = RivoColors.Obsidian,
            title = { Text(currentItem.displayName, color = RivoColors.TextPrimary, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${currentItem.mimeType}", color = RivoColors.TextSecondary, fontSize = 13.sp)
                    Text("Resolution: ${currentItem.width} × ${currentItem.height}", color = RivoColors.TextSecondary, fontSize = 13.sp)
                    Text("Size: ${String.format(Locale.US, "%.2f MB", currentItem.sizeBytes / (1024f * 1024f))}", color = RivoColors.TextSecondary, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("OK", color = RivoColors.LavenderGlow)
                }
            }
        )
    }
}

@Composable
private fun ZoomablePhotoBox(uri: Uri) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(uri) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            scale = 2.8f
                        }
                    }
                )
            }
            .pointerInput(uri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 6f)
                    scale = newScale
                    if (newScale > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY
                )
        )
    }
}

@Composable
private fun VideoPlayerBox(uri: Uri) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun PhotoEditorView(
    item: MediaItem,
    saveLocation: SaveLocationOption,
    glassIntensity: Float,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var params by remember { mutableStateOf(ImageEditParams()) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Filters, 1 = Adjust
    var isSaving by remember { mutableStateOf(false) }

    val androidMatrix = remember(params) { ImageProcessor.buildEditColorMatrix(params) }
    val composeColorMatrix = remember(androidMatrix) { ColorMatrix(androidMatrix.array) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RivoColors.DeepBlack)
            .systemBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                glassIntensity = glassIntensity
            )
            Text(
                text = stringResource(R.string.editor_title),
                color = RivoColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
            Button(
                onClick = {
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch(Dispatchers.Default) {
                        val bmp = context.contentResolver.openInputStream(item.uri)?.use {
                            BitmapFactory.decodeStream(it)
                        }
                        if (bmp != null) {
                            val edited = ImageProcessor.applyEditsToBitmap(bmp, params)
                            bmp.recycle()
                            ImageProcessor.saveBitmapToMediaStore(
                                context = context,
                                bitmap = edited,
                                displayName = "RIVO_EDIT_${System.currentTimeMillis()}.jpg",
                                saveLocation = saveLocation,
                                quality = 98
                            )
                            edited.recycle()
                        }
                        withContext(Dispatchers.Main) {
                            isSaving = false
                            onSaved()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RivoColors.RoyalPurple),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSaving) {
                    PurpleLoadingSpinner(size = 18.dp)
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.editor_save), fontSize = 13.sp)
                }
            }
        }

        // Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = item.uri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(composeColorMatrix),
                modifier = Modifier.fillMaxSize()
            )
        }

        // Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .rivoGlassSurface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    intensity = glassIntensity
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorTabChip(stringResource(R.string.editor_filters), activeTab == 0) { activeTab = 0 }
                Spacer(Modifier.size(12.dp))
                EditorTabChip(stringResource(R.string.editor_adjust), activeTab == 1) { activeTab = 1 }
            }
            Spacer(Modifier.height(12.dp))

            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterPreset.entries.forEach { preset ->
                        val selected = params.filter == preset
                        val label = when (preset) {
                            FilterPreset.ORIGINAL -> stringResource(R.string.filter_original)
                            FilterPreset.VIVID -> stringResource(R.string.filter_vivid)
                            FilterPreset.RIVO_PURPLE -> stringResource(R.string.filter_rivo_purple)
                            FilterPreset.NOIR -> stringResource(R.string.filter_noir)
                            FilterPreset.VINTAGE -> stringResource(R.string.filter_vintage)
                            FilterPreset.CINEMA -> stringResource(R.string.filter_cinema)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) RivoColors.RoyalPurple else RivoColors.Obsidian)
                                .border(
                                    1.dp,
                                    if (selected) RivoColors.LavenderGlow else RivoColors.GlassBorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { params = params.copy(filter = preset) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(label, color = RivoColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EditorSlider(stringResource(R.string.editor_brightness), params.brightness, -80f..80f) {
                        params = params.copy(brightness = it)
                    }
                    EditorSlider(stringResource(R.string.editor_contrast), params.contrast, 0.5f..1.8f) {
                        params = params.copy(contrast = it)
                    }
                    EditorSlider(stringResource(R.string.editor_saturation), params.saturation, 0f..2f) {
                        params = params.copy(saturation = it)
                    }
                    EditorSlider(stringResource(R.string.editor_warmth), params.warmth, -1f..1f) {
                        params = params.copy(warmth = it)
                    }
                    EditorSlider(stringResource(R.string.editor_sharpness), params.sharpness, 0f..1f) {
                        params = params.copy(sharpness = it)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorTabChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) RivoColors.RoyalPurple else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else RivoColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = RivoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(0.28f))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = RivoColors.LavenderGlow,
                activeTrackColor = RivoColors.NeonViolet
            ),
            modifier = Modifier
                .weight(0.72f)
                .height(30.dp)
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
