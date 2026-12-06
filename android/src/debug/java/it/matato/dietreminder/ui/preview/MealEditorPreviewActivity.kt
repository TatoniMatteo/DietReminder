package it.matato.dietreminder.ui.preview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import it.matato.dietreminder.data.database.entity.Course
import it.matato.dietreminder.data.database.entity.FoodItem
import it.matato.dietreminder.data.database.relation.CourseWithItems
import it.matato.dietreminder.data.model.MealType
import it.matato.dietreminder.data.model.QuantityUnit
import it.matato.dietreminder.ui.screens.mealdetail.MealDetailContent
import it.matato.dietreminder.ui.theme.DietTheme
import it.matato.dietreminder.ui.theme.LocalCompactLayout

/** Debug-only activity: real editor content with local demo state, no persistence. */
class MealEditorPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isNew = intent.getBooleanExtra("new", false)
        setContent {
            var courses by remember { mutableStateOf(if (isNew) emptyList() else listOf(
                CourseWithItems(Course(id = 1, mealId = 1, name = "Pasta al pomodoro", description = "Cuocere e condire.", alternativeGroup = "preview"),
                    listOf(FoodItem(id = 1, courseId = 1, name = "Pasta integrale", amount = "80", unit = QuantityUnit.GRAMS))),
                CourseWithItems(Course(id = 2, mealId = 1, name = "Riso alle verdure", alternativeGroup = "preview", order = 1), emptyList())
            )) }
            var type by remember { mutableStateOf(MealType.LUNCH) }
            var custom by remember { mutableStateOf("") }
            var description by remember { mutableStateOf("Una preparazione semplice.") }
            var notifications by remember { mutableStateOf(true) }
            var error by remember { mutableStateOf<String?>(null) }
            DietTheme(darkTheme = false) {
                CompositionLocalProvider(LocalCompactLayout provides true) {
                    Surface(modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars)) {
                        Column {
                            Text("Anteprima R6 · Solo sviluppo · Dati locali", style = MaterialTheme.typography.bodySmall)
                            MealDetailContent(isLoading = false, isNew = isNew, type = type, timeMinutes = 780,
                                customLabel = custom, description = description, isNotificationEnabled = notifications,
                                isNotificationSwitchEnabled = true, courses = courses, saveError = error,
                                onBack = { finish() }, onSave = { error = "Salvataggio di anteprima non riuscito. La bozza è conservata." },
                                onDelete = {}, onTimeClick = {}, onTypeChange = { type = it },
                                onCustomLabelChange = { custom = it }, onDescriptionChange = { description = it },
                                onNotificationEnabledChange = { notifications = it },
                                onAddAlternative = { index ->
                                    val group = courses[index].course.alternativeGroup ?: "preview-$index"
                                    courses = courses.mapIndexed { i, c -> if (i == index) c.copy(course = c.course.copy(alternativeGroup = group)) else c } +
                                        CourseWithItems(Course(mealId = 1, name = "", alternativeGroup = group, order = courses.size), emptyList())
                                },
                                onAddCourse = { courses = courses + CourseWithItems(Course(mealId = 1, name = "", order = courses.size), emptyList()) },
                                onUpdateCourse = { index, value -> courses = courses.mapIndexed { i, row -> if (i == index) value else row } },
                                onDeleteCourse = { index -> courses = courses.filterIndexed { i, _ -> i != index } })
                        }
                    }
                }
            }
        }
    }
}
