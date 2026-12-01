package io.github.jlieuw.tripmeter.app.construction

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.jlieuw.tripmeter.engine.ConstructionEditor
import io.github.jlieuw.tripmeter.engine.ConstructionState
import io.github.jlieuw.tripmeter.engine.ConstructionTool
import io.github.jlieuw.tripmeter.engine.DrawStyle
import io.github.jlieuw.tripmeter.engine.ImagePoint
import io.github.jlieuw.tripmeter.engine.PointRef
import io.github.jlieuw.tripmeter.engine.SavedConstruction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** The saved construction that is open: every change to its work is saved automatically. */
data class CurrentSave(val id: String, val data: SavedConstruction)

/**
 * State of the construction page. Lives as long as the activity, so leaving and reopening the page
 * keeps the map and the paths. Unsaved work is lost when the app is closed; once saved with [save],
 * every change is written to the save automatically (shortly after the change).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConstructionViewModel(app: Application) : AndroidViewModel(app) {
    private val editor = ConstructionEditor()

    private val _state = MutableStateFlow(editor.state)
    val state: StateFlow<ConstructionState> = _state.asStateFlow()

    private val _image = MutableStateFlow<Bitmap?>(null)
    val image: StateFlow<Bitmap?> = _image.asStateFlow()

    /** Incremented to ask the canvas to fit the image to the screen. */
    private val _fitRequest = MutableStateFlow(0)
    val fitRequest: StateFlow<Int> = _fitRequest.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val store = ConstructionStore(File(app.filesDir, "constructions"))

    /** One writer at a time, in order, so an older save never overwrites a newer one. */
    private val diskWriter = Dispatchers.IO.limitedParallelism(1)

    private val _current = MutableStateFlow<CurrentSave?>(null)
    val current: StateFlow<CurrentSave?> = _current.asStateFlow()

    private val _saved = MutableStateFlow<List<SavedEntry>>(emptyList())
    val saved: StateFlow<List<SavedEntry>> = _saved.asStateFlow()

    /** Small copy of the map for the overview picture, and its size relative to the map. */
    private var thumbBase: Bitmap? = null
    private var thumbScale = 1f

    /** Change waiting to be written, and the timer that writes it. */
    private var pending: Pair<String, SavedConstruction>? = null
    private var pendingJob: Job? = null

    /** A deleted save that was open, with its map: restoring it links the open work to it again. */
    private var unlinked: Pair<String, Bitmap?>? = null

    init {
        // Deleted constructions stay restorable while this page's state lives, then go for good.
        viewModelScope.launch(diskWriter) { store.emptyTrash() }
    }

    private fun edit(block: ConstructionEditor.() -> String?) {
        val msg = editor.block()
        _state.value = editor.state
        if (msg != null) _messages.trySend(msg)
        scheduleAutosave()
    }

    // ---- Saving ----

    /** Name suggested when saving: "Constructie 28 nov 14:05". */
    fun defaultSaveName(): String =
        "Constructie " + DateTimeFormatter.ofPattern("d MMM HH:mm", DUTCH).format(LocalDateTime.now()).replace(".", "")

    /** Saves the current work under [name]; from then on changes are saved automatically. */
    fun save(name: String) {
        val map = _image.value ?: return
        if (_current.value != null) return
        Analytics.event(AnalyticsEvent.CONSTRUCTION_SAVED)
        viewModelScope.launch {
            _busy.value = true
            val now = System.currentTimeMillis()
            val data = SavedConstruction(name.trim().ifEmpty { defaultSaveName() }, now, now).withWork(editor.state, now)
            val (base, scale) = thumbnailBase(map)
            val id = try {
                withContext(diskWriter) {
                    store.create(data) { f -> f.outputStream().use { check(map.compress(Bitmap.CompressFormat.JPEG, 92, it)) } }
                        .also { writeThumbnail(it, data, base, scale) }
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                null
            }
            _busy.value = false
            if (id == null) {
                message("Opslaan is mislukt")
                return@launch
            }
            // Link only when the same map is still open (another one may have been opened meanwhile).
            if (_image.value === map && _current.value == null) {
                thumbBase = base
                thumbScale = scale
                _current.value = CurrentSave(id, data)
                scheduleAutosave() // changes made while saving
                message("Opgeslagen als ${data.name}. Wijzigingen worden automatisch bewaard.")
            }
        }
    }

    fun renameSave(name: String) {
        val cur = _current.value ?: return
        val n = name.trim()
        if (n.isEmpty() || n == cur.data.name) return
        val renamed = cur.copy(data = cur.data.copy(name = n))
        _current.value = renamed
        queueWrite(renamed.id, renamed.data, delayMs = 0)
    }

    /** Queues a write of the open save when its drawn work changed. */
    private fun scheduleAutosave() {
        val cur = _current.value ?: return
        if (!cur.data.differsFrom(editor.state)) return
        val updated = cur.data.withWork(editor.state, System.currentTimeMillis())
        _current.value = cur.copy(data = updated)
        // A freehand stroke changes the path many times a second: write once it calms down.
        queueWrite(cur.id, updated, delayMs = AUTOSAVE_DELAY_MS)
    }

    private fun queueWrite(id: String, data: SavedConstruction, delayMs: Long) {
        pendingJob?.cancel()
        pending = id to data
        pendingJob = viewModelScope.launch {
            delay(delayMs)
            flushPending()
        }
    }

    /** Starts writing the waiting change now, in the background. */
    private fun flushPending() {
        val (id, data) = pending ?: return
        pending = null
        pendingJob = null
        val base = thumbBase
        val scale = thumbScale
        viewModelScope.launch(diskWriter) { writeSafely(id, data, base, scale) }
    }

    private fun writeSafely(id: String, data: SavedConstruction, base: Bitmap?, scale: Float) {
        try {
            store.update(id, data)
            writeThumbnail(id, data, base, scale)
        } catch (e: Exception) {
            // Deleted meanwhile (nothing to report), or the disk is full.
            if (_current.value?.id == id) message("Automatisch opslaan is mislukt")
        }
    }

    override fun onCleared() {
        // The activity is finishing: write the last change before the scope goes away.
        val p = pending ?: return
        pending = null
        writeSafely(p.first, p.second, thumbBase, thumbScale)
    }

    /** The map scaled down to [THUMB_SIDE], and the factor from map to thumbnail pixels. */
    private suspend fun thumbnailBase(map: Bitmap): Pair<Bitmap, Float> = withContext(Dispatchers.Default) {
        val f = THUMB_SIDE.toFloat() / max(map.width, map.height)
        if (f >= 1f) map to 1f
        else Bitmap.createScaledBitmap(map, max(1, (map.width * f).roundToInt()), max(1, (map.height * f).roundToInt()), true) to f
    }

    /** The overview picture: the small map with the visible paths on it. */
    private fun writeThumbnail(id: String, data: SavedConstruction, base: Bitmap?, scale: Float) {
        base ?: return
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, max(out.width, out.height) / 100f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (p in data.paths) {
            if (!p.visible || p.points.size < 2) continue
            paint.color = p.argb.toInt()
            val path = Path()
            p.points.forEachIndexed { i, q ->
                if (i == 0) path.moveTo(q.x * scale, q.y * scale) else path.lineTo(q.x * scale, q.y * scale)
            }
            canvas.drawPath(path, paint)
        }
        val file = store.thumbnailFile(id)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        out.recycle()
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    // ---- Saved constructions ----

    /** Reloads the overview. */
    fun refreshSaved() {
        viewModelScope.launch { _saved.value = withContext(diskWriter) { store.list() } }
    }

    /** Opens a saved construction, replacing the current work (unsaved work is lost). */
    fun openSaved(id: String) {
        if (_current.value?.id == id) return
        flushPending()
        viewModelScope.launch {
            _busy.value = true
            val loaded = try {
                withContext(diskWriter) {
                    val data = store.load(id)
                    val bmp = BitmapFactory.decodeFile(store.imageFile(id).path)
                    if (data == null || bmp == null) null else data to bmp
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                null // OutOfMemoryError included
            }
            _busy.value = false
            if (loaded == null) {
                message("Constructie kon niet worden geopend")
                return@launch
            }
            val (data, bmp) = loaded
            val (base, scale) = thumbnailBase(bmp)
            thumbBase = base
            thumbScale = scale
            unlinked = null
            _image.value = bmp
            _current.value = CurrentSave(id, data)
            editor.load(data.paths, data.scales, data.activeScaleId)
            _state.value = editor.state
            requestFit()
        }
    }

    /** Deletes a saved construction (restorable with [restoreSaved]). An open one stays open, unsaved. */
    fun deleteSaved(id: String) {
        if (pending?.first == id) {
            pendingJob?.cancel()
            pending = null
        }
        if (_current.value?.id == id) {
            _current.value = null
            unlinked = id to _image.value
        }
        _saved.value = _saved.value.filterNot { it.id == id }
        viewModelScope.launch(diskWriter) { store.delete(id) }
    }

    fun restoreSaved(id: String) {
        viewModelScope.launch {
            val data = withContext(diskWriter) { if (store.restore(id)) store.load(id) else null }
            val u = unlinked
            if (u?.first == id) {
                unlinked = null
                // Still the same map open and nothing else saved: the open work belongs to it again.
                if (data != null && _current.value == null && u.second === _image.value) {
                    _current.value = CurrentSave(id, data)
                    scheduleAutosave() // changes made after the delete
                }
            }
            _saved.value = withContext(diskWriter) { store.list() }
        }
    }

    fun hint(): String = editor.hint()
    fun defaultScaleName(): String = editor.defaultScaleName()
    fun pathAt(p: ImagePoint, radius: Float) = editor.pathAt(p, radius)
    fun pointAt(p: ImagePoint, radius: Float) = editor.pointAt(p, radius)

    fun setTool(t: ConstructionTool) = edit { setTool(t) }
    fun setDrawStyle(s: DrawStyle) = edit { setDrawStyle(s); null }
    fun undo() = edit { undo(); null }
    fun newPath() = edit { newPath(); null }
    fun addPoint(p: ImagePoint) = edit { addPoint(p); null }
    fun beginStroke(p: ImagePoint) = edit { beginStroke(p); null }
    fun extendStroke(p: ImagePoint, tolerance: Float) = edit { extendStroke(p, tolerance); null }
    fun selectPath(id: Long?) = edit { selectPath(id); null }
    fun beginMovePoint(ref: PointRef) = edit { beginMovePoint(ref); null }
    fun movePoint(ref: PointRef, to: ImagePoint) = edit { movePoint(ref, to); null }
    fun renamePath(id: Long, name: String) = edit { renamePath(id, name); null }
    fun setPathColor(id: Long, argb: Long) = edit { setPathColor(id, argb); null }
    fun toggleVisible(id: Long) = edit { toggleVisible(id); null }
    fun clearPoints(id: Long) = edit { clearPoints(id); null }
    fun deletePath(id: Long) = edit { deletePath(id); null }
    fun deleteAllPaths() = edit { deleteAllPaths(); null }
    fun setPathScale(pathId: Long, scaleId: Long) = edit { setPathScale(pathId, scaleId) }
    fun addScalePoint(p: ImagePoint) = edit { addScalePoint(p); null }
    fun cancelScale() = edit { cancelScale(); null }
    fun confirmScale(name: String, meters: Double) = edit { confirmScale(name, meters) }
    fun updateScale(id: Long, name: String, meters: Double) = edit { updateScale(id, name, meters); null }
    fun setActiveScale(id: Long) = edit { setActiveScale(id); null }
    fun removeScale(id: Long) = edit { removeScale(id); null }
    fun requestFit() { _fitRequest.value++ }

    fun message(text: String) { _messages.trySend(text) }

    /** File for a camera photo, shared with the camera app through the file provider. */
    fun newCameraUri(): Uri {
        val app = getApplication<Application>()
        val dir = File(app.cacheDir, "camera").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(app, app.packageName + ".fileprovider", file)
    }

    /** Opens another map image; this starts over with no paths and no scales. */
    fun openImage(uri: Uri) {
        Analytics.event(AnalyticsEvent.CONSTRUCTION_IMAGE_OPENED)
        viewModelScope.launch {
            _busy.value = true
            // OutOfMemoryError is caught too: a huge image must not crash the app.
            val bmp = try {
                withContext(Dispatchers.IO) { decode(uri) }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                null
            }
            _busy.value = false
            if (bmp == null) {
                message("Afbeelding kon niet worden geopend")
                return@launch
            }
            // A new image is new, unsaved work: unlink the save first, or the reset below would be
            // saved into it as "all paths removed".
            flushPending()
            _current.value = null
            unlinked = null
            thumbBase = null
            _image.value = bmp
            edit { reset(); null }
            requestFit()
        }
    }

    private fun decode(uri: Uri): Bitmap {
        val bmp = decodeRaw(uri)
        // 16-bit/HDR images decode as RGBA_F16 (8 bytes per pixel): too large to draw, so use 8 bit.
        if (Build.VERSION.SDK_INT >= 26 && bmp.config == Bitmap.Config.RGBA_F16) {
            return bmp.copy(Bitmap.Config.ARGB_8888, false).also { bmp.recycle() }
        }
        return bmp
    }

    private fun decodeRaw(uri: Uri): Bitmap {
        val resolver = getApplication<Application>().contentResolver
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Software bitmap: the export draws it on a Canvas.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_IMAGE_SIDE) {
                    val f = MAX_IMAGE_SIDE.toFloat() / longest
                    decoder.setTargetSize((info.size.width * f).roundToInt(), (info.size.height * f).roundToInt())
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_IMAGE_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("decode failed")
        // Android 8: BitmapFactory ignores the EXIF orientation of camera photos.
        val orientation = runCatching {
            resolver.openInputStream(uri).use { ExifInterface(checkNotNull(it)) }
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bmp
        }
        val m = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { if (it !== bmp) bmp.recycle() }
    }

    private suspend fun renderExport(): Bitmap? {
        val map = _image.value ?: return null
        val s = editor.state
        return withContext(Dispatchers.Default) { ConstructionExport.render(map, s.paths, s.scales) }
    }

    /** Writes the export to the cache and returns a shareable uri, or null without an image. */
    suspend fun exportForSharing(): Uri? {
        Analytics.event(AnalyticsEvent.CONSTRUCTION_SHARED)
        val app = getApplication<Application>()
        return try {
            val bmp = renderExport() ?: return null
            withContext(Dispatchers.IO) {
                val dir = File(app.cacheDir, "exports").apply { mkdirs() }
                // Old exports go after an hour; a share target may still be reading a recent one.
                val cutoff = System.currentTimeMillis() - 60 * 60 * 1000
                dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
                val file = File(dir, "routes_${System.currentTimeMillis()}.png")
                file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                FileProvider.getUriForFile(app, app.packageName + ".fileprovider", file)
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            message("Afbeelding maken is mislukt")
            null
        }
    }

    /** Saves the export to Pictures/SARK Tripmeter. */
    fun saveToGallery() {
        viewModelScope.launch {
            if (_image.value == null) return@launch
            Analytics.event(AnalyticsEvent.CONSTRUCTION_GALLERY)
            val ok = try {
                val bmp = renderExport() ?: return@launch
                withContext(Dispatchers.IO) { writeToMediaStore(bmp) }
                true
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                false
            }
            message(if (ok) "Afbeelding opgeslagen in de galerij" else "Opslaan in de galerij is mislukt")
        }
    }

    private fun writeToMediaStore(bmp: Bitmap) {
        val resolver = getApplication<Application>().contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "routes_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SARK Tripmeter")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri).use { out ->
                checkNotNull(out)
                check(bmp.compress(Bitmap.CompressFormat.PNG, 100, out))
            }
            if (Build.VERSION.SDK_INT >= 29) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    companion object {
        /** Longest image side kept in memory; larger photos are scaled down when opened. */
        const val MAX_IMAGE_SIDE = 4096

        /** Longest side of the overview picture. */
        private const val THUMB_SIDE = 360

        /** Quiet time after the last change before it is written. */
        private const val AUTOSAVE_DELAY_MS = 500L

        private val DUTCH: Locale = Locale.forLanguageTag("nl-NL")

        /** "28 nov 2026 14:05" in the device's time zone. */
        fun formatDate(epochMs: Long): String =
            DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", DUTCH)
                .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
                .replace(".", "")
    }
}
