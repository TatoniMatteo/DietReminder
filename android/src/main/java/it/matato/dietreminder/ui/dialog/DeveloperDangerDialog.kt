package it.matato.dietreminder.ui.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.components.AppConfirmDialog
import it.matato.dietreminder.ui.theme.DietTheme

@Composable
fun DeveloperDangerDialog(
	title: String,
	message: String,
	onDismiss: () -> Unit,
	onConfirm: () -> Unit,
) {
	AppConfirmDialog(
		title = title,
		message = message,
		confirmLabel = stringResource(R.string.confirm),
		onConfirm = onConfirm,
		onClose = onDismiss,
	)
}

@Preview(showBackground = true)
@Composable
private fun DeveloperDangerDialogPreview() {
	DietTheme {
		DeveloperDangerDialog(
			title = "Danger Zone",
			message = "Are you sure you want to perform this action?",
			onDismiss = {},
			onConfirm = {},
		)
	}
}

