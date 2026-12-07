package com.funcgraph.app.ui.screens.calc

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.funcgraph.app.R
import com.funcgraph.app.math.AngleMode
import com.funcgraph.app.math.Evaluator
import com.funcgraph.app.math.FormulaException
import com.funcgraph.app.math.NumberFormat
import com.funcgraph.app.math.Parser
import com.funcgraph.app.math.SymbolCodec
import com.funcgraph.app.ui.components.decodeFormulaField
import com.funcgraph.app.ui.components.insertFormulaText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(val id: Long, val expression: String, val result: String, val mode: AngleMode)
data class CalcState(
    val input: TextFieldValue = TextFieldValue(),
    val history: List<HistoryEntry> = emptyList(),
    val confirmed: Boolean = false
)

data class Calculation(val result: String? = null, val error: String? = null, val errorResource: Int? = null)

class CalcViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("calculator", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(CalcState(history = loadHistory()))
    val state = mutable.asStateFlow()

    fun edit(value: TextFieldValue) {
        if (value.text.length <= 2_000) mutable.value = mutable.value.copy(input = decodeFormulaField(value), confirmed = false)
    }

    fun loadFormula(formula: String) {
        val decoded = SymbolCodec.decode(formula).take(2_000)
        edit(TextFieldValue(decoded, TextRange(decoded.length)))
    }

    fun key(symbol: String) {
        val field = mutable.value.input
        val start = field.selection.min
        val end = field.selection.max
        val next = when (symbol) {
            "C" -> TextFieldValue()
            "⌫" -> {
                val from = if (start == end) (start - 1).coerceAtLeast(0) else start
                TextFieldValue(field.text.removeRange(from, end), TextRange(from))
            }
            "( )" -> {
                if (start != end) insertFormulaText(field, "(${field.text.substring(start, end)})")
                else {
                    val left = field.text.take(start)
                    val open = left.count { it == '(' } > left.count { it == ')' }
                    val last = left.lastOrNull()
                    insertFormulaText(field, if (open && last != null && last !in "(+−-×*÷/^,") ")" else "(")
                }
            }
            "±" -> {
                if (start != end) insertFormulaText(field, "−(${field.text.substring(start, end)})")
                else {
                    val text = field.text
                    val changed = when {
                        text.startsWith("−(") && text.endsWith(")") -> text.substring(2, text.lastIndex)
                        text.isBlank() -> "−"
                        text == "−" -> ""
                        else -> "−($text)"
                    }
                    TextFieldValue(changed, TextRange(changed.length))
                }
            }
            "sin", "cos", "tan", "ln", "log", "√" -> {
                if (start != end) insertFormulaText(field, "$symbol(${field.text.substring(start, end)})")
                else insertFormulaText(field, "$symbol(")
            }
            "x²" -> {
                if (start != end) insertFormulaText(field, "(${field.text.substring(start, end)})²")
                else insertFormulaText(field, "²")
            }
            "xʸ" -> insertFormulaText(field, "^")
            "1/x" -> {
                val expression = if (start != end) field.text.substring(start, end) else field.text
                if (expression.isBlank()) insertFormulaText(field, "1÷(")
                else if (start != end) insertFormulaText(field, "1÷($expression)") else {
                    val reciprocal = "1÷($expression)"
                    TextFieldValue(reciprocal, TextRange(reciprocal.length))
                }
            }
            else -> insertFormulaText(field, symbol)
        }
        edit(next)
    }

    fun confirm(mode: AngleMode) {
        val state = mutable.value
        val expression = state.input.text.trim()
        if (expression.isBlank()) return
        val result = calculate(expression, mode).result
        if (result == null) {
            mutable.value = state.copy(confirmed = true)
            return
        }
        val id = maxOf(System.currentTimeMillis(), (state.history.firstOrNull()?.id ?: 0L) + 1L)
        val history = (listOf(HistoryEntry(id, expression, result, mode)) + state.history).take(50)
        mutable.value = state.copy(history = history, confirmed = true)
        val items = JSONArray()
        for (entry in history) {
            items.put(JSONObject().put("id", entry.id).put("expression", entry.expression)
                .put("result", entry.result).put("mode", entry.mode.name))
        }
        preferences.edit().putString("history", items.toString()).apply()
    }

    private fun loadHistory(): List<HistoryEntry> = runCatching {
        val items = JSONArray(preferences.getString("history", "[]") ?: "[]")
        List(minOf(items.length(), 50)) { index ->
            val item = items.getJSONObject(index)
            HistoryEntry(
                item.getLong("id"), item.getString("expression"), item.getString("result"),
                if (item.optString("mode") == AngleMode.DEG.name) AngleMode.DEG else AngleMode.RAD
            )
        }
    }.getOrDefault(emptyList())

    companion object {
        fun calculate(source: String, mode: AngleMode): Calculation {
            if (source.isBlank()) return Calculation()
            return try {
                val ast = Parser.parse(source)
                if (ast.variables().isNotEmpty()) Calculation(errorResource = R.string.calc_needs_value)
                else {
                    val value = Evaluator.evaluate(ast, mode = mode)
                    if (value.isFinite()) Calculation(result = NumberFormat.format(value))
                    else Calculation(errorResource = R.string.calc_invalid)
                }
            } catch (error: FormulaException) {
                Calculation(error = error.message)
            }
        }
    }
}
