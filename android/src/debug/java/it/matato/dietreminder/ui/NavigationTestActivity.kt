package it.matato.dietreminder.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import it.matato.dietreminder.data.repository.fake.FakeDietRepository
import it.matato.dietreminder.ui.navigation.AppNavigation
import it.matato.dietreminder.ui.navigation.AppNavigator
import it.matato.dietreminder.ui.theme.DietTheme
import it.matato.dietreminder.viewmodel.DietViewModel
import kotlinx.coroutines.runBlocking

/** Debug-only navigation host: reinstall the composition after Activity recreation. */
class NavigationTestActivity : ComponentActivity() {
    private val vm: DietViewModel by viewModels {
        viewModelFactory {
            initializer {
                val repository = FakeDietRepository()
                runBlocking { repository.createShoppingList("Spesa nav test") }
                DietViewModel(application, repository)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val nav = rememberNavController()
            val entry by nav.currentBackStackEntryAsState()
            val navigator = AppNavigator(nav)
            DietTheme {
                AppContent(currentRoute = entry?.destination?.route, showBottomBar = true,
                    isOffline = false, onNavigateToRoot = navigator::navigateToRoot,
                    content = { padding -> AppNavigation(nav, vm, padding) })
            }
        }
    }
}
