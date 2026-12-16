package com.gatelab.android.data

import android.content.Context
import com.gatelab.core.circuit.CircuitSerializer
import com.gatelab.core.circuit.ICDefinition
import java.io.File
import java.util.UUID

/** Summary row for chips in the library and palette. */
data class SavedICSummary(
    val filePath: String,
    val id: String,
    val name: String,
    val inputCount: Int,
    val outputCount: Int,
    val updatedAt: Long
)

/** Persistent chip templates stored beside the circuit library. */
class ICRepository(context: Context) {

    private val directory: File = File(context.filesDir, "ics").apply { mkdirs() }

    fun listSaved(): List<SavedICSummary> {
        val files = directory.listFiles { file ->
            file.isFile && file.name.startsWith("ic-") && file.name.endsWith(".ocic.json")
        } ?: return emptyList()
        return files.mapNotNull { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@mapNotNull null
            val header = CircuitSerializer.decodeICFile(text) ?: return@mapNotNull null
            SavedICSummary(
                filePath = file.absolutePath,
                id = header.id,
                name = header.name.ifBlank { "Untitled Chip" },
                inputCount = header.inputs.size,
                outputCount = header.outputs.size,
                updatedAt = file.lastModified()
            )
        }.sortedByDescending { it.updatedAt }
    }

    fun loadAll(): Map<String, ICDefinition> {
        val files = directory.listFiles { file ->
            file.isFile && file.name.endsWith(".ocic.json")
        } ?: return emptyMap()
        return files.mapNotNull { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@mapNotNull null
            CircuitSerializer.decodeIC(text)
        }.associateBy { it.id }
    }

    fun save(definition: ICDefinition): SavedICSummary? = runCatching {
        val safeId = definition.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { UUID.randomUUID().toString() }
        val file = File(directory, "ic-$safeId.ocic.json")
        file.writeText(CircuitSerializer.encodeIC(definition))
        SavedICSummary(
            filePath = file.absolutePath,
            id = definition.id,
            name = definition.name,
            inputCount = definition.inputCount,
            outputCount = definition.outputCount,
            updatedAt = file.lastModified()
        )
    }.getOrNull()

    fun load(summary: SavedICSummary): ICDefinition? {
        val file = File(summary.filePath)
        if (!file.isFile) return null
        return CircuitSerializer.decodeIC(runCatching { file.readText() }.getOrNull() ?: return null)
    }

    fun delete(summary: SavedICSummary): Boolean =
        runCatching { File(summary.filePath).delete() }.getOrDefault(false)
}
