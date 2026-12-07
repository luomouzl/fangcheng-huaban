package com.funcgraph.app.ui.screens.convert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.math.ChineseConverter
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.PageTitle
import com.funcgraph.app.ui.components.PillButton
import com.funcgraph.app.ui.components.SymbolBar
import com.funcgraph.app.ui.components.decodeFormulaField
import com.funcgraph.app.ui.components.insertFormulaText
import com.funcgraph.app.ui.components.rememberFormulaCopy
import com.funcgraph.app.ui.screens.settings.UiSettings
import com.funcgraph.app.ui.theme.FormulaStyle
import com.funcgraph.app.ui.theme.InputShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvertScreen(settings: UiSettings, onCalculate: (String) -> Unit, onGraph: (String) -> Unit) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val formula = remember(input.text) { ChineseConverter.convert(input.text) }
    val copy = rememberFormulaCopy(settings.alwaysCodes)
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PageTitle(R.string.convert_title, Icons.Filled.Translate)
        GradientCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.text.length <= 2_000) input = decodeFormulaField(it) },
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                label = { Text(stringResource(R.string.convert_input)) },
                placeholder = { Text(stringResource(R.string.convert_placeholder)) },
                minLines = 3, maxLines = 8, shape = InputShape
            )
        }
        GradientCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.convert_result), style = MaterialTheme.typography.titleMedium)
                Text(
                    formula.ifBlank { stringResource(R.string.convert_empty) },
                    style = MaterialTheme.typography.titleLarge.merge(FormulaStyle),
                    color = if (formula.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PillButton(stringResource(R.string.copy), { copy(formula) }, enabled = formula.isNotBlank())
                    PillButton(stringResource(R.string.send_calc), { onCalculate(formula) }, enabled = formula.isNotBlank())
                    PillButton(stringResource(R.string.send_graph), { onGraph(formula) }, enabled = formula.isNotBlank())
                }
            }
        }
        Text(stringResource(R.string.keywords), style = MaterialTheme.typography.titleMedium)
        SymbolBar(stringArrayResource(R.array.keyword_hints).toList(), {
            if (input.text.length + it.length <= 2_000) input = insertFormulaText(input, it)
        })
    }
}
