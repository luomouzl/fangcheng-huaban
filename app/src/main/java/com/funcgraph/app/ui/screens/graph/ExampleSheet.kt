package com.funcgraph.app.ui.screens.graph

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.examples.Example
import com.funcgraph.app.examples.ExampleLibrary
import com.funcgraph.app.math.Parameters
import com.funcgraph.app.ui.theme.CardShape
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.InputShape
import com.funcgraph.app.ui.theme.PillShape
import com.funcgraph.app.ui.theme.curveColors

/** 分类配色：同一类的卡片左上角圆点同色，方便一眼区分。 */
@Composable
private fun categoryColor(category: String): Color {
    val colors = curveColors
    return colors[ExampleLibrary.categories.indexOf(category).coerceAtLeast(0) % colors.size]
}

private val parameterLetters = Regex("(?<![a-zA-Z])[${Parameters.names.joinToString("")}](?![a-zA-Z])")

/**
 * 示例库（几乎全屏的底部面板）：
 * 搜索框（标题 / 关键词 / 公式都能搜）+ 分类标签 + 卡片网格；「全部」且未搜索时按分类分段显示。
 * 点卡片只填入公式并关闭面板，不自动生成。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExampleSheet(onPick: (Example) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val results = remember(query, category) { ExampleLibrary.search(query, category) }
    val grouped = query.isBlank() && category == null
    val grid = rememberLazyGridState()
    LaunchedEffect(query, category) { grid.scrollToItem(0) }
    val scheme = MaterialTheme.colorScheme
    // 折叠了哪些分类：存在本地，下次打开（重启 App 也一样）保持原样
    val prefs = LocalContext.current.getSharedPreferences("examples", Context.MODE_PRIVATE)
    var collapsed by remember { mutableStateOf(prefs.getStringSet(KEY_COLLAPSED, emptySet())!!.toSet()) }
    fun saveCollapsed(value: Set<String>) {
        collapsed = value
        prefs.edit().putStringSet(KEY_COLLAPSED, value).apply()
    }
    val allCollapsed = collapsed.containsAll(ExampleLibrary.categories)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.examples), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (grouped) {
                    TextButton(onClick = {
                        saveCollapsed(if (allCollapsed) emptySet() else ExampleLibrary.categories.toSet())
                    }) {
                        Text(stringResource(if (allCollapsed) R.string.examples_expand_all else R.string.examples_collapse_all))
                    }
                }
                Text(
                    stringResource(R.string.examples_count, results.size),
                    color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge
                )
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(40) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.examples_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, stringResource(R.string.clear)) } }
                } else null,
                singleLine = true, shape = InputShape
            )
            // 分类标签：横向滑动
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item("all") {
                    CategoryChip(stringResource(R.string.examples_all), category == null, scheme.primary) { category = null }
                }
                items(ExampleLibrary.categories, key = { it }) { name ->
                    CategoryChip(name, category == name, categoryColor(name)) {
                        category = if (category == name) null else name
                    }
                }
            }
            if (results.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.examples_empty), color = scheme.onSurfaceVariant)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                state = grid,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (grouped) {
                    for (name in ExampleLibrary.categories) {
                        val section = results.filter { it.category == name }
                        val open = name !in collapsed
                        item(key = "header_$name", span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(name, section.size, open) {
                                saveCollapsed(if (open) collapsed + name else collapsed - name)
                            }
                        }
                        if (open) {
                            items(section, key = { "${it.category}|${it.title}" }) { example ->
                                ExampleCard(example) { onPick(example) }
                            }
                        }
                    }
                } else {
                    items(results, key = { "${it.category}|${it.title}" }) { example ->
                        ExampleCard(example) { onPick(example) }
                    }
                }
            }
        }
    }
}

private const val KEY_COLLAPSED = "collapsed_categories"

/** 分类标题：整行可点，右侧箭头表示展开 / 收起，收起时显示该类有几个示例。 */
@Composable
private fun SectionHeader(name: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = categoryColor(name)
    val turn by animateFloatAsState(if (open) 0f else -90f, label = "chevron")
    Row(
        Modifier.fillMaxWidth().clip(PillShape)
            .background(if (open) Color.Transparent else color.copy(alpha = 0.10f))
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.examples_section_count, count),
            color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium
        )
        Icon(
            Icons.Filled.ExpandMore,
            stringResource(if (open) R.string.examples_collapse else R.string.examples_expand),
            Modifier.size(22.dp).rotate(turn), tint = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.heightIn(min = 38.dp).clip(PillShape)
            .background(if (selected) color.copy(alpha = 0.2f) else scheme.surfaceVariant)
            .then(if (selected) Modifier.border(1.5.dp, color, PillShape) else Modifier)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            text, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ExampleCard(example: Example, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = categoryColor(example.category)
    val is3D = example.category == ExampleLibrary.SURFACE || example.category == ExampleLibrary.SOLID
    val sliders = parameterLetters.containsMatchIn(example.formula.replace(Regex("sin|cos|tan|abs|sign|floor|log|ln|sqrt|cbrt|max|min|exp"), ""))
    Column(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(CardShape)
            .background(scheme.surface)
            .border(1.dp, color.copy(alpha = 0.35f), CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(
                example.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            example.formula, style = MaterialTheme.typography.bodyLarge.merge(FormulaStyle),
            color = scheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Badge(if (is3D) "3D" else "2D", color)
            if (sliders) Badge(stringResource(R.string.examples_badge_sliders), scheme.tertiary)
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text,
        Modifier.clip(PillShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall
    )
}
