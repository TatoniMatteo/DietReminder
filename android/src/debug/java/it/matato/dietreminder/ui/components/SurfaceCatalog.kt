package it.matato.dietreminder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.tooling.preview.Preview
import it.matato.dietreminder.ui.dialog.DeveloperDangerDialog
import it.matato.dietreminder.ui.icons.AppIcons
import it.matato.dietreminder.ui.theme.AppSpace
import it.matato.dietreminder.ui.theme.DietTheme
import it.matato.dietreminder.ui.theme.LocalCompactLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Debug-only, stateful examples. No repositories, workspace or network access. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurfaceCatalog(disabled: Boolean, busy: Boolean, error: Boolean, onSuccess: () -> Unit) {
    var state by remember { mutableStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var existingDialog by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(AppSpace.section)) {
        AppPageHeader("Superfici e feedback", "Catalogo R3: solo stato locale.",
            action = { AppButton("Azione di anteprima", onSuccess, enabled = !disabled) })
        AppSectionHeader("Intestazioni e liste", "Azioni indipendenti dalla superficie della riga.")
        AppCard {
            Column(Modifier.padding(AppSpace.card)) {
                Text("Una superficie", style = MaterialTheme.typography.titleLarge)
                AppListRow("Titolo della riga", "Descrizione secondaria che può andare a capo.",
                    leading = { IconContainer(AppIcons.Rounded.Info) },
                    action = { AppIconButton("Apri la riga di anteprima", AppIcons.Rounded.Add, onSuccess, enabled = !disabled) })
                HorizontalDivider()
                AppListRow("Una riga senza azione", "Solo contenuto informativo.")
            }
        }
        AppSectionHeader("Stato del contenuto")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Caricamento", "Vuoto", "Errore").forEachIndexed { index, label ->
                SegmentedButton(selected = state == index, onClick = { state = index },
                    shape = SegmentedButtonDefaults.itemShape(index, 3), label = { Text(label) })
            }
        }
        when (state) {
            0 -> AppLoadingState("Caricamento dell’anteprima")
            1 -> AppEmptyState("Nessun piano", "Illustrazione decorativa, titolo e una sola azione disponibile.",
                AppIllustration.EmptyPlans, action = { AppButton("Azione disponibile", onSuccess, enabled = !disabled) })
            else -> AppErrorNotice("Operazione non riuscita. Il messaggio resta disponibile.", onRetry = { state = 0 })
        }
        AppSectionHeader("Avvisi persistenti")
        AppStatusNotice("Un avviso leggibile insieme al contenuto.", title = "Informazione")
        AppStatusNotice("La situazione richiede un intervento: l’avviso rimane visibile.", AppNoticeKind.Warning, "Attenzione")
        AppStatusNotice("Stato di anteprima disponibile.", AppNoticeKind.Success)
        AppErrorNotice("Esempio di errore operativo persistente.", onRetry = { state = 0 })
        AppSectionHeader("Azioni del form")
        OutlinedTextField(draft, { draft = it }, label = { Text("Bozza locale") }, minLines = 2,
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small, enabled = !disabled)
        if (error) AppErrorNotice("Salvataggio di anteprima non riuscito: la bozza è conservata.")
        AppFormActions("Salva anteprima", "Annulla", onSave = { if (!error) onSuccess() },
            onCancel = { draft = "" }, busy = busy, enabled = !disabled)
        AppSectionHeader("Dialog e snackbar")
        AppButton("Apri conferma", { confirmError = null; confirm = true }, style = AppButtonStyle.Danger, enabled = !disabled)
        AppButton("Dialog esistente", { existingDialog = true }, style = AppButtonStyle.Outlined, enabled = !disabled)
        AppButton("Mostra snackbar", onSuccess, style = AppButtonStyle.Text, enabled = !disabled)
        AppSectionHeader("Illustrazioni originali", "Dieci VectorDrawable decorativi da 160 dp.")
        AppIllustration.entries.forEach { illustration ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpace.group)) {
                AppIllustrationImage(illustration)
                Text(illustration.assetName, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (confirm) AppConfirmDialog("Conferma l’azione di anteprima", "Questa azione modifica soltanto lo stato locale del catalogo.",
        "Conferma azione", onConfirm = {
            confirming = true
            confirmError = null
            scope.launch {
                delay(1200)
                confirming = false
                if (error) confirmError = "Errore di anteprima: il dialog rimane aperto."
                else { confirm = false; onSuccess() }
            }
        }, onClose = { if (!confirming && !busy) confirm = false }, busy = confirming || busy, error = confirmError)
    if (existingDialog) DeveloperDangerDialog("Dialog esistente", "Conferma dimostrativa, senza dati reali.",
        onDismiss = { existingDialog = false }, onConfirm = { existingDialog = false; onSuccess() })
}

@Preview(name = "Status page · Light", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun LightStatusPage() = StatusPagePreview(dark = false)

@Preview(name = "Status page · Dark", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun DarkStatusPage() = StatusPagePreview(dark = true)

@Composable
private fun StatusPagePreview(dark: Boolean) {
    DietTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalCompactLayout provides false) {
            AppStatusPage(AppIcons.Rounded.CloudOff, "Stato di anteprima", "Esempio isolato con illustrazione decorativa.",
                "Riprova", {}, illustration = AppIllustration.Offline)
        }
    }
}
