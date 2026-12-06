package it.matato.dietreminder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.icons.AppIcons
import it.matato.dietreminder.ui.theme.AppSpace

@Composable
fun AppEmptyState(
    title: String,
    description: String,
    illustration: AppIllustration,
    action: (@Composable () -> Unit)? = null,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(AppSpace.card), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppIllustrationImage(illustration)
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(description, modifier = Modifier.widthIn(max = 320.dp), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            action?.invoke()
        }
    }
}

@Composable
fun AppLoadingState(label: String, minHeight: Dp = 240.dp) {
    Column(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(AppSpace.card)
        .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        CircularProgressIndicator(Modifier.size(24.dp))
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
fun AppErrorNotice(message: String, onRetry: (() -> Unit)? = null) {
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
        shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Column(Modifier.padding(AppSpace.card), verticalArrangement = Arrangement.spacedBy(AppSpace.item)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Rounded.ErrorOutline, null, Modifier.size(24.dp))
                Text(message, Modifier.weight(1f))
            }
            onRetry?.let { AppButton(stringResource(R.string.retry), it, style = AppButtonStyle.Text) }
        }
    }
}

enum class AppNoticeKind { Info, Warning, Success }

@Composable
fun AppStatusNotice(message: String, kind: AppNoticeKind = AppNoticeKind.Info, title: String? = null) {
    val colors = MaterialTheme.colorScheme
    val background = when (kind) {
        AppNoticeKind.Info -> colors.secondaryContainer
        AppNoticeKind.Warning -> colors.tertiary
        AppNoticeKind.Success -> colors.primaryContainer
    }
    val foreground = when (kind) {
        AppNoticeKind.Info -> colors.onSecondaryContainer
        AppNoticeKind.Warning -> colors.onTertiary
        AppNoticeKind.Success -> colors.onPrimaryContainer
    }
    val icon = when (kind) {
        AppNoticeKind.Info -> AppIcons.Rounded.Info
        AppNoticeKind.Warning -> AppIcons.Rounded.Warning
        AppNoticeKind.Success -> AppIcons.Rounded.CheckCircle
    }
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.small, color = background, contentColor = foreground) {
        Row(Modifier.padding(AppSpace.card), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpace.item)) {
                title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                Text(message)
            }
        }
    }
}

@Composable
fun AppConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
) {
    val cancelFocus = remember { FocusRequester() }
    AlertDialog(onDismissRequest = onClose, shape = MaterialTheme.shapes.large,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(message)
                error?.let { AppErrorNotice(it) }
            }
        },
        confirmButton = { AppButton(confirmLabel, onConfirm, style = AppButtonStyle.Danger, busy = busy) },
        dismissButton = { AppButton(stringResource(R.string.cancel), onClose,
            modifier = Modifier.focusRequester(cancelFocus), style = AppButtonStyle.Text, enabled = !busy) },
    )
    LaunchedEffect(Unit) { if (!busy) cancelFocus.requestFocus() }
}

/** Nonblocking feedback. Operational errors stay visible in AppErrorNotice. */
@Composable
fun AppSnackbar(message: String, dismissLabel: String, onDismiss: () -> Unit) {
    Snackbar(shape = MaterialTheme.shapes.small,
        dismissAction = { AppIconButton(dismissLabel, AppIcons.Rounded.Cancel, onDismiss) }) {
        Text(message)
    }
}
