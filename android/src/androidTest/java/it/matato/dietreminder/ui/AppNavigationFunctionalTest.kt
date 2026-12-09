package it.matato.dietreminder.ui

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.matato.dietreminder.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationFunctionalTest {

	@get:Rule
	val composeTestRule = createAndroidComposeRule<NavigationTestActivity>()

	@Test
	fun testAppNavigation_SwitchTabs() {
		composeTestRule.activityRule.scenario.recreate()

		appRobot(composeTestRule) {
			navigateToDiets()
			navigateToShoppingList()
			navigateToSettings()
			navigateToWeek()
		}
	}
    @Test
    fun tappingSelectedShoppingTabReturnsFromDetailToLists() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext
        val shopping = resources.getString(R.string.nav_shopping_lists)
        composeTestRule.onNode(hasText(shopping) and hasClickAction()).performClick()
        composeTestRule.onNodeWithText("Spesa nav test").performClick()
        composeTestRule.onNodeWithContentDescription(resources.getString(R.string.add_item)).assertIsDisplayed()
        composeTestRule.onNode(hasText(shopping) and hasClickAction()).performClick()
        composeTestRule.onNodeWithText(resources.getString(R.string.shopping_lists)).assertIsDisplayed()
    }

}
