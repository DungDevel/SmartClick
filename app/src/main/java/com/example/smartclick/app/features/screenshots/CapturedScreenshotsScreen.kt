package com.example.smartclick.app.features.screenshots

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CapturedScreenshotsScreen(onClose: () -> Unit, viewModel: CapturedScreenshotsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var enlarged by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingPermissionDelete by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingPermissionDelete) viewModel.deleteConfirmed()
        else if (!granted) viewModel.reportPermissionDenied()
        pendingPermissionDelete = false
    }
    val systemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { viewModel.systemDeleteResult(it.resultCode == android.app.Activity.RESULT_OK) }
    LaunchedEffect(Unit) { viewModel.effects.collect { effect ->
        when (effect) {
            is GalleryEffect.ConfirmSystemDelete -> systemDelete.launch(IntentSenderRequest.Builder(effect.intentSender).build())
            is GalleryEffect.ShowDeleteSuccess -> android.widget.Toast.makeText(
                context,
                context.resources.getQuantityString(R.plurals.gallery_deleted_count, effect.deletedCount, effect.deletedCount),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    } }
    BackHandler(onBack = onClose)
    val colors = SmartClickThemeTokens.colors
    Column(Modifier.fillMaxSize().background(colors.bg).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose, modifier = Modifier.wrapContentWidth().padding(end = 4.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_back), maxLines = 1, softWrap = false)
            }
            Text(
                stringResource(R.string.gallery_title),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = colors.tx1,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            TextButton(
                onClick = { viewModel.confirmDialog(true) },
                enabled = state.selected.isNotEmpty(),
                modifier = Modifier.wrapContentWidth().padding(start = 4.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(stringResource(R.string.gallery_delete), maxLines = 1, softWrap = false, modifier = Modifier.semantics { contentDescription = context.getString(R.string.gallery_delete_accessibility) })
            }
        }
        if (state.selected.isNotEmpty()) Text(stringResource(R.string.gallery_selected, state.selected.size), color = colors.tx2, modifier = Modifier.align(Alignment.CenterHorizontally))
        if (state.images.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.gallery_empty), color = colors.tx2) }
        } else LazyVerticalGrid(columns = GridCells.Adaptive(112.dp), contentPadding = PaddingValues(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.images, key = { it.uri.toString() }) { entry ->
                val bitmapState = remember(entry.uri) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(entry.uri) {
                    bitmapState.value = withContext(Dispatchers.IO) { runCatching {
                        if (entry.uri.scheme == "file") BitmapFactory.decodeFile(entry.uri.path)
                        else context.contentResolver.openInputStream(entry.uri)?.use(BitmapFactory::decodeStream)
                    }.getOrNull() }
                    if (bitmapState.value == null) viewModel.dropUnavailable(entry.uri)
                }
                val isSelected = entry.uri in state.selected
                Column(Modifier.pointerInput(entry.uri, state.selected) {
                    detectTapGestures(onLongPress = { viewModel.toggle(entry.uri) }, onTap = {
                        if (state.selected.isNotEmpty()) viewModel.toggle(entry.uri) else enlarged = entry.uri
                    })
                }.semantics { contentDescription = context.getString(R.string.gallery_thumbnail_description) }) {
                    Box {
                        bitmapState.value?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp))) }
                        SelectionIndicator(
                            selected = isSelected,
                            onClick = { viewModel.toggle(entry.uri) },
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                            selectedDescription = stringResource(R.string.gallery_selection_selected),
                            unselectedDescription = stringResource(R.string.gallery_selection_unselected),
                            accent = colors.acc
                        )
                    }
                    if (entry.unsaved) Text(stringResource(R.string.gallery_unsaved), style = MaterialTheme.typography.labelSmall, color = colors.tx2)
                }
            }
        }
    }
    if (state.confirmDelete) AlertDialog(onDismissRequest = { viewModel.confirmDialog(false) }, title = { Text(stringResource(R.string.gallery_confirm_delete, state.selected.size)) }, confirmButton = { TextButton(onClick = {
        val hasSavedSelection = state.images.any { it.uri in state.selected && !it.unsaved }
        if (hasSavedSelection && Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingPermissionDelete = true
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else viewModel.deleteConfirmed()
    }) { Text(stringResource(R.string.gallery_delete)) } }, dismissButton = { TextButton(onClick = { viewModel.confirmDialog(false) }) { Text(stringResource(R.string.gallery_cancel)) } })
    state.error?.let { error -> AlertDialog(onDismissRequest = viewModel::dismissError, text = {
        Text(stringResource(if (error == GalleryError.PERMISSION_DENIED) R.string.gallery_permission_denied else R.string.gallery_error_generic))
    }, confirmButton = { TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.gallery_ok)) } }) }
    enlarged?.let { uri ->
        val imageState = remember(uri) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(uri) {
            imageState.value = withContext(Dispatchers.IO) { runCatching { if (uri.scheme == "file") BitmapFactory.decodeFile(uri.path) else context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream) }.getOrNull() }
            if (imageState.value == null) {
                viewModel.dropUnavailable(uri)
                enlarged = null
            }
        }
        AlertDialog(onDismissRequest = { enlarged = null }, text = { imageState.value?.let { Image(it.asImageBitmap(), stringResource(R.string.gallery_thumbnail_description), Modifier.fillMaxWidth()) } }, confirmButton = { TextButton(onClick = { enlarged = null }) { Text(stringResource(R.string.gallery_back)) } })
    }
}

@Composable
private fun SelectionIndicator(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedDescription: String,
    unselectedDescription: String,
    accent: Color
) {
    val colors = SmartClickThemeTokens.colors
    Box(
        modifier = modifier.size(40.dp).clip(CircleShape)
            .background(if (selected) accent else colors.bg.copy(alpha = .72f), CircleShape)
            .then(if (selected) Modifier else Modifier.border(1.dp, colors.tx2.copy(alpha = .8f), CircleShape))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = if (selected) selectedDescription else unselectedDescription
                this.selected = selected
            },
        contentAlignment = Alignment.Center
    ) {
        if (selected) androidx.compose.foundation.Canvas(Modifier.size(17.dp)) {
            val check = Path().apply {
                moveTo(size.width * .18f, size.height * .52f)
                lineTo(size.width * .42f, size.height * .76f)
                lineTo(size.width * .84f, size.height * .28f)
            }
            drawPath(check, Color.White, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
