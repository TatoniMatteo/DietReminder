package it.matato.dietreminder.ui.dialog

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import it.matato.dietreminder.ui.components.AppCard
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import it.matato.dietreminder.ui.icons.AppIcons as Icons
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.theme.DietTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportDialog(
	onDismiss: () -> Unit,
	onImportText: (String) -> Unit,
	onPickFile: () -> Unit,
) {
	var json by remember { mutableStateOf("") }
	var tabIndex by remember { mutableIntStateOf(0) }

	BasicAlertDialog(
		onDismissRequest = onDismiss,
	) {
		AppCard(
			shape = MaterialTheme.shapes.extraLarge,
		) {
			Column(
				modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
				verticalArrangement = Arrangement.spacedBy(24.dp),
			) {
				Text(
					text = stringResource(R.string.import_diet),
					style = MaterialTheme.typography.titleLarge,
					fontWeight = FontWeight.Bold,
				)

				SecondaryTabRow(
					selectedTabIndex = tabIndex,
				) {
					Tab(
						selected = tabIndex == 0,
						onClick = { tabIndex = 0 },
						text = {
							Text(stringResource(R.string.import_text))
						},
					)

					Tab(
						selected = tabIndex == 1,
						onClick = { tabIndex = 1 },
						text = {
							Text(stringResource(R.string.import_file))
						},
					)
				}

				if (tabIndex == 0) {
					OutlinedTextField(
						value = json,
						onValueChange = { json = it },
						label = {
							Text(stringResource(R.string.json_content))
						},
						modifier = Modifier
							.fillMaxWidth()
							.height(160.dp),
						shape = MaterialTheme.shapes.small,
					)
				} else {
					Box(
						modifier = Modifier
							.fillMaxWidth()
							.height(64.dp),
						contentAlignment = Alignment.Center,
					) {
						Button(onClick = onPickFile) {
							Icon(
								imageVector = Icons.Rounded.FileOpen,
								contentDescription = null,
							)

							Spacer(Modifier.width(8.dp))

							Text(stringResource(R.string.import_file))
						}
					}
				}

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.End,
				) {
					TextButton(onClick = onDismiss) {
						Text(stringResource(R.string.cancel))
					}

					if (tabIndex == 0) {
						Button(
							onClick = {
								onImportText(json)
							},
							enabled = json.isNotBlank(),
						) {
							Text(stringResource(R.string.import_label))
						}
					}
				}
			}
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun ImportDialogPreview() {
	DietTheme {
		ImportDialog(
			onDismiss = {},
			onImportText = {},
			onPickFile = {},
		)
	}
}
