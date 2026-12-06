package it.matato.dietreminder.ui.screens.mealdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import it.matato.dietreminder.ui.theme.AppSpace
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import it.matato.dietreminder.ui.components.AppErrorNotice
import it.matato.dietreminder.ui.components.AppFormActions
import it.matato.dietreminder.ui.components.AppConfirmDialog
import it.matato.dietreminder.ui.components.AppSectionHeader
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.matato.dietreminder.R
import it.matato.dietreminder.data.database.entity.Course
import it.matato.dietreminder.data.database.entity.FoodItem
import it.matato.dietreminder.data.database.entity.Meal
import it.matato.dietreminder.data.database.relation.CourseWithItems
import it.matato.dietreminder.data.model.MealType
import it.matato.dietreminder.data.model.QuantityUnit
import it.matato.dietreminder.ui.dialog.TimePickerDialog
import it.matato.dietreminder.ui.theme.DietTheme
import it.matato.dietreminder.viewmodel.DietViewModel
import java.time.DayOfWeek

@Composable
fun MealDetailScreen(
	vm: DietViewModel,
	mealId: Long,
	dietId: Long,
	dayOfWeek: DayOfWeek,
	onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
	val diets by vm.diets.collectAsState()
	val mealRemindersEnabled by vm.mealRemindersEnabled.collectAsState()
	val suggestions by vm.existingFoodNames.collectAsState()

	var meal by remember { mutableStateOf<Meal?>(null) }
	var courses by remember { mutableStateOf<List<CourseWithItems>>(emptyList()) }
	var isLoading by remember { mutableStateOf(true) }

	var description by remember { mutableStateOf("") }
	var timeMinutes by remember { mutableIntStateOf(0) }
	var type by remember { mutableStateOf(MealType.LUNCH) }
	var customLabel by remember { mutableStateOf("") }
	var isNotificationEnabled by remember { mutableStateOf(true) }

	var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var baseline by remember { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    fun draftKey() = listOf(type, timeMinutes, customLabel, description, isNotificationEnabled, courses).toString()
    fun requestBack() { if (!saving) { if (draftKey() != baseline) leaving = true else onBack() } }
    BackHandler(enabled = !isLoading) { requestBack() }

	val diet = remember(diets, dietId) {
		diets.find { it.id == dietId }
	}

	LaunchedEffect(mealId, dietId, dayOfWeek) {
		val mealWithDetails = vm.getMeal(mealId)

		if (mealWithDetails != null) {
			meal = mealWithDetails.meal
			courses = mealWithDetails.courses
			description = mealWithDetails.meal.description
			timeMinutes = mealWithDetails.meal.timeMinutes
			type = mealWithDetails.meal.type
			customLabel = mealWithDetails.meal.customTypeLabel.orEmpty()
			isNotificationEnabled = mealWithDetails.meal.isNotificationEnabled
		} else {
			val defaultTime = vm.getDefaultTime(MealType.LUNCH)

			meal = Meal(
				dietId = dietId,
				dayOfWeek = dayOfWeek,
				type = MealType.LUNCH,
				timeMinutes = defaultTime,
				isNotificationEnabled = true,
			)

			courses = emptyList()
			description = ""
			type = MealType.LUNCH
			customLabel = ""
			timeMinutes = defaultTime
			isNotificationEnabled = true
		}

        baseline = draftKey()
		isLoading = false
	}

	fun saveMeal() {
		if (saving) return
		val currentMeal = meal ?: return

		val updatedMeal = currentMeal.copy(
			description = description.trim(),
			timeMinutes = timeMinutes,
			type = type,
			customTypeLabel = if (type == MealType.OTHER) {
				customLabel.trim().ifBlank { null }
			} else {
				null
			},
			isNotificationEnabled = isNotificationEnabled,
		)

        saving = true
        saveError = null
        vm.saveMeal(updatedMeal, courses) { result ->
            saving = false
            if (result.isSuccess) onBack()
            else saveError = result.exceptionOrNull()?.localizedMessage ?: context.getString(R.string.account_generic_error)
        }
	}

	fun deleteMeal() {
		if (mealId == 0L) {
			return
		}

		vm.deleteMeal(mealId)
		onBack()
	}

	fun addCourse() {
		val currentMeal = meal ?: return

		courses = courses + CourseWithItems(
			course = Course(
				mealId = currentMeal.id,
				order = courses.size,
			),
			items = emptyList(),
		)
	}

	val isDayNotificationEnabled = diet?.isDayNotificationEnabled(dayOfWeek) != false
	val isNotificationSwitchEnabled = mealRemindersEnabled && isDayNotificationEnabled

	MealDetailContent(
        saving = saving,
        saveError = saveError,
		isLoading = isLoading,
		isNew = mealId == 0L,
		type = type,
		timeMinutes = timeMinutes,
		customLabel = customLabel,
		description = description,
		isNotificationEnabled = isNotificationEnabled,
		isNotificationSwitchEnabled = isNotificationSwitchEnabled,
		courses = courses,
		suggestions = suggestions,
		onBack = ::requestBack,
		onSave = ::saveMeal,
		onDelete = ::deleteMeal,
		onTimeClick = { showTimePicker = true },
		onTypeChange = { newType ->
			type = newType
			timeMinutes = vm.getDefaultTime(newType)
		},
		onCustomLabelChange = { customLabel = it },
		onDescriptionChange = { description = it },
		onNotificationEnabledChange = { isNotificationEnabled = it },
        onAddAlternative = { index ->
            val group = courses[index].course.alternativeGroup ?: java.util.UUID.randomUUID().toString()
            courses = courses.mapIndexed { i, row -> if (i == index) row.copy(course = row.course.copy(alternativeGroup = group)) else row } + CourseWithItems(Course(mealId = mealId, order = courses.size, alternativeGroup = group), emptyList())
        },
		onAddCourse = ::addCourse,
		onUpdateCourse = { index, updated ->
			courses = courses.toMutableList().apply {
				set(index, updated)
			}
		},
		onDeleteCourse = { index ->
			courses = courses.toMutableList().apply {
				removeAt(index)
			}
		},
	)

    if (leaving) AppConfirmDialog(stringResource(R.string.meal_discard_title), stringResource(R.string.meal_discard_message),
        stringResource(R.string.meal_discard_action), onConfirm = onBack, onClose = { leaving = false })

	if (showTimePicker) {
		TimePickerDialog(
			title = stringResource(R.string.meal_time),
			initialTimeMinutes = timeMinutes,
			onDismiss = {
				showTimePicker = false
			},
			onTimeSelected = { selectedTime ->
				timeMinutes = selectedTime
				showTimePicker = false
			},
		)
	}
}

@Composable
fun MealDetailContent(
    saving: Boolean = false,
    saveError: String? = null,
	isLoading: Boolean,
	isNew: Boolean,
	type: MealType,
	timeMinutes: Int,
	customLabel: String,
	description: String,
	isNotificationEnabled: Boolean,
	isNotificationSwitchEnabled: Boolean,
	courses: List<CourseWithItems>,
	suggestions: List<String> = emptyList(),
	onBack: () -> Unit,
	onSave: () -> Unit,
	onDelete: () -> Unit,
	onTimeClick: () -> Unit,
	onTypeChange: (MealType) -> Unit,
	onCustomLabelChange: (String) -> Unit,
	onDescriptionChange: (String) -> Unit,
	onNotificationEnabledChange: (Boolean) -> Unit,
    onAddAlternative: (Int) -> Unit = {},
	onAddCourse: () -> Unit,
	onUpdateCourse: (Int, CourseWithItems) -> Unit,
	onDeleteCourse: (Int) -> Unit,
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(saveError) { if (saveError != null) listState.scrollToItem(0) }
    var deleting by remember { mutableStateOf(false) }
    if (deleting) AppConfirmDialog(stringResource(R.string.delete), stringResource(R.string.meal_delete_confirmation),
        stringResource(R.string.delete), onConfirm = { deleting = false; onDelete() }, onClose = { deleting = false })
    androidx.compose.runtime.CompositionLocalProvider(it.matato.dietreminder.ui.LocalOfflineMode provides
        (it.matato.dietreminder.ui.LocalOfflineMode.current || saving)) {

	Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {},
    ) { padding ->
		if (isLoading) {
			Box(
				modifier = Modifier
					.fillMaxSize()
					.padding(padding).imePadding(),
				contentAlignment = Alignment.Center,
			) {
				CircularProgressIndicator()
			}
		} else {
			LazyColumn(state = listState,
				modifier = Modifier
					.testTag("meal_detail_list")
					.fillMaxSize()
					.padding(padding).imePadding(),
				verticalArrangement = Arrangement.spacedBy(AppSpace.section),
				contentPadding = PaddingValues(
					start = AppSpace.screen,
					end = AppSpace.screen,
					top = AppSpace.group,
					bottom = AppSpace.section,
				),
			) {
                item {
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        androidx.compose.material3.TextButton(onClick = onBack, enabled = !saving) { androidx.compose.material3.Text(stringResource(R.string.back)) }
                        if (!isNew) androidx.compose.material3.TextButton(onClick = { deleting = true }, enabled = !saving && !it.matato.dietreminder.ui.LocalOfflineMode.current) {
                            androidx.compose.material3.Text(stringResource(R.string.delete), color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                        }
                    }
					MealHeader(
                        showActions = false,
						isNew = isNew,
						type = type,
						timeMinutes = timeMinutes,
						onBack = onBack,
						onSave = onSave,
						onDelete = onDelete,
					)
				}

                item { AppSectionHeader(stringResource(R.string.meal_data)) }
                if (saveError != null) item { AppErrorNotice(saveError) }
				item {
					MealInformationSection(
						timeMinutes = timeMinutes,
						onTimeClick = onTimeClick,
						type = type,
						onTypeChange = onTypeChange,
						isNotificationEnabled = isNotificationEnabled,
						onNotificationEnabledChange = onNotificationEnabledChange,
						isNotificationSwitchEnabled = isNotificationSwitchEnabled,
					)
				}

				if (type == MealType.OTHER) {
					item {
						CustomLabelField(
							value = customLabel,
							onValueChange = onCustomLabelChange,
						)
					}
				}

				item {
					MealNotesSection(
						description = description,
						onDescriptionChange = onDescriptionChange,
					)
				}

				item {
					CoursesHeader(count = courses.size)
				}

				if (courses.isEmpty()) {
					item {
						EmptyCourses(
							onAddCourse = onAddCourse,
						)
					}
				} else {
					item {
						CoursesList(
                            onAddAlternative = onAddAlternative,
                            courses = courses,
							suggestions = suggestions,
							onUpdate = onUpdateCourse,
							onDelete = onDeleteCourse,
							onAddCourse = onAddCourse,
						)
					}
				}
                item {
                    AppFormActions(stringResource(if (isNew) R.string.meal_create else R.string.meal_save_changes),
                        stringResource(R.string.cancel), onSave, onBack, busy = saving,
                        enabled = !it.matato.dietreminder.ui.LocalOfflineMode.current)
                }

			}
		}
	}
}
}

@Preview(showBackground = true)
@Composable
private fun MealDetailContentPreview() {
	DietTheme {
		MealDetailContent(
			isLoading = false,
			isNew = false,
			type = MealType.LUNCH,
			timeMinutes = 780,
			customLabel = "",
			description = "Test notes",
			isNotificationEnabled = true,
			isNotificationSwitchEnabled = true,
			courses = listOf(
				CourseWithItems(
					course = Course(id = 1, mealId = 1, name = "Pasta", order = 0),
					items = listOf(
						FoodItem(
							id = 1,
							courseId = 1,
							name = "Spaghetti",
							amount = "100",
							unit = QuantityUnit.GRAMS,
							order = 0)
					)
				)
			),
			onBack = {},
			onSave = {},
			onDelete = {},
			onTimeClick = {},
			onTypeChange = {},
			onCustomLabelChange = {},
			onDescriptionChange = {},
			onNotificationEnabledChange = {},
			onAddCourse = {},
			onUpdateCourse = { _, _ -> },
			onDeleteCourse = {},
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun MealDetailContentLoadingPreview() {
	DietTheme {
		MealDetailContent(
			isLoading = true,
			isNew = true,
			type = MealType.BREAKFAST,
			timeMinutes = 480,
			customLabel = "",
			description = "",
			isNotificationEnabled = true,
			isNotificationSwitchEnabled = true,
			courses = emptyList(),
			onBack = {},
			onSave = {},
			onDelete = {},
			onTimeClick = {},
			onTypeChange = {},
			onCustomLabelChange = {},
			onDescriptionChange = {},
			onNotificationEnabledChange = {},
			onAddCourse = {},
			onUpdateCourse = { _, _ -> },
			onDeleteCourse = {},
		)
	}
}
