package it.matato.dietreminder.ui.screens.settings

import it.matato.dietreminder.ui.theme.AppSpace
import it.matato.dietreminder.ui.components.AppCard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import it.matato.dietreminder.ui.icons.AppIcons as Icons
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.theme.DietTheme

@Composable
fun SettingsHeader() {
	Column(
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		Text(
			text = stringResource(R.string.settings),
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.Bold,
        )
        Text(stringResource(R.string.settings_description), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsSection(
	title: String,
	icon: ImageVector,
	content: @Composable ColumnScope.() -> Unit,
) {
	Column(
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Row(
			modifier = Modifier.padding(horizontal = 4.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp),
		) {
			Icon(
				imageVector = icon,
				contentDescription = null,
				tint = MaterialTheme.colorScheme.primary,
				modifier = Modifier.size(20.dp),
			)

			Text(
				text = title,
				style = MaterialTheme.typography.titleMedium,
				color = MaterialTheme.colorScheme.primary,
				fontWeight = FontWeight.Bold,
			)
		}

		AppCard(
			modifier = Modifier,
			shape = MaterialTheme.shapes.medium,
			colors = CardDefaults.outlinedCardColors(
				containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
			),
		) {
			Column(content = content)
		}
	}
}

@Composable
fun SettingsDivider() {
	HorizontalDivider(
		modifier = Modifier.padding(horizontal = AppSpace.card),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
	)
}

@Composable
fun SettingsListItem(
	title: String,
	subtitle: String? = null,
	leadingIcon: ImageVector? = null,
	trailingContent: @Composable (() -> Unit)? = null,
	enabled: Boolean = true,
	onClick: () -> Unit,
) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
		headlineContent = {
			Text(
				text = title,
				fontWeight = FontWeight.SemiBold,
			)
		},
		supportingContent = subtitle?.let {
			{
				Text(
					text = it,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
				)
			}
		},
		leadingContent = leadingIcon?.let {
			{
				Box(
					modifier = Modifier
						.size(40.dp)
						.background(
							color = MaterialTheme.colorScheme.primaryContainer,
							shape = MaterialTheme.shapes.medium,
						),
					contentAlignment = Alignment.Center,
				) {
					Icon(
						imageVector = it,
						contentDescription = null,
						tint = MaterialTheme.colorScheme.onPrimaryContainer,
						modifier = Modifier.size(20.dp),
					)
				}
			}
		},
		trailingContent = trailingContent,
		modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(vertical = AppSpace.row),
	)
}

fun parseSeedColor(value: String): Color = runCatching {
	Color(value.removePrefix("0x").toLong(16).toInt())
}.getOrDefault(Color(0xFF6750A4))

@Preview(showBackground = true)
@Composable
private fun SettingsHeaderPreview() {
	DietTheme {
		Column(modifier = Modifier.padding(AppSpace.card)) {
			SettingsHeader()
		}
	}
}

@Preview(showBackground = true)
@Composable
private fun SettingsSectionPreview() {
	DietTheme {
		Column(modifier = Modifier.padding(AppSpace.card)) {
			SettingsSection(
				title = "Test Section",
				icon = Icons.Rounded.Settings,
			) {
				SettingsListItem(
					title = "Test Item",
					subtitle = "Test Subtitle",
					leadingIcon = Icons.Rounded.Settings,
					onClick = {},
				)
			}
		}
	}
}