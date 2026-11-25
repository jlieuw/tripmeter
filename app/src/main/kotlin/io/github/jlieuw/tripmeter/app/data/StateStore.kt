package io.github.jlieuw.tripmeter.app.data

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.json.Json
import io.github.jlieuw.tripmeter.engine.TripsSnapshot

/** Persists [TripsSnapshot] as JSON, written atomically (tmp file then rename). No Android dependencies. */
class StateStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Writes to a tmp file, syncs it to disk, then atomically replaces [file]. */
    @Synchronized
    fun save(s: TripsSnapshot) {
        val tmp = File(file.absoluteFile.parentFile, file.name + ".tmp")
        val bytes = json.encodeToString(TripsSnapshot.serializer(), s).toByteArray(Charsets.UTF_8)
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** Returns null when the file is missing or corrupt. */
    fun load(): TripsSnapshot? = try {
        if (!file.exists()) null else json.decodeFromString(TripsSnapshot.serializer(), file.readText())
    } catch (e: Exception) {
        null
    }
}
