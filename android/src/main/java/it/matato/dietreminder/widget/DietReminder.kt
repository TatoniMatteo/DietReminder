package it.matato.dietreminder.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.*
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.*
import androidx.glance.appwidget.state.*
import androidx.glance.layout.*
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import it.matato.dietreminder.DietApplication
import it.matato.dietreminder.R
import it.matato.dietreminder.data.database.entity.ConfigKey
import it.matato.dietreminder.data.model.resId
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first

internal object MealWidgetKeys {
    val id = longPreferencesKey("meal")
    val scope = stringPreferencesKey("scope")
    val date = stringPreferencesKey("date")
    val at = longPreferencesKey("selectedAt")
    val direction = ActionParameters.Key<Int>("direction")
    val expectedScope = ActionParameters.Key<String>("scope")
}
class DietReminder : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact
    companion object { suspend fun updateAll(context: Context) { DietReminder().updateAll(context) } }
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as DietApplication
        val scope = app.currentAccountScope()
        val repos = app.accountRepositories.forScope(scope)
        val diet = repos.diets.active.first()
        val meals = diet?.let { repos.diets.getMeals(it.id) }.orEmpty()
        val prefs = getAppWidgetState<Preferences>(context, id)
        val selection = prefs[MealWidgetKeys.id]?.let { MealWidgetSelection(it, prefs[MealWidgetKeys.scope].orEmpty(), prefs[MealWidgetKeys.at] ?: 0L, prefs[MealWidgetKeys.date].orEmpty()) }
        val window = app.accountRepositories.forScope(scope).config.observeConfig(ConfigKey.MEAL_VISIBILITY_WINDOW_MINUTES).first()?.value?.toIntOrNull() ?: 90
        val now = LocalDateTime.now()
        val model = mealWidgetModel(meals, now, window, scope, selection)
        val scheme = widgetScheme(context, app)
        provideContent {
            val current = scope == app.currentAccountScope()
            val shown = model.takeIf { current } ?: MealWidgetModel(null, emptyList(), false)
            MealWidgetContent(context, shown, if (current) diet?.name ?: context.getString(R.string.no_diet) else context.getString(R.string.no_diet), scheme, scope, now)

        }
    }
}
@Composable
internal fun MealWidgetContent(context: Context, shown: MealWidgetModel, dietName: String, scheme: androidx.compose.material3.ColorScheme, scope: String, now: LocalDateTime) {
    val meal = shown.selected?.meal
    val size = LocalSize.current
    val compact = size.height < 220.dp
    val narrow = size.width < 240.dp
    val open = widgetOpen(context, meal?.let { "week?mealId=${it.meal.id}&dayName=${it.meal.dayOfWeek.name}" } ?: "week")
    val label = meal?.meal?.customTypeLabel?.takeIf { it.isNotBlank() }
        ?: meal?.meal?.type?.let { context.getString(it.resId) } ?: context.getString(R.string.widget_no_meals)
    val tomorrow = shown.selected?.dateTime?.toLocalDate()?.let { it != now.toLocalDate() } == true
    val status = context.getString(if (shown.browsing) R.string.widget_today_meals else R.string.next_meal) +
        if (tomorrow) " · " + context.getString(R.string.widget_tomorrow) else ""
    val courses = widgetMealCourseNames(meal)
    Column(GlanceModifier.widgetSurface(scheme)) {
        WidgetBrand(context, label, if (size.height >= 280.dp) "$status · $dietName" else status, scheme, open, showSubtitle = size.height >= 200.dp)
        Spacer(GlanceModifier.height(8.dp))
        Column(
            GlanceModifier.fillMaxWidth().defaultWeight().clickable(open).padding(vertical = if (compact) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(courses.joinToString(if (compact) ", " else "\n").ifBlank {
                context.getString(if (meal == null) R.string.widget_no_meals else R.string.week_no_courses)
            }, style = TextStyle(fontSize = (if (compact) 16 else if (narrow) 20 else 24).sp,
                fontWeight = FontWeight.Bold, color = ColorProvider(scheme.onSurface)),
                maxLines = if (compact) 2 else ((size.height.value - 130) / 30).toInt().coerceIn(2, 8))
            if (size.height >= 300.dp && meal != null) {
                val foods = meal.courses.filter { it.course.alternativeGroup == null }.flatMap { it.items }.joinToString(" · ") { it.name }
                if (foods.isNotBlank()) {
                    Spacer(GlanceModifier.height(8.dp))
                    Text(foods, style = TextStyle(fontSize = 12.sp, color = ColorProvider(scheme.onSurface)), maxLines = 2)
                }
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (shown.today.isNotEmpty()) {
                WidgetAction(context.getString(R.string.widget_previous_meal), scheme, mealAction(-1, scope), R.drawable.widget_previous, tonal = false)
                Spacer(GlanceModifier.defaultWeight())
                WidgetAction(context.getString(R.string.widget_next_default), scheme, mealAction(0, scope), if (narrow) R.drawable.widget_reset else null, tonal = false)
                Spacer(GlanceModifier.defaultWeight())
                WidgetAction(context.getString(R.string.widget_next_meal), scheme, mealAction(1, scope), R.drawable.widget_next, tonal = false)
            } else WidgetAction(context.getString(R.string.widget_open_app), scheme, open)
        }
    }
}

private fun mealAction(direction: Int, scope: String) = actionRunCallback<BrowseMealsAction>(actionParametersOf(MealWidgetKeys.direction to direction, MealWidgetKeys.expectedScope to scope))
class BrowseMealsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as DietApplication
        val scope = app.currentAccountScope()
        if (parameters[MealWidgetKeys.expectedScope] != scope || scope == "locked") { DietReminder().update(context, glanceId); return }
        val direction = parameters[MealWidgetKeys.direction] ?: return
        if (direction !in -1..1) return
        val repo = app.accountRepositories.forScope(scope).diets
        val diet = repo.active.first()
        val meals = diet?.let { repo.getMeals(it.id) }.orEmpty()
        val window = app.accountRepositories.forScope(scope).config.observeConfig(ConfigKey.MEAL_VISIBILITY_WINDOW_MINUTES).first()?.value?.toIntOrNull() ?: 90
        val now = LocalDateTime.now()
        updateAppWidgetState(context, glanceId) { prefs ->
            if (scope != app.currentAccountScope()) return@updateAppWidgetState
            val selection = prefs[MealWidgetKeys.id]?.let { MealWidgetSelection(it, prefs[MealWidgetKeys.scope].orEmpty(), prefs[MealWidgetKeys.at] ?: 0L, prefs[MealWidgetKeys.date].orEmpty()) }
            val selected = mealWidgetModel(meals, now, window, scope, selection).adjacent(direction)
            if (direction == 0 || selected == null) prefs.clear() else {
                prefs[MealWidgetKeys.id] = selected.meal.id
                prefs[MealWidgetKeys.scope] = scope
                prefs[MealWidgetKeys.date] = now.toLocalDate().toString()
                prefs[MealWidgetKeys.at] = System.currentTimeMillis()
            }
        }
        DietReminder().update(context, glanceId)
    }
}
class DietReminderReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = DietReminder() }
