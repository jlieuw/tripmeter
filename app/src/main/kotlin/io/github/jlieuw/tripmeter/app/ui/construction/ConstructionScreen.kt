package io.github.jlieuw.tripmeter.app.ui.construction

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.app.construction.ConstructionViewModel
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.app.ui.theme.PanelColor
import io.github.jlieuw.tripmeter.engine.Construction
import io.github.jlieuw.tripmeter.engine.ConstructionState
import io.github.jlieuw.tripmeter.engine.ConstructionTool
import io.github.jlieuw.tripmeter.engine.DrawStyle
import io.github.jlieuw.tripmeter.engine.MeasurePath
import io.github.jlieuw.tripmeter.engine.Ranking
import kotlinx.coroutines.launch

private val ShortestColor = Color(0xFF66BB6A)
private val LongestColor = Color(0xFFEF5350)

/**
 * Measuring routes on a photo of a map: set the scale from the map's scale bar, draw each possible
 * route in its own colour and compare their lengths.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConstructionScreen(onBack: () -> Unit, onOpenSaved: () -> Unit) {
    val context = LocalContext.current
    // Activity-scoped: the map and paths survive leaving and reopening this page.
    val vm: ConstructionViewModel = viewModel(viewModelStoreOwner = context.findActivity())
    val state by vm.state.collectAsState()
    val image by vm.image.collectAsState()
    val current by vm.current.collectAsState()
    var nameDialog by rememberSaveable { mutableStateOf(false) }
    val fitRequest by vm.fitRequest.collectAsState()
    val busy by vm.busy.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var openMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    var optionsPathId by rememberSaveable { mutableStateOf<Long?>(null) }
    var optionsScaleId by rememberSaveable { mutableStateOf<Long?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val noCamera = stringResource(R.string.no_camera_app)
    val needsPermission = stringResource(R.string.save_needs_permission)
    val shareTitle = stringResource(R.string.share_chooser)
    val pathDeleted = stringResource(R.string.path_deleted)
    val undoLabel = stringResource(R.string.undo)

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) vm.openImage(uri)
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::openImage)
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::openImage)
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.saveToGallery() else vm.message(needsPermission)
    }

    val open = object : ImageOpeners {
        override fun camera() {
            val uri = vm.newCameraUri()
            cameraUri = uri
            try {
                takePhoto.launch(uri)
            } catch (_: ActivityNotFoundException) {
                vm.message(noCamera)
            }
        }
        override fun gallery() = pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        override fun files() = pickFile.launch(arrayOf("image/*"))
    }

    fun share() {
        scope.launch {
            val uri = vm.exportForSharing() ?: return@launch // null: no image, or the export failed
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, shareTitle))
        }
    }

    fun saveToGallery() {
        val legacy = Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (legacy) storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else vm.saveToGallery()
    }

    /** Deletes a swiped-away path; the snackbar's action takes it back. */
    fun deleteSwiped(path: MeasurePath) {
        // The swipe can report its end more than once; delete (and record undo) only once.
        if (vm.state.value.paths.none { it.id == path.id }) return
        vm.deletePath(path.id)
        val after = vm.state.value
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(pathDeleted.format(path.name), undoLabel, duration = SnackbarDuration.Short)
            // Only when nothing changed since, or undo would take back that later edit instead.
            val now = vm.state.value
            if (result == SnackbarResult.ActionPerformed && now.paths == after.paths && now.scales == after.scales) vm.undo()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                // The name of the open save (changes are saved automatically), else just the page name.
                title = {
                    Text(
                        current?.data?.name ?: stringResource(R.string.construction),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 24.sp) } },
                actions = {
                    Box {
                        TextButton(onClick = { openMenu = true }) { Text(stringResource(R.string.open_image)) }
                        DropdownMenu(expanded = openMenu, onDismissRequest = { openMenu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.take_photo)) }, onClick = { openMenu = false; open.camera() })
                            DropdownMenuItem(text = { Text(stringResource(R.string.photo_gallery)) }, onClick = { openMenu = false; open.gallery() })
                            DropdownMenuItem(text = { Text(stringResource(R.string.files)) }, onClick = { openMenu = false; open.files() })
                        }
                    }
                    if (image != null) {
                        TextButton(onClick = vm::requestFit) { Text(stringResource(R.string.fit_image)) }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Text("⋮", fontSize = 22.sp) }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            if (image != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(if (current == null) R.string.save_construction else R.string.rename_construction)) },
                                    onClick = { moreMenu = false; nameDialog = true },
                                )
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.saved_constructions)) }, onClick = { moreMenu = false; onOpenSaved() })
                            if (image != null) {
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text(stringResource(R.string.share_image)) }, onClick = { moreMenu = false; share() })
                                DropdownMenuItem(text = { Text(stringResource(R.string.save_to_gallery)) }, onClick = { moreMenu = false; saveToGallery() })
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete_all_paths)) },
                                    enabled = state.paths.isNotEmpty(),
                                    onClick = { moreMenu = false; confirmDeleteAll = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val img = image
            if (img == null) {
                EmptyState(open, onOpenSaved)
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val landscape = maxWidth > maxHeight
                    val panelMaxHeight = maxHeight * 0.38f
                    val canvas: @Composable (Modifier) -> Unit = { m ->
                        Column(m) {
                            ToolRows(vm, state) { optionsScaleId = it }
                            Text(
                                vm.hint(),
                                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                color = LabelColor,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                MapCanvas(vm, img, state, fitRequest, Modifier.fillMaxSize())
                                UndoButton(vm, state, Modifier.align(Alignment.BottomEnd).padding(12.dp))
                            }
                        }
                    }
                    if (landscape) {
                        Row(Modifier.fillMaxSize()) {
                            canvas(Modifier.weight(1f).fillMaxHeight())
                            VerticalDivider()
                            PathsPanel(vm, state, { optionsPathId = it }, ::deleteSwiped, Modifier.width(340.dp).fillMaxHeight())
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            canvas(Modifier.weight(1f).fillMaxWidth())
                            HorizontalDivider()
                            PathsPanel(vm, state, { optionsPathId = it }, ::deleteSwiped, Modifier.fillMaxWidth().heightIn(max = panelMaxHeight))
                        }
                    }
                }
            }
        }
    }

    if (state.tool == ConstructionTool.SCALE && state.pendingScalePoints.size == 2) {
        NewScaleDialog(
            defaultName = vm.defaultScaleName(),
            onConfirm = { name, meters -> vm.confirmScale(name, meters) },
            onDismiss = vm::cancelScale,
        )
    }
    state.paths.firstOrNull { it.id == optionsPathId }?.let { path ->
        PathOptionsSheet(vm, path, state, onDismiss = { optionsPathId = null })
    }
    state.scales.firstOrNull { it.id == optionsScaleId }?.let { scale ->
        ScaleOptionsDialog(
            scale = scale,
            onSave = { name, meters -> vm.updateScale(scale.id, name, meters); optionsScaleId = null },
            onRemove = { vm.removeScale(scale.id); optionsScaleId = null },
            onDismiss = { optionsScaleId = null },
        )
    }
    if (nameDialog) {
        val cur = current
        NameDialog(
            title = stringResource(if (cur == null) R.string.save_construction else R.string.rename_construction),
            initial = cur?.data?.name ?: vm.defaultSaveName(),
            supporting = if (cur == null) stringResource(R.string.save_construction_info) else null,
            onConfirm = { name -> if (cur == null) vm.save(name) else vm.renameSave(name); nameDialog = false },
            onDismiss = { nameDialog = false },
        )
    }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(stringResource(R.string.delete_all_paths_question)) },
            text = { Text(stringResource(R.string.can_still_undo)) },
            confirmButton = {
                TextButton(onClick = { vm.deleteAllPaths(); confirmDeleteAll = false }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private interface ImageOpeners {
    fun camera()
    fun gallery()
    fun files()
}

internal fun Context.findActivity(): ComponentActivity {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is ComponentActivity) return c
        c = c.baseContext
    }
    error("No activity")
}

@Composable
private fun EmptyState(open: ImageOpeners, onOpenSaved: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.construction_empty_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.construction_intro), color = LabelColor, textAlign = TextAlign.Center)
        Button(onClick = open::camera, Modifier.widthIn(min = 220.dp)) { Text(stringResource(R.string.take_photo)) }
        OutlinedButton(onClick = open::gallery, Modifier.widthIn(min = 220.dp)) { Text(stringResource(R.string.photo_gallery)) }
        OutlinedButton(onClick = open::files, Modifier.widthIn(min = 220.dp)) { Text(stringResource(R.string.files)) }
        TextButton(onClick = onOpenSaved, Modifier.widthIn(min = 220.dp)) { Text(stringResource(R.string.saved_constructions)) }
    }
}

/**
 * Round undo button floating over the map, so it stays within reach while drawing. Each tap takes
 * back one step: a point, a whole freehand stroke, or another edit.
 */
@Composable
private fun UndoButton(vm: ConstructionViewModel, state: ConstructionState, modifier: Modifier) {
    val label = stringResource(R.string.undo)
    IconButton(
        onClick = vm::undo,
        enabled = state.canUndo,
        modifier = modifier
            .size(48.dp)
            .alpha(if (state.canUndo) 1f else 0.4f)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.6f))
            .semantics { contentDescription = label },
    ) {
        Text("↶", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

/** Tool choice; below it the draw style and the scales. */
@Composable
private fun ToolRows(vm: ConstructionViewModel, state: ConstructionState, onScaleOptions: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            ConstructionTool.MOVE to R.string.tool_move,
            ConstructionTool.DRAW to R.string.tool_draw,
            ConstructionTool.EDIT to R.string.tool_edit,
            ConstructionTool.SCALE to R.string.tool_scale,
        ).forEach { (tool, label) ->
            FilterChip(selected = state.tool == tool, onClick = { vm.setTool(tool) }, label = { Text(stringResource(label)) })
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.tool == ConstructionTool.DRAW) {
            FilterChip(
                selected = state.drawStyle == DrawStyle.POINTS,
                onClick = { vm.setDrawStyle(DrawStyle.POINTS) },
                label = { Text(stringResource(R.string.style_points)) },
            )
            FilterChip(
                selected = state.drawStyle == DrawStyle.FREEHAND,
                onClick = { vm.setDrawStyle(DrawStyle.FREEHAND) },
                label = { Text(stringResource(R.string.style_freehand)) },
            )
            VerticalDivider(Modifier.padding(horizontal = 4.dp).size(1.dp, 24.dp))
        }
        if (state.scales.isEmpty()) {
            if (state.tool != ConstructionTool.SCALE) {
                TextButton(onClick = { vm.setTool(ConstructionTool.SCALE) }) { Text(stringResource(R.string.set_scale)) }
            }
            Text(stringResource(R.string.no_scale), color = LabelColor, style = MaterialTheme.typography.bodySmall)
        } else {
            val active = state.activeScale?.id
            for (s in state.scales) {
                FilterChip(
                    selected = s.id == active,
                    // Tap selects the scale for new paths; tapping the selected one opens its options.
                    onClick = { if (s.id == active) onScaleOptions(s.id) else vm.setActiveScale(s.id) },
                    label = { Text(s.name) },
                )
            }
            if (state.scales.size < Construction.MAX_SCALES && state.tool != ConstructionTool.SCALE) {
                TextButton(onClick = { vm.setTool(ConstructionTool.SCALE) }) { Text(stringResource(R.string.add_scale)) }
            }
        }
    }
}

@Composable
private fun PathsPanel(
    vm: ConstructionViewModel,
    state: ConstructionState,
    onOptions: (Long) -> Unit,
    onDelete: (MeasurePath) -> Unit,
    modifier: Modifier,
) {
    val ranking = Construction.ranking(state.paths, state.scales)
    val shortest = state.paths.firstOrNull { ranking[it.id]?.rank == 1 }
    LazyColumn(modifier) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.paths), style = MaterialTheme.typography.titleMedium)
                if (shortest != null && state.paths.count { it.isMeasurable } > 1) {
                    Text(
                        stringResource(R.string.shortest_value, shortest.name),
                        color = ShortestColor,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                TextButton(onClick = vm::newPath) { Text(stringResource(R.string.new_path)) }
            }
        }
        if (state.paths.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_paths),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = LabelColor,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(state.paths, key = { it.id }) { p ->
            SwipeToDelete(onDelete = { onDelete(p) }) {
                PathRow(
                    path = p,
                    state = state,
                    ranking = ranking[p.id],
                    onClick = { vm.selectPath(p.id) },
                    onToggle = { vm.toggleVisible(p.id) },
                    onOptions = { onOptions(p.id) },
                )
            }
        }
    }
}

/** Swiping the row away to either side calls [onDelete]; a red band shows behind it while swiping. */
@Composable
internal fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it != SwipeToDismissBoxValue.Settled) currentOnDelete()
            // The row disappears with its path; stay settled so a restored path comes back in place.
            false
        },
        // Well past halfway, so a sloppy vertical scroll does not delete a path.
        positionalThreshold = { it * 0.4f },
    )
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {
            val toStart = swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().background(LongestColor).padding(horizontal = 20.dp),
                contentAlignment = if (toStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Text(stringResource(R.string.delete), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}

@Composable
private fun PathRow(
    path: MeasurePath,
    state: ConstructionState,
    ranking: Ranking?,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onOptions: () -> Unit,
) {
    val selected = path.id == state.selectedPathId
    val detail = buildString {
        append(
            when (path.points.size) {
                0 -> stringResource(R.string.not_drawn_yet)
                1 -> stringResource(R.string.one_point)
                else -> Construction.lengthLabel(path, state.scales)
            },
        )
        if (state.scales.size > 1) Construction.scaleFor(path, state.scales)?.let { append("  ·  ").append(it.name) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) PanelColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
            .alpha(if (path.visible) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).background(Color(path.argb)))
        Column(Modifier.weight(1f)) {
            Text(
                path.name,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(detail, color = LabelColor, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
        if (ranking != null) {
            Column(horizontalAlignment = Alignment.End) {
                when {
                    ranking.isShortest -> Badge("🏆 " + stringResource(R.string.badge_shortest), ShortestColor)
                    ranking.isLongest -> Badge(stringResource(R.string.badge_longest), LongestColor)
                }
                if (!ranking.isShortest) {
                    Text(
                        Construction.diffLabel(ranking, state.scales.isNotEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelColor,
                    )
                }
            }
        }
        TextButton(onClick = onToggle) {
            Text(
                if (path.visible) "◉" else "○",
                fontSize = 18.sp,
                color = if (path.visible) AccentColor else LabelColor,
            )
        }
        IconButton(onClick = onOptions) { Text("⋮", fontSize = 20.sp) }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(4.dp)).background(color).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color.Black,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelSmall,
    )
}
