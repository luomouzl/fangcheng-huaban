package com.funcgraph.app

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.funcgraph.app.ui.screens.calc.CalcScreen
import com.funcgraph.app.ui.screens.calc.CalcViewModel
import com.funcgraph.app.ui.screens.convert.ConvertScreen
import com.funcgraph.app.ui.screens.graph.GraphScreen
import com.funcgraph.app.ui.screens.graph.GraphViewModel
import com.funcgraph.app.ui.screens.settings.SettingsScreen
import com.funcgraph.app.ui.screens.settings.SettingsViewModel
import com.funcgraph.app.ui.theme.FuncGraphTheme
import com.funcgraph.app.ui.theme.isGraphDark

private enum class Page(val label: Int, val icon: ImageVector) {
    GRAPH(R.string.graph_tab, Icons.Filled.ShowChart),
    CALC(R.string.calc_tab, Icons.Filled.Calculate),
    CONVERT(R.string.convert_tab, Icons.Filled.Translate),
    SETTINGS(R.string.settings_tab, Icons.Filled.Settings)
}

@Composable
fun FuncGraphApp(activity: ComponentActivity, widthClass: WindowWidthSizeClass) {
    val model: SettingsViewModel = viewModel(viewModelStoreOwner = activity)
    val graph: GraphViewModel = viewModel(viewModelStoreOwner = activity)
    val calc: CalcViewModel = viewModel(viewModelStoreOwner = activity)
    val settings by model.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(Page.GRAPH.name) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val page = Page.valueOf(selected)
    val wide = widthClass != WindowWidthSizeClass.Compact
    val expanded = widthClass == WindowWidthSizeClass.Expanded
    val saveable = rememberSaveableStateHolder()

    fun navigate(destination: Page) {
        if (page == destination) return
        if (page == Page.GRAPH) {
            graph.stopWork()
            fullscreen = false
        }
        selected = destination.name
    }
    fun toGraph(source: String) {
        graph.loadFormula(source)
        navigate(Page.GRAPH)
    }
    fun toCalc(source: String) {
        calc.loadFormula(source)
        navigate(Page.CALC)
    }

    var keypadOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = fullscreen || page != Page.GRAPH) {
        if (fullscreen) fullscreen = false else navigate(Page.GRAPH)
    }
    DisposableEffect(activity, graph, page) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) graph.stopWork()
            if (event == Lifecycle.Event.ON_START && page == Page.GRAPH) graph.resumeSampling()
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    FuncGraphTheme(settings.theme) {
        val dark = isGraphDark
        SideEffect {
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        val scheme = MaterialTheme.colorScheme
        val hazePurple = scheme.primary.copy(alpha = if (dark) 0.14f else 0.11f)
        val hazePink = scheme.tertiary.copy(alpha = if (dark) 0.09f else 0.11f)
        val chrome = !fullscreen || page != Page.GRAPH
        // 作图页数学键盘打开时收起底部导航，把空间留给输入区（和系统键盘的行为一致）
        val bottomBar = !(keypadOpen && page == Page.GRAPH)
        val content: @Composable (Page) -> Unit = { destination ->
            saveable.SaveableStateProvider(destination.name) {
                when (destination) {
                    Page.GRAPH -> GraphScreen(
                        graph, settings, wide, expanded, destination == page, fullscreen && destination == page,
                        { fullscreen = it }, ::toCalc, { keypadOpen = it }
                    )
                    Page.CALC -> CalcScreen(calc, settings, expanded, model::setDegrees, ::toGraph) { navigate(Page.CONVERT) }
                    Page.CONVERT -> ConvertScreen(settings, ::toCalc, ::toGraph)
                    Page.SETTINGS -> SettingsScreen(settings, model)
                }
            }
        }
        val screen: @Composable (Modifier) -> Unit = { modifier ->
            if (settings.lowPerformance) {
                Box(modifier) { content(page) }
            } else {
                AnimatedContent(
                    targetState = page, modifier = modifier, label = "页面切换",
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 42 }) togetherWith fadeOut(tween(150))
                    }
                ) { destination -> content(destination) }
            }
        }
        Box(
            Modifier.fillMaxSize().background(scheme.background).drawBehind {
                val radius = size.maxDimension * 0.72f
                if (radius > 0f) {
                    drawRect(Brush.radialGradient(listOf(hazePurple, Color.Transparent), Offset(size.width, 0f), radius))
                    drawRect(Brush.radialGradient(listOf(hazePink, Color.Transparent), Offset(0f, size.height), radius))
                }
            }.safeDrawingPadding()
        ) {
            if (wide && chrome) {
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = scheme.surface.copy(alpha = 0.82f),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        for (item in Page.entries) {
                            NavigationRailItem(
                                selected = item == page, onClick = { navigate(item) },
                                icon = { PageIcon(item, item == page, settings.lowPerformance) },
                                label = { NavigationLabel(item) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = scheme.primaryContainer, selectedIconColor = scheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    screen(Modifier.weight(1f).fillMaxHeight())
                }
            } else if (chrome) {
                Column(Modifier.fillMaxSize()) {
                    screen(Modifier.weight(1f))
                    if (bottomBar) NavigationBar(
                        containerColor = scheme.surface.copy(alpha = 0.82f), tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        for (item in Page.entries) {
                            NavigationBarItem(
                                selected = item == page, onClick = { navigate(item) },
                                icon = { PageIcon(item, item == page, settings.lowPerformance) },
                                label = { NavigationLabel(item) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = scheme.primaryContainer, selectedIconColor = scheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            } else screen(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun NavigationLabel(page: Page) {
    Text(stringResource(page.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun PageIcon(page: Page, selected: Boolean, lowPerformance: Boolean) {
    val offset = if (lowPerformance) 0f else animateFloatAsState(
        if (selected) -2f else 0f, spring(dampingRatio = 0.42f), label = "导航图标"
    ).value
    Icon(page.icon, contentDescription = null, modifier = Modifier.graphicsLayer { translationY = offset.dp.toPx() })
}
