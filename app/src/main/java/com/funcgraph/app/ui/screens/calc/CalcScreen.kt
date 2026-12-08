package com.funcgraph.app.ui.screens.calc

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.funcgraph.app.R
import com.funcgraph.app.math.AngleMode
import com.funcgraph.app.math.Parser
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.MathKeyboard
import com.funcgraph.app.ui.components.NoSoftKeyboard
import com.funcgraph.app.ui.components.PageTitle
import com.funcgraph.app.ui.components.PillButton
import com.funcgraph.app.ui.components.rememberFormulaCopy
import com.funcgraph.app.ui.screens.settings.UiSettings
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.InputShape

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalcScreen(
    model: CalcViewModel, settings: UiSettings, expanded: Boolean,
    onDegrees: (Boolean) -> Unit, onGraph: (String) -> Unit, onConvert: () -> Unit
) {
    val state by model.state.collectAsStateWithLifecycle()
    val source = state.input.text
    val preview = remember(source, settings.angleMode) { CalcViewModel.calculate(source, settings.angleMode) }
    val hasX = remember(source) {
        runCatching { 0 in Parser.parse(source).variables() }.getOrDefault(false)
    }
    var scientific by rememberSaveable { mutableStateOf(false) }
    val copy = rememberFormulaCopy(settings.alwaysCodes)
    val pressed: (String) -> Unit = { symbol ->
        when (symbol) {
            "=" -> model.confirm(settings.angleMode)
            "ANGLE" -> onDegrees(settings.angleMode != AngleMode.DEG)
            else -> model.key(symbol)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("title") {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PageTitle(R.string.calc_title, Icons.Filled.Calculate, Modifier.weight(1f))
                PillButton(stringResource(R.string.convert_tab), onConvert)
            }
        }
        item("display") {
            GradientCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    // 计算器有自己的按键，点算式框只移动光标，不弹系统键盘
                    NoSoftKeyboard(disable = true) {
                        OutlinedTextField(
                            value = state.input, onValueChange = model::edit, modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.calc_expression)) }, singleLine = true,
                            shape = InputShape, textStyle = MaterialTheme.typography.titleMedium.merge(FormulaStyle)
                        )
                    }
                    val result = preview.result
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AutoFitResult(result ?: "0", expanded, result == null, Modifier.weight(1f).then(
                            if (result == null) Modifier else Modifier.clickable { copy(result) }
                        ))
                        // 点一下删一个字，长按清空
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).combinedClickable(
                                enabled = source.isNotEmpty(), role = Role.Button,
                                onLongClick = { model.key("C") }, onClick = { model.key("⌫") }
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.key_delete),
                                tint = if (source.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                        IconButton(onClick = { if (result != null) copy(result) }, enabled = result != null) {
                            Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy_result))
                        }
                    }
                    val issue = preview.error ?: preview.errorResource?.let { stringResource(it) }
                    if (state.confirmed && issue != null) {
                        Text(issue, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (hasX) PillButton(stringResource(R.string.calc_to_graph), { onGraph(source) })
                }
            }
        }
        item("keyboard") {
            GradientCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (expanded) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MathKeyboard(false, settings.angleMode, settings.lowPerformance, pressed, Modifier.weight(1f))
                            MathKeyboard(true, settings.angleMode, settings.lowPerformance, pressed, Modifier.weight(1f), paired = true)
                        }
                    } else {
                        PillButton(stringResource(if (scientific) R.string.calc_basic else R.string.calc_scientific), {
                            scientific = !scientific
                        })
                        MathKeyboard(scientific, settings.angleMode, settings.lowPerformance, pressed)
                    }
                }
            }
        }
        item("history") { Text(stringResource(R.string.history), style = MaterialTheme.typography.titleMedium) }
        if (state.history.isEmpty()) {
            item("history_empty") { Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(state.history, key = { it.id }) { entry ->
            GradientCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable {
                        model.loadFormula(entry.expression)
                        onDegrees(entry.mode == AngleMode.DEG)
                    }.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(entry.expression, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, style = FormulaStyle)
                    Text("= ${entry.result}", fontWeight = FontWeight.SemiBold, style = FormulaStyle)
                }
            }
        }
    }
}

@Composable
private fun AutoFitResult(value: String, expanded: Boolean, placeholder: Boolean, modifier: Modifier) {
    val size = if (expanded) 56f else 44f
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.headlineSmall.merge(FormulaStyle)
        .copy(fontSize = size.sp, lineHeight = (size * 1.16f).sp)
    BoxWithConstraints(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
        val measured = measurer.measure(AnnotatedString(value), style, maxLines = 1).size.width
        val ratio = (with(LocalDensity.current) { maxWidth.toPx() } / measured.coerceAtLeast(1)).coerceIn(0.3f, 1f)
        Text(
            value, style = style.copy(fontSize = (size * ratio).sp, lineHeight = (size * 1.16f * ratio).sp),
            maxLines = 1, softWrap = false,
            color = if (placeholder) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface
        )
    }
}
