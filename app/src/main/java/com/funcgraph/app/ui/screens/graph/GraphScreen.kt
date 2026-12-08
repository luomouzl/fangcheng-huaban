package com.funcgraph.app.ui.screens.graph

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.funcgraph.app.R
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.math.Pretty
import com.funcgraph.app.plot2d.KeyPoint
import com.funcgraph.app.plot2d.Plot2D
import com.funcgraph.app.plot2d.keyPointNames
import com.funcgraph.app.plot2d.rememberChartStyle
import com.funcgraph.app.plot2d.saveChart
import com.funcgraph.app.plot3d.Camera3D
import com.funcgraph.app.plot3d.Graph3DView
import com.funcgraph.app.ui.components.CuteLoader
import com.funcgraph.app.ui.components.ExpandableCard
import com.funcgraph.app.ui.components.FormulaKeypad
import com.funcgraph.app.ui.components.GradientButton
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.LittleCube
import com.funcgraph.app.ui.components.NoSoftKeyboard
import com.funcgraph.app.ui.components.PillButton
import com.funcgraph.app.ui.components.applyPadKey
import com.funcgraph.app.ui.components.rememberFormulaCopy
import com.funcgraph.app.ui.screens.settings.UiSettings
import com.funcgraph.app.ui.theme.CardShape
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.InputShape
import com.funcgraph.app.ui.theme.PillShape
import com.funcgraph.app.ui.theme.curveColors
import com.funcgraph.app.ui.theme.isGraphDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 作图页（参考 Desmos / GeoGebra 的交互）：
 * - 手机：画布固定在上方，下面是输入区，数学键盘贴底，边输入边能看到图；
 * - 平板：左侧输入面板 + 键盘，右侧大画布。
 * 图形仍然只在点「生成」后计算；参数滑块对 2D 实时生效（很便宜），3D 松手后再生成。
 */
@Composable
fun GraphScreen(
    model: GraphViewModel, settings: UiSettings, wide: Boolean, expanded: Boolean, active: Boolean,
    fullscreen: Boolean, onFullscreen: (Boolean) -> Unit, onCalculate: (String) -> Unit,
    onKeypad: (Boolean) -> Unit = {}
) {
    val tablet = expanded || LocalConfiguration.current.smallestScreenWidthDp >= 600
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var systemKeyboard by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<KeyPoint?>(null) }
    val params by model.params.collectAsStateWithLifecycle()
    val canvasState by model.canvas.collectAsStateWithLifecycle()
    val keypadVisible = focused && !systemKeyboard && active && !fullscreen
    LaunchedEffect(params, canvasState.displayed?.source) { selected = null }
    LaunchedEffect(systemKeyboard) {
        // 切换键盘类型后重新获取焦点，让新的输入方式生效
        if (systemKeyboard) {
            delay(80)
            runCatching { requester.requestFocus() }
            keyboard?.show()
        }
    }
    BackHandler(enabled = keypadVisible) { focus.clearFocus() }
    LaunchedEffect(keypadVisible) { onKeypad(keypadVisible) }

    val generate = {
        focus.clearFocus()
        selected = null
        model.generate(settings.lowPerformance)
    }
    val controls: @Composable () -> Unit = {
        GraphControls(
            model, settings, active, systemKeyboard, requester,
            onFocus = { focused = it },
            onUseMathPad = {
                systemKeyboard = false
                focus.clearFocus()
            },
            onGenerate = generate, onCalculate = onCalculate,
            selected = selected, onSelect = { selected = it }
        )
    }
    val keypad: @Composable (Modifier) -> Unit = { modifier ->
        FormulaKeypad(
            onKey = { key -> if (key.action == "generate") generate() else model.applyKey(key) },
            onSystemKeyboard = {
                focus.clearFocus()
                systemKeyboard = true
            },
            onHide = { focus.clearFocus() },
            lowPerformance = settings.lowPerformance,
            modifier = modifier,
            // 横屏手机高度很小，按键调矮，给输入框留出位置
            keyHeight = if (LocalConfiguration.current.screenHeightDp < 520) 34.dp else 44.dp
        )
    }
    val panel: @Composable (Boolean, Modifier) -> Unit = { full, modifier ->
        GraphPanel(
            model, settings, tablet, active, full, { onFullscreen(!full) }, modifier,
            selected, { selected = it }
        )
    }
    when {
        fullscreen -> panel(true, Modifier.fillMaxSize())
        wide -> Row(
            Modifier.fillMaxSize().imePadding().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val input = if (expanded) Modifier.width(380.dp) else Modifier.weight(0.95f)
            Column(input.fillMaxSize().clip(CardShape)) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GraphHeader(model)
                    controls()
                }
                if (keypadVisible) keypad(Modifier.fillMaxWidth().clip(CardShape))
            }
            panel(false, Modifier.weight(1.2f).fillMaxSize())
        }
        else -> BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            // 手机：键盘打开时画布变矮一点，给输入区留空间
            val canvasHeight = if (keypadVisible) maxHeight * 0.34f else maxHeight * 0.46f
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) { GraphHeader(model) }
                panel(
                    false,
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth().height(canvasHeight)
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { controls() }
                if (keypadVisible) keypad(Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GraphHeader(model: GraphViewModel) {
    var examples by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(InputShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.AutoGraph, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary) }
        Text(
            stringResource(R.string.graph_title), Modifier.weight(1f).padding(start = 10.dp),
            style = MaterialTheme.typography.titleLarge
        )
        Row(
            Modifier.clip(PillShape).background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { focus.clearFocus(); examples = true }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Filled.Lightbulb, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.examples), color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
    if (examples) {
        ModalBottomSheet(onDismissRequest = { examples = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.examples), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.graph_examples_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                for ((category, formulas) in exampleFormulas()) key(category) {
                    Text(stringResource(category), style = MaterialTheme.typography.titleMedium)
                    ExampleChips(formulas) {
                        model.loadFormula(it)
                        examples = false
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExampleChips(formulas: List<String>, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (formula in formulas) key(formula) {
            Text(
                formula,
                Modifier.clip(PillShape).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onPick(formula) }.padding(horizontal = 14.dp, vertical = 9.dp),
                style = MaterialTheme.typography.bodyLarge.merge(FormulaStyle)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GraphControls(
    model: GraphViewModel, settings: UiSettings, active: Boolean, systemKeyboard: Boolean,
    requester: FocusRequester, onFocus: (Boolean) -> Unit, onUseMathPad: () -> Unit,
    onGenerate: () -> Unit, onCalculate: (String) -> Unit,
    selected: KeyPoint?, onSelect: (KeyPoint?) -> Unit
) {
    val draft by model.draft.collectAsStateWithLifecycle()
    val canvas by model.canvas.collectAsStateWithLifecycle()
    val params by model.params.collectAsStateWithLifecycle()
    val copy = rememberFormulaCopy(settings.alwaysCodes)
    val classification = draft.classification
    val calculation = classification?.let { it.formulas.isNotEmpty() && !it.canPlot } == true
    val label: Pair<Int, ImageVector>? = when {
        classification?.is3D == true -> R.string.label_3d to Icons.Filled.ViewInAr
        classification?.formulas?.any { it.kind == PlotKind.IMPLICIT_2D || it.kind == PlotKind.VERTICAL_2D } == true ->
            R.string.label_2d_curve to Icons.Filled.Gesture
        classification?.canPlot == true -> R.string.label_2d_function to Icons.Filled.AutoGraph
        else -> null
    }

    GradientCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NoSoftKeyboard(disable = !systemKeyboard) {
                OutlinedTextField(
                    draft.field, model::edit,
                    Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged { onFocus(it.isFocused) },
                    placeholder = { Text(stringResource(R.string.graph_placeholder)) },
                    minLines = 2, maxLines = 6, shape = InputShape, isError = draft.error != null,
                    textStyle = MaterialTheme.typography.titleMedium.merge(FormulaStyle)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (label != null) key(label.first) {
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    val scale = if (settings.lowPerformance) 1f else animateFloatAsState(
                        if (shown) 1f else 0.72f, spring(dampingRatio = 0.48f), label = "识别标签"
                    ).value
                    Row(
                        Modifier.scale(scale).clip(PillShape).background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(label.second, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(label.first), color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (systemKeyboard) {
                    IconButton(onClick = onUseMathPad) {
                        Icon(Icons.Filled.Calculate, stringResource(R.string.keypad_basic), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = { copy(draft.field.text) }, enabled = draft.field.text.isNotBlank()) {
                    Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy_formula))
                }
                IconButton(onClick = { model.loadFormula("") }, enabled = draft.field.text.isNotEmpty()) {
                    Icon(Icons.Filled.DeleteOutline, stringResource(R.string.clear))
                }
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
        onClick = onGenerate, modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled = classification?.canPlot == true, lowPerformance = settings.lowPerformance
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        Text(stringResource(R.string.generate), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }

    // 参数滑块：公式里出现 a b c k m n h 时出现
    val names = classification?.parameters.orEmpty()
    if (names.isNotEmpty()) {
        val is3D = canvas.displayed is DisplayedGraph.ThreeD
        GradientCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Tune, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.params_title), style = MaterialTheme.typography.titleMedium)
                    if (is3D) Text(
                        stringResource(R.string.params_3d_hint), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                for (name in names) key(name) {
                    val value = params[name] ?: 1f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$name = ${Pretty.coordinate(value.toDouble())}", Modifier.width(84.dp),
                            style = MaterialTheme.typography.titleMedium.merge(FormulaStyle),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = value,
                            onValueChange = { model.setParam(name, (it * 10).roundToInt() / 10f) },
                            onValueChangeFinished = { model.paramFinished(settings.lowPerformance) },
                            valueRange = -10f..10f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            )
                        )
                    }
                }
            }
        }
    }

    // 关键点列表：和画布上的圆点联动
    val twoD = canvas.displayed as? DisplayedGraph.TwoD
    if (twoD != null && canvas.generation == null) {
        val points = twoD.graph.keyPoints
        val names2 = keyPointNames()
        val colors = curveColors
        GradientCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.key_points), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (points.isEmpty()) R.string.key_points_empty else R.string.key_points_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                    )
                }
                if (points.isNotEmpty()) FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (point in points.take(30)) {
                        val color = colors[point.curve % colors.size]
                        val chosen = point == selected
                        Row(
                            Modifier.clip(PillShape)
                                .background(if (chosen) color.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelect(if (chosen) null else point) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                            Text(
                                "${names2[point.type] ?: ""} ${Pretty.point(point.x, point.y)}",
                                style = MaterialTheme.typography.bodyMedium.merge(FormulaStyle)
                            )
                        }
                    }
                }
            }
        }
    }

    ExpandableCard(R.string.help_title) {
        Text(stringResource(R.string.graph_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun exampleFormulas() = listOf(
    R.string.example_linear to listOf("y=kx+b", "y=2x+1; y=−x+4", "y=−x+3; x=2"),
    R.string.example_quadratic to listOf("y=x²−2x−3", "y=a(x−h)²+k", "y=−x²+4; y=x"),
    R.string.example_trig to listOf("y=sin x; y=cos x", "y=a·sin(b·x)", "y=tan x"),
    R.string.example_ellipse to listOf("x²+y²=4", "x²/9+y²/4=1", "(x−a)²+(y−b)²=4"),
    R.string.example_surface to listOf("sin(x)cos(y)", "z=x²−y²", "z=√(25−x²−y²)"),
    R.string.example_sphere to listOf("x²+y²+z²=9", "x²+y²/2+z²/3=4")
)

@Composable
private fun GraphPanel(
    model: GraphViewModel, settings: UiSettings, tablet: Boolean, active: Boolean,
    fullscreen: Boolean, toggleFullscreen: () -> Unit, modifier: Modifier,
    selected: KeyPoint? = null, onSelect: (KeyPoint?) -> Unit = {}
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
                        displayed.graph, state.viewport, chartStyle, model::transform, model::reset2D, Modifier.fillMaxSize(),
                        selected, onSelect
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
