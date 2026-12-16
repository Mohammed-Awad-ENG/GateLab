package com.gatelab.android.export

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.render.ColorUtils
import com.gatelab.android.ui.render.ComponentRenderer
import com.gatelab.android.ui.render.GatePaths
import com.gatelab.android.ui.render.GridRenderer
import com.gatelab.android.ui.render.WireRenderer
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.DigitalComponent
import com.gatelab.core.circuit.LogicAnalysis
import com.gatelab.core.circuit.PortDirection
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import com.gatelab.core.circuit.WireGeometry
import com.gatelab.core.circuit.isLabelKind
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ImageFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG", "png", "image/png"),
    SVG("SVG", "svg", "image/svg+xml")
}

enum class LogicIncludeMode {
    SAME_IMAGE,
    SEPARATE
}

data class ImageExportOptions(
    val format: ImageFormat = ImageFormat.PNG,
    val includeExpression: Boolean = false,
    val includeTruthTable: Boolean = false,
    val logicMode: LogicIncludeMode = LogicIncludeMode.SAME_IMAGE
) {
    val wantsAnyLogic: Boolean
        get() = includeExpression || includeTruthTable
}

object CircuitImageExporter {

    private const val MAX_BITMAP_WIDTH = 3200
    private const val MAX_BITMAP_HEIGHT = 8192
    private const val DEFAULT_WORLD_WIDTH = 10f
    private const val DEFAULT_WORLD_HEIGHT = 6f
    private const val PNG_WORLD_SCALE = 96f
    private const val SVG_WORLD_SCALE = 64f

    fun renderCircuitPng(
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        scopeHistory: Map<String, List<List<Signal>>>,
        textMeasurer: TextMeasurer,
        density: Density,
        analysis: LogicAnalysis? = null,
        includeExpression: Boolean = false,
        includeTruthTable: Boolean = false
    ): ByteArray {
        val bounds = ComponentGeometry.circuitBounds(circuit, padding = 1.0f)
        val worldW = bounds?.width?.coerceAtLeast(3.5f) ?: DEFAULT_WORLD_WIDTH
        val worldH = bounds?.height?.coerceAtLeast(2.5f) ?: DEFAULT_WORLD_HEIGHT
        val center = bounds?.center ?: Vec2(0f, 0f)

        var scale = PNG_WORLD_SCALE
        val maxSchematicDim = max(worldW * scale, worldH * scale)
        if (maxSchematicDim > MAX_BITMAP_WIDTH) {
            scale *= MAX_BITMAP_WIDTH / maxSchematicDim
        }

        var schematicW = ceil(worldW * scale).toInt().coerceAtLeast(480)
        var schematicH = ceil(worldH * scale).toInt().coerceAtLeast(320)

        val showExpr = includeExpression && analysis != null && analysis.outputs.isNotEmpty()
        val showTable = includeTruthTable && analysis != null && analysis.hasTruthTable
        var logicLayout = if ((showExpr || showTable) && analysis != null) {
            measureLogicPanel(
                analysis = analysis,
                includeExpression = showExpr,
                includeTruthTable = showTable,
                minWidth = schematicW.toFloat(),
                textMeasurer = textMeasurer
            )
        } else {
            null
        }

        // If schematic + logic exceeds max bitmap height, shrink the schematic scale first
        // so the logic panel is never pushed past the bottom of the bitmap.
        if (logicLayout != null && schematicH + logicLayout.height.roundToInt() > MAX_BITMAP_HEIGHT) {
            val availableSchematicH = (MAX_BITMAP_HEIGHT - logicLayout.height.roundToInt()).coerceAtLeast(480)
            val shrink = availableSchematicH.toFloat() / schematicH.toFloat()
            scale *= shrink
            schematicW = ceil(worldW * scale).toInt().coerceAtLeast(480)
            schematicH = ceil(worldH * scale).toInt().coerceAtLeast(320)
            logicLayout = measureLogicPanel(
                analysis = analysis!!,
                includeExpression = showExpr,
                includeTruthTable = showTable,
                minWidth = schematicW.toFloat(),
                textMeasurer = textMeasurer
            )
        }

        val totalW = max(schematicW, logicLayout?.width?.roundToInt() ?: 0)
            .coerceAtMost(MAX_BITMAP_WIDTH)
        val totalH = (schematicH + (logicLayout?.height?.roundToInt() ?: 0))
            .coerceAtMost(MAX_BITMAP_HEIGHT)

        val bitmap = ImageBitmap(totalW, totalH, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bitmap)
        val drawScope = CanvasDrawScope()

        val viewport = Viewport(
            pan = Offset(
                totalW / 2f - center.x * scale,
                schematicH / 2f - center.y * scale
            ),
            scale = scale
        )

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(totalW.toFloat(), totalH.toFloat())
        ) {
            drawRect(color = CircuitColors.CanvasBackground)

            clipRect(0f, 0f, totalW.toFloat(), schematicH.toFloat()) {
                if (AppSettings.showGrid) {
                    with(GridRenderer) { drawGrid(viewport) }
                }
                for (wire in circuit.wires.values) {
                    val signal = signals[wire.fromPortId]
                        ?: signals[wire.toPortId]
                        ?: Signal.OFF
                    with(WireRenderer) {
                        drawWire(
                            viewport = viewport,
                            circuit = circuit,
                            wire = wire,
                            signal = signal,
                            selected = false
                        )
                    }
                }
                for (component in circuit.components.values) {
                    with(ComponentRenderer) {
                        drawComponent(
                            circuit = circuit,
                            component = component,
                            signals = signals,
                            viewport = viewport,
                            selected = false,
                            textMeasurer = textMeasurer,
                            scopeHistory = scopeHistory[component.id].orEmpty()
                        )
                    }
                }
            }

            if (logicLayout != null && analysis != null) {
                drawLine(
                    color = CircuitColors.ComponentBorder.copy(alpha = 0.45f),
                    start = Offset(0f, schematicH.toFloat()),
                    end = Offset(totalW.toFloat(), schematicH.toFloat()),
                    strokeWidth = 2f
                )
                drawLogicPanel(
                    analysis = analysis,
                    layout = logicLayout,
                    topY = schematicH.toFloat(),
                    totalWidth = totalW.toFloat(),
                    textMeasurer = textMeasurer
                )
            }
        }

        val out = ByteArrayOutputStream()
        bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    fun renderLogicPng(
        circuitName: String,
        analysis: LogicAnalysis,
        includeExpression: Boolean,
        includeTruthTable: Boolean,
        textMeasurer: TextMeasurer,
        density: Density
    ): ByteArray {
        val showExpr = includeExpression && analysis.outputs.isNotEmpty()
        val showTable = includeTruthTable && analysis.hasTruthTable
        val layout = measureLogicPanel(
            analysis = analysis,
            includeExpression = showExpr,
            includeTruthTable = showTable,
            minWidth = 680f,
            textMeasurer = textMeasurer,
            title = circuitName.ifBlank { "Circuit logic" }
        )
        val totalW = layout.width.roundToInt().coerceIn(480, MAX_BITMAP_WIDTH)
        val totalH = layout.height.roundToInt().coerceIn(220, MAX_BITMAP_HEIGHT)

        val bitmap = ImageBitmap(totalW, totalH, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bitmap)
        val drawScope = CanvasDrawScope()

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(totalW.toFloat(), totalH.toFloat())
        ) {
            drawRect(color = CircuitColors.CanvasBackground)
            drawLogicPanel(
                analysis = analysis,
                layout = layout,
                topY = 0f,
                totalWidth = totalW.toFloat(),
                textMeasurer = textMeasurer
            )
        }

        val out = ByteArrayOutputStream()
        bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    fun renderCircuitSvg(
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        analysis: LogicAnalysis? = null,
        includeExpression: Boolean = false,
        includeTruthTable: Boolean = false
    ): String {
        val bounds = ComponentGeometry.circuitBounds(circuit, padding = 1.0f)
        val worldW = bounds?.width?.coerceAtLeast(3.5f) ?: DEFAULT_WORLD_WIDTH
        val worldH = bounds?.height?.coerceAtLeast(2.5f) ?: DEFAULT_WORLD_HEIGHT
        val center = bounds?.center ?: Vec2(0f, 0f)

        val scale = SVG_WORLD_SCALE
        val schematicW = ceil(worldW * scale).coerceAtLeast(480f)
        val schematicH = ceil(worldH * scale).coerceAtLeast(320f)

        val showExpr = includeExpression && analysis != null && analysis.outputs.isNotEmpty()
        val showTable = includeTruthTable && analysis != null && analysis.hasTruthTable
        val logicLayout = if ((showExpr || showTable) && analysis != null) {
            measureSvgLogicPanel(
                analysis = analysis,
                includeExpression = showExpr,
                includeTruthTable = showTable,
                minWidth = schematicW
            )
        } else {
            null
        }

        val totalW = max(schematicW, logicLayout?.width ?: 0f)
        val totalH = schematicH + (logicLayout?.height ?: 0f)
        val offsetX = totalW / 2f - center.x * scale
        val offsetY = schematicH / 2f - center.y * scale

        fun toSvgX(worldX: Float): Float = offsetX + worldX * scale
        fun toSvgY(worldY: Float): Float = offsetY + worldY * scale

        val sb = StringBuilder()
        sb.append(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${fmt(totalW)} ${fmt(totalH)}" width="${totalW.roundToInt()}" height="${totalH.roundToInt()}">"""
        ).append('\n')
        sb.append(
            """  <rect width="100%" height="100%" fill="${svgColor(CircuitColors.CanvasBackground)}"/>"""
        ).append('\n')

        // Schematic clip & grid
        sb.append("""  <g id="schematic">""").append('\n')
        if (AppSettings.showGrid) {
            val minWorldX = ((0f - offsetX) / scale).toInt() - 1
            val maxWorldX = ((totalW - offsetX) / scale).toInt() + 1
            val minWorldY = ((0f - offsetY) / scale).toInt() - 1
            val maxWorldY = ((schematicH - offsetY) / scale).toInt() + 1
            for (gx in minWorldX..maxWorldX) {
                val sx = toSvgX(gx.toFloat())
                val color = if (gx % 5 == 0) CircuitColors.GridMajor else CircuitColors.GridMinor
                sb.append(
                    """    <line x1="${fmt(sx)}" y1="0" x2="${fmt(sx)}" y2="${fmt(schematicH)}" stroke="${svgColor(color)}" stroke-width="1"/>"""
                ).append('\n')
            }
            for (gy in minWorldY..maxWorldY) {
                val sy = toSvgY(gy.toFloat())
                val color = if (gy % 5 == 0) CircuitColors.GridMajor else CircuitColors.GridMinor
                sb.append(
                    """    <line x1="0" y1="${fmt(sy)}" x2="${fmt(totalW)}" y2="${fmt(sy)}" stroke="${svgColor(color)}" stroke-width="1"/>"""
                ).append('\n')
            }
        }

        // Wires
        val wireWidth = (0.055f * scale).coerceIn(2.4f, 6.5f)
        for (wire in circuit.wires.values) {
            val signal = signals[wire.fromPortId] ?: signals[wire.toPortId] ?: Signal.OFF
            val color = WireRenderer.signalColor(signal, wire.colorHex)
            val loopPoints = WireGeometry.selfFeedbackLoop(circuit, wire)
            if (loopPoints != null && loopPoints.isNotEmpty()) {
                val d = buildString {
                    append("M ${fmt(toSvgX(loopPoints[0].x))} ${fmt(toSvgY(loopPoints[0].y))}")
                    for (i in 1 until loopPoints.size) {
                        append(" L ${fmt(toSvgX(loopPoints[i].x))} ${fmt(toSvgY(loopPoints[i].y))}")
                    }
                }
                sb.append(
                    """    <path d="$d" fill="none" stroke="${svgColor(color)}" stroke-width="${fmt(wireWidth)}" stroke-linecap="round" stroke-linejoin="round"/>"""
                ).append('\n')
            } else {
                val cubic = WireGeometry.forWire(circuit, wire) ?: continue
                val d = "M ${fmt(toSvgX(cubic.p0.x))} ${fmt(toSvgY(cubic.p0.y))} " +
                    "C ${fmt(toSvgX(cubic.c0.x))} ${fmt(toSvgY(cubic.c0.y))}, " +
                    "${fmt(toSvgX(cubic.c1.x))} ${fmt(toSvgY(cubic.c1.y))}, " +
                    "${fmt(toSvgX(cubic.p1.x))} ${fmt(toSvgY(cubic.p1.y))}"
                sb.append(
                    """    <path d="$d" fill="none" stroke="${svgColor(color)}" stroke-width="${fmt(wireWidth)}" stroke-linecap="round" stroke-linejoin="round"/>"""
                ).append('\n')
            }
        }

        // Components
        for (component in circuit.components.values) {
            appendSvgComponent(sb, circuit, component, signals, scale, offsetX, offsetY, wireWidth)
        }
        sb.append("  </g>\n")

        if (logicLayout != null && analysis != null) {
            sb.append(
                """  <line x1="0" y1="${fmt(schematicH)}" x2="${fmt(totalW)}" y2="${fmt(schematicH)}" stroke="${svgColor(CircuitColors.ComponentBorder)}" stroke-opacity="0.45" stroke-width="1.5"/>"""
            ).append('\n')
            appendSvgLogicPanel(sb, analysis, logicLayout, topY = schematicH, totalWidth = totalW)
        }

        sb.append("</svg>\n")
        return sb.toString()
    }

    fun renderLogicSvg(
        circuitName: String,
        analysis: LogicAnalysis,
        includeExpression: Boolean,
        includeTruthTable: Boolean
    ): String {
        val showExpr = includeExpression && analysis.outputs.isNotEmpty()
        val showTable = includeTruthTable && analysis.hasTruthTable
        val layout = measureSvgLogicPanel(
            analysis = analysis,
            includeExpression = showExpr,
            includeTruthTable = showTable,
            minWidth = 560f,
            title = circuitName.ifBlank { "Circuit logic" }
        )
        val sb = StringBuilder()
        sb.append(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${fmt(layout.width)} ${fmt(layout.height)}" width="${layout.width.roundToInt()}" height="${layout.height.roundToInt()}">"""
        ).append('\n')
        sb.append(
            """  <rect width="100%" height="100%" fill="${svgColor(CircuitColors.CanvasBackground)}"/>"""
        ).append('\n')
        appendSvgLogicPanel(sb, analysis, layout, topY = 0f, totalWidth = layout.width)
        sb.append("</svg>\n")
        return sb.toString()
    }

    fun formatLogicText(
        circuitName: String,
        analysis: LogicAnalysis,
        includeExpression: Boolean,
        includeTruthTable: Boolean
    ): String = buildString {
        appendLine(circuitName.ifBlank { "Circuit Logic" })
        if (includeExpression && analysis.outputs.isNotEmpty()) {
            appendLine()
            appendLine("Expressions:")
            for (output in analysis.outputs) {
                appendLine("  ${output.name} = ${output.expression ?: "Unavailable"}")
            }
        }
        if (includeTruthTable && analysis.hasTruthTable) {
            appendLine()
            appendLine("Truth Table:")
            val headers = analysis.inputs.map { it.name } + analysis.outputs.map { it.name }
            val colWidths = headers.map { max(it.length, 2) }
            appendLine("  " + headers.mapIndexed { i, h -> h.padStart(colWidths[i]) }.joinToString("  "))
            appendLine("  " + colWidths.joinToString("  ") { "-".repeat(it) })
            for (row in analysis.rows) {
                val cells = row.inputs.map { if (it) "1" else "0" } +
                    row.outputs.map {
                        when (it) {
                            true -> "1"
                            false -> "0"
                            null -> "?"
                        }
                    }
                appendLine("  " + cells.mapIndexed { i, c -> c.padStart(colWidths[i]) }.joinToString("  "))
            }
        }
    }.trimEnd()

    // --- PNG Logic Panel ---

    private data class LogicPanelLayout(
        val title: String?,
        val includeExpression: Boolean,
        val includeTruthTable: Boolean,
        val width: Float,
        val height: Float,
        val padding: Float,
        val titleHeight: Float,
        val sectionLabelHeight: Float,
        val cardHeight: Float,
        val cardGap: Float,
        val colWidth: Float,
        val rowHeight: Float
    )

    private fun measureLogicPanel(
        analysis: LogicAnalysis,
        includeExpression: Boolean,
        includeTruthTable: Boolean,
        minWidth: Float,
        textMeasurer: TextMeasurer,
        title: String? = null
    ): LogicPanelLayout {
        val padding = 32f
        val titleStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val sectionStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
        val exprStyle = TextStyle(fontSize = 14.sp, fontFamily = FontFamily.Monospace)
        val tableHeaderStyle = TextStyle(
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        val cellStyle = TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace)

        val titleHeight = if (title != null) {
            textMeasurer.measure(title, style = titleStyle).size.height + 18f
        } else {
            0f
        }
        val sectionLabelHeight = textMeasurer.measure("EXPRESSION", style = sectionStyle).size.height + 14f

        val exprSampleHeight = textMeasurer.measure("OUT = !IN", style = exprStyle).size.height.toFloat()
        val cardHeight = exprSampleHeight + 24f
        val cardGap = 12f
        val maxExprWidth = if (includeExpression) {
            analysis.outputs.maxOfOrNull { output ->
                val line = "${output.name} = ${output.expression ?: "Unavailable"}"
                textMeasurer.measure(line, style = exprStyle).size.width.toFloat() + 32f
            } ?: 0f
        } else {
            0f
        }

        val headers = analysis.inputs.map { it.name } + analysis.outputs.map { it.name }
        val maxHeaderWidth = headers.maxOfOrNull { name ->
            textMeasurer.measure(name, style = tableHeaderStyle).size.width.toFloat()
        } ?: 32f
        val colWidth = max(maxHeaderWidth + 28f, 72f)
        val cellTextHeight = textMeasurer.measure("0", style = cellStyle).size.height.toFloat()
        val headerTextHeight = textMeasurer.measure("IN", style = tableHeaderStyle).size.height.toFloat()
        val rowHeight = max(cellTextHeight, headerTextHeight) + 18f

        val exprBlockH = if (includeExpression) {
            sectionLabelHeight + analysis.outputs.size * (cardHeight + cardGap)
        } else {
            0f
        }
        val tableW = if (includeTruthTable) headers.size * colWidth + padding * 2 else 0f
        val tableBlockH = if (includeTruthTable) {
            sectionLabelHeight + rowHeight + 8f + analysis.rows.size * rowHeight
        } else {
            0f
        }
        val sectionGap = if (includeExpression && includeTruthTable) 20f else 0f

        val width = max(minWidth, max(tableW, max(maxExprWidth + padding * 2, 560f)))
        val height = padding * 2 + titleHeight + exprBlockH + sectionGap + tableBlockH
        return LogicPanelLayout(
            title = title,
            includeExpression = includeExpression,
            includeTruthTable = includeTruthTable,
            width = width,
            height = height,
            padding = padding,
            titleHeight = titleHeight,
            sectionLabelHeight = sectionLabelHeight,
            cardHeight = cardHeight,
            cardGap = cardGap,
            colWidth = colWidth,
            rowHeight = rowHeight
        )
    }

    private fun DrawScope.drawLogicPanel(
        analysis: LogicAnalysis,
        layout: LogicPanelLayout,
        topY: Float,
        totalWidth: Float,
        textMeasurer: TextMeasurer
    ) {
        var y = topY + layout.padding
        val x = layout.padding
        val contentW = (totalWidth - layout.padding * 2).coerceAtLeast(100f)

        if (layout.title != null) {
            val titleResult = textMeasurer.measure(
                text = layout.title,
                style = TextStyle(
                    color = CircuitColors.ComponentText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = titleResult,
                topLeft = Offset(x, y)
            )
            y += layout.titleHeight
        }

        if (layout.includeExpression) {
            val exprHeading = textMeasurer.measure(
                text = "EXPRESSION",
                style = TextStyle(
                    color = CircuitColors.ComponentSelectedBorder,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = exprHeading,
                topLeft = Offset(x, y)
            )
            y += layout.sectionLabelHeight
            for (output in analysis.outputs) {
                drawRoundRect(
                    color = CircuitColors.ComponentFill,
                    topLeft = Offset(x, y),
                    size = Size(contentW, layout.cardHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val line = "${output.name} = ${output.expression ?: "Unavailable"}"
                val exprResult = textMeasurer.measure(
                    text = line,
                    style = TextStyle(
                        color = CircuitColors.ComponentText,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                )
                val textY = y + (layout.cardHeight - exprResult.size.height) / 2f
                drawText(
                    textLayoutResult = exprResult,
                    topLeft = Offset(x + 16f, textY)
                )
                y += layout.cardHeight + layout.cardGap
            }
            if (layout.includeTruthTable) y += 20f
        }

        if (layout.includeTruthTable) {
            val tableHeading = textMeasurer.measure(
                text = "TRUTH TABLE",
                style = TextStyle(
                    color = CircuitColors.ComponentSelectedBorder,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = tableHeading,
                topLeft = Offset(x, y)
            )
            y += layout.sectionLabelHeight

            val headers = analysis.inputs.map { it.name } + analysis.outputs.map { it.name }
            val tableWidth = headers.size * layout.colWidth
            drawRect(
                color = CircuitColors.ComponentFillAlt,
                topLeft = Offset(x, y),
                size = Size(tableWidth, layout.rowHeight)
            )
            headers.forEachIndexed { colIndex, name ->
                val headerResult = textMeasurer.measure(
                    text = name,
                    style = TextStyle(
                        color = CircuitColors.ComponentSelectedBorder,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                )
                val cellX = x + colIndex * layout.colWidth + (layout.colWidth - headerResult.size.width) / 2f
                val cellY = y + (layout.rowHeight - headerResult.size.height) / 2f
                drawText(
                    textLayoutResult = headerResult,
                    topLeft = Offset(cellX, cellY)
                )
            }
            y += layout.rowHeight
            drawLine(
                color = CircuitColors.ComponentBorder.copy(alpha = 0.45f),
                start = Offset(x, y + 2f),
                end = Offset(x + tableWidth, y + 2f),
                strokeWidth = 2f
            )
            y += 8f

            analysis.rows.forEachIndexed { rowIndex, row ->
                if (rowIndex % 2 == 0) {
                    drawRect(
                        color = CircuitColors.ComponentFill.copy(alpha = 0.55f),
                        topLeft = Offset(x, y),
                        size = Size(tableWidth, layout.rowHeight)
                    )
                }
                row.inputs.forEachIndexed { colIndex, value ->
                    val cellResult = textMeasurer.measure(
                        text = if (value) "1" else "0",
                        style = TextStyle(
                            color = CircuitColors.MutedText,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                    val cellX = x + colIndex * layout.colWidth + (layout.colWidth - cellResult.size.width) / 2f
                    val cellY = y + (layout.rowHeight - cellResult.size.height) / 2f
                    drawText(
                        textLayoutResult = cellResult,
                        topLeft = Offset(cellX, cellY)
                    )
                }
                val inputCount = analysis.inputs.size
                row.outputs.forEachIndexed { outIndex, value ->
                    val text = when (value) {
                        true -> "1"
                        false -> "0"
                        null -> "?"
                    }
                    val color = when (value) {
                        true -> CircuitColors.SignalOn
                        false -> CircuitColors.MutedText
                        null -> CircuitColors.SignalMetastable
                    }
                    val cellResult = textMeasurer.measure(
                        text = text,
                        style = TextStyle(
                            color = color,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (value == true) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    val cellX = x + (inputCount + outIndex) * layout.colWidth + (layout.colWidth - cellResult.size.width) / 2f
                    val cellY = y + (layout.rowHeight - cellResult.size.height) / 2f
                    drawText(
                        textLayoutResult = cellResult,
                        topLeft = Offset(cellX, cellY)
                    )
                }
                y += layout.rowHeight
            }
        }
    }

    // --- SVG Helpers ---

    private fun measureSvgLogicPanel(
        analysis: LogicAnalysis,
        includeExpression: Boolean,
        includeTruthTable: Boolean,
        minWidth: Float,
        title: String? = null
    ): LogicPanelLayout {
        val padding = 24f
        val titleH = if (title != null) 38f else 0f
        val exprH = if (includeExpression) 26f + analysis.outputs.size * 42f else 0f
        val colCount = analysis.inputs.size + analysis.outputs.size
        val colWidth = if (colCount > 6) 44f else 54f
        val rowHeight = 26f
        val tableW = if (includeTruthTable) colCount * colWidth + padding * 2 else 0f
        val tableH = if (includeTruthTable) 26f + rowHeight + 6f + analysis.rows.size * rowHeight else 0f
        val gap = if (includeExpression && includeTruthTable) 14f else 0f
        val width = max(minWidth, max(tableW, 440f))
        val height = padding * 2 + titleH + exprH + gap + tableH
        return LogicPanelLayout(
            title = title,
            includeExpression = includeExpression,
            includeTruthTable = includeTruthTable,
            width = width,
            height = height,
            padding = padding,
            titleHeight = titleH,
            sectionLabelHeight = 22f,
            cardHeight = 34f,
            cardGap = 8f,
            colWidth = colWidth,
            rowHeight = rowHeight
        )
    }

    private fun appendSvgLogicPanel(
        sb: StringBuilder,
        analysis: LogicAnalysis,
        layout: LogicPanelLayout,
        topY: Float,
        totalWidth: Float
    ) {
        sb.append("""  <g id="logic-panel">""").append('\n')
        var y = topY + layout.padding
        val x = layout.padding
        val contentW = (totalWidth - layout.padding * 2).coerceAtLeast(100f)

        if (layout.title != null) {
            sb.append(
                """    <text x="${fmt(x)}" y="${fmt(y + 18f)}" fill="${svgColor(CircuitColors.ComponentText)}" font-family="sans-serif" font-size="18" font-weight="bold">${xmlEscape(layout.title)}</text>"""
            ).append('\n')
            y += 38f
        }

        if (layout.includeExpression) {
            sb.append(
                """    <text x="${fmt(x)}" y="${fmt(y + 12f)}" fill="${svgColor(CircuitColors.ComponentSelectedBorder)}" font-family="sans-serif" font-size="11" font-weight="bold">EXPRESSION</text>"""
            ).append('\n')
            y += 22f
            for (output in analysis.outputs) {
                val cardH = 34f
                sb.append(
                    """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(contentW)}" height="${fmt(cardH)}" rx="8" fill="${svgColor(CircuitColors.ComponentFill)}"/>"""
                ).append('\n')
                val line = "${output.name} = ${output.expression ?: "Unavailable"}"
                sb.append(
                    """    <text x="${fmt(x + 12f)}" y="${fmt(y + 22f)}" fill="${svgColor(CircuitColors.ComponentText)}" font-family="monospace" font-size="13">${xmlEscape(line)}</text>"""
                ).append('\n')
                y += 42f
            }
            if (layout.includeTruthTable) y += 14f
        }

        if (layout.includeTruthTable) {
            sb.append(
                """    <text x="${fmt(x)}" y="${fmt(y + 12f)}" fill="${svgColor(CircuitColors.ComponentSelectedBorder)}" font-family="sans-serif" font-size="11" font-weight="bold">TRUTH TABLE</text>"""
            ).append('\n')
            y += 22f
            val headers = analysis.inputs.map { it.name } + analysis.outputs.map { it.name }
            val tableW = headers.size * layout.colWidth
            sb.append(
                """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(tableW)}" height="${fmt(layout.rowHeight)}" fill="${svgColor(CircuitColors.ComponentFillAlt)}"/>"""
            ).append('\n')
            headers.forEachIndexed { colIndex, name ->
                val cx = x + (colIndex + 0.5f) * layout.colWidth
                sb.append(
                    """    <text x="${fmt(cx)}" y="${fmt(y + 17f)}" text-anchor="middle" fill="${svgColor(CircuitColors.ComponentSelectedBorder)}" font-family="monospace" font-size="12" font-weight="bold">${xmlEscape(name)}</text>"""
                ).append('\n')
            }
            y += layout.rowHeight + 6f
            val inputCount = analysis.inputs.size
            analysis.rows.forEachIndexed { rowIndex, row ->
                if (rowIndex % 2 == 0) {
                    sb.append(
                        """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(tableW)}" height="${fmt(layout.rowHeight)}" fill="${svgColor(CircuitColors.ComponentFill)}" fill-opacity="0.55"/>"""
                    ).append('\n')
                }
                row.inputs.forEachIndexed { colIndex, value ->
                    val cx = x + (colIndex + 0.5f) * layout.colWidth
                    sb.append(
                        """    <text x="${fmt(cx)}" y="${fmt(y + 17f)}" text-anchor="middle" fill="${svgColor(CircuitColors.MutedText)}" font-family="monospace" font-size="12">${if (value) "1" else "0"}</text>"""
                    ).append('\n')
                }
                row.outputs.forEachIndexed { outIndex, value ->
                    val cx = x + (inputCount + outIndex + 0.5f) * layout.colWidth
                    val text = when (value) {
                        true -> "1"
                        false -> "0"
                        null -> "?"
                    }
                    val color = when (value) {
                        true -> CircuitColors.SignalOn
                        false -> CircuitColors.MutedText
                        null -> CircuitColors.SignalMetastable
                    }
                    val weight = if (value == true) "bold" else "normal"
                    sb.append(
                        """    <text x="${fmt(cx)}" y="${fmt(y + 17f)}" text-anchor="middle" fill="${svgColor(color)}" font-family="monospace" font-size="12" font-weight="$weight">$text</text>"""
                    ).append('\n')
                }
                y += layout.rowHeight
            }
        }
        sb.append("  </g>\n")
    }

    private fun appendSvgComponent(
        sb: StringBuilder,
        circuit: DigitalCircuit,
        component: DigitalComponent,
        signals: Map<String, Signal>,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        wireWidth: Float
    ) {
        if (component.kind == ComponentKind.WIRE_NODE) {
            val port = circuit.getOutputPorts(component.id).firstOrNull()
            val signal = port?.let { signals[it.id] } ?: Signal.OFF
            val cx = offsetX + component.position.x * scale
            val cy = offsetY + component.position.y * scale
            val r = (0.14f * scale).coerceAtLeast(3.5f)
            sb.append(
                """    <circle cx="${fmt(cx)}" cy="${fmt(cy)}" r="${fmt(r)}" fill="${svgColor(WireRenderer.signalColor(signal))}"/>"""
            ).append('\n')
            return
        }

        val cx = offsetX + component.position.x * scale
        val cy = offsetY + component.position.y * scale
        val deg = component.normalizedRotation * 90f

        sb.append(
            """    <g transform="translate(${fmt(cx)}, ${fmt(cy)}) rotate(${fmt(deg)})">"""
        ).append('\n')

        val size = ComponentGeometry.size(component)
        val w = size.x * scale
        val h = size.y * scale
        val stroke = (0.045f * scale).coerceIn(1.5f, 4f)

        // Port stems & dots
        val ports = circuit.getInputPorts(component.id) + circuit.getOutputPorts(component.id)
        for (port in ports) {
            val anchor = ComponentGeometry.localPortAnchor(component, port)
            val stemStart = anchor.origin
            val localPos = anchor.target
            val signal = signals[port.id] ?: Signal.OFF
            val stemColor = WireRenderer.signalColor(signal)
            sb.append(
                """      <line x1="${fmt(stemStart.x * scale)}" y1="${fmt(stemStart.y * scale)}" x2="${fmt(localPos.x * scale)}" y2="${fmt(localPos.y * scale)}" stroke="${svgColor(stemColor)}" stroke-width="${fmt(wireWidth)}" stroke-linecap="round"/>"""
            ).append('\n')
            val portRadius = (0.09f * scale).coerceIn(2.5f, 6f)
            sb.append(
                """      <circle cx="${fmt(localPos.x * scale)}" cy="${fmt(localPos.y * scale)}" r="${fmt(portRadius)}" fill="${svgColor(if (signal.isOn) CircuitColors.SignalOn else CircuitColors.CanvasBackground)}" stroke="${svgColor(stemColor)}" stroke-width="${fmt(stroke * 0.8f)}"/>"""
            ).append('\n')
        }

        val fill = ColorUtils.parse(component.colorHex) ?: CircuitColors.ComponentFill
        val border = CircuitColors.ComponentBorder

        when {
            component.kind.isLabelKind -> {
                val text = component.text.ifBlank { component.label }
                sb.append(
                    """      <rect x="${fmt(-w / 2f)}" y="${fmt(-h / 2f)}" width="${fmt(w)}" height="${fmt(h)}" rx="6" fill="${svgColor(fill)}" stroke="${svgColor(border)}" stroke-width="${fmt(stroke * 0.7f)}"/>"""
                ).append('\n')
                if (text.isNotBlank()) {
                    sb.append(
                        """      <text x="0" y="4" text-anchor="middle" fill="${svgColor(CircuitColors.ComponentText)}" font-family="sans-serif" font-size="${fmt((0.26f * scale).coerceIn(10f, 22f))}">${xmlEscape(text)}</text>"""
                    ).append('\n')
                }
            }

            component.kind == ComponentKind.LED -> {
                val port = circuit.getInputPorts(component.id).firstOrNull()
                val isOn = port?.let { signals[it.id]?.isOn } == true
                val ledColor = ColorUtils.parse(component.colorHex) ?: CircuitColors.LedRed
                val bodyFill = if (isOn) ledColor else CircuitColors.FaceBackground
                val r = min(w, h) * 0.42f
                sb.append(
                    """      <circle cx="0" cy="0" r="${fmt(r)}" fill="${svgColor(bodyFill)}" stroke="${svgColor(border)}" stroke-width="${fmt(stroke)}"/>"""
                ).append('\n')
            }

            component.kind in setOf(
                ComponentKind.BUF, ComponentKind.NOT,
                ComponentKind.AND, ComponentKind.NAND,
                ComponentKind.OR, ComponentKind.NOR,
                ComponentKind.XOR, ComponentKind.XNOR
            ) -> {
                val d = svgGatePath(component.kind, size, scale)
                sb.append(
                    """      <path d="$d" fill="${svgColor(fill)}" stroke="${svgColor(border)}" stroke-width="${fmt(stroke)}" stroke-linejoin="round"/>"""
                ).append('\n')
                if (component.kind == ComponentKind.XOR || component.kind == ComponentKind.XNOR) {
                    val hh = size.y / 2f * 0.94f * scale
                    val x1 = -0.79f * scale
                    val cx1 = -0.45f * scale
                    sb.append(
                        """      <path d="M ${fmt(x1)} ${fmt(-hh)} Q ${fmt(cx1)} 0 ${fmt(x1)} ${fmt(hh)}" fill="none" stroke="${svgColor(border)}" stroke-width="${fmt(stroke)}" stroke-linecap="round"/>"""
                    ).append('\n')
                }
                if (GatePaths.isInverted(component.kind)) {
                    val bubbleR = 0.13f * scale
                    val bubbleX = (size.x / 2f + 0.14f) * scale
                    sb.append(
                        """      <circle cx="${fmt(bubbleX)}" cy="0" r="${fmt(bubbleR)}" fill="${svgColor(fill)}" stroke="${svgColor(border)}" stroke-width="${fmt(stroke)}"/>"""
                    ).append('\n')
                }
            }

            component.kind == ComponentKind.MULTIPLEXER || component.kind == ComponentKind.DEMULTIPLEXER -> {
                val hw = w / 2f
                val hh = h / 2f
                val inset = hh * 0.42f
                val d = if (component.kind == ComponentKind.MULTIPLEXER) {
                    "M ${fmt(-hw)} ${fmt(-hh)} L ${fmt(hw)} ${fmt(-hh + inset)} L ${fmt(hw)} ${fmt(hh - inset)} L ${fmt(-hw)} ${fmt(hh)} Z"
                } else {
                    "M ${fmt(-hw)} ${fmt(-hh + inset)} L ${fmt(hw)} ${fmt(-hh)} L ${fmt(hw)} ${fmt(hh)} L ${fmt(-hw)} ${fmt(hh - inset)} Z"
                }
                sb.append(
                    """      <path d="$d" fill="${svgColor(fill)}" stroke="${svgColor(border)}" stroke-width="${fmt(stroke)}" stroke-linejoin="round"/>"""
                ).append('\n')
                sb.append(
                    """      <text x="0" y="4" text-anchor="middle" fill="${svgColor(CircuitColors.ComponentText)}" font-family="sans-serif" font-size="${fmt((0.22f * scale).coerceIn(9f, 16f))}" font-weight="bold">${component.kind.shortName}</text>"""
                ).append('\n')
            }

            else -> {
                val active = when (component.kind) {
                    ComponentKind.SWITCH, ComponentKind.BUTTON -> component.isActive
                    ComponentKind.CONSTANT_HIGH -> true
                    ComponentKind.CLOCK -> circuit.getOutputPorts(component.id).firstOrNull()?.let { signals[it.id]?.isOn } == true
                    else -> false
                }
                val boxFill = if (active) CircuitColors.SignalOn.copy(alpha = 0.22f) else fill
                val boxStroke = if (active) CircuitColors.SignalOn else border
                sb.append(
                    """      <rect x="${fmt(-w / 2f)}" y="${fmt(-h / 2f)}" width="${fmt(w)}" height="${fmt(h)}" rx="6" fill="${svgColor(boxFill)}" stroke="${svgColor(boxStroke)}" stroke-width="${fmt(stroke)}"/>"""
                ).append('\n')
                val centerText = when (component.kind) {
                    ComponentKind.CONSTANT_HIGH -> "1"
                    ComponentKind.CONSTANT_LOW -> "0"
                    ComponentKind.CONSTANT_NUMBER -> component.value.toString()
                    ComponentKind.SWITCH, ComponentKind.BUTTON -> if (component.isActive) "1" else "0"
                    ComponentKind.CLOCK -> "CLK"
                    else -> component.label.ifBlank { component.kind.shortName }
                }
                sb.append(
                    """      <text x="0" y="4" text-anchor="middle" fill="${svgColor(CircuitColors.ComponentText)}" font-family="monospace" font-size="${fmt((0.24f * scale).coerceIn(9f, 18f))}" font-weight="bold">${xmlEscape(centerText)}</text>"""
                ).append('\n')
            }
        }

        // Component label above/below (for non-label kinds)
        if (!component.kind.isLabelKind && component.label.isNotBlank()) {
            val labelY = -h / 2f - 0.18f * scale
            sb.append(
                """      <text x="0" y="${fmt(labelY)}" text-anchor="middle" fill="${svgColor(CircuitColors.MutedText)}" font-family="sans-serif" font-size="${fmt((0.20f * scale).coerceIn(9f, 15f))}">${xmlEscape(component.label)}</text>"""
            ).append('\n')
        }

        sb.append("    </g>\n")
    }

    private fun svgGatePath(kind: ComponentKind, size: Vec2, scale: Float): String {
        val hw = size.x / 2f * scale
        val hh = size.y / 2f * scale
        return when (kind) {
            ComponentKind.BUF, ComponentKind.NOT -> {
                val x0 = -hw + 0.02f * scale
                val y0 = -hh + 0.04f * scale
                val x1 = hw - 0.02f * scale
                val y1 = hh - 0.04f * scale
                "M ${fmt(x0)} ${fmt(y0)} L ${fmt(x1)} 0 L ${fmt(x0)} ${fmt(y1)} Z"
            }

            ComponentKind.AND, ComponentKind.NAND -> {
                val hScaled = hh * 0.96f
                "M ${fmt(-hw)} ${fmt(-hScaled)} L 0 ${fmt(-hScaled)} " +
                    "C ${fmt(hw)} ${fmt(-hScaled)}, ${fmt(hw)} 0, ${fmt(hw)} 0 " +
                    "C ${fmt(hw)} 0, ${fmt(hw)} ${fmt(hScaled)}, 0 ${fmt(hScaled)} " +
                    "L ${fmt(-hw)} ${fmt(hScaled)} Z"
            }

            else -> {
                val hScaled = hh * 0.94f
                val tip = hw - 0.02f * scale
                val backX = -0.55f * scale
                val midX = -0.04f * scale
                val ctrlX = 0.36f * scale
                val backCtrlX = -0.21f * scale
                "M ${fmt(backX)} ${fmt(-hScaled)} L ${fmt(midX)} ${fmt(-hScaled)} " +
                    "C ${fmt(ctrlX)} ${fmt(-hScaled)}, ${fmt(tip)} 0, ${fmt(tip)} 0 " +
                    "C ${fmt(tip)} 0, ${fmt(ctrlX)} ${fmt(hScaled)}, ${fmt(midX)} ${fmt(hScaled)} " +
                    "L ${fmt(backX)} ${fmt(hScaled)} " +
                    "Q ${fmt(backCtrlX)} 0 ${fmt(backX)} ${fmt(-hScaled)} Z"
            }
        }
    }

    private fun svgColor(color: Color): String {
        val argb = color.toArgb()
        val rgb = argb and 0x00FFFFFF
        return String.format("#%06X", rgb)
    }

    private fun fmt(value: Float): String = String.format(java.util.Locale.US, "%.2f", value)

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
