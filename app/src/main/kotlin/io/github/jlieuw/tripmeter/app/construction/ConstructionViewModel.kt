package io.github.jlieuw.tripmeter.app.construction

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * State of the construction page. Lives as long as the activity, so leaving and reopening the page
 * keeps the map and the paths; it is not saved when the app is closed.
 */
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

    private fun edit(block: ConstructionEditor.() -> String?) {
        val msg = editor.block()
        _state.value = editor.state
        if (msg != null) _messages.trySend(msg)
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

    /** Saves the export to Pictures/Rally Tripmeter. */
    fun saveToGallery() {
        viewModelScope.launch {
            if (_image.value == null) return@launch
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
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Rally Tripmeter")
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
    }
}
