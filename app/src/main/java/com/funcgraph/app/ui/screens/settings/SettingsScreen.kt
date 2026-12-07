package com.funcgraph.app.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.funcgraph.app.R
import com.funcgraph.app.math.AngleMode
import com.funcgraph.app.ui.components.ExpandableCard
import com.funcgraph.app.ui.components.GradientCard
import com.funcgraph.app.ui.components.PageTitle
import com.funcgraph.app.ui.components.SymbolCodeTable
import com.funcgraph.app.ui.theme.ThemeMode

@Composable
fun SettingsScreen(settings: UiSettings, model: SettingsViewModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageTitle(R.string.settings_title, Icons.Filled.Tune)
        GradientCard(Modifier.fillMaxWidth()) {
            SettingSwitch(R.string.settings_copy, R.string.settings_copy_desc, settings.alwaysCodes, model::setCodes)
            SettingSwitch(R.string.settings_angles, R.string.settings_angles_desc, settings.angleMode == AngleMode.DEG, model::setDegrees)
            SettingSwitch(R.string.settings_power, R.string.settings_power_desc, settings.lowPerformance, model::setPower)
        }
        GradientCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.settings_theme), Modifier.padding(start = 16.dp, top = 14.dp),
                style = MaterialTheme.typography.titleMedium
            )
            Column(Modifier.selectableGroup().padding(vertical = 6.dp)) {
                for ((mode, label) in listOf(
                    ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark
                )) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(settings.theme == mode, role = Role.RadioButton, onClick = { model.setTheme(mode) })
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = settings.theme == mode, onClick = null)
                        Text(stringResource(label))
                    }
                }
            }
        }
        ExpandableCard(R.string.code_table) { SymbolCodeTable() }
        ExpandableCard(R.string.about) {
            Text(stringResource(R.string.about_app), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingSwitch(
    @StringRes title: Int, @StringRes description: Int, checked: Boolean, onChecked: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChecked)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}
