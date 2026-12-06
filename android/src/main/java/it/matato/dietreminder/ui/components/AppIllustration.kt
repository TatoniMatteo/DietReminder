package it.matato.dietreminder.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R

/** Originals live in web/public/illustrations; Android uses vector paths only. */
enum class AppIllustration(@DrawableRes val resourceId: Int, val assetName: String) {
    AuthWelcome(R.drawable.illustration_auth_welcome, "auth-welcome"),
    EmptyWeek(R.drawable.illustration_empty_week, "empty-week"),
    EmptyMeal(R.drawable.illustration_empty_meal, "empty-meal"),
    EmptyPlans(R.drawable.illustration_empty_plans, "empty-plans"),
    EmptyShopping(R.drawable.illustration_empty_shopping, "empty-shopping"),
    EmptyIngredients(R.drawable.illustration_empty_ingredients, "empty-ingredients"),
    Enrollment(R.drawable.illustration_enrollment, "enrollment"),
    Offline(R.drawable.illustration_offline, "offline"),
    Backup(R.drawable.illustration_backup, "backup"),
    Update(R.drawable.illustration_update, "update"),
}

@Composable
fun AppIllustrationImage(illustration: AppIllustration, modifier: Modifier = Modifier) {
    Image(painterResource(illustration.resourceId), contentDescription = null,
        modifier = modifier.width(160.dp).aspectRatio(4f / 3f))
}
