package it.matato.dietreminder.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

enum class AppButtonStyle { Primary, Tonal, Outlined, Text, Danger }

/** Keeps the label measured while busy and disables repeated clicks. */
@Composable
fun AppButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AppButtonStyle = AppButtonStyle.Primary,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val buttonModifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Text(label, Modifier.alpha(if (busy) 0f else 1f))
            if (busy) CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = androidx.compose.material3.LocalContentColor.current,
                strokeWidth = 2.dp,
            )
        }
    }
    when (style) {
        AppButtonStyle.Primary -> Button(onClick, buttonModifier, enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small) { content() }
        AppButtonStyle.Tonal -> FilledTonalButton(onClick, buttonModifier, enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )) { content() }
        AppButtonStyle.Outlined -> OutlinedButton(onClick, buttonModifier, enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small) { content() }
        AppButtonStyle.Text -> TextButton(onClick, buttonModifier, enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small) { content() }
        AppButtonStyle.Danger -> Button(onClick, buttonModifier, enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            )) { content() }
    }
}

/** Requires the accessible action label and standardizes the touch target. */
@Composable
fun AppIconButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick, modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), enabled = enabled) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
    }
}
