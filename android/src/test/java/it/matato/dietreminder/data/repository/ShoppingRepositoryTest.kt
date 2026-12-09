package it.matato.dietreminder.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject
import androidx.test.core.app.ApplicationProvider
import it.matato.dietreminder.TestDietApplication
import it.matato.dietreminder.data.database.AppDatabase
import it.matato.dietreminder.data.database.entity.*
import it.matato.dietreminder.data.repository.room.RoomShoppingListRepository
import it.matato.dietreminder.data.sync.WorkspaceCache
import it.matato.dietreminder.common.model.WorkspaceSnapshot
import it.matato.dietreminder.common.model.CloudDiet
import it.matato.dietreminder.common.model.WorkspacePutRequest
import it.matato.dietreminder.common.model.WorkspaceDto
import it.matato.dietreminder.common.model.WorkspaceRequestStatus
import it.matato.dietreminder.common.model.WorkspaceAck
import it.matato.dietreminder.data.sync.PendingWorkspace
import it.matato.dietreminder.data.sync.SyncState
import it.matato.dietreminder.data.sync.SyncJournal
import it.matato.dietreminder.data.sync.WorkspaceSync
import it.matato.dietreminder.data.sync.TestWorkspaceApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestDietApplication::class)
class ShoppingRepositoryTest {
    @Test fun movingAllocationsAndTogglingParentsPreservesQuantitiesAndSyncMetadata() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Application>(),AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao=db.shoppingListDao()
            val repo=RoomShoppingListRepository(db,dao,db.dietDao(),db.mealDao())
            val list=repo.createShoppingList("Spesa",null, emptyList())
            val item=dao.insertItem(ShoppingListItem(shoppingListId=list,name="Insalata",isFresh=true,category="Orto"))
            dao.insertItemDays(listOf(ShoppingListItemDay(id=1,shoppingListItemId=item,dayOfWeek=DayOfWeek.MONDAY,amount="150"),ShoppingListItemDay(id=2,shoppingListItemId=item,dayOfWeek=DayOfWeek.TUESDAY,amount="200")))
            repo.moveShoppingPurchase(item,1,DayOfWeek.SUNDAY)
            repo.toggleShoppingListItemBought(item,true)
            repo.updateShoppingReminders(list,true,1110)
            val snapshot=WorkspaceCache(db).read()
            assertEquals(1,snapshot.days.first().dayOfWeek)
            assertEquals(7,snapshot.days.first().purchaseDayOfWeek)
            assertEquals("150",snapshot.days.first().amount)
            assertTrue(snapshot.days.all { it.isBought })
            assertEquals("Orto",snapshot.items.first().category)
            assertEquals(1110,snapshot.lists.first().reminderTimeMinutes)
            repo.toggleShoppingListItemDayBought(1,false)
            assertFalse(WorkspaceCache(db).read().items.first().isBought)
        } finally { db.close() }
    }
    @Test fun schemaElevenUpgrade() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val json = kotlinx.serialization.json.Json { encodeDefaults = true }
        for (scenario in listOf("confirmed", "unconfirmed", "clean", "new-edits", "mismatched")) {
            val name = "upgrade-$scenario.db"
            context.deleteDatabase(name)
            val original = AppDatabase.create(context, name)
            val cached = WorkspaceSnapshot(
                diets = listOf(CloudDiet(1, "diet", "Local", isActive = true)))
            original.withTransaction { WorkspaceCache(original).replace(cached) }
            original.dietDao().insert(Diet(id = 100, uuid = "deleted", name = "Deleted"))
            original.dietDao().delete(100)
            val pending = PendingWorkspace(2,
                WorkspacePutRequest(4, "original-request", cached))
            val state = SyncState(baseVersion = 4,
                generation = if (scenario == "new-edits") 3 else 2,
                acknowledgedGeneration = if (scenario == "clean") 2 else 1,
                pending = pending.takeUnless { scenario == "clean" })
            val raw = json.encodeToString(state)
                .replace("\"schemaVersion\":4", "\"schemaVersion\":3")
                .replace("\"name\":\"Local\"", "\"name\":\"Local\",\"nextMealWindowMinutes\":45")
            val oldSnapshot = kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject["pending"]
                ?.takeIf { it != kotlinx.serialization.json.JsonNull }?.jsonObject?.get("request")?.jsonObject?.get("snapshot")
            val hash = java.security.MessageDigest.getInstance("SHA-256").digest(oldSnapshot.toString().toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            original.configDao().insertConfig(AppConfig("_cloud.workspace", raw))
            if (scenario == "clean") original.configDao().insertConfig(AppConfig(ConfigKey.MEAL_VISIBILITY_WINDOW_MINUTES, "30"))
            original.close()
            val sqlite = android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path,
                null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)
            sqlite.execSQL("ALTER TABLE diets ADD COLUMN nextMealWindowMinutes INTEGER NOT NULL DEFAULT 45")
            if (scenario != "clean") sqlite.execSQL("DELETE FROM app_config WHERE `key` = 'MEAL_VISIBILITY_WINDOW_MINUTES'")
            sqlite.version = 11
            sqlite.close()
            val upgraded = AppDatabase.create(context, name)
            try {
                val expectedWindow = if (scenario == "clean") 30 else 45
                assertEquals(expectedWindow.toString(), upgraded.configDao().getConfig("MEAL_VISIBILITY_WINDOW_MINUTES")?.value)
                val journal = SyncJournal(upgraded)
                if (scenario != "clean") assertEquals(raw, upgraded.configDao().getConfig("_cloud.workspace.upgrade")?.value)
                val remote = WorkspaceDto(6,
                    cached.copy(diets = listOf(cached.diets.single().copy(name = "Remote")), mealVisibilityWindowMinutes = expectedWindow))
                val api = object : TestWorkspaceApi() {
                    override suspend fun workspaceRequest(id: String): WorkspaceRequestStatus {
                        assertEquals("original-request", id)
                        return WorkspaceRequestStatus(
                            if (scenario == "unconfirmed") null else WorkspaceAck(5, id),
                            if (scenario == "mismatched") "different-payload" else hash, 4L)
                    }
                    override suspend fun putWorkspace(request: WorkspacePutRequest): WorkspaceAck = error("Must not replay or overwrite during upgrade")
                }
                api.remote = remote
                assertTrue(WorkspaceSync(journal, api).run())
                if (scenario == "confirmed" || scenario == "clean") {
                    assertNull(journal.state().conflictVersion)
                    assertEquals(6L, journal.state().baseVersion)
                    assertEquals("Remote", upgraded.dietDao().get(1)?.name)
                    assertNull(upgraded.configDao().getConfig("_cloud.workspace.upgrade"))
                } else {
                    assertEquals(6L, journal.state().conflictVersion)
                    assertEquals("Local", upgraded.dietDao().get(1)?.name)
                    assertEquals(raw, upgraded.configDao().getConfig("_cloud.workspace.upgrade")?.value)
                }
                assertEquals(101L, upgraded.dietDao().insert(Diet(uuid = "next", name = "Next")))
            } finally { upgraded.close(); context.deleteDatabase(name) }
        }
    }

    @Test fun schemaNineMigratesWithoutDroppingExistingShoppingData() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<Application>()
        val name="shopping-migration-test.db"
        context.deleteDatabase(name)
        val original=AppDatabase.create(context,name)
        original.shoppingListDao().insertList(ShoppingList(id=1,name="Da conservare"))
        original.shoppingListDao().insertItem(ShoppingListItem(id=1,shoppingListId=1,name="Mele",amount="2"))
        original.dietDao().insert(Diet(id=1, uuid="legacy-diet", name="Piano"))
        original.mealDao().insert(Meal(id=1, dietId=1, dayOfWeek=DayOfWeek.MONDAY, type=it.matato.dietreminder.data.model.MealType.LUNCH, timeMinutes=720))
        original.courseDao().insert(Course(id=1, mealId=1, name="Pasta"))
        original.foodItemDao().insert(FoodItem(id=1, courseId=1, name="Pasta", amount="80"))
        original.close()
        val sqlite=android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path,null,android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)
        sqlite.execSQL("PRAGMA foreign_keys=OFF")
        val definitions=mapOf(
            "shopping_list" to "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `dietId` INTEGER",
            "shopping_list_item" to "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shoppingListId` INTEGER NOT NULL, `name` TEXT NOT NULL, `amount` TEXT NOT NULL, `unit` TEXT NOT NULL, `isBought` INTEGER NOT NULL, `isCustom` INTEGER NOT NULL, `isFresh` INTEGER NOT NULL, `dayOfWeek` INTEGER, FOREIGN KEY(`shoppingListId`) REFERENCES `shopping_list`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE",
            "shopping_list_item_day" to "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shoppingListItemId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `amount` TEXT NOT NULL, `unit` TEXT NOT NULL, `isBought` INTEGER NOT NULL, FOREIGN KEY(`shoppingListItemId`) REFERENCES `shopping_list_item`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"
        )
        for ((table,definition) in definitions) {
            val columns=definition.substringBefore(", FOREIGN KEY").split(", ").map { it.substringBefore(' ') }.joinToString(",")
            sqlite.execSQL("CREATE TABLE ${table}_old ($definition)")
            sqlite.execSQL("INSERT INTO ${table}_old ($columns) SELECT $columns FROM $table")
            sqlite.execSQL("DROP TABLE $table")
            sqlite.execSQL("ALTER TABLE ${table}_old RENAME TO $table")
        }
        sqlite.execSQL("CREATE INDEX index_shopping_list_item_shoppingListId ON shopping_list_item(shoppingListId)")
        sqlite.execSQL("CREATE INDEX index_shopping_list_item_day_shoppingListItemId ON shopping_list_item_day(shoppingListItemId)")
        sqlite.execSQL("CREATE TABLE courses_old (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mealId` INTEGER NOT NULL, `name` TEXT NOT NULL, `order` INTEGER NOT NULL, FOREIGN KEY(`mealId`) REFERENCES `meals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
        sqlite.execSQL("INSERT INTO courses_old SELECT id,mealId,name,`order` FROM courses")
        sqlite.execSQL("DROP TABLE courses")
        sqlite.execSQL("ALTER TABLE courses_old RENAME TO courses")
        sqlite.execSQL("CREATE INDEX index_courses_mealId ON courses(mealId)")
        sqlite.execSQL("ALTER TABLE diets ADD COLUMN nextMealWindowMinutes INTEGER NOT NULL DEFAULT 90")
        sqlite.version=9
        sqlite.close()
        val migrated=AppDatabase.create(context,name)
        try {
            val snapshot=WorkspaceCache(migrated).read()
            assertEquals("Da conservare",snapshot.lists.single().name)
            assertEquals("Mele",snapshot.items.single().name)
            assertEquals("Pasta",snapshot.courses.single().name)
            assertNull(snapshot.courses.single().alternativeGroup)
            assertEquals("",snapshot.courses.single().description)
            assertEquals("80",snapshot.foods.single().amount)
            assertFalse(snapshot.lists.single().remindersEnabled)
            assertNull(snapshot.items.single().category)
        } finally { migrated.close();context.deleteDatabase(name) }
    }
}
