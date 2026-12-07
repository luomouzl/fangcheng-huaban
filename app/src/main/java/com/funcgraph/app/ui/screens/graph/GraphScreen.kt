package com.funcgraph.app.ui.screens.graph

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.funcgraph.app.R
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.plot2d.Plot2D
import com.funcgraph.app.plot2d.rememberChartStyle
import com.funcgraph.app.plot2d.saveChart
import com.funcgraph.app.plot3d.Camera3D
import com.funcgraph.app.plot3d.Graph3DView
import com.funcgraph.app.ui.components.CuteLoader
import com.funcgraph.app.ui.components.ExpandableCard
import com.funcgraph.app.ui.components.GradientButton
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.LittleCube
import com.funcgraph.app.ui.components.PageTitle
import com.funcgraph.app.ui.components.PillButton
import com.funcgraph.app.ui.components.SymbolBar
import com.funcgraph.app.ui.components.rememberFormulaCopy
import com.funcgraph.app.ui.screens.settings.UiSettings
import com.funcgraph.app.ui.theme.CardShape
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.InputShape
import com.funcgraph.app.ui.theme.PillShape
import com.funcgraph.app.ui.theme.isGraphDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val graphSymbols = listOf("x", "y", "z", "²", "³", "√", "π", "^", "(", ")", "sin", "cos", "=", ";")

@Composable
fun GraphScreen(
    model: GraphViewModel, settings: UiSettings, wide: Boolean, expanded: Boolean, active: Boolean,
    fullscreen: Boolean, onFullscreen: (Boolean) -> Unit, onCalculate: (String) -> Unit
) {
    val tablet = expanded || LocalConfiguration.current.smallestScreenWidthDp >= 600
    val controls: @Composable () -> Unit = { GraphControls(model, settings, active, onCalculate) }
    when {
        fullscreen -> GraphPanel(model, settings, tablet, active, true, { onFullscreen(false) }, Modifier.fillMaxSize())
        wide -> Row(
            Modifier.fillMaxSize().imePadding().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val input = if (expanded) Modifier.width(360.dp) else Modifier.weight(0.95f)
            Column(input.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { controls() }
            GraphPanel(model, settings, tablet, active, false, { onFullscreen(true) }, Modifier.weight(1.2f).fillMaxSize())
        }
        else -> Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            controls()
            GraphPanel(model, settings, tablet, active, false, { onFullscreen(true) }, Modifier.fillMaxWidth().aspectRatio(1f / 0.9f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun GraphControls(model: GraphViewModel, settings: UiSettings, active: Boolean, onCalculate: (String) -> Unit) {
    val draft by model.draft.collectAsStateWithLifecycle()
    val copy = rememberFormulaCopy(settings.alwaysCodes)
    val focus = LocalFocusManager.current
    var examples by rememberSaveable { mutableStateOf(false) }
    val classification = draft.classification
    val calculation = classification?.let { it.formulas.isNotEmpty() && !it.canPlot } == true
    val label = when {
        classification?.is3D == true -> R.string.label_3d
        classification?.formulas?.any { it.kind == PlotKind.IMPLICIT_2D || it.kind == PlotKind.VERTICAL_2D } == true -> R.string.label_2d_curve
        classification?.canPlot == true -> R.string.label_2d_function
        else -> null
    }

    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        PageTitle(R.string.graph_title, Icons.Filled.AutoGraph, Modifier.weight(1f))
        IconButton(onClick = { focus.clearFocus(); examples = true }) {
            Icon(Icons.Filled.Lightbulb, stringResource(R.string.examples), tint = MaterialTheme.colorScheme.primary)
        }
    }
    GradientCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SymbolBar(graphSymbols, model::insert)
            OutlinedTextField(
                draft.field, model::edit, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.formula)) },
                placeholder = { Text(stringResource(R.string.graph_placeholder)) },
                minLines = 3, maxLines = 8, shape = InputShape, isError = draft.error != null,
                textStyle = MaterialTheme.typography.bodyLarge.merge(FormulaStyle)
            )
            if (label != null) key(label) {
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                val scale = if (settings.lowPerformance) 1f else animateFloatAsState(
                    if (shown) 1f else 0.72f, spring(dampingRatio = 0.48f), label = "识别标签"
                ).value
                Text(
                    stringResource(label),
                    Modifier.scale(scale).clip(PillShape).background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge
                )
            }
            val problem = draft.error
            if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (calculation) {
                Text(stringResource(R.string.only_calculation), style = MaterialTheme.typography.bodyMedium)
                PillButton(stringResource(R.string.go_calculate), {
                    onCalculate(classification?.formulas?.firstOrNull()?.source ?: draft.field.text)
                })
            }
        }
    }
    GradientButton(
        onClick = { focus.clearFocus(); model.generate(settings.lowPerformance) },
        modifier = Modifier.fillMaxWidth(), enabled = classification?.canPlot == true, lowPerformance = settings.lowPerformance
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        Text(stringResource(R.string.generate), fontWeight = FontWeight.Bold)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(stringResource(R.string.copy_formula), { copy(draft.field.text) }, enabled = draft.field.text.isNotBlank())
        PillButton(stringResource(R.string.clear), { model.loadFormula("") }, enabled = draft.field.text.isNotEmpty())
    }
    ExpandableCard(R.string.help_title) {
        Text(stringResource(R.string.graph_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (examples && active) {
        ModalBottomSheet(onDismissRequest = { examples = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.examples), style = MaterialTheme.typography.titleLarge)
                for ((category, formulas) in exampleFormulas()) key(category) {
                    ExpandableCard(category) {
                        for (formula in formulas) key(formula) {
                            PillButton(formula, {
                                model.loadFormula(formula)
                                examples = false
                            })
                        }
                    }
                }
            }
        }
    }
}

private fun exampleFormulas() = listOf(
    R.string.example_linear to listOf("y=2x+1", "y=−x+3; x=2"),
    R.string.example_quadratic to listOf("x²−2x+1", "y=−x²+4"),
    R.string.example_trig to listOf("sin x; cos x", "tan(x)"),
    R.string.example_ellipse to listOf("x²+y²=4", "x²/9+y²/4=1"),
    R.string.example_surface to listOf("sin(x)cos(y)", "z=x²−y²", "z=√(25−x²−y²)"),
    R.string.example_sphere to listOf("x²+y²+z²=9", "x²+y²/2+z²/3=4")
)

@Composable
private fun GraphPanel(
    model: GraphViewModel, settings: UiSettings, tablet: Boolean, active: Boolean,
    fullscreen: Boolean, toggleFullscreen: () -> Unit, modifier: Modifier
) {
    val state by model.canvas.collectAsStateWithLifecycle()
    val draft by model.draft.collectAsStateWithLifecycle()
    val displayed = state.displayed
    val loading = state.generation
    val dirty = displayed != null && draft.field.text != displayed.source
    val chartStyle = rememberChartStyle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var measured by remember { mutableStateOf(IntSize.Zero) }
    var saving by remember { mutableStateOf(false) }
    val compactText = MaterialTheme.typography.bodySmall
    GradientCard(modifier) {
        Box(Modifier.fillMaxSize().clip(CardShape).onSizeChanged {
            measured = it
            if (active) model.resize(it.width, it.height, tablet)
        }) {
            LaunchedEffect(active, tablet, measured) {
                if (active) model.resize(measured.width, measured.height, tablet)
            }
            when (displayed) {
                is DisplayedGraph.TwoD -> key(displayed.source) {
                    Plot2D(
                        displayed.graph, state.viewport, chartStyle, model::transform, model::reset2D, Modifier.fillMaxSize()
                    )
                    if (displayed.graph.curves.all { it.segments.isEmpty() } && loading == null) {
                        GraphNotice(stringResource(R.string.no_visible_graph), Modifier.align(Alignment.Center))
                    }
                }
                is DisplayedGraph.ThreeD -> if (active) {
                    val camera by model.camera.collectAsStateWithLifecycle()
                    val autoRotate by model.autoRotate.collectAsStateWithLifecycle()
                    val mesh = displayed.graph.mesh
                    Graph3DView(mesh, isGraphDark, camera, autoRotate, model::setCamera, Modifier.fillMaxSize())
                    if (mesh.triangleVertices + mesh.lineVertices == 0 && loading == null) {
                        GraphNotice(stringResource(R.string.no_visible_graph), Modifier.align(Alignment.Center))
                    }
                    Text(
                        displayed.graph.labels.joinToString(" · "),
                        Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = if (dirty) 40.dp else 8.dp, end = 106.dp)
                            .clip(PillShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 2, overflow = TextOverflow.Ellipsis, style = compactText.merge(FormulaStyle)
                    )
                    Column(Modifier.align(Alignment.BottomEnd).padding(8.dp), horizontalAlignment = Alignment.End) {
                        if (displayed.limited) GraphNotice(stringResource(R.string.limited_3d))
                        Row(
                            Modifier.clip(PillShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(stringResource(R.string.auto_rotate), style = compactText)
                            Switch(autoRotate, onCheckedChange = model::setAutoRotate)
                        }
                    }
                }
                null -> if (loading == null) Column(
                    Modifier.align(Alignment.Center).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LittleCube()
                    Text(
                        stringResource(R.string.empty_graph), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val issue = state.error
            if (issue != null) GraphNotice(
                stringResource(issue), Modifier.align(Alignment.BottomCenter).padding(12.dp),
                MaterialTheme.colorScheme.error
            )
            if (dirty) Text(
                stringResource(R.string.dirty_graph),
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f))
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer, textAlign = TextAlign.Center, style = compactText
            )
            if (displayed != null || fullscreen) {
                Row(
                    Modifier.align(Alignment.TopEnd).padding(top = if (dirty) 35.dp else 5.dp, end = 5.dp)
                        .clip(PillShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (displayed is DisplayedGraph.TwoD) {
                        IconButton(onClick = model::reset2D) {
                            Icon(Icons.Filled.RestartAlt, stringResource(R.string.reset_view))
                        }
                        if (Build.VERSION.SDK_INT >= 29) IconButton(
                            enabled = !saving && measured.width > 0,
                            onClick = {
                                saving = true
                                scope.launch {
                                    try {
                                        val ok = saveChart(context.applicationContext, displayed.graph, state.viewport, chartStyle, measured.width, measured.height)
                                        Toast.makeText(context, if (ok) R.string.save_ok else R.string.save_failed, Toast.LENGTH_SHORT).show()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        Toast.makeText(context, R.string.save_failed, Toast.LENGTH_SHORT).show()
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        ) { Icon(Icons.Filled.SaveAlt, stringResource(R.string.save_picture)) }
                    }
                    if (displayed is DisplayedGraph.ThreeD) IconButton(onClick = { model.setCamera(Camera3D()) }) {
                        Icon(Icons.Filled.RestartAlt, stringResource(R.string.reset_view))
                    }
                    IconButton(onClick = toggleFullscreen) {
                        Icon(
                            if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            stringResource(if (fullscreen) R.string.exit_full_screen else R.string.full_screen)
                        )
                    }
                }
            }
            if (loading != null) {
                if (loading.is3D) Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    CuteLoader(loading.progress, settings.lowPerformance, Modifier.fillMaxWidth(0.8f))
                } else LinearProgressIndicator(Modifier.align(Alignment.BottomCenter).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun GraphNotice(
    text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text, modifier.padding(8.dp).clip(InputShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        color = color, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
    )
}
