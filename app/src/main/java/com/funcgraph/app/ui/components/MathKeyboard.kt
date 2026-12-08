package com.funcgraph.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.math.AngleMode
import com.funcgraph.app.ui.theme.ButtonShape
import com.funcgraph.app.ui.theme.FormulaStyle

private val basicKeys = listOf(
    listOf("C", "( )", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("±", "0", ".", "=")
)
private val scientificKeys = listOf(
    listOf("sin", "cos", "tan", "√"),
    listOf("ln", "log", "x²", "xʸ"),
    listOf("π", "e", "!", "1/x"),
    listOf("ANGLE", "x", "⌫", "=")
)
// 平板上科学键盘和基础键盘并排显示时，= 已在基础键盘里，不再重复
private val pairedScientificKeys = scientificKeys.dropLast(1) + listOf(listOf("ANGLE", "x", "∛", "⌫"))

@Composable
fun MathKeyboard(
    scientific: Boolean, mode: AngleMode, lowPerformance: Boolean, onKey: (String) -> Unit,
    modifier: Modifier = Modifier, paired: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((row, symbols) in (if (scientific) (if (paired) pairedScientificKeys else scientificKeys) else basicKeys).withIndex()) {
            key(row) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (symbol in symbols) key(symbol) {
                        // 长按 ⌫ 等于按 C：一键清空
                        MathKey(symbol, mode, lowPerformance, Modifier.weight(1f), onLongClick = if (symbol == "⌫") {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onKey("C")
                            }
                        } else null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onKey(symbol)
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun MathKey(
    symbol: String, mode: AngleMode, lowPerformance: Boolean, modifier: Modifier,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit
) {
    val label = if (symbol == "ANGLE") mode.name else symbol
    val description = when (symbol) {
        "C" -> stringResource(R.string.key_clear)
        "⌫" -> stringResource(R.string.key_delete)
        "±" -> stringResource(R.string.key_sign)
        "=" -> stringResource(R.string.key_equals)
        "ANGLE" -> stringResource(if (mode == AngleMode.DEG) R.string.key_degrees else R.string.key_radians)
        else -> label
    }
    val access = if (description == label) modifier else modifier.semantics { contentDescription = description }
    val style = MaterialTheme.typography.titleMedium.merge(FormulaStyle)
    if (symbol == "=") {
        GradientButton(onClick, access, lowPerformance = lowPerformance, shape = ButtonShape) {
            Text(label, fontWeight = FontWeight.Bold, style = style)
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = if (lowPerformance) 1f else animateFloatAsState(
        if (pressed) 0.95f else 1f, spring(dampingRatio = 0.65f), label = "key"
    ).value
    val scheme = MaterialTheme.colorScheme
    val accent = symbol !in listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", ".")
    val background = when {
        symbol == "C" -> scheme.tertiaryContainer
        accent -> scheme.secondaryContainer
        else -> scheme.surfaceVariant
    }
    val foreground = when {
        symbol == "C" -> scheme.onTertiaryContainer
        accent -> scheme.onSecondaryContainer
        else -> scheme.onSurface
    }
    Box(
        access.heightIn(min = 48.dp).scale(scale).clip(ButtonShape).background(background)
            .combinedClickable(
                interactionSource = interaction, indication = null, role = Role.Button,
                onLongClick = onLongClick, onClick = onClick
            )
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = foreground, style = style, maxLines = 1) }
}
