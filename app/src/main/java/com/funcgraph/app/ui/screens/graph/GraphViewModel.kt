package com.funcgraph.app.ui.screens.graph

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.funcgraph.app.R
import com.funcgraph.app.math.Classification
import com.funcgraph.app.math.Classifier
import com.funcgraph.app.math.Compiler
import com.funcgraph.app.math.FormulaException
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.math.SymbolCodec
import com.funcgraph.app.plot2d.Graph2D
import com.funcgraph.app.plot2d.PlotFormula
import com.funcgraph.app.plot2d.Sampler2D
import com.funcgraph.app.plot2d.Viewport
import com.funcgraph.app.plot3d.Camera3D
import com.funcgraph.app.plot3d.GraphMesh
import com.funcgraph.app.plot3d.MeshBuilder
import com.funcgraph.app.ui.components.decodeFormulaField
import com.funcgraph.app.ui.components.insertFormulaText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GraphDraft(
    val field: TextFieldValue = TextFieldValue(),
    val classification: Classification? = null,
    val error: String? = null
)

sealed interface DisplayedGraph {
    val source: String
    data class TwoD(override val source: String, val graph: Graph2D) : DisplayedGraph
    data class ThreeD(override val source: String, val graph: GraphMesh, val limited: Boolean) : DisplayedGraph
}

data class Generation(val id: Long, val is3D: Boolean, val progress: Int = 0)
data class GraphCanvasState(
    val displayed: DisplayedGraph? = null,
    val generation: Generation? = null,
    val error: Int? = null,
    val viewport: Viewport = Viewport()
)

class GraphViewModel : ViewModel() {
    private data class Sampling(val width: Int = 480, val height: Int = 432, val tablet: Boolean = false) {
        val aspect get() = width.toDouble() / height
    }
    private val mutableDraft = MutableStateFlow(GraphDraft())
    private val mutableCanvas = MutableStateFlow(GraphCanvasState())
    private val mutableCamera = MutableStateFlow(Camera3D())
    private val mutableAutoRotate = MutableStateFlow(false)
    val draft = mutableDraft.asStateFlow()
    val canvas = mutableCanvas.asStateFlow()
    val camera = mutableCamera.asStateFlow()
    val autoRotate = mutableAutoRotate.asStateFlow()
    private var generationJob: Job? = null
    private var nextGeneration = 0L
    private var samplingJob: Job? = null
    private var pendingSample = false
    private var sampling = Sampling()

    fun edit(field: TextFieldValue) {
        if (field.text.length > 8_000) return
        val decoded = decodeFormulaField(field)
        val previous = mutableDraft.value
        mutableDraft.value = if (previous.field.text == decoded.text) previous.copy(field = decoded) else {
            try {
                GraphDraft(decoded, Classifier.classify(decoded.text))
            } catch (error: FormulaException) {
                GraphDraft(decoded, error = error.message)
            }
        }
    }

    fun loadFormula(formula: String) {
        val text = SymbolCodec.decode(formula).take(8_000)
        edit(TextFieldValue(text, TextRange(text.length)))
    }

    fun insert(symbol: String) = edit(insertFormulaText(mutableDraft.value.field, symbol))

    fun generate(lowPerformance: Boolean) {
        val draft = mutableDraft.value
        val classification = draft.classification ?: return
        if (!classification.canPlot) return
        generationJob?.cancel()
        stopSampling()
        val source = draft.field.text
        val size = sampling
        val initialView = Viewport(aspect = size.aspect)
        val id = ++nextGeneration
        mutableCanvas.update { it.copy(generation = Generation(id, classification.is3D), error = null) }
        generationJob = viewModelScope.launch {
            try {
                val displayed = withContext(Dispatchers.Default) {
                    val context = coroutineContext
                    val plottable = classification.formulas.filter { it.kind != PlotKind.CALCULATION }
                    val ordered = if (classification.is3D) {
                        plottable.withIndex().sortedByDescending {
                            it.value.kind == PlotKind.SURFACE_3D || it.value.kind == PlotKind.IMPLICIT_3D
                        }.take(3).sortedBy { it.index }.map { it.value }
                    } else plottable
                    val formulas = ordered.map { PlotFormula(it.source, it.kind, Compiler.compile(it.ast)) }
                    if (classification.is3D) {
                        val mesh = MeshBuilder.build(formulas, lowPerformance, { context.ensureActive() }) { percent ->
                            context.ensureActive()
                            mutableCanvas.update { current ->
                                val loading = current.generation
                                if (loading == null || loading.id != id) current
                                else current.copy(generation = loading.copy(progress = maxOf(loading.progress, percent)))
                            }
                        }
                        DisplayedGraph.ThreeD(source, mesh, plottable.size > formulas.size)
                    } else {
                        DisplayedGraph.TwoD(source, sample(formulas, initialView, size) { context.ensureActive() })
                    }
                }
                val view = initialView.copy(aspect = sampling.aspect)
                mutableCamera.value = Camera3D()
                mutableCanvas.value = GraphCanvasState(displayed, viewport = view)
                if (sampling != size) requestSampling()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableCanvas.update { it.copy(generation = null, error = R.string.graph_error) }
            }
        }
    }

    fun resize(width: Int, height: Int, tablet: Boolean) {
        if (width <= 0 || height <= 0) return
        val next = Sampling(width, height, tablet)
        if (sampling == next) return
        sampling = next
        mutableCanvas.update { it.copy(viewport = it.viewport.copy(aspect = next.aspect)) }
        requestSampling()
    }

    fun transform(panX: Double, panY: Double, zoom: Double, focusX: Double, focusY: Double) {
        if (!zoom.isFinite() || zoom <= 0) return
        mutableCanvas.update { it.copy(viewport = it.viewport.transform(panX, panY, zoom, focusX, focusY)) }
        requestSampling()
    }

    fun reset2D() {
        mutableCanvas.update { it.copy(viewport = Viewport(aspect = sampling.aspect)) }
        requestSampling()
    }

    fun setCamera(camera: Camera3D) { mutableCamera.value = camera }
    fun setAutoRotate(enabled: Boolean) { mutableAutoRotate.value = enabled }

    fun stopWork() {
        generationJob?.cancel()
        stopSampling()
        mutableCanvas.update { it.copy(generation = null) }
    }

    fun resumeSampling() = requestSampling()

    private fun stopSampling() {
        pendingSample = false
        samplingJob?.cancel()
        samplingJob = null
    }

    /** 采样进行时只保留最新视野，旧曲线可继续随手势投影。 */
    private fun requestSampling() {
        val state = mutableCanvas.value
        if (state.displayed !is DisplayedGraph.TwoD || state.generation != null) return
        pendingSample = true
        if (samplingJob?.isActive == true) return
        samplingJob = viewModelScope.launch {
            while (pendingSample) {
                pendingSample = false
                val current = mutableCanvas.value
                val graph = current.displayed as? DisplayedGraph.TwoD ?: break
                val size = sampling
                val result = try {
                    withContext(Dispatchers.Default) {
                        val context = coroutineContext
                        sample(graph.graph.formulas, current.viewport, size) { context.ensureActive() }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableCanvas.update { it.copy(error = R.string.graph_error) }
                    break
                }
                mutableCanvas.update { it.copy(displayed = graph.copy(graph = result)) }
            }
        }
    }

    private fun sample(formulas: List<PlotFormula>, viewport: Viewport, size: Sampling, check: () -> Unit): Graph2D {
        var segmentCount = 0
        val curves = formulas.map {
            check()
            val curve = Sampler2D.sample(it, viewport, size.width, size.tablet, check)
            segmentCount += curve.segments.size
            require(segmentCount <= 240_000)
            curve
        }
        return Graph2D(formulas, curves)
    }
}
