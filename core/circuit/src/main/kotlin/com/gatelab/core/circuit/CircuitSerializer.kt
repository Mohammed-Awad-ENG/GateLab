package com.gatelab.core.circuit

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * JSON persistence for the Android app (`.oc.json`). Ports are regenerated from the
 * component configuration on load, which keeps files compact and self-consistent.
 */
object CircuitSerializer {

    const val FORMAT = "gatelab-android"
    const val IC_FORMAT = "gatelab-android-ic"
    const val VERSION = 1

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Serializable
    data class CircuitFile(
        val format: String = FORMAT,
        val version: Int = VERSION,
        val name: String = "Untitled Circuit",
        val id: String = UUID.randomUUID().toString(),
        val components: List<ComponentData> = emptyList(),
        val wires: List<WireData> = emptyList(),
        /**
         * Chip templates referenced (directly or transitively) by IC instances in this
         * circuit. Exported files include these so the circuit still resolves when opened
         * on another device. Old files omit the field and load with an empty list.
         */
        val embeddedICs: List<ICFile> = emptyList()
    )

    @Serializable
    data class ComponentData(
        val id: String,
        val kind: String,
        val label: String = "",
        val x: Float = 0f,
        val y: Float = 0f,
        val isActive: Boolean = false,
        val rotationSteps: Int = 0,
        val inputCount: Int = 0,
        val selectCount: Int = 2,
        val bitWidth: Int = 4,
        val value: Int = 0,
        val colorHex: String? = null,
        val delayTicks: Int = 1,
        val paused: Boolean = false,
        val channels: Int = 1,
        val samples: Int = 64,
        val text: String = "",
        val labelFont: String = LabelFont.SANS.name,
        val labelStyle: String = LabelStyle.NORMAL.name,
        val labelWeight: String = LabelWeight.SEMIBOLD.name,
        val labelBackground: Boolean = false,
        val labelBackgroundColorHex: String? = null,
        val labelWidth: Float = 0f,
        val labelHeight: Float = 0f,
        val icId: String? = null,
        val icName: String = "",
        val icInputs: List<String> = emptyList(),
        val icOutputs: List<String> = emptyList(),
        val icInputSides: List<ICPinSide> = emptyList(),
        val icOutputSides: List<ICPinSide> = emptyList()
    )

    @Serializable
    data class ICFile(
        val format: String = IC_FORMAT,
        val version: Int = VERSION,
        val id: String,
        val name: String,
        val createdAt: Long = 0L,
        val inputs: List<ICPinData> = emptyList(),
        val outputs: List<ICPinData> = emptyList(),
        val circuit: CircuitFile
    )

    @Serializable
    data class WireData(
        val from: String,
        val to: String,
        val colorHex: String? = null
    )

    fun encode(circuit: DigitalCircuit): String = encode(circuit, emptyMap())

    /**
     * Encodes [circuit] and embeds every chip definition it references, plus chips those
     * definitions reference in turn. Files exported with this overload are portable: the
     * importer can restore missing chip templates before loading the circuit.
     */
    fun encode(circuit: DigitalCircuit, definitions: Map<String, ICDefinition>): String {
        val file = buildFile(circuit, collectEmbeddedDefinitions(circuit, definitions))
        return json.encodeToString(CircuitFile.serializer(), file)
    }

    private fun buildFile(circuit: DigitalCircuit, embedded: List<ICFile>): CircuitFile =
        CircuitFile(
            name = circuit.name,
            id = circuit.id,
            components = circuit.components.values.map { comp ->
                ComponentData(
                    id = comp.id,
                    kind = comp.kind.name,
                    label = comp.label,
                    x = comp.position.x,
                    y = comp.position.y,
                    isActive = comp.isActive,
                    rotationSteps = comp.normalizedRotation,
                    inputCount = comp.inputCount,
                    selectCount = comp.selectCount,
                    bitWidth = comp.bitWidth,
                    value = comp.value,
                    colorHex = comp.colorHex,
                    delayTicks = comp.delayTicks,
                    paused = comp.paused,
                    channels = comp.channels,
                    samples = comp.samples,
                    text = comp.text,
                    labelFont = comp.labelFont.name,
                    labelStyle = comp.labelStyle.name,
                    labelWeight = comp.labelWeight.name,
                    labelBackground = comp.labelBackground,
                    labelBackgroundColorHex = comp.labelBackgroundColorHex,
                    labelWidth = comp.labelWidth,
                    labelHeight = comp.labelHeight,
                    icId = comp.icId,
                    icName = comp.icName,
                    icInputs = comp.icInputLabels,
                    icOutputs = comp.icOutputLabels,
                    icInputSides = comp.icInputSides,
                    icOutputSides = comp.icOutputSides
                )
            },
            wires = circuit.wires.values.map { WireData(it.fromPortId, it.toPortId, it.colorHex) },
            embeddedICs = embedded
        )

    private fun collectEmbeddedDefinitions(
        circuit: DigitalCircuit,
        definitions: Map<String, ICDefinition>
    ): List<ICFile> {
        val embedded = mutableListOf<ICFile>()
        val visited = mutableSetOf<String>()
        fun visit(current: DigitalCircuit) {
            for (comp in current.components.values) {
                if (comp.kind != ComponentKind.IC) continue
                val id = comp.icId ?: continue
                if (!visited.add(id)) continue
                val definition = definitions[id] ?: continue
                embedded += ICFile(
                    id = definition.id,
                    name = definition.name,
                    createdAt = definition.createdAt,
                    inputs = definition.inputs,
                    outputs = definition.outputs,
                    circuit = buildFile(definition.circuit, emptyList())
                )
                visit(definition.circuit)
            }
        }
        visit(circuit)
        return embedded
    }

    /** Decodes chip templates carried inside an exported circuit file. */
    fun embeddedDefinitions(file: CircuitFile): List<ICDefinition> =
        file.embeddedICs.mapNotNull(::fromICFile)

    fun decode(text: String): DigitalCircuit? = runCatching {
        val file = json.decodeFromString(CircuitFile.serializer(), text)
        fromFile(file)
    }.getOrNull()

    fun decodeFile(text: String): CircuitFile? = runCatching {
        json.decodeFromString(CircuitFile.serializer(), text)
    }.getOrNull()

    fun fromFile(file: CircuitFile): DigitalCircuit? {
        var circuit = DigitalCircuit(id = file.id, name = file.name)
        for (data in file.components) {
            val kind = ComponentKind.entries.firstOrNull { it.name == data.kind } ?: continue
            // Nodes are regenerated by wire splits, never persisted as standalone artifacts
            // unless they are genuinely present.
            val comp = DigitalComponent(
                id = data.id,
                kind = kind,
                label = data.label.ifBlank { kind.shortName },
                position = Vec2(data.x, data.y),
                isActive = data.isActive,
                rotationSteps = ((data.rotationSteps % 4) + 4) % 4,
                inputCount = if (data.inputCount <= 0) kind.defaultInputCount else data.inputCount,
                selectCount = data.selectCount,
                bitWidth = data.bitWidth,
                value = data.value,
                colorHex = data.colorHex,
                delayTicks = data.delayTicks,
                paused = data.paused,
                channels = data.channels,
                samples = data.samples,
                text = data.text,
                icId = data.icId,
                icName = data.icName,
                icInputLabels = data.icInputs,
                icOutputLabels = data.icOutputs,
                icInputSides = data.icInputSides,
                icOutputSides = data.icOutputSides,
                labelFont = LabelFont.entries.firstOrNull { it.name == data.labelFont }
                    ?: LabelCatalog.defaultFont(kind),
                labelStyle = LabelStyle.entries.firstOrNull { it.name == data.labelStyle }
                    ?: LabelCatalog.defaultStyle(kind),
                labelWeight = LabelWeight.entries.firstOrNull { it.name == data.labelWeight }
                    ?: LabelCatalog.defaultWeight(kind),
                labelBackground = if (kind.isLabelKind) data.labelBackground else false,
                labelBackgroundColorHex = if (kind.isLabelKind) data.labelBackgroundColorHex else null,
                labelWidth = if (kind.isLabelKind) data.labelWidth.coerceIn(0f, LabelCatalog.MAX_WIDTH) else 0f,
                labelHeight = if (kind.isLabelKind) data.labelHeight.coerceIn(0f, LabelCatalog.MAX_HEIGHT) else 0f
            )
            circuit = circuit.copy(
                components = circuit.components + (comp.id to comp),
                ports = circuit.ports + ComponentCatalog.buildPorts(comp)
            )
        }

        val seenInputs = mutableSetOf<String>()
        for (wire in file.wires) {
            val from = circuit.ports[wire.from] ?: continue
            val to = circuit.ports[wire.to] ?: continue
            if (from.direction != PortDirection.OUTPUT || to.direction != PortDirection.INPUT) continue
            if (!seenInputs.add(to.id)) continue
            val id = UUID.randomUUID().toString()
            circuit = circuit.copy(
                wires = circuit.wires + (id to Wire(id, from.id, to.id, wire.colorHex))
            )
        }
        return circuit
    }

    fun toFile(circuit: DigitalCircuit): CircuitFile {
        val decoded = decodeFile(encode(circuit)) ?: return CircuitFile(name = circuit.name)
        return decoded
    }

    fun encodeIC(definition: ICDefinition): String {
        val file = ICFile(
            id = definition.id,
            name = definition.name,
            createdAt = definition.createdAt,
            inputs = definition.inputs,
            outputs = definition.outputs,
            circuit = toFile(definition.circuit)
        )
        return json.encodeToString(ICFile.serializer(), file)
    }

    fun decodeIC(text: String): ICDefinition? =
        decodeICFile(text)?.let(::fromICFile)

    fun decodeICFile(text: String): ICFile? = runCatching {
        json.decodeFromString(ICFile.serializer(), text)
    }.getOrNull()

    fun fromICFile(file: ICFile): ICDefinition? {
        val circuit = fromFile(file.circuit) ?: return null
        val inputs = file.inputs
            .filter { circuit.components[it.componentId]?.kind == ComponentKind.INPUT_PIN }
            .mapIndexed { index, pin ->
                pin.copy(name = pin.name.ifBlank { "IN${index + 1}" })
            }
        val outputs = file.outputs
            .filter { circuit.components[it.componentId]?.kind == ComponentKind.OUTPUT_PIN }
            .mapIndexed { index, pin ->
                pin.copy(name = pin.name.ifBlank { "OUT${index + 1}" })
            }
        if (inputs.isEmpty() || outputs.isEmpty()) return null
        return ICDefinition(
            id = file.id,
            name = file.name.ifBlank { "Untitled Chip" },
            circuit = circuit,
            inputs = inputs,
            outputs = outputs,
            createdAt = file.createdAt
        )
    }
}
