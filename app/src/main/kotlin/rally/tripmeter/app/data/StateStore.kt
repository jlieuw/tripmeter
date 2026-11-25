package rally.tripmeter.app.data

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.json.Json
import rally.tripmeter.engine.TripsSnapshot

/** Persists [TripsSnapshot] as JSON, written atomically (tmp file then rename). No Android dependencies. */
class StateStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun save(s: TripsSnapshot) {
        val tmp = File(file.absoluteFile.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(TripsSnapshot.serializer(), s))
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
