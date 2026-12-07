package com.funcgraph.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.math.SymbolCodec
import com.funcgraph.app.ui.theme.FormulaStyle

@Composable
fun rememberFormulaCopy(alwaysCodes: Boolean): (String) -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val formula = pending
    if (formula != null) {
        val missing = unsupported(formula)
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.missing_symbols_title)) },
            text = {
                Column(
                    Modifier.heightIn(max = 310.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.missing_symbols, missing.joinToString(" ")))
                    ExpandableCard(R.string.code_table) { SymbolCodeTable() }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copy(context, formula, true)
                    pending = null
                }) { Text(stringResource(R.string.copy_codes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    copy(context, formula, false)
                    pending = null
                }) { Text(stringResource(R.string.keep_symbols)) }
            }
        )
    }
    return { text ->
        if (text.isNotBlank()) {
            when {
                alwaysCodes -> copy(context, text, true)
                unsupported(text).isNotEmpty() -> pending = text
                else -> copy(context, text, false)
            }
        }
    }
}

@Composable
fun SymbolCodeTable() {
    for (row in SymbolCodec.symbols.entries.chunked(2)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((symbol, code) in row) {
                Text(
                    "$symbol  #$code#", Modifier.weight(1f).padding(vertical = 5.dp),
                    style = MaterialTheme.typography.bodyMedium.merge(FormulaStyle)
                )
            }
        }
    }
}

private fun unsupported(formula: String): List<String> {
    val paint = Paint()
    return SymbolCodec.symbols.keys.filter { it in formula && !paint.hasGlyph(it) }
}

private fun copy(context: Context, formula: String, codes: Boolean) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val text = if (codes) SymbolCodec.encode(formula) else formula
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.formula), text))
    Toast.makeText(context, if (codes) R.string.copied_codes else R.string.copied, Toast.LENGTH_SHORT).show()
}
