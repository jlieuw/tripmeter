package io.github.jlieuw.tripmeter.app.ui.construction

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.app.construction.ConstructionViewModel
import io.github.jlieuw.tripmeter.app.construction.SavedEntry
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.app.ui.theme.PanelColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Overview of saved constructions, newest first. Tap one to open it on the Constructie page; swipe
 * one away to delete it (the snackbar can take that back).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedConstructionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: ConstructionViewModel = viewModel(viewModelStoreOwner = context.findActivity())
    val saved by vm.saved.collectAsState()
    val current by vm.current.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deleted = stringResource(R.string.path_deleted)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(vm) { vm.refreshSaved() }

    fun delete(entry: SavedEntry) {
        // The swipe can report its end more than once.
        if (vm.saved.value.none { it.id == entry.id }) return
        vm.deleteSaved(entry.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(deleted.format(entry.data.name), undoLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.restoreSaved(entry.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.saved_constructions)) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 24.sp) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (saved.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_saved_constructions), color = LabelColor, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(saved, key = { it.id }) { entry ->
                    SwipeToDelete(onDelete = { delete(entry) }) {
                        SavedRow(entry, opened = entry.id == current?.id) {
                            vm.openSaved(entry.id)
                            onBack()
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun SavedRow(entry: SavedEntry, opened: Boolean, onClick: () -> Unit) {
    val data = entry.data
    val shortest = data.shortest()
    val count = pluralStringResource(R.plurals.saved_path_count, data.paths.size, data.paths.size)
    val detail = shortest?.let { stringResource(R.string.saved_shortest, it.first, it.second) }
        ?: stringResource(R.string.saved_no_routes)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Thumbnail(entry, Modifier.size(width = 88.dp, height = 66.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    data.name,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (opened) Text(stringResource(R.string.construction_opened), color = AccentColor, style = MaterialTheme.typography.labelSmall)
            }
            Text(ConstructionViewModel.formatDate(data.createdAtMs), color = LabelColor, style = MaterialTheme.typography.bodySmall)
            Text("$count · $detail", color = LabelColor, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The small map with routes; re-read when the construction was saved again. */
@Composable
private fun Thumbnail(entry: SavedEntry, modifier: Modifier) {
    val bitmap = remember(entry.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(entry.id, entry.data.updatedAtMs) {
        bitmap.value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(entry.thumbnail.path)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(PanelColor)) {
        bitmap.value?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
