package it.matato.dietreminder.ui.screens.mealdetail

import it.matato.dietreminder.ui.theme.AppSpace
import it.matato.dietreminder.ui.components.AppCard
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import it.matato.dietreminder.ui.theme.AppMotion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import it.matato.dietreminder.ui.icons.AppIcons as Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.data.database.entity.Course
import it.matato.dietreminder.data.database.entity.FoodItem
import it.matato.dietreminder.data.database.relation.CourseWithItems
import it.matato.dietreminder.data.model.QuantityUnit
import it.matato.dietreminder.ui.components.IconContainer
import it.matato.dietreminder.ui.components.SectionTitle
import it.matato.dietreminder.ui.LocalOfflineMode
import it.matato.dietreminder.ui.theme.DietTheme

@Composable
fun CoursesHeader(count: Int) {
	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
	) {
		SectionTitle(
			title = stringResource(R.string.courses),
			icon = Icons.Rounded.Restaurant,
			modifier = Modifier.weight(1f),
		)

		Box(
			modifier = Modifier
				.clip(MaterialTheme.shapes.small)
				.background(MaterialTheme.colorScheme.surfaceVariant)
				.padding(
					horizontal = 10.dp,
					vertical = 5.dp,
				),
		) {
			Text(
				text = count.toString(),
				style = MaterialTheme.typography.labelMedium,
				fontWeight = FontWeight.Bold,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
			)
		}
	}
}

@Composable
fun CoursesList(
	courses: List<CourseWithItems>,
	suggestions: List<String> = emptyList(),
	onUpdate: (Int, CourseWithItems) -> Unit,
	onDelete: (Int) -> Unit,
    onAddAlternative: (Int) -> Unit = {},
	onAddCourse: () -> Unit,
) {
    val isOffline = LocalOfflineMode.current
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        courses.forEachIndexed { index, course ->
            AppCard(Modifier.fillMaxWidth()) {
                if (course.course.alternativeGroup != null) Text(stringResource(R.string.meal_alternative), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                CourseListItem(index, course, suggestions, onUpdate = { onUpdate(index, it) }, onDelete = { onDelete(index) })
                TextButton(onClick = { onAddAlternative(index) }, enabled = !isOffline, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.add_course_alternative))
                }
            }
        }
        TextButton(onClick = onAddCourse, enabled = !isOffline) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_course))
        }
    }
}

@Composable
fun EmptyCourses(
	onAddCourse: () -> Unit,
) {
    val isOffline = LocalOfflineMode.current
    it.matato.dietreminder.ui.components.AppEmptyState(
        stringResource(R.string.courses), stringResource(R.string.add_course),
        it.matato.dietreminder.ui.components.AppIllustration.EmptyMeal,
        action = { it.matato.dietreminder.ui.components.AppButton(stringResource(R.string.add_course), onAddCourse, enabled = !isOffline) })
}

@Preview(showBackground = true)
@Composable
private fun CoursesHeaderPreview() {
	DietTheme {
		CoursesHeader(count = 2)
	}
}

@Preview(showBackground = true)
@Composable
private fun CoursesListPreview() {
	DietTheme {
		CoursesList(
			courses = listOf(
				CourseWithItems(
					course = Course(id = 1, mealId = 1, name = "Course 1"),
					items = listOf(
						FoodItem(id = 1, courseId = 1, name = "Item 1", amount = "100", unit = QuantityUnit.GRAMS),
					),
				),
				CourseWithItems(
					course = Course(id = 2, mealId = 1, name = "Course 2"),
					items = emptyList(),
				),
			),
			onUpdate = { _, _ -> },
			onDelete = {},
			onAddCourse = {},
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun EmptyCoursesPreview() {
	DietTheme {
		EmptyCourses(onAddCourse = {})
	}
}
