package com.funcgraph.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.funcgraph.app.math.SymbolCodec
import com.funcgraph.app.ui.theme.PillShape

fun decodeFormulaField(value: TextFieldValue): TextFieldValue {
    val decoded = SymbolCodec.decodeWithOffsets(value.text)
    if (decoded.text == value.text) return value
    return TextFieldValue(
        decoded.text, TextRange(decoded.offset(value.selection.start), decoded.offset(value.selection.end)),
        value.composition?.let { TextRange(decoded.offset(it.start), decoded.offset(it.end)) }
    )
}

fun insertFormulaText(value: TextFieldValue, text: String, cursor: Int = text.length): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    return decodeFormulaField(TextFieldValue(value.text.replaceRange(start, end, text), TextRange(start + cursor)))
}

@Composable
fun SymbolBar(symbols: List<String>, onSymbol: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (symbol in symbols) key(symbol) {
            Box(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(PillShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(role = Role.Button) { onSymbol(symbol) }.padding(horizontal = 11.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(symbol, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
