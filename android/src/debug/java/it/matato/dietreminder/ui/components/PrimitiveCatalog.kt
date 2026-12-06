package it.matato.dietreminder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.data.model.QuantityUnit
import it.matato.dietreminder.ui.icons.AppIcons
import it.matato.dietreminder.ui.theme.AppSpace
import it.matato.dietreminder.ui.theme.DietTheme
import kotlinx.coroutines.launch
import it.matato.dietreminder.ui.theme.LocalCompactLayout

/** Debug source set only; Preview interactive mode, no Activity or production route. */
@Preview(name = "Light · normal", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun LightPrimitives() = PrimitiveCatalog(dark = false, compact = false)

@Preview(name = "Light · compact", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun LightCompactPrimitives() = PrimitiveCatalog(dark = false, compact = true)

@Preview(name = "Dark · normal", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun DarkPrimitives() = PrimitiveCatalog(dark = true, compact = false)

@Preview(name = "Dark · compact", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun DarkCompactPrimitives() = PrimitiveCatalog(dark = true, compact = true)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrimitiveCatalog(dark: Boolean, compact: Boolean) {
    var disabled by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var switched by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("100") }
    var unit by remember { mutableStateOf(QuantityUnit.GRAMS) }
    var clicks by remember { mutableStateOf(0) }
    val snackbarState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    DietTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalCompactLayout provides compact) {
            AppScaffold(snackbarHost = {
                SnackbarHost(snackbarState) { data -> AppSnackbar(data.visuals.message, "Chiudi anteprima", data::dismiss) }
            }) { padding ->
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding).padding(AppSpace.screen),
                    verticalArrangement = Arrangement.spacedBy(AppSpace.group)) {
                    Text("Componenti · R2–R3 · Solo debug", style = MaterialTheme.typography.headlineSmall)
                    CatalogSwitch("Disabilita controlli", disabled, { disabled = it })
                    CatalogSwitch("Caricamento", busy, { busy = it })
                    CatalogSwitch("Errori visibili", error, { error = it })
                    SurfaceCatalog(disabled, busy, error, onSuccess = {
                        scope.launch { snackbarState.showSnackbar("Azione di anteprima completata.") }
                    })
                    SectionTitle("Pulsanti", AppIcons.Rounded.Add)
                    AppButtonStyle.entries.forEach { style ->
                        AppButton(style.name, { clicks++ }, style = style, enabled = !disabled, busy = busy)
                    }
                    AppIconButton("Aggiungi alla prova locale", AppIcons.Rounded.Add, { clicks++ }, enabled = !disabled)
                    Text("Azioni locali: $clicks")
                    SectionTitle("Campi", AppIcons.Rounded.Restaurant)
                    OutlinedTextField(text, { text = it }, label = { Text("Nome") },
                        supportingText = { Text(if (error) "Esempio di errore persistente" else "Aiuto collegato al campo") },
                        isError = error, enabled = !disabled, shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("Note") }, minLines = 3,
                        supportingText = { Text(if (error) "Esempio di errore multilinea" else "Campo multilinea") },
                        isError = error, enabled = !disabled, shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth())
                    QuantityInputRow(amount, unit, { amount = it }, { unit = it }, enabled = !disabled)
                    SectionTitle("Scelte", AppIcons.Rounded.Restaurant)
                    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !disabled,
                        role = Role.Checkbox, onValueChange = { checked = it }), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked, onCheckedChange = null, enabled = !disabled)
                        Text("Scelta indipendente")
                    }
                    CatalogSwitch("Opzione attiva", switched, { switched = it }, enabled = !disabled)
                    FilterChip(selected, { selected = !selected }, label = { Text("Scelta selezionabile") }, enabled = !disabled)
                    SingleChoiceSegmentedButtonRow {
                        listOf("Uno", "Due", "Disabilitato").forEachIndexed { index, label ->
                            SegmentedButton(selected = choice == index, onClick = { choice = index },
                                enabled = !disabled && index != 2,
                                shape = SegmentedButtonDefaults.itemShape(index, 3), label = { Text(label) })
                        }
                    }
                    IconContainer(AppIcons.Rounded.Restaurant)
                }
            }
        }
    }
}

@Composable
private fun CatalogSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(checked, onCheckedChange = null, enabled = enabled)
        Text(label)
    }
}
