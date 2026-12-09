package it.matato.dietreminder.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.LocalOfflineMode

@Composable
internal fun MealVisibilityDialog(minutes: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by rememberSaveable { mutableStateOf(minutes.toString()) }
    val valid = value.toIntOrNull()?.let { it in 1..1440 } == true
    val offline = LocalOfflineMode.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.meal_visibility_window)) },
        text = { Column {
            Text(stringResource(R.string.meal_visibility_window_summary))
            OutlinedTextField(
                value = value, onValueChange = { value = it }, singleLine = true,
                label = { Text(stringResource(R.string.minutes)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = !valid, enabled = !offline,
                supportingText = { Text(stringResource(R.string.meal_visibility_window_range)) },
            )
        } },
        confirmButton = { TextButton(enabled = valid && !offline, onClick = { onSave(value.toInt()) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
