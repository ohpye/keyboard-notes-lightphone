package app.clicksnotes

import java.io.File
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class Note(
    val id: String,
    val text: String,
    val updatedAt: Long,
)

/**
 * Keeps every note in one JSON file in the tool's private storage. Notes are small, so the
 * whole list is read once and rewritten on each save (via a temp file, so a crash mid-write
 * can't corrupt it).
 */
object NotesStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(Note.serializer())
    private var file: File? = null
    private var cache: MutableList<Note>? = null

    @Synchronized
    fun init(filesDir: File) {
        if (file == null) file = File(filesDir, "notes.json")
    }

    @Synchronized
    private fun notes(): MutableList<Note> {
        cache?.let { return it }
        val f = requireNotNull(file) { "NotesStore.init was not called" }
        val loaded = runCatching {
            if (f.exists()) json.decodeFromString(listSerializer, f.readText()) else emptyList()
        }.getOrDefault(emptyList())
        return loaded.toMutableList().also { cache = it }
    }

    @Synchronized
    fun all(): List<Note> = notes().sortedByDescending { it.updatedAt }

    @Synchronized
    fun get(id: String): Note? = notes().firstOrNull { it.id == id }

    @Synchronized
    fun create(): Note {
        val note = Note(UUID.randomUUID().toString(), "", System.currentTimeMillis())
        notes().add(note)
        persist()
        return note
    }

    @Synchronized
    fun save(id: String, text: String) {
        val list = notes()
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return
        if (list[i].text == text) return
        list[i] = list[i].copy(text = text, updatedAt = System.currentTimeMillis())
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        if (notes().removeAll { it.id == id }) persist()
    }

    /** Drops notes that were opened but never typed in. */
    @Synchronized
    fun removeEmpty() {
        if (notes().removeAll { it.text.isBlank() }) persist()
    }

    private fun persist() {
        val f = requireNotNull(file)
        val tmp = File(f.parentFile, "notes.json.tmp")
        tmp.writeText(json.encodeToString(listSerializer, notes().toList()))
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
