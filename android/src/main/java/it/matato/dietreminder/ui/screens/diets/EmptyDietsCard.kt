package it.matato.dietreminder.ui.screens.diets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.matato.dietreminder.R
import it.matato.dietreminder.ui.components.AppEmptyState
import it.matato.dietreminder.ui.components.AppIllustration

@Composable
fun EmptyDietsCard() {
    AppEmptyState(
        title = stringResource(R.string.diets),
        description = stringResource(R.string.new_diet),
        illustration = AppIllustration.EmptyPlans,
    )
}
