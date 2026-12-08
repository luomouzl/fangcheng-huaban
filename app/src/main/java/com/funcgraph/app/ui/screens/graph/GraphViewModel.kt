package com.funcgraph.app.ui.screens.graph

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.funcgraph.app.R
import com.funcgraph.app.examples.Example
import com.funcgraph.app.math.Classification
import com.funcgraph.app.math.Classifier
import com.funcgraph.app.math.Compiler
import com.funcgraph.app.math.FormulaException
import com.funcgraph.app.math.Parameters
import com.funcgraph.app.math.Pretty
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.math.SymbolCodec
import com.funcgraph.app.plot2d.Graph2D
import com.funcgraph.app.plot2d.KeyPoints
import com.funcgraph.app.plot2d.PlotFormula
import com.funcgraph.app.plot2d.Sampler2D
import com.funcgraph.app.plot2d.Viewport
import com.funcgraph.app.plot3d.Camera3D
import com.funcgraph.app.plot3d.GraphMesh
import com.funcgraph.app.plot3d.MeshBuilder
import com.funcgraph.app.ui.components.PadKey
import com.funcgraph.app.ui.components.applyPadKey
import com.funcgraph.app.ui.components.decodeFormulaField
import com.funcgraph.app.ui.components.insertFormulaText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private val mutableParams = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** 参数滑块当前值，比如 k=1.5、b=-2。 */
    val params = mutableParams.asStateFlow()
    /** 采样时实际使用的（已代入参数的）公式；拖滑块时只换这里，避免旧采样结果覆盖新参数。 */
    @Volatile private var liveFormulas: List<PlotFormula>? = null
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
                val classification = Classifier.classify(decoded.text)
                val missing = classification.parameters.filter { it !in mutableParams.value }
                if (missing.isNotEmpty()) mutableParams.update { it + missing.associateWith { 1f } }
                GraphDraft(decoded, classification)
            } catch (error: FormulaException) {
                GraphDraft(decoded, error = error.message)
            }
        }
    }

    /** 示例自带的视野宽度：只对这条公式原样生成时生效，改了公式就恢复默认。 */
    private var exampleView: Pair<String, Double>? = null
    /** 当前图形的「家」视野宽度，双击 / 复位按钮回到这里。 */
    private var homeWidth = 20.0

    fun loadExample(example: Example) {
        loadFormula(example.formula)
        val text = mutableDraft.value.field.text
        exampleView = example.viewWidth?.let { text to it }
    }

    fun loadFormula(formula: String) {
        val text = SymbolCodec.decode(formula).take(8_000)
        edit(TextFieldValue(text, TextRange(text.length)))
    }

    fun insert(symbol: String) = edit(insertFormulaText(mutableDraft.value.field, symbol))

    /** 数学键盘按键（生成键由界面处理）。 */
    fun applyKey(key: PadKey) = edit(applyPadKey(mutableDraft.value.field, key))

    fun generate(lowPerformance: Boolean) {
        val draft = mutableDraft.value
        val classification = draft.classification ?: return
        if (!classification.canPlot) return
        generationJob?.cancel()
        stopSampling()
        val source = draft.field.text
        // 同一个公式重新生成（例如 3D 拖完参数）时保留当前视角
        val sameFormula = mutableCanvas.value.displayed?.source == source
        val size = sampling
        val width = exampleView?.takeIf { it.first == source }?.second ?: 20.0
        val initialView = Viewport(width = width, aspect = size.aspect)
        val id = ++nextGeneration
        mutableCanvas.update { it.copy(generation = Generation(id, classification.is3D), error = null) }
        generationJob = viewModelScope.launch {
            try {
                val started = System.currentTimeMillis()
                val displayed = withContext(Dispatchers.Default) {
                    val context = coroutineContext
                    val plottable = classification.formulas.filter { it.kind != PlotKind.CALCULATION }
                    val ordered = if (classification.is3D) {
                        plottable.withIndex().sortedByDescending {
                            it.value.kind == PlotKind.SURFACE_3D || it.value.kind == PlotKind.IMPLICIT_3D
                        }.take(3).sortedBy { it.index }.map { it.value }
                    } else plottable
                    val values = parameterValues()
                    val formulas = ordered.map {
                        PlotFormula(Pretty.formula(it.source), it.kind, Compiler.compile(it.ast.substitute(values)), it.ast)
                    }
                    if (classification.is3D) {
                        val mesh = MeshBuilder.build(formulas, lowPerformance, { context.ensureActive() }) { percent ->
                            context.ensureActive()
                            mutableCanvas.update { current ->
                                val loading = current.generation
                                if (loading == null || loading.id != id) current
                                else {
                                    // 进度不超过「已用时间 / 0.9 秒」，保证和加载动画的最短时长同步、只增不减
                                    val cap = if (lowPerformance || sameFormula) 100 else ((System.currentTimeMillis() - started) * 100 / 900).toInt()
                                    current.copy(generation = loading.copy(progress = maxOf(loading.progress, minOf(percent, cap))))
                                }
                            }
                        }
                        DisplayedGraph.ThreeD(source, mesh, plottable.size > formulas.size)
                    } else {
                        DisplayedGraph.TwoD(source, sample(formulas, initialView, size) { context.ensureActive() })
                    }
                }
                // 3D 算得太快时，可爱的加载动画会一闪而过；至少展示 0.9 秒（省电模式不等）
                if (classification.is3D && !lowPerformance && !sameFormula) {
                    // 进度条在剩余时间里平滑走到 100%，不会卡在 100% 干等
                    while (true) {
                        val elapsed = System.currentTimeMillis() - started
                        if (elapsed >= 900) break
                        val shown = (elapsed * 100 / 900).toInt()
                        mutableCanvas.update { current ->
                            val loading = current.generation
                            if (loading == null || loading.id != id) current
                            else current.copy(generation = loading.copy(progress = maxOf(loading.progress, shown.coerceAtMost(99))))
                        }
                        delay(45)
                    }
                }
                val view = initialView.copy(aspect = sampling.aspect)
                if (!sameFormula) mutableCamera.value = Camera3D()
                homeWidth = width
                mutableCanvas.value = GraphCanvasState(displayed, viewport = view)
                liveFormulas = (displayed as? DisplayedGraph.TwoD)?.graph?.formulas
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
        mutableCanvas.update { it.copy(viewport = Viewport(width = homeWidth, aspect = sampling.aspect)) }
        requestSampling()
    }

    /** 拖动参数滑块：2D 图很便宜，实时重画；3D 等松手后再重新生成。 */
    fun setParam(name: String, value: Float) {
        mutableParams.update { it + (name to value) }
        val displayed = mutableCanvas.value.displayed as? DisplayedGraph.TwoD ?: return
        if (mutableCanvas.value.generation != null) return
        val values = parameterValues()
        val formulas = displayed.graph.formulas.map { formula ->
            val ast = formula.ast ?: return@map formula
            formula.copy(evaluate = Compiler.compile(ast.substitute(values)))
        }
        liveFormulas = formulas
        requestSampling()
    }

    fun paramFinished(lowPerformance: Boolean) {
        val displayed = mutableCanvas.value.displayed as? DisplayedGraph.ThreeD ?: return
        if (displayed.source == mutableDraft.value.field.text) generate(lowPerformance)
    }

    private fun parameterValues(): Map<Int, Double> =
        mutableParams.value.mapKeys { Parameters.index(it.key) }.mapValues { it.value.toDouble() }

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
                        sample(liveFormulas ?: graph.graph.formulas, current.viewport, size) { context.ensureActive() }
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
        val keyPoints = KeyPoints.find(formulas, viewport, check)
        return Graph2D(formulas, curves, keyPoints)
    }
}
