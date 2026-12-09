package it.matato.dietreminder.ui.screens.diets

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import it.matato.dietreminder.ui.theme.AppSpace
import it.matato.dietreminder.ui.components.AppCard
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.LocalOfflineMode
import it.matato.dietreminder.ui.theme.DietTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDietDialog(
	onDismiss: () -> Unit,
	onCreate: (String) -> Unit,
) {
	var name by rememberSaveable { mutableStateOf("") }

	BasicAlertDialog(
		onDismissRequest = onDismiss,
	) {
		NewDietDialogContent(
			name = name,
			onNameChange = { name = it },
			onDismiss = onDismiss,
			onCreate = { onCreate(name.trim()) }
		)
	}
}

@Composable
fun NewDietDialogContent(
	name: String,
	onNameChange: (String) -> Unit,
	onDismiss: () -> Unit,
	onCreate: () -> Unit,
) {
	val isOffline = LocalOfflineMode.current
	AppCard(
		shape = MaterialTheme.shapes.extraLarge,
		colors = CardDefaults.elevatedCardColors(
			containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
		),
	) {
		Column(
			modifier = Modifier.verticalScroll(rememberScrollState()).padding(AppSpace.card),
			verticalArrangement = Arrangement.spacedBy(24.dp),
		) {
            Text(
                text = stringResource(R.string.new_diet),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

			OutlinedTextField(
				value = name,
				onValueChange = onNameChange,
				enabled = !isOffline,
				label = {
					Text(stringResource(R.string.diet_name))
				},
				modifier = Modifier.fillMaxWidth(),
				singleLine = true,
				shape = MaterialTheme.shapes.small,
			)

            it.matato.dietreminder.ui.components.AppFormActions(
                primaryLabel = stringResource(R.string.create),
                cancelLabel = stringResource(R.string.cancel),
                onSave = onCreate, onCancel = onDismiss,
                enabled = name.isNotBlank() && !isOffline,
            )
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun NewDietDialogContentPreview() {
	DietTheme {
		NewDietDialogContent(
			name = "My New Diet",
			onNameChange = {},
			onDismiss = {},
			onCreate = {}
		)
	}
}