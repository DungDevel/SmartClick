package com.example.smartclick.app.features.screenshots

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CapturedScreenshotsScreen(
    onClose: () -> Unit,
    viewModel: CapturedScreenshotsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var pendingPermissionDelete by remember { mutableStateOf(false) }
    var pendingPermissionDownload by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingPermissionDownload) viewModel.downloadSelected()
        else if (granted && pendingPermissionDelete) viewModel.deleteConfirmed()
        else if (!granted && pendingPermissionDownload) viewModel.reportDownloadPermissionDenied()
        else if (!granted) viewModel.reportPermissionDenied()
        pendingPermissionDelete = false
        pendingPermissionDownload = false
    }
    val systemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.systemDeleteResult(it.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is GalleryEffect.ConfirmSystemDelete -> systemDelete.launch(IntentSenderRequest.Builder(effect.intentSender).build())
                is GalleryEffect.ShowDeleteSuccess -> android.widget.Toast.makeText(
                    context,
                    context.resources.getQuantityString(R.plurals.gallery_deleted_count, effect.deletedCount, effect.deletedCount),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                is GalleryEffect.DownloadComplete -> {
                    val message = when {
                        effect.failedCount == 0 -> context.resources.getQuantityString(
                            R.plurals.gallery_download_success_count,
                            effect.savedCount,
                            effect.savedCount
                        )
                        effect.savedCount == 0 -> context.getString(R.string.gallery_download_error)
                        else -> context.getString(R.string.gallery_download_partial, effect.savedCount, effect.failedCount)
                    }
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    BackHandler { if (!viewModel.handleBack()) onClose() }

    val colors = SmartClickThemeTokens.colors
    val viewerUri = state.viewerUri
    if (viewerUri != null) {
        FullscreenPhotoViewer(
            uri = viewerUri,
            onClose = viewModel::closeViewer,
            onUnavailable = viewModel::dropUnavailable
        )
    } else {
        Column(Modifier.fillMaxSize().background(colors.bg)) {
            GalleryHeader(
                title = if (state.selectionMode) {
                    context.resources.getQuantityString(R.plurals.gallery_selected_count, state.selected.size, state.selected.size)
                } else stringResource(R.string.gallery_title),
                selectionMode = state.selectionMode,
                onClose = { if (state.selectionMode) viewModel.exitSelectionMode() else onClose() }
            )
            if (state.images.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.gallery_empty), color = colors.tx2)
                }
            } else {
                LazyVerticalGrid(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    columns = GridCells.Adaptive(112.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.images, key = { it.uri.toString() }) { entry ->
                        val bitmapState = remember(entry.uri) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(entry.uri) {
                            bitmapState.value = loadScreenshotBitmap(context, entry.uri)
                            if (bitmapState.value == null) viewModel.dropUnavailable(entry.uri)
                        }
                        val selected = entry.uri in state.selected
                        Column(
                            Modifier.pointerInput(entry.uri, state.selectionMode, state.selected) {
                                detectTapGestures(
                                    onLongPress = { viewModel.longPressThumbnail(entry.uri) },
                                    onTap = { viewModel.tapThumbnail(entry.uri) }
                                )
                            }.semantics {
                                contentDescription = context.getString(R.string.gallery_thumbnail_description)
                            }
                        ) {
                            Box(Modifier.fillMaxWidth()) {
                                bitmapState.value?.let { bitmap ->
                                    Image(
                                        bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (state.selectionMode) {
                                    SelectionIndicator(
                                        selected = selected,
                                        selectedDescription = stringResource(R.string.gallery_selection_selected),
                                        unselectedDescription = stringResource(R.string.gallery_selection_unselected),
                                        accent = colors.acc,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(48.dp),
                                        onClick = { viewModel.toggle(entry.uri) }
                                    )
                                }
                            }
                            if (entry.unsaved) {
                                Text(
                                    stringResource(R.string.gallery_unsaved),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.tx2
                                )
                            }
                        }
                    }
                }
            }
            if (state.selectionMode) {
                SelectionActionBar(
                    downloadEnabled = viewModel.canDownloadSelection(),
                    deleteEnabled = state.selected.isNotEmpty() && state.downloadProgress == null,
                    progress = state.downloadProgress,
                    onDownload = {
                        val hasUnsaved = state.images.any { it.uri in state.selected && it.unsaved }
                        if (hasUnsaved && Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                            pendingPermissionDownload = true
                            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else viewModel.downloadSelected()
                    },
                    onDelete = { viewModel.confirmDialog(true) }
                )
            }
        }
    }

    if (state.confirmDelete && state.viewerUri == null) {
        AlertDialog(
            onDismissRequest = { viewModel.confirmDialog(false) },
            title = { Text(stringResource(R.string.gallery_confirm_delete, state.selected.size)) },
            confirmButton = {
                TextButton(onClick = {
                    val hasSavedSelection = state.images.any { it.uri in state.selected && !it.unsaved }
                    if (hasSavedSelection && Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        pendingPermissionDelete = true
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else viewModel.deleteConfirmed()
                }) { Text(stringResource(R.string.gallery_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmDialog(false) }) { Text(stringResource(R.string.gallery_cancel)) }
            }
        )
    }
    state.error?.takeIf { state.viewerUri == null }?.let { error ->
        val message = when (error) {
            GalleryError.PERMISSION_DENIED -> R.string.gallery_permission_denied
            GalleryError.DOWNLOAD_PERMISSION_DENIED -> R.string.gallery_download_permission_denied
            GalleryError.DELETE_FAILED -> R.string.gallery_error_generic
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            text = { Text(stringResource(message)) },
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.gallery_ok)) } }
        )
    }
}

@Composable
private fun GalleryHeader(title: String, selectionMode: Boolean, onClose: () -> Unit) {
    val closeDescription = stringResource(if (selectionMode) R.string.gallery_exit_selection else R.string.gallery_close_gallery)
    Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 56.dp),
            style = MaterialTheme.typography.titleLarge,
            color = SmartClickThemeTokens.colors.tx1,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart).size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = closeDescription, tint = SmartClickThemeTokens.colors.tx1)
        }
    }
}

@Composable
private fun SelectionActionBar(
    downloadEnabled: Boolean,
    deleteEnabled: Boolean,
    progress: ScreenshotDownloadProgress?,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val colors = SmartClickThemeTokens.colors
    Column(
        Modifier.fillMaxWidth().background(colors.bg).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        progress?.let {
            Text(stringResource(R.string.gallery_downloading, it.completed, it.total), color = colors.tx2, modifier = Modifier.align(Alignment.CenterHorizontally))
            LinearProgressIndicator(
                progress = { if (it.total == 0) 0f else it.completed.toFloat() / it.total },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onDownload,
                enabled = downloadEnabled,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics {
                    contentDescription = context.getString(R.string.gallery_download_accessibility)
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                DownloadGlyph()
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.gallery_download), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onDelete,
                enabled = deleteEnabled,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics {
                    contentDescription = context.getString(R.string.gallery_delete_accessibility)
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.gallery_delete), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FullscreenPhotoViewer(uri: Uri, onClose: () -> Unit, onUnavailable: (Uri) -> Unit) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = loadScreenshotBitmap(context, uri)
        if (bitmap == null) onUnavailable(uri)
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = stringResource(R.string.gallery_thumbnail_description),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp).size(48.dp)
                .background(Color.Black.copy(alpha = 0.48f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.gallery_close_image), tint = Color.White)
        }
    }
}

private suspend fun loadScreenshotBitmap(context: android.content.Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        if (uri.scheme == "file") BitmapFactory.decodeFile(uri.path)
        else context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
    }.getOrNull()
}

@Composable
private fun DownloadGlyph() {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val strokeWidth = 2.dp.toPx()
        drawLine(tint, Offset(size.width * .5f, size.height * .12f), Offset(size.width * .5f, size.height * .62f), strokeWidth, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * .28f, size.height * .43f), Offset(size.width * .5f, size.height * .65f), strokeWidth, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * .72f, size.height * .43f), Offset(size.width * .5f, size.height * .65f), strokeWidth, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * .2f, size.height * .8f), Offset(size.width * .8f, size.height * .8f), strokeWidth, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * .2f, size.height * .68f), Offset(size.width * .2f, size.height * .8f), strokeWidth, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width * .8f, size.height * .68f), Offset(size.width * .8f, size.height * .8f), strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
private fun SelectionIndicator(
    selected: Boolean,
    selectedDescription: String,
    unselectedDescription: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    Box(
        modifier = modifier.semantics {
                contentDescription = if (selected) selectedDescription else unselectedDescription
                role = Role.Checkbox
                this.selected = selected
                onClick(label = if (selected) selectedDescription else unselectedDescription) {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape)
                .background(if (selected) accent else colors.bg.copy(alpha = .72f), CircleShape)
                .then(if (selected) Modifier else Modifier.border(1.dp, colors.tx2.copy(alpha = .8f), CircleShape)),
            contentAlignment = Alignment.Center
        ) {
        if (selected) androidx.compose.foundation.Canvas(Modifier.size(12.dp)) {
            val check = Path().apply {
                moveTo(size.width * .18f, size.height * .52f)
                lineTo(size.width * .42f, size.height * .76f)
                lineTo(size.width * .84f, size.height * .28f)
            }
            drawPath(check, Color.White, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
        }
        }
    }
}
