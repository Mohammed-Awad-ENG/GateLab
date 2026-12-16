package com.gatelab.android.data

import android.content.Context
import com.gatelab.core.circuit.CircuitSerializer
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.ICDefinition
import java.io.File

/** Summary row for the circuit library sheet. */
data class SavedCircuitSummary(
    val filePath: String,
    val circuitId: String,
    val name: String,
    val updatedAt: Long
)

/**
 * Local persistence for `.oc.json` circuits. Saved circuits live in
 * `filesDir/circuits/`, while the last workspace is kept in a single session file so a
 * cold start lands exactly where the user left off.
 */
class CircuitRepository(context: Context) {

    private val directory: File = File(context.filesDir, "circuits").apply { mkdirs() }
    private val sessionFile: File = File(directory, SESSION_FILE)

    fun listSaved(): List<SavedCircuitSummary> {
        val files = directory.listFiles { file ->
            file.isFile && file.name.endsWith(".oc.json") && file.name != SESSION_FILE
        } ?: return emptyList()

        return files.mapNotNull { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@mapNotNull null
            val header = CircuitSerializer.decodeFile(text) ?: return@mapNotNull null
            SavedCircuitSummary(
                filePath = file.absolutePath,
                circuitId = header.id,
                name = header.name.ifBlank { "Untitled Circuit" },
                updatedAt = file.lastModified()
            )
        }.sortedByDescending { it.updatedAt }
    }

    fun save(circuit: DigitalCircuit): SavedCircuitSummary? {
        return runCatching {
            val safeId = circuit.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .ifBlank { java.util.UUID.randomUUID().toString() }
            val file = File(directory, "circuit-$safeId.oc.json")
            file.writeText(CircuitSerializer.encode(circuit))
            SavedCircuitSummary(
                filePath = file.absolutePath,
                circuitId = circuit.id,
                name = circuit.name.ifBlank { "Untitled Circuit" },
                updatedAt = file.lastModified()
            )
        }.getOrNull()
    }

    fun load(summary: SavedCircuitSummary): DigitalCircuit? = loadFile(summary.filePath)

    fun loadFile(path: String): DigitalCircuit? {
        val file = File(path)
        if (!file.isFile) return null
        return decode(runCatching { file.readText() }.getOrNull())
    }

    fun delete(summary: SavedCircuitSummary): Boolean =
        runCatching { File(summary.filePath).delete() }.getOrDefault(false)

    fun saveSession(circuit: DigitalCircuit) {
        runCatching { sessionFile.writeText(CircuitSerializer.encode(circuit)) }
    }

    fun loadSession(): DigitalCircuit? {
        if (!sessionFile.isFile) return null
        return decode(runCatching { sessionFile.readText() }.getOrNull())
    }

    fun encode(circuit: DigitalCircuit): String = CircuitSerializer.encode(circuit)

    /** Encodes with the referenced chip templates embedded for portable export. */
    fun encode(
        circuit: DigitalCircuit,
        definitions: Map<String, ICDefinition>
    ): String = CircuitSerializer.encode(circuit, definitions)

    fun decode(text: String?): DigitalCircuit? =
        text?.takeIf { it.isNotBlank() }?.let(CircuitSerializer::decode)

    fun decodeFile(text: String?): CircuitSerializer.CircuitFile? =
        text?.takeIf { it.isNotBlank() }?.let(CircuitSerializer::decodeFile)

    private companion object {
        const val SESSION_FILE = "last-session.oc.json"
    }
}
