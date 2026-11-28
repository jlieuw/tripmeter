package io.github.jlieuw.tripmeter.app.construction

import io.github.jlieuw.tripmeter.engine.SavedConstruction
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A saved construction in the overview. */
data class SavedEntry(val id: String, val data: SavedConstruction, val thumbnail: File)

/**
 * Saved constructions on disk, one folder per construction under [root]:
 * `construction.json` (paths and scales), `map.jpg` (the image) and `thumb.jpg` (overview picture).
 * Deleting moves the folder to `.trash` so it can be restored; the trash is emptied by [emptyTrash].
 * No Android dependencies; the caller writes the image files and runs this off the main thread.
 */
class ConstructionStore(private val root: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val trash = File(root, ".trash")

    fun dir(id: String) = File(root, id)
    fun imageFile(id: String) = File(dir(id), "map.jpg")
    fun thumbnailFile(id: String) = File(dir(id), "thumb.jpg")
    private fun dataFile(id: String) = File(dir(id), "construction.json")

    /**
     * Creates a construction: [writeImage] writes the map image into the given file. Returns the new
     * id. A half-written folder is removed when anything fails.
     */
    @Synchronized
    fun create(data: SavedConstruction, writeImage: (File) -> Unit): String {
        root.mkdirs()
        var id = "c${data.createdAtMs}"
        var n = 2
        while (dir(id).exists()) id = "c${data.createdAtMs}_${n++}"
        val d = dir(id)
        check(d.mkdirs()) { "cannot create $d" }
        try {
            writeImage(imageFile(id))
            update(id, data)
        } catch (t: Throwable) {
            d.deleteRecursively()
            throw t
        }
        return id
    }

    /** Writes [data] atomically (tmp file then rename), so a crash never leaves a half file. */
    @Synchronized
    fun update(id: String, data: SavedConstruction) {
        val file = dataFile(id)
        check(file.parentFile.isDirectory) { "no construction $id" }
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(json.encodeToString(SavedConstruction.serializer(), data).toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** Null when missing or unreadable. */
    fun load(id: String): SavedConstruction? = try {
        json.decodeFromString(SavedConstruction.serializer(), dataFile(id).readText())
    } catch (e: Exception) {
        null
    }

    /** All readable constructions with their image, newest first. */
    fun list(): List<SavedEntry> =
        (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it != trash && imageFile(it.name).isFile }
            .mapNotNull { d -> load(d.name)?.let { SavedEntry(d.name, it, thumbnailFile(d.name)) } }
            .sortedByDescending { it.data.createdAtMs }

    /** Moves a construction to the trash; [restore] brings it back until [emptyTrash]. */
    @Synchronized
    fun delete(id: String) {
        val d = dir(id)
        if (!d.isDirectory) return
        trash.mkdirs()
        val target = File(trash, id)
        target.deleteRecursively()
        if (!d.renameTo(target)) d.deleteRecursively()
    }

    @Synchronized
    fun restore(id: String): Boolean {
        val t = File(trash, id)
        return t.isDirectory && !dir(id).exists() && t.renameTo(dir(id))
    }

    @Synchronized
    fun emptyTrash() {
        trash.deleteRecursively()
    }
}
