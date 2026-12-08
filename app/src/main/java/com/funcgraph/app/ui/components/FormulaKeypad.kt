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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.funcgraph.app.R
import com.funcgraph.app.ui.theme.ButtonShape
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.Grape
import com.funcgraph.app.ui.theme.Pink
import com.funcgraph.app.ui.theme.PillShape

/** 键的种类决定配色：数字=浅紫灰，变量/参数=葡萄紫浅底，函数/符号=薄荷浅底，操作=蜜桃浅底。 */
enum class PadKind { DIGIT, VARIABLE, SYMBOL, ACTION, GENERATE }

/**
 * 一个键：label 是显示的文字，insert 是插入的文本，cursor 是插入后光标相对插入点的位置。
 * action 不为空时是功能键（删除、左右移动、生成）。
 */
data class PadKey(
    val label: String,
    val insert: String = label,
    val cursor: Int = insert.length,
    val kind: PadKind = PadKind.SYMBOL,
    val action: String? = null
)

private fun digit(d: String) = PadKey(d, kind = PadKind.DIGIT)
private fun variable(v: String) = PadKey(v, kind = PadKind.VARIABLE)
private fun function(name: String) = PadKey(name, "$name()", name.length + 1)
private val backspace = PadKey("⌫", kind = PadKind.ACTION, action = "delete")
private val left = PadKey("←", kind = PadKind.ACTION, action = "left")
private val right = PadKey("→", kind = PadKind.ACTION, action = "right")
private val generate = PadKey("生成", kind = PadKind.GENERATE, action = "generate")
// 长按功能：⌫ 清空整个公式，← / → 跳到开头 / 结尾
private val clearAll = PadKey("清空", kind = PadKind.ACTION, action = "clear")
private val home = PadKey("开头", kind = PadKind.ACTION, action = "home")
private val end = PadKey("结尾", kind = PadKind.ACTION, action = "end")

private val basicPad = listOf(
    listOf(variable("x"), variable("y"), PadKey("□²", "²"), PadKey("□ʸ", "^"), PadKey("√", "√()", 2), backspace),
    listOf(digit("7"), digit("8"), digit("9"), PadKey("("), PadKey(")"), PadKey("÷")),
    listOf(digit("4"), digit("5"), digit("6"), PadKey("="), variable("z"), PadKey("×")),
    listOf(digit("1"), digit("2"), digit("3"), PadKey("π"), PadKey(";"), PadKey("−")),
    listOf(digit("0"), digit("."), left, right, PadKey("+"), generate)
)
private val functionPad = listOf(
    listOf(function("sin"), function("cos"), function("tan"), function("ln"), function("log"), backspace),
    listOf(variable("a"), variable("b"), variable("c"), variable("k"), variable("m"), variable("n")),
    listOf(variable("h"), PadKey("|□|", "||", 1), PadKey("∛", "∛()", 2), PadKey("□³", "³"), PadKey("e"), PadKey(",")),
    listOf(function("asin"), function("acos"), function("atan"), PadKey("("), PadKey(")"), PadKey("=")),
    listOf(left, right, variable("x"), variable("y"), variable("z"), generate)
)

/** 把一个键作用到输入框上，返回新的输入框内容。生成键由调用方处理。 */
fun applyPadKey(field: TextFieldValue, key: PadKey): TextFieldValue {
    val start = field.selection.min
    val end = field.selection.max
    val text = field.text
    return when (key.action) {
        "delete" -> {
            if (start != end) TextFieldValue(text.removeRange(start, end), TextRange(start))
            else if (start == 0) field
            else {
                // 成对删除：光标在 () 或 || 中间时一起删
                val pair = start < text.length && ((text[start - 1] == '(' && text[start] == ')') || (text[start - 1] == '|' && text[start] == '|'))
                val to = if (pair) start + 1 else start
                TextFieldValue(text.removeRange(start - 1, to), TextRange(start - 1))
            }
        }
        "clear" -> TextFieldValue()
        "home" -> TextFieldValue(text, TextRange(0))
        "end" -> TextFieldValue(text, TextRange(text.length))
        "left" -> TextFieldValue(text, TextRange((start - 1).coerceAtLeast(0)))
        "right" -> TextFieldValue(text, TextRange((end + 1).coerceAtMost(text.length)))
        null -> {
            // 选中了一段再按函数键，就把选中部分包进括号里
            val selectedText = text.substring(start, end)
            val insert = if (selectedText.isNotEmpty() && key.insert.endsWith("()")) {
                key.insert.dropLast(1) + selectedText + ")"
            } else key.insert
            val cursor = if (selectedText.isNotEmpty() && key.insert.endsWith("()")) insert.length else key.cursor
            insertFormulaText(field, insert, cursor)
        }
        else -> field
    }
}

@Composable
fun FormulaKeypad(
    onKey: (PadKey) -> Unit,
    onSystemKeyboard: () -> Unit,
    onHide: () -> Unit,
    lowPerformance: Boolean,
    modifier: Modifier = Modifier,
    keyHeight: Dp = 44.dp
) {
    var functions by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.background(scheme.surfaceContainer).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 顶部：页签 + 切换系统键盘 + 收起
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PadTab(stringResource(R.string.keypad_basic), !functions) { functions = false }
            PadTab(stringResource(R.string.keypad_functions), functions) { functions = true }
            Spacer(Modifier.weight(1f))
            PadIcon(Icons.Filled.Keyboard, stringResource(R.string.keypad_system), onSystemKeyboard)
            PadIcon(Icons.Filled.KeyboardHide, stringResource(R.string.keypad_hide), onHide)
        }
        for ((row, keys) in (if (functions) functionPad else basicPad).withIndex()) key(functions, row) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((column, padKey) in keys.withIndex()) key(column) {
                    val longPress: PadKey? = when (padKey.action) {
                        "delete" -> clearAll
                        "left" -> home
                        "right" -> end
                        else -> null
                    }
                    PadButton(
                        padKey, lowPerformance, Modifier.weight(1f), keyHeight,
                        onLongClick = longPress?.let { target ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onKey(target)
                                if (target === clearAll) Toast.makeText(context, R.string.cleared, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onKey(padKey)
                    }
                }
            }
        }
    }
}

@Composable
private fun PadTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.height(34.dp).clip(PillShape)
            .background(if (selected) scheme.primary else scheme.surface)
            .clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun PadIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp, 34.dp).clip(PillShape).background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun PadButton(
    padKey: PadKey, lowPerformance: Boolean, modifier: Modifier, keyHeight: Dp,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (padKey.kind == PadKind.GENERATE) {
        // 键盘格子很窄，不用带内边距的 GradientButton，直接画渐变底
        Box(
            modifier.height(keyHeight).clip(ButtonShape).background(Brush.horizontalGradient(listOf(Grape, Pink)))
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(padKey.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, softWrap = false)
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = if (lowPerformance) 1f else animateFloatAsState(
        if (pressed) 0.92f else 1f, spring(dampingRatio = 0.6f), label = "pad"
    ).value
    val (background, foreground) = when (padKey.kind) {
        PadKind.DIGIT -> scheme.surface to scheme.onSurface
        PadKind.VARIABLE -> scheme.primaryContainer to scheme.onPrimaryContainer
        PadKind.ACTION -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Box(
        modifier.height(keyHeight).scale(scale).clip(ButtonShape).background(if (pressed) foreground.copy(alpha = 0.18f) else background)
            .combinedClickable(
                interactionSource = interaction, indication = null, role = Role.Button,
                onLongClick = onLongClick, onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        when (padKey.action) {
            "delete" -> Icon(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.key_delete), tint = foreground)
            "left" -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.keypad_left), tint = foreground)
            "right" -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.keypad_right), tint = foreground)
            else -> Text(
                padKey.label, color = foreground, maxLines = 1,
                fontSize = if (padKey.label.length > 3) 14.sp else 18.sp,
                fontWeight = if (padKey.kind == PadKind.VARIABLE) FontWeight.SemiBold else FontWeight.Medium,
                style = FormulaStyle
            )
        }
    }
}
