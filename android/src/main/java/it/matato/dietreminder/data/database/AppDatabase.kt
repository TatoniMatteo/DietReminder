package it.matato.dietreminder.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import it.matato.dietreminder.data.database.dao.ConfigDao
import it.matato.dietreminder.data.database.dao.CourseDao
import it.matato.dietreminder.data.database.dao.DietDao
import it.matato.dietreminder.data.database.dao.FoodItemDao
import it.matato.dietreminder.data.database.dao.MealDao
import it.matato.dietreminder.data.database.dao.ShoppingListDao
import it.matato.dietreminder.data.database.entity.AppConfig
import it.matato.dietreminder.data.database.entity.Course
import it.matato.dietreminder.data.database.entity.Diet
import it.matato.dietreminder.data.database.entity.FoodItem
import it.matato.dietreminder.data.database.entity.Meal
import it.matato.dietreminder.data.database.entity.MealDefaultTime
import it.matato.dietreminder.data.database.entity.ShoppingList
import it.matato.dietreminder.data.database.entity.ShoppingListItem
import it.matato.dietreminder.data.database.entity.ShoppingListItemDay

@Database(
	entities = [
		Diet::class,
		Meal::class,
		Course::class,
		FoodItem::class,
		MealDefaultTime::class,
		AppConfig::class,
		ShoppingList::class,
		ShoppingListItem::class,
		ShoppingListItemDay::class,
	],
	version = 12,
	exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

	abstract fun dietDao(): DietDao

	abstract fun mealDao(): MealDao

	abstract fun courseDao(): CourseDao

	abstract fun foodItemDao(): FoodItemDao

	abstract fun configDao(): ConfigDao

	abstract fun shoppingListDao(): ShoppingListDao

	companion object {

        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("INSERT OR IGNORE INTO app_config (`key`, value) SELECT 'MEAL_VISIBILITY_WINDOW_MINUTES', CAST(COALESCE((SELECT nextMealWindowMinutes FROM diets WHERE isActive = 1 AND nextMealWindowMinutes BETWEEN 1 AND 1440 LIMIT 1), 90) AS TEXT)")
                db.query("SELECT value FROM app_config WHERE `key` = '_cloud.workspace'").use { cursor ->
                    if (cursor.moveToFirst()) {
                        val original = cursor.getString(0)
                        val state = Json.parseToJsonElement(original) as JsonObject
                        if (state["pending"] != null && state["pending"] != JsonNull) {
                            db.execSQL("INSERT OR IGNORE INTO app_config (`key`, value) VALUES ('_cloud.workspace.upgrade', ?)", arrayOf(original))
                            val next = JsonObject(state + ("pending" to JsonNull))
                            db.execSQL("UPDATE app_config SET value = ? WHERE `key` = '_cloud.workspace'", arrayOf(next.toString()))
                        }
                    }
                }
                val sequence = db.query("SELECT seq FROM sqlite_sequence WHERE name = 'diets'").use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }
                // Preserve descendants even when dropping the old parent triggers FK cascades.
                for (table in listOf("meals", "courses", "food_items")) {
                    db.execSQL("CREATE TEMP TABLE upgrade_$table AS SELECT * FROM $table")
                }
                db.execSQL("CREATE TABLE diets_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `uuid` TEXT NOT NULL, `name` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `disabledNotificationDays` TEXT NOT NULL)")
                db.execSQL("INSERT INTO diets_new SELECT id, uuid, name, isActive, disabledNotificationDays FROM diets")
                db.execSQL("DROP TABLE diets")
                db.execSQL("ALTER TABLE diets_new RENAME TO diets")
                db.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, ?) WHERE name = 'diets'", arrayOf(sequence))
                for (table in listOf("meals", "courses", "food_items")) {
                    db.execSQL("INSERT OR IGNORE INTO $table SELECT * FROM upgrade_$table")
                    db.execSQL("DROP TABLE upgrade_$table")
                }
            }
        }

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE courses ADD COLUMN alternativeGroup TEXT")
                db.execSQL("ALTER TABLE courses ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_list ADD COLUMN remindersEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shopping_list ADD COLUMN reminderTimeMinutes INTEGER NOT NULL DEFAULT 1080")
                db.execSQL("ALTER TABLE shopping_list_item ADD COLUMN category TEXT")
                db.execSQL("ALTER TABLE shopping_list_item ADD COLUMN purchaseDayOfWeek INTEGER")
                db.execSQL("ALTER TABLE shopping_list_item_day ADD COLUMN purchaseDayOfWeek INTEGER")
            }
        }

		fun create(context: Context, name: String = "diet.db"): AppDatabase =
			Room.databaseBuilder(
				context,
				AppDatabase::class.java,
				name
			)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // Keys are stored as strings; no schema change or destructive migration is needed.
                        db.execSQL("DELETE FROM app_config WHERE `key` IN ('HYDRATION_ENABLED', 'HYDRATION_RANGES', 'HYDRATION_DAYS', 'HYDRATION_INTERVAL')")
                    }
                })
				.addMigrations(MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
				.build()
	}
}