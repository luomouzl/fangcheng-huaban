package com.funcgraph.app.ui.screens.convert

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.funcgraph.app.R
import com.funcgraph.app.math.ChineseConverter
import com.funcgraph.app.math.Classifier
import com.funcgraph.app.math.FormulaException
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.ui.components.GradientButton
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.PageTitle
import com.funcgraph.app.ui.components.decodeFormulaField
import com.funcgraph.app.ui.components.insertFormulaText
import com.funcgraph.app.ui.components.rememberFormulaCopy
import com.funcgraph.app.ui.screens.calc.CalcViewModel
import com.funcgraph.app.ui.screens.settings.UiSettings
import com.funcgraph.app.ui.theme.CardShape
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.Grape
import com.funcgraph.app.ui.theme.InputShape
import com.funcgraph.app.ui.theme.PillShape
import com.funcgraph.app.ui.theme.Pink

/** 转换结果的分析：能不能作图、是不是算式（顺便算出来）、哪些字没认出来。 */
private data class ConvertAnalysis(
    val formula: String,
    val kind: Int? = null,
    val kindIcon: ImageVector? = null,
    val canPlot: Boolean = false,
    val value: String? = null,
    val unknown: String = "",
    val problem: String? = null
)

private val hanzi = Regex("[\\u4e00-\\u9fa5]")

private fun analyze(input: String, settings: UiSettings): ConvertAnalysis {
    val formula = ChineseConverter.convert(input)
    if (formula.isBlank()) return ConvertAnalysis(formula)
    val unknown = hanzi.findAll(formula).map { it.value }.distinct().take(8).joinToString("、")
    if (unknown.isNotEmpty()) return ConvertAnalysis(formula, unknown = unknown)
    return try {
        val classification = Classifier.classify(formula)
        when {
            classification.is3D -> ConvertAnalysis(formula, R.string.label_3d, Icons.Filled.ViewInAr, canPlot = true)
            classification.formulas.any { it.kind == PlotKind.IMPLICIT_2D || it.kind == PlotKind.VERTICAL_2D } ->
                ConvertAnalysis(formula, R.string.label_2d_curve, Icons.Filled.Gesture, canPlot = true)
            classification.canPlot -> ConvertAnalysis(formula, R.string.label_2d_function, Icons.Filled.AutoGraph, canPlot = true)
            else -> {
                // 纯算式：直接给出结果，学生不用再跳去计算器
                val result = CalcViewModel.calculate(formula, settings.angleMode).result
                ConvertAnalysis(formula, R.string.convert_kind_calc, Icons.Filled.Calculate, value = result)
            }
        }
    } catch (error: FormulaException) {
        ConvertAnalysis(formula, problem = error.message)
    }
}

/** 一键填入的例句，覆盖 DESIGN.md 第 10 节的典型说法。 */
private val examples = listOf(
    "x的平方加3x减2", "y等于x的立方减x", "二分之一加三分之一", "根号2乘3",
    "正弦三十度", "三的四次方", "x平方加y平方等于九", "负五的绝对值", "十二点五除以五", "派乘以半径的平方"
)

/** 关键词按用途分组，点一下插入到光标处。 */
private val keywordGroups = listOf(
    R.string.kw_group_ops to listOf("加", "减", "乘以", "除以", "等于", "负", "点"),
    R.string.kw_group_power to listOf("的平方", "的立方", "的四次方", "根号", "立方根", "分之", "百分之"),
    R.string.kw_group_func to listOf("正弦", "余弦", "正切", "对数", "自然对数", "的绝对值", "的倒数"),
    R.string.kw_group_symbol to listOf("左括号", "右括号", "圆周率", "度", "大于", "小于", "大于等于", "小于等于", "不等于")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvertScreen(settings: UiSettings, onCalculate: (String) -> Unit, onGraph: (String) -> Unit) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    // 文本转换很轻，可以实时；不涉及作图
    val analysis = remember(input.text, settings.angleMode) { analyze(input.text, settings) }
    val formula = analysis.formula
    val copy = rememberFormulaCopy(settings.alwaysCodes)
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val insert: (String) -> Unit = { text -> if (input.text.length + text.length <= 2_000) input = insertFormulaText(input, text) }

    val resultCard: @Composable () -> Unit = { ResultCard(analysis, copy, onCalculate, onGraph, settings.lowPerformance) }
    val inputCard: @Composable () -> Unit = {
        GradientCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.text.length <= 2_000) input = decodeFormulaField(it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.convert_input)) },
                    placeholder = { Text(stringResource(R.string.convert_placeholder)) },
                    trailingIcon = if (input.text.isNotEmpty()) {
                        { IconButton(onClick = { input = TextFieldValue() }) { Icon(Icons.Filled.Close, stringResource(R.string.clear)) } }
                    } else null,
                    minLines = 2, maxLines = 6, shape = InputShape,
                    textStyle = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.convert_voice_tip), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    val examplesBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(R.string.convert_examples)
            // 例句一行横滑，省空间
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (example in examples) key(example) {
                    Text(
                        example,
                        Modifier.clip(PillShape).border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), PillShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .clickable(role = Role.Button) { input = TextFieldValue(example, TextRange(example.length)) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
    val keywordsBlock: @Composable () -> Unit = {
        GradientCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle(R.string.keywords)
                for ((title, words) in keywordGroups) key(title) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            stringResource(title), Modifier.width(56.dp).padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium
                        )
                        FlowRow(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (word in words) key(word) {
                                Text(
                                    word,
                                    Modifier.heightIn(min = 36.dp).clip(PillShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(role = Role.Button) { insert(word) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (wide) {
        // 平板 / 横屏：左边输入和关键词，右边结果
        Row(Modifier.fillMaxSize().imePadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PageTitle(R.string.convert_title, Icons.Filled.Translate)
                inputCard()
                examplesBlock()
                keywordsBlock()
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 64.dp)) { resultCard() }
        }
    } else {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PageTitle(R.string.convert_title, Icons.Filled.Translate)
            // 结果放在输入框上面：弹出输入法时也能一直看到转换结果
            resultCard()
            inputCard()
            examplesBlock()
            keywordsBlock()
        }
    }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultCard(
    analysis: ConvertAnalysis, copy: (String) -> Unit,
    onCalculate: (String) -> Unit, onGraph: (String) -> Unit, lowPerformance: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val formula = analysis.formula
    val empty = formula.isBlank()
    // 渐变描边的「结果」卡片，是这一页的视觉焦点
    Box(
        Modifier.fillMaxWidth().clip(CardShape)
            .background(Brush.linearGradient(listOf(Grape.copy(alpha = 0.55f), Pink.copy(alpha = 0.55f))))
            .padding(1.5.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().clip(CardShape).background(scheme.surface).padding(18.dp)
                .then(if (lowPerformance) Modifier else Modifier.animateContentSize()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.convert_result), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Text(
                if (empty) stringResource(R.string.convert_empty) else formula,
                style = if (empty) MaterialTheme.typography.bodyLarge
                else MaterialTheme.typography.headlineSmall.merge(FormulaStyle).copy(fontSize = 30.sp, lineHeight = 38.sp),
                fontWeight = if (empty) FontWeight.Normal else FontWeight.SemiBold,
                color = if (empty) scheme.onSurfaceVariant else scheme.onSurface
            )
            AnimatedVisibility(visible = !empty) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (analysis.kind != null && analysis.kindIcon != null) {
                            InfoChip(analysis.kindIcon, stringResource(analysis.kind), scheme.primaryContainer, scheme.onPrimaryContainer)
                        }
                        if (analysis.value != null) {
                            Text(
                                "= ${analysis.value}",
                                Modifier.clip(PillShape).background(scheme.secondaryContainer).padding(horizontal = 12.dp, vertical = 5.dp),
                                color = scheme.onSecondaryContainer, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium.merge(FormulaStyle)
                            )
                        }
                    }
                    if (analysis.unknown.isNotEmpty()) {
                        InfoChip(Icons.Filled.Info, stringResource(R.string.convert_unknown, analysis.unknown), scheme.tertiaryContainer, scheme.onTertiaryContainer)
                    }
                    if (analysis.problem != null) {
                        Text(analysis.problem, color = scheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ActionChip(Icons.Filled.ContentCopy, stringResource(R.string.copy), Modifier.weight(1f)) { copy(formula) }
                        ActionChip(Icons.Filled.Calculate, stringResource(R.string.send_calc_short), Modifier.weight(1f)) { onCalculate(formula) }
                        GradientButton(
                            onClick = { onGraph(formula) }, modifier = Modifier.weight(1.2f).height(44.dp),
                            enabled = analysis.canPlot, lowPerformance = lowPerformance
                        ) {
                            Icon(Icons.Filled.AutoGraph, null, Modifier.size(18.dp))
                            Text(stringResource(R.string.send_graph_short), fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String, background: androidx.compose.ui.graphics.Color, foreground: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.clip(PillShape).background(background).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = foreground)
        Text(text, color = foreground, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ActionChip(icon: ImageVector, text: String, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.height(44.dp).clip(PillShape).border(BorderStroke(1.dp, scheme.primary.copy(alpha = 0.3f)), PillShape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = scheme.primary)
        Text(text, color = scheme.primary, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 14.sp)
    }
}
