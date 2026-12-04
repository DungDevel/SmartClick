package com.example.smartclick.app.features.screenshots

import android.content.Intent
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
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
        }
    } }
    BackHandler(onBack = onClose)
    val colors = SmartClickThemeTokens.colors
    Column(Modifier.fillMaxSize().background(colors.bg).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onClose) { Text(stringResource(R.string.gallery_back)) }
            Text(stringResource(R.string.gallery_title), style = MaterialTheme.typography.titleLarge, color = colors.tx1)
            TextButton(onClick = { viewModel.confirmDialog(true) }, enabled = state.selected.isNotEmpty()) { Text(stringResource(R.string.gallery_delete)) }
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
                }
                Column(Modifier.pointerInput(entry.uri, state.selected) {
                    detectTapGestures(onLongPress = { viewModel.toggle(entry.uri) }, onTap = {
                        if (state.selected.isNotEmpty()) viewModel.toggle(entry.uri) else enlarged = entry.uri
                    })
                }.semantics { contentDescription = context.getString(R.string.gallery_thumbnail_description) }) {
                    Box {
                        bitmapState.value?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp))) }
                        if (entry.uri in state.selected) Checkbox(true, onCheckedChange = { viewModel.toggle(entry.uri) }, modifier = Modifier.align(Alignment.TopEnd))
                    }
                    if (entry.unsaved) Text(stringResource(R.string.gallery_unsaved), style = MaterialTheme.typography.labelSmall, color = colors.tx2)
                }
            }
        }
    }
    if (state.confirmDelete) AlertDialog(onDismissRequest = { viewModel.confirmDialog(false) }, title = { Text(stringResource(R.string.gallery_confirm_delete, state.selected.size)) }, confirmButton = { TextButton(onClick = {
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingPermissionDelete = true
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else viewModel.deleteConfirmed()
    }) { Text(stringResource(R.string.gallery_delete)) } }, dismissButton = { TextButton(onClick = { viewModel.confirmDialog(false) }) { Text(stringResource(R.string.gallery_cancel)) } })
    state.error?.let { message -> AlertDialog(onDismissRequest = viewModel::dismissError, text = { Text(if (state.permissionDenied) stringResource(R.string.gallery_permission_denied) else message.ifBlank { context.getString(R.string.gallery_error_generic) }) }, confirmButton = { TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.yes)) } }) }
    enlarged?.let { uri ->
        val imageState = remember(uri) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(uri) {
            imageState.value = withContext(Dispatchers.IO) { runCatching { if (uri.scheme == "file") BitmapFactory.decodeFile(uri.path) else context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream) }.getOrNull() }
        }
        AlertDialog(onDismissRequest = { enlarged = null }, text = { imageState.value?.let { Image(it.asImageBitmap(), stringResource(R.string.gallery_thumbnail_description), Modifier.fillMaxWidth()) } }, confirmButton = { TextButton(onClick = { enlarged = null }) { Text(stringResource(R.string.gallery_back)) } })
    }
}
