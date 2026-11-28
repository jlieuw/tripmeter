package io.github.jlieuw.tripmeter.app.construction

import io.github.jlieuw.tripmeter.engine.ImagePoint
import io.github.jlieuw.tripmeter.engine.MeasurePath
import io.github.jlieuw.tripmeter.engine.SavedConstruction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ConstructionStoreTest {
    private fun saved(name: String, created: Long) = SavedConstruction(
        name, created, created,
        paths = listOf(MeasurePath(1, "Rood", 0xFFE53935, listOf(ImagePoint(0f, 0f), ImagePoint(10f, 0f)))),
    )
    private val image: (File) -> Unit = { it.writeText("jpeg") }

    @Test fun create_then_load(@TempDir d: File) {
        val s = ConstructionStore(d)
        val id = s.create(saved("Rit", 1000), image)
        assertEquals(saved("Rit", 1000), s.load(id))
        assertEquals("jpeg", s.imageFile(id).readText())
    }

    @Test fun same_moment_gets_a_different_id(@TempDir d: File) {
        val s = ConstructionStore(d)
        assertNotEquals(s.create(saved("A", 1000), image), s.create(saved("B", 1000), image))
        assertEquals(2, s.list().size)
    }

    @Test fun list_is_newest_first(@TempDir d: File) {
        val s = ConstructionStore(d)
        s.create(saved("Oud", 1000), image)
        s.create(saved("Nieuw", 3000), image)
        s.create(saved("Midden", 2000), image)
        assertEquals(listOf("Nieuw", "Midden", "Oud"), s.list().map { it.data.name })
    }

    @Test fun update_replaces_the_data(@TempDir d: File) {
        val s = ConstructionStore(d)
        val id = s.create(saved("Rit", 1000), image)
        s.update(id, saved("Rit", 1000).copy(name = "Anders", updatedAtMs = 5000))
        assertEquals("Anders", s.load(id)?.name)
        assertEquals(5000L, s.load(id)?.updatedAtMs)
        assertFalse(File(s.dir(id), "construction.json.tmp").exists())
    }

    @Test fun failed_image_write_leaves_nothing(@TempDir d: File) {
        val s = ConstructionStore(d)
        assertThrows<IllegalStateException> { s.create(saved("Rit", 1000)) { error("disk full") } }
        assertTrue(s.list().isEmpty())
        assertTrue(d.listFiles()!!.isEmpty())
    }

    @Test fun corrupt_or_imageless_folders_are_skipped(@TempDir d: File) {
        val s = ConstructionStore(d)
        val ok = s.create(saved("Goed", 1000), image)
        val bad = s.create(saved("Kapot", 2000), image)
        File(s.dir(bad), "construction.json").writeText("{bad")
        val noImage = s.create(saved("Geen beeld", 3000), image)
        s.imageFile(noImage).delete()
        assertEquals(listOf(ok), s.list().map { it.id })
        assertNull(s.load(bad))
    }

    @Test fun delete_restore_and_empty_trash(@TempDir d: File) {
        val s = ConstructionStore(d)
        val id = s.create(saved("Rit", 1000), image)
        s.delete(id)
        assertTrue(s.list().isEmpty())
        assertTrue(s.restore(id))
        assertEquals(listOf(id), s.list().map { it.id })
        s.delete(id)
        s.emptyTrash()
        assertFalse(s.restore(id))
        assertTrue(s.list().isEmpty())
    }
}
