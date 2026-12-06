package it.matato.dietreminder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.TextButton
import it.matato.dietreminder.data.sync.CloudSyncStatus
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import it.matato.dietreminder.R
import it.matato.dietreminder.data.model.AppVersionState
import it.matato.dietreminder.util.permission.rememberPermissionRequester
import it.matato.dietreminder.ui.dialog.UpdateDialog
import it.matato.dietreminder.ui.navigation.AppNavigation
import it.matato.dietreminder.ui.navigation.AppNavigator
import it.matato.dietreminder.ui.navigation.RootDestination
import it.matato.dietreminder.ui.screens.update.ObsoleteScreen
import it.matato.dietreminder.ui.screens.update.OfflineScreen
import it.matato.dietreminder.ui.theme.DietTheme
import it.matato.dietreminder.util.FirstLaunchManager
import it.matato.dietreminder.viewmodel.DietViewModel

@Composable
fun App() {
    val auth: it.matato.dietreminder.viewmodel.AccountViewModel = hiltViewModel()
    val account by auth.account.collectAsState()
    val configuringServer by auth.serverConfiguration.collectAsState()
    LaunchedEffect(account.session?.token) { auth.validateSession() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, auth) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) auth.validateSession()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    androidx.compose.runtime.CompositionLocalProvider(it.matato.dietreminder.ui.screens.account.LocalAccountViewModel provides auth) {
        androidx.compose.runtime.key(account.scope) {
            if (configuringServer || (account.serverUrl.isEmpty() && (account.cloud || !account.serverSetupComplete))) {
                DietTheme { it.matato.dietreminder.ui.screens.account.ServerConfigurationScreen(auth) }
            } else if (account.cloud && account.session == null) {
                DietTheme { it.matato.dietreminder.ui.screens.account.AccountScreen(auth) }
            } else if (account.session?.account?.ready == false) {
                DietTheme { it.matato.dietreminder.ui.screens.account.EnrollmentScreen(auth) }
            } else {
                if (account.session?.account?.let { it.role == "ADMIN" && it.adminIntroductionPending } == true) {
                    DietTheme { it.matato.dietreminder.ui.screens.account.AdminIntroductionDialog(auth) }
                }
                AuthenticatedApp(account.scope, account.session?.account)
            }
        }
    }
}

@Composable
private fun AuthenticatedApp(accountScope: String, account: it.matato.dietreminder.common.model.AccountDto? = null) {
    val accountViewModel = requireNotNull(it.matato.dietreminder.ui.screens.account.LocalAccountViewModel.current)
    val syncStatus by accountViewModel.syncStatus.collectAsState()
	val context = LocalContext.current
	val navController = rememberNavController()
	val navigator = AppNavigator(navController)
	val vm: DietViewModel = hiltViewModel(key = "diet:$accountScope")

	val requestPermissions = rememberPermissionRequester(context) {
		FirstLaunchManager.markCompleted(context)
	}

	LaunchedEffect(Unit) {
		if (FirstLaunchManager.isFirstLaunch(context)) {
			requestPermissions()
		}
	}

	val useDynamicColors by vm.useDynamicColors.collectAsState()
	val seedColor by vm.seedColor.collectAsState()
	val theme by vm.theme.collectAsState()
	val versionStatus by vm.versionStatus.collectAsState()
	val snackbarHostState = remember { SnackbarHostState() }
	val permissionsLimited = account != null && (!account.permits(it.matato.dietreminder.common.model.AccountPermission.DIETS_WRITE) || !account.permits(it.matato.dietreminder.common.model.AccountPermission.SHOPPING_WRITE))
    val writeBlockedMessage = stringResource(if (permissionsLimited) R.string.account_permission_denied else R.string.offline_write_blocked)
	val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
	var showUpdateDialog by rememberSaveable(versionStatus.state) { mutableStateOf(true) }
	var continueOffline by rememberSaveable { mutableStateOf(false) }

	LaunchedEffect(versionStatus.isOffline) {
		if (!versionStatus.isOffline) {
			continueOffline = false
		}
	}

	LaunchedEffect(vm, writeBlockedMessage) {
		vm.writeBlockedEvents.collect {
			snackbarHostState.showSnackbar(writeBlockedMessage)
		}
	}

	val isDarkTheme = when (theme) {
		"dark" -> true
		"light" -> false
		else -> isSystemInDarkTheme()
	}

	DietTheme(
		darkTheme = isDarkTheme,
		dynamicColor = useDynamicColors,
		seedColor = seedColor.toColorOrNull(),
	) {
		if (versionStatus.state == AppVersionState.OBSOLETE) {
			ObsoleteScreen(
				onUpdateClick = { uriHandler.openUri(versionStatus.updateUrl) },
			)
		} else if (versionStatus.isOffline && !continueOffline) {
			OfflineScreen(
				onRetryClick = vm::checkUpdate,
				onContinueClick = { continueOffline = true },
			)
		} else {
			if (showUpdateDialog && (versionStatus.state == AppVersionState.RECENT || versionStatus.state == AppVersionState.DEPRECATED)) {
				UpdateDialog(
					state = versionStatus.state,
					onUpdateClick = { uriHandler.openUri(versionStatus.updateUrl) },
					onDismiss = { showUpdateDialog = false },
				)
			}

			val backStackEntry by navController.currentBackStackEntryAsState()
			val currentRoute = backStackEntry?.destination?.route
            val permission = if (RootDestination.SHOPPING_LISTS.matches(currentRoute)) it.matato.dietreminder.common.model.AccountPermission.SHOPPING_WRITE else it.matato.dietreminder.common.model.AccountPermission.DIETS_WRITE
            val permissionReadOnly = account != null && !RootDestination.SETTINGS.matches(currentRoute) && !account.permits(permission)

			androidx.compose.runtime.CompositionLocalProvider(
				LocalOfflineMode provides (((versionStatus.isOffline || versionStatus.isChecking) && accountScope == "local") || permissionReadOnly),
			) {
				AppContent(
					currentRoute = currentRoute,
					showBottomBar = navigator.isRootDestination(currentRoute),
					isOffline = versionStatus.isOffline,
                    cloudMode = accountScope != "local",
                    permissionReadOnly = permissionReadOnly,
                    syncStatus = if (accountScope != "local") syncStatus else null,
                    onSyncAction = {
                        if (syncStatus.conflict) navigator.navigateToRoot(RootDestination.SETTINGS)
                        else accountViewModel.synchronize()
                    },
					snackbarHostState = snackbarHostState,
					onNavigateToRoot = { navigator.navigateToRoot(it) },
					content = { padding ->
						AppNavigation(
							navController = navController,
							vm = vm,
							contentPadding = padding,
						)
					},
				)
			}
		}
	}
}

@Composable
fun AppContent(
    currentRoute: String?,
    showBottomBar: Boolean,
    isOffline: Boolean,
    cloudMode: Boolean = false,
    permissionReadOnly: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateToRoot: (RootDestination) -> Unit,
    syncStatus: CloudSyncStatus? = null,
    onSyncAction: () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    BoxWithConstraints(Modifier.imePadding()) {
        val rail = maxWidth >= 600.dp
        androidx.compose.material3.Scaffold(
            topBar = {
                if (isOffline || permissionReadOnly || syncStatus != null) {
                    Surface(color = if (isOffline || permissionReadOnly || syncStatus?.conflict == true || syncStatus?.error != null)
                        MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
                        Column(Modifier.fillMaxWidth().padding(8.dp)) {
                            if (isOffline || permissionReadOnly) Text(
                                stringResource(if (permissionReadOnly) R.string.account_permission_denied
                                    else if (cloudMode) R.string.cloud_offline_banner else R.string.offline_mode_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            syncStatus?.let { status ->
                                val label = when {
                                    status.conflict -> R.string.cloud_sync_conflict
                                    status.running -> R.string.cloud_sync_running
                                    status.error != null -> R.string.cloud_sync_error
                                    status.pending -> R.string.cloud_sync_pending
                                    status.lastSyncedAt > 0 -> R.string.cloud_sync_done
                                    else -> R.string.cloud_sync_waiting
                                }
                                Text(stringResource(label), style = MaterialTheme.typography.bodySmall,
                                    color = if (status.conflict || status.error != null || isOffline || permissionReadOnly)
                                        MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface)
                                if (status.conflict || status.error != null) TextButton(onClick = onSyncAction,
                                    enabled = !status.running) {
                                    Text(stringResource(if (status.conflict) R.string.settings else R.string.cloud_sync_now))
                                }
                            }
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = { if (showBottomBar && !rail) AppBottomBar(currentRoute, onNavigateToRoot) },
        ) { padding ->
            Row {
                if (showBottomBar && rail) {
                    NavigationRail(modifier = Modifier.width(80.dp).fillMaxHeight()
                        .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        containerColor = MaterialTheme.colorScheme.surface) {
                        RootDestination.entries.forEach { destination ->
                            NavigationRailItem(selected = destination.matches(currentRoute),
                                onClick = { onNavigateToRoot(destination) },
                                icon = { Icon(destination.icon, null, Modifier.size(24.dp)) },
                                label = { Text(stringResource(destination.labelRes), textAlign = TextAlign.Center) },
                                alwaysShowLabel = true)
                        }
                    }
                }
                Box(Modifier.weight(1f)) { content(padding) }
            }
        }
    }
}

@Composable
private fun AppBottomBar(currentRoute: String?, onNavigateToRoot: (RootDestination) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        RootDestination.entries.forEach { destination ->
            val selected = destination.matches(currentRoute)
            NavigationBarItem(selected = selected, onClick = { onNavigateToRoot(destination) },
                icon = { Icon(destination.icon, null, Modifier.size(24.dp)) },
                label = { Text(stringResource(destination.labelRes), textAlign = TextAlign.Center,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                alwaysShowLabel = true)
        }
    }
}

private fun String.toColorOrNull(): Color? = runCatching {
	Color(removePrefix("0x").toLong(16))
}.getOrNull()

@Preview(showBackground = true)
@Composable
private fun AppContentPreview() {
	DietTheme {
		AppContent(
			currentRoute = "WeekRoute",
			showBottomBar = true,
			isOffline = false,
			onNavigateToRoot = {},
			content = { padding ->
				Text(
					text = "App Content",
					modifier = Modifier.padding(padding),
				)
			},
		)
	}
}
