package it.matato.dietreminder.backend

import it.matato.dietreminder.backend.auth.*
import it.matato.dietreminder.backend.shared.SharedResourceService
import it.matato.dietreminder.backend.shared.SharedOperationService
import it.matato.dietreminder.client.BackendClient
import it.matato.dietreminder.client.UserService
import it.matato.dietreminder.common.model.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder
import org.springframework.transaction.support.TransactionTemplate
import retrofit2.HttpException
import java.util.UUID

@SpringBootTest(classes = [DietBackendApplication::class], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["collaboration.api-enabled=true", "collaboration.promotion-enabled=true", "auth.attempt-limit=1000", "auth.notifications.poll-ms=3600000", "google.client-id=test-client"])
@Import(PostgresTestConfiguration::class)
class SharedResourceIntegrationTest {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var creation: AccountCreationService
    @Autowired private lateinit var resources: SharedResourceService
    @Autowired private lateinit var operations: SharedOperationService
    @Autowired private lateinit var transaction: TransactionTemplate
    @org.springframework.boot.test.mock.mockito.MockBean private lateinit var mail: org.springframework.mail.javamail.JavaMailSender
    @org.springframework.boot.test.mock.mockito.MockBean(name = "googleJwtDecoder") private lateinit var googleJwt: org.springframework.security.oauth2.jwt.JwtDecoder
    private val sent = java.util.concurrent.ConcurrentLinkedQueue<jakarta.mail.internet.MimeMessage>()
    private lateinit var a: SessionDto
    private lateinit var b: SessionDto
    private lateinit var c: SessionDto
    private val password = "A synthetic password 123!"
    private fun user(session: SessionDto? = null): UserService = BackendClient.create("http://localhost:$port/", tokenProvider = { session?.token })
    private fun shared(session: SessionDto? = null) = BackendClient.createShared("http://localhost:$port/", tokenProvider = { session?.token })
    private fun fields(vararg values: Pair<String, JsonElement>) = JsonObject(mapOf(*values))
    private fun update(id: String, vararg values: Pair<String, JsonElement>) = SharedOperationDto(SharedOperationType.UPDATE_FIELDS, id, fields = fields(*values))
    private fun request(base: Long, vararg operations: SharedOperationDto, id: String = UUID.randomUUID().toString()) = SharedOperationsRequest(id, base, operations.toList())
    private fun error(code: Int, action: suspend () -> Unit): ApiErrorDto {
        val ex = assertThrows(HttpException::class.java) { runBlocking { action() } }
        assertEquals(code, ex.code())
        return Json.decodeFromString(ex.response()!!.errorBody()!!.string())
    }
    private fun snapshot() = WorkspaceSnapshot(
        mealVisibilityWindowMinutes = 45,
        diets = listOf(CloudDiet(1, "diet-uuid", "Diet", isActive = true, disabledNotificationDays = "SUNDAY")),
        meals = listOf(CloudMeal(1, 1, 1, MealType.LUNCH, 720, isNotificationEnabled = false)),
        courses = listOf(CloudCourse(1, 1, "Lunch")), foods = listOf(CloudFood(1, 1, "Rice", "80")),
        lists = listOf(CloudShoppingList(1, "Shopping", 1, 1, true, 1080)),
        items = listOf(CloudShoppingItem(1, 1, "Rice", "150", isFresh = true), CloudShoppingItem(2, 1, "Oil", "20")),
        days = listOf(CloudShoppingDay(1, 1, 1, "80"), CloudShoppingDay(2, 1, 2, "70")))
    @BeforeEach fun prepare() = runBlocking<Unit> {
        sent.clear()
        org.mockito.Mockito.`when`(mail.createMimeMessage()).thenAnswer { jakarta.mail.internet.MimeMessage(jakarta.mail.Session.getInstance(java.util.Properties())) }
        org.mockito.Mockito.doAnswer { invocation -> sent.add(invocation.getArgument(0)); null }.`when`(mail).send(org.mockito.ArgumentMatchers.any(jakarta.mail.internet.MimeMessage::class.java))
        jdbc.update("UPDATE account_administration_guard SET initialized=false,active_admin_count=0 WHERE id=1")
        jdbc.execute("TRUNCATE accounts CASCADE")
        val encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()
        suspend fun create(name: String): SessionDto {
            creation.create(AccountEntity(UUID.randomUUID().toString(), "${name.lowercase()}@example.test", encoder.encode(password), name,
                emailVerified = true, enrollmentStatus = "APPROVED"))
            return user().login(LoginRequest("${name.lowercase()}@example.test", password))
        }
        a = create("Alice"); b = create("Bob"); c = create("Carol")
        user(a).putWorkspace(WorkspacePutRequest(0, "seed", snapshot()))
    }
    @Test fun promotionAndAccess() = runBlocking<Unit> {
        error(401) { shared().list() }
        val reserved = resources.reserve(a.account.userId, SharedResourceType.DIET, 1)
        assertEquals(reserved, resources.reserve(a.account.userId, SharedResourceType.DIET, 1))
        assertEquals(snapshot(), user(a).getWorkspace().snapshot)
        assertTrue(shared(a).list().isEmpty())
        error(404) { shared(a).get(reserved) }
        assertThrows(IllegalStateException::class.java) { transaction.execute {
            resources.promote(a.account.userId, SharedResourceType.DIET, 1, 1, b.account.userId, SharedRole.EDITOR)
            throw IllegalStateException("Rollback the complete promotion")
        } }
        assertEquals(snapshot(), user(a).getWorkspace().snapshot)
        assertTrue(shared(b).list().isEmpty())
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM resource_mappings", Long::class.java)!!)
        val latest = snapshot().copy(diets = snapshot().diets.map { it.copy(name = "Updated before sharing") })
        user(a).putWorkspace(WorkspacePutRequest(1, "last-private-edit", latest))
        val stale = assertThrows(it.matato.dietreminder.backend.error.ApiException::class.java) {
            resources.promote(a.account.userId, SharedResourceType.DIET, 1, 1, b.account.userId, SharedRole.EDITOR)
        }
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, stale.status)
        val id = resources.promote(a.account.userId, SharedResourceType.DIET, 1, 2, b.account.userId, SharedRole.EDITOR)
        resources.promote(a.account.userId, SharedResourceType.DIET, 1, 3, c.account.userId, SharedRole.VIEWER)
        assertEquals(JsonPrimitive("Updated before sharing"), shared(a).get(id).entities.single { it.type == SharedEntityType.DIET }.fields["name"])
        val private = user(a).getWorkspace()
        assertTrue(private.snapshot.diets.isEmpty()); assertTrue(private.snapshot.meals.isEmpty())
        assertNull(private.snapshot.lists.single().dietId)
        assertEquals(listOf(id), private.snapshot.sharedResourceIds)
        assertEquals(45, private.snapshot.mealVisibilityWindowMinutes)
        val ownerPrefs = shared(a).preferences(id)
        assertTrue(ownerPrefs.active); assertEquals("SUNDAY", ownerPrefs.disabledNotificationDays)
        assertFalse(ownerPrefs.meals.single().notificationEnabled)
        assertEquals(SharedRole.EDITOR, shared(b).get(id).role)
        val meal = shared(c).get(id).entities.single { it.type == SharedEntityType.MEAL }
        assertEquals(720, meal.fields.getValue("referenceTimeMinutes").jsonPrimitive.int)
        val viewerPrefs = shared(c).preferences(id, SharedPreferencesRequest(0, SharedPreferencesDto(active = true,
            meals = listOf(PersonalMealPreferenceDto(meal.id, 780)))))
        shared(a).operations(id, request(1, update(meal.id, "referenceTimeMinutes" to JsonPrimitive(730))))
        assertEquals(780, shared(c).preferences(id).meals.single().personalTimeMinutes)
        assertEquals(viewerPrefs.revision, shared(c).preferences(id).revision)
        error(403) { shared(c).operations(id, request(2, update(meal.id, "description" to JsonPrimitive("Denied")))) }
        error(403) { shared(b).member(id, c.account.userId, SharedMemberRequest(SharedRole.EDITOR)) }
        assertEquals(3, shared(c).members(id).size)
        assertTrue(shared(c).members(id).none { it.name.contains('@') })
        assertEquals("WORKSPACE_CLIENT_OUTDATED", error(409) { user(a).putWorkspace(WorkspacePutRequest(0, "seed", snapshot())) }.code)
        assertEquals("RESOURCE_ALREADY_PROMOTED", error(409) { user(a).putWorkspace(WorkspacePutRequest(private.version, "restore", snapshot().copy(collaborationVersion = 1, sharedResourceIds = listOf(id)))) }.code)
        val root = shared(a).get(id).entities.single { it.type == SharedEntityType.DIET }
        val edit = request(2, update(root.id, "name" to JsonPrimitive("Edited")), id = "editor-change")
        shared(b).operations(id, edit)
        jdbc.update("UPDATE accounts SET permissions='WORKSPACE_READ' WHERE id=?", b.account.userId)
        error(403) { shared(b).operations(id, edit) }
        val beforeDeletion = shared(c).preferences(id)
        val currentResource = shared(a).get(id)
        shared(a).operations(id, request(currentResource.revision, SharedOperationDto(SharedOperationType.DELETE_ENTITY, meal.id)))
        val afterDeletion = shared(c).preferences(id)
        assertTrue(afterDeletion.meals.isEmpty())
        assertEquals(beforeDeletion.revision + 1, afterDeletion.revision)
        shared(a).revoke(id, c.account.userId)
        error(404) { shared(c).get(id) }
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM resource_preferences WHERE resource_id=? AND account_id=?", Long::class.java, id, c.account.userId)!!)
        shared(a).makePrivate(id)
        assertEquals(1, shared(a).members(id).size)
        error(404) { shared(b).get(id) }
        assertTrue(shared(a).preferences(id).meals.isEmpty())
        assertEquals(ownerPrefs.disabledNotificationDays, shared(a).preferences(id).disabledNotificationDays)
        shared(a).delete(id)
        error(404) { shared(a).get(id) }
        assertEquals(2, user(a).getWorkspace().snapshot.items.size)
        error(409) { user(a).putWorkspace(WorkspacePutRequest(user(a).getWorkspace().version, "resurrect", snapshot().copy(collaborationVersion = 1))) }
        val remaining = user(a).getWorkspace()
        val temporary = remaining.snapshot.copy(diets = listOf(CloudDiet(2, "temporary", "Temporary")))
        user(a).putWorkspace(WorkspacePutRequest(remaining.version, "temporary", temporary))
        val pending = resources.reserve(a.account.userId, SharedResourceType.DIET, 2)
        val invitation = UUID.randomUUID().toString()
        jdbc.update("INSERT INTO resource_invitations(id,resource_id,invitation_type,recipient_email,creator_account_id,member_role,invitation_status,created_at,updated_at,expires_at) VALUES (?,?,'EMAIL','carol@example.test',?,'VIEWER','PENDING',1,1,10000000000000)", invitation, pending, a.account.userId)
        user(a).putWorkspace(WorkspacePutRequest(remaining.version + 1, "delete-temporary", remaining.snapshot))
        assertEquals("REVOKED", jdbc.queryForObject("SELECT invitation_status FROM resource_invitations WHERE id=?", String::class.java, invitation))
        error(409) { user(a).putWorkspace(WorkspacePutRequest(remaining.version + 2, "revive-temporary", temporary)) }
    }

    @Test fun operationsAndConflicts() = runBlocking<Unit> {
        val id = resources.promote(a.account.userId, SharedResourceType.SHOPPING_LIST, 1, 1, b.account.userId, SharedRole.EDITOR)
        resources.promote(a.account.userId, SharedResourceType.SHOPPING_LIST, 1, 2, c.account.userId, SharedRole.VIEWER)
        val first = shared(a).get(id)
        assertEquals(1, user(a).getWorkspace().snapshot.diets.size)
        assertTrue(user(a).getWorkspace().snapshot.lists.isEmpty())
        assertNotNull(first.sourceDietId)
        assertNull(shared(b).get(id).sourceDietId)
        val diet = resources.promote(a.account.userId, SharedResourceType.DIET, 1, 2, c.account.userId, SharedRole.VIEWER)
        assertEquals(first.sourceDietId, diet)
        assertNull(shared(b).get(id).sourceDietId)
        shared(a).delete(diet)
        assertNull(shared(a).get(id).sourceDietId)
        assertEquals(2, shared(a).get(id).entities.count { it.type == SharedEntityType.ITEM })
        val items = first.entities.filter { it.type == SharedEntityType.ITEM }
        val rice = items.single { it.fields["name"] == JsonPrimitive("Rice") }
        val oil = items.single { it.fields["name"] == JsonPrimitive("Oil") }
        val days = first.entities.filter { it.type == SharedEntityType.DAY }.sortedBy { it.fields.getValue("dayOfWeek").jsonPrimitive.int }
        val independent = coroutineScope { listOf(
            async { shared(a).operations(id, request(1, update(rice.id, "name" to JsonPrimitive("Brown rice")))) },
            async { shared(b).operations(id, request(1, update(oil.id, "amount" to JsonPrimitive("30")))) }
        ).awaitAll() }
        assertEquals(setOf(2L, 3L), independent.map { it.revision }.toSet())
        val conflict = error(409) { shared(b).operations(id, request(1, update(rice.id, "name" to JsonPrimitive("White rice")))) }
        assertEquals(rice.id, conflict.conflict!!.entityId)
        assertEquals(JsonPrimitive("Brown rice"), conflict.conflict!!.currentFields["name"])
        assertEquals(3, shared(a).operations(id, request(1, update(rice.id, "name" to JsonPrimitive("Brown rice")))).revision)
        val buy = request(3, update(days[0].id, "isBought" to JsonPrimitive(true)), id = "buy-first")
        shared(a).operations(id, buy)
        shared(b).operations(id, request(3, update(days[1].id, "isBought" to JsonPrimitive(true))))
        assertTrue(shared(a).get(id).entities.single { it.id == rice.id }.fields.getValue("isBought").jsonPrimitive.boolean)
        assertEquals(4, shared(a).operations(id, buy).revision)
        error(409) { shared(a).operations(id, buy.copy(baseRevision = 4)) }
        error(409) { shared(b).operations(id, request(3, update(days[0].id, "isBought" to JsonPrimitive(false)))) }
        error(409) { shared(a).operations(id, request(3, SharedOperationDto(SharedOperationType.RESET_PURCHASE_STATE))) }
        val reset = shared(a).operations(id, request(5, SharedOperationDto(SharedOperationType.RESET_PURCHASE_STATE)))
        assertEquals(6, reset.revision)
        assertTrue(shared(a).get(id).entities.filter { "isBought" in it.fields }.none { it.fields.getValue("isBought").jsonPrimitive.boolean })
        error(409) { shared(a).operations(id, request(1000, update(oil.id, "name" to JsonPrimitive("Future")))) }
        error(403) { shared(c).operations(id, request(6, update(oil.id, "name" to JsonPrimitive("Denied")))) }
        error(400) { shared(a).operations(id, request(6, update(oil.id, "name" to JsonPrimitive("Must rollback")), update(rice.id, "ownerAccountId" to JsonPrimitive(b.account.userId)))) }
        assertEquals(JsonPrimitive("Oil"), shared(a).get(id).entities.single { it.id == oil.id }.fields["name"])
        val newItem = UUID.randomUUID().toString()
        val newDay = UUID.randomUUID().toString()
        val create = request(6,
            SharedOperationDto(SharedOperationType.CREATE_ENTITY, newItem, SharedEntityType.ITEM, id, fields("name" to JsonPrimitive("Fresh"), "isFresh" to JsonPrimitive(true))),
            SharedOperationDto(SharedOperationType.CREATE_ENTITY, newDay, SharedEntityType.DAY, newItem, fields("dayOfWeek" to JsonPrimitive(1))))
        shared(a).operations(id, create)
        val deleted = shared(b).operations(id, request(7, SharedOperationDto(SharedOperationType.DELETE_ENTITY, newItem)))
        assertEquals(8, deleted.revision)
        assertEquals(8, shared(a).operations(id, request(7, update(newDay, "amount" to JsonPrimitive("100")))).revision)
        assertEquals(8, shared(b).operations(id, request(7, SharedOperationDto(SharedOperationType.DELETE_ENTITY, newItem))).revision)
        error(409) { shared(a).operations(id, create.copy(requestId = "recreate", baseRevision = 8)) }
        error(400) { shared(a).operations(id, request(8, update(UUID.randomUUID().toString(), "name" to JsonPrimitive("Other resource")))) }
        val secondWorkspace = user(c).getWorkspace()
        user(c).putWorkspace(WorkspacePutRequest(secondWorkspace.version, "second-owner", snapshot().copy(
            collaborationVersion = secondWorkspace.snapshot.collaborationVersion, sharedResourceIds = secondWorkspace.snapshot.sharedResourceIds)))
        val otherId = resources.promote(c.account.userId, SharedResourceType.SHOPPING_LIST, 1, 1, a.account.userId, SharedRole.EDITOR)
        val beforeFirst = shared(a).get(id)
        val beforeOther = shared(c).get(otherId)
        val collision = UUID.randomUUID().toString()
        jdbc.execute("CREATE FUNCTION review_collision_gate() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN PERFORM pg_advisory_xact_lock(64646); RETURN NEW; END $$")
        jdbc.execute("CREATE TRIGGER review_collision_gate BEFORE INSERT ON shared_entities FOR EACH ROW WHEN (NEW.id='$collision') EXECUTE FUNCTION review_collision_gate()")
        val collisionResults = try {
            jdbc.dataSource!!.connection.use { gate ->
                gate.createStatement().use { it.execute("SELECT pg_advisory_lock(64646)") }
                try {
                    coroutineScope {
                        val calls = listOf(
                            async { runCatching { shared(b).operations(id, request(beforeFirst.revision,
                                update(id, "name" to JsonPrimitive("First winner")),
                                SharedOperationDto(SharedOperationType.CREATE_ENTITY, collision, SharedEntityType.ITEM, id, fields("name" to JsonPrimitive("First item"))), id = "collision-first")) } },
                            async { runCatching { shared(a).operations(otherId, request(beforeOther.revision,
                                update(otherId, "name" to JsonPrimitive("Other winner")),
                                SharedOperationDto(SharedOperationType.CREATE_ENTITY, collision, SharedEntityType.ITEM, otherId, fields("name" to JsonPrimitive("Other item"))), id = "collision-other")) } }
                        )
                        try {
                            withTimeout(20_000) {
                                while (jdbc.queryForObject("SELECT COUNT(*) FROM pg_locks WHERE locktype='advisory' AND objid=64646 AND NOT granted", Long::class.java)!! < 2) {
                                    assertTrue(calls.none { it.isCompleted }, "Both inserts must reach the database gate")
                                    delay(10)
                                }
                            }
                        } finally { gate.createStatement().use { it.execute("SELECT pg_advisory_unlock(64646)") } }
                        calls.awaitAll()
                    }
                } finally { gate.createStatement().use { it.execute("SELECT pg_advisory_unlock_all()") } }
            }
        } finally {
            jdbc.execute("DROP TRIGGER review_collision_gate ON shared_entities")
            jdbc.execute("DROP FUNCTION review_collision_gate()")
        }
        assertEquals(1, collisionResults.count { it.isSuccess })
        assertEquals(409, (collisionResults.single { it.isFailure }.exceptionOrNull() as HttpException).code())
        val afterFirst = shared(a).get(id)
        val afterOther = shared(c).get(otherId)
        if (collisionResults[0].isSuccess) {
            assertEquals(JsonPrimitive("First item"), afterFirst.entities.single { it.id == collision }.fields["name"])
            assertEquals(beforeOther, afterOther)
        } else {
            assertEquals(JsonPrimitive("Other item"), afterOther.entities.single { it.id == collision }.fields["name"])
            assertEquals(beforeFirst, afterFirst)
        }
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM shared_entities WHERE id=?", Long::class.java, collision)!!)
        val loser = if (collisionResults[0].isSuccess) "collision-other" else "collision-first"
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM resource_operations WHERE request_id=?", Long::class.java, loser)!!)

        suspend fun <T> duringWrite(write: () -> Unit, read: suspend () -> T): T = coroutineScope {
            val entered = CompletableDeferred<Int>()
            val release = java.util.concurrent.CountDownLatch(1)
            val writing = async(Dispatchers.IO) {
                transaction.execute {
                    write()
                    entered.complete(jdbc.queryForObject("SELECT pg_backend_pid()", Int::class.java)!!)
                    check(release.await(30, java.util.concurrent.TimeUnit.SECONDS)) { "Read did not reach the resource lock" }
                }
            }
            try {
                val writerPid = withTimeout(20_000) { entered.await() }
                val reading = async { read() }
                try {
                    withTimeout(20_000) {
                        while (jdbc.queryForObject("SELECT COUNT(*) FROM pg_stat_activity WHERE ? = ANY(pg_blocking_pids(pid))", Long::class.java, writerPid)!! == 0L) {
                            assertFalse(reading.isCompleted, "Reader returned before the resource writer committed")
                            delay(10)
                        }
                    }
                } finally { release.countDown() }
                writing.await()
                reading.await()
            } finally { release.countDown() }
        }
        val beforeRead = shared(a).get(id)
        val consistent = duringWrite({
            operations.apply(a.account.userId, id, request(beforeRead.revision, update(id, "name" to JsonPrimitive("Consistent read"))))
        }, { shared(b).get(id) })
        assertEquals(beforeRead.revision + 1, consistent.revision)
        assertEquals(JsonPrimitive("Consistent read"), consistent.entities.single { it.id == id }.fields["name"])
        val currentMembers = duringWrite({ resources.changeMember(a.account.userId, id, b.account.userId, SharedRole.VIEWER) }, { shared(b).members(id) })
        assertEquals(SharedRole.VIEWER, currentMembers.single { it.accountId == b.account.userId }.role)
        val revokedPreferences = duringWrite({ resources.changeMember(a.account.userId, id, b.account.userId, null) }, { runCatching { shared(b).preferences(id) } })
        assertEquals(404, (revokedPreferences.exceptionOrNull() as HttpException).code())
        error(404) { shared(b).operations(id, request(1, update(oil.id, "amount" to JsonPrimitive("30")))) }
        shared(a).delete(id)
        error(404) { shared(c).get(id) }
    }
    private fun token(invite: SharedInvitationDto) = invite.link!!.substringAfter("#invitation=")
    private suspend fun delivered(id: String) {
        withTimeout(10_000) {
            while (jdbc.queryForObject("SELECT delivery FROM resource_invitations WHERE id=?", String::class.java, id) == "QUEUED") delay(10)
        }
    }
    @Test fun invitations() = runBlocking<Unit> {
        val privateRef = SharedPrivateReference(SharedResourceType.DIET, 1)
        error(401) { shared().invite(SharedInvitationRequest("anon", SharedInvitationType.LINK, privateReference = privateRef)) }
        error(400) { shared(a).invite(SharedInvitationRequest("self", SharedInvitationType.EMAIL, privateReference = privateRef, recipientEmail = a.account.email)) }
        // Unregistered recipient: only reserve the identity; mail is delivered after commit.
        val pendingRequest = SharedInvitationRequest("pending", SharedInvitationType.EMAIL, privateReference = privateRef, recipientEmail = "  DAVE@EXAMPLE.TEST ")
        val pending = shared(a).invite(pendingRequest)
        delivered(pending.id)
        assertEquals(SharedInvitationStatus.PENDING, pending.status)
        assertEquals(snapshot(), user(a).getWorkspace().snapshot)
        assertTrue(shared(a).list().isEmpty())
        assertNull(shared(a).invite(pendingRequest).link)
        val message = sent.single { it.allRecipients.any { address -> address.toString() == "dave@example.test" } }
        fun plainText(part: jakarta.mail.Part): String {
            val content = part.content
            return if (content is jakarta.mail.Multipart) (0 until content.count).joinToString("\n") { plainText(content.getBodyPart(it)) }
                else if (part.isMimeType("text/plain")) content.toString() else ""
        }
        val text = plainText(message)
        val emailToken = Regex("#invitation=([A-Za-z0-9_-]{43})").find(text)!!.groupValues[1]
        error(404) { shared(b).preview(SharedInvitationToken(emailToken)) }
        val dave = user().register(RegisterRequest("dave@example.test", password, "Dave"))
        error(403) { shared(dave).preview(SharedInvitationToken(emailToken)) }
        jdbc.update("UPDATE accounts SET email_verified=true,enrollment_status='APPROVED' WHERE id=?", dave.account.userId)
        assertEquals(SharedResourceType.DIET, shared(dave).preview(SharedInvitationToken(emailToken)).resourceType)
        val accepted = shared(dave).accept(SharedInvitationAccept(emailToken, "accept-pending"))
        assertTrue(accepted.accessGranted)
        assertTrue(user(a).getWorkspace().snapshot.diets.isEmpty())
        assertEquals(accepted.id, shared(dave).accept(SharedInvitationAccept(emailToken, "accept-pending")).id)
        error(410) { shared(dave).accept(SharedInvitationAccept(emailToken, "another-accept")) }
        val id = pending.resourceId
        val automatic = shared(a).invite(SharedInvitationRequest("automatic", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = b.account.email, role = SharedRole.VIEWER))
        delivered(automatic.id)
        assertEquals(SharedInvitationStatus.ACCEPTED, automatic.status)
        assertEquals(SharedRole.VIEWER, shared(b).get(id).role)
        error(403) { shared(b).invite(SharedInvitationRequest("viewer", SharedInvitationType.LINK, resourceId = id)) }
        val linkRequest = SharedInvitationRequest("link", SharedInvitationType.LINK, resourceId = id)
        val link = shared(a).invite(linkRequest)
        assertEquals(43, token(link).length)
        assertNull(shared(a).invite(linkRequest).link)
        error(409) { shared(a).invite(linkRequest.copy(role = SharedRole.VIEWER)) }
        assertTrue(shared(b).accept(SharedInvitationAccept(token(link), "member-does-not-consume")).accessGranted)
        assertEquals(SharedRole.VIEWER, shared(b).get(id).role)
        assertEquals(SharedInvitationStatus.PENDING, shared(a).invitations(id).single { it.id == link.id }.status)
        val regenerated = shared(a).resend(link.id)
        error(404) { shared(c).preview(SharedInvitationToken(token(link))) }
        shared(b).reject(SharedInvitationToken(token(regenerated)))
        assertEquals(SharedInvitationStatus.PENDING, shared(a).invitations(id).single { it.id == link.id }.status)
        assertEquals(SharedRole.VIEWER, shared(b).get(id).role)
        assertFalse(shared(c).preview(SharedInvitationToken(token(regenerated))).alreadyMember)

        shared(a).revoke(id, dave.account.userId)
        error(404) { shared(dave).accept(SharedInvitationAccept(emailToken, "accept-pending")) }
        val concurrent = coroutineScope { listOf(
            async { runCatching { shared(dave).accept(SharedInvitationAccept(token(regenerated), "first-consumer")) } },
            async { runCatching { shared(c).accept(SharedInvitationAccept(token(regenerated), "new-member")) } }
        ).awaitAll() }
        assertEquals(1, concurrent.count { it.isSuccess })
        assertEquals(404, (concurrent.single { it.isFailure }.exceptionOrNull() as HttpException).code())
        val winner = if (concurrent[0].isSuccess) dave else c
        assertEquals(SharedRole.EDITOR, shared(winner).get(id).role)
        assertEquals(SharedInvitationStatus.ACCEPTED, shared(a).invitations(id).single { it.id == link.id }.status)
        error(404) { shared(b).preview(SharedInvitationToken(token(regenerated))) }
        val revoked = shared(a).invite(linkRequest.copy(requestId = "revoked"))
        shared(a).revokeInvitation(revoked.id)
        error(404) { shared(b).preview(SharedInvitationToken(token(revoked))) }
        val expired = shared(a).invite(linkRequest.copy(requestId = "expired"))
        jdbc.update("UPDATE resource_invitations SET expires_at=0 WHERE id=?", expired.id)
        assertEquals(SharedInvitationStatus.EXPIRED, shared(a).invitations(id).single { it.id == expired.id }.status)
        error(410) { shared(a).resend(expired.id) }
        val eve = user().register(RegisterRequest("eve@example.test", password, "Eve"))
        val rejected = shared(a).invite(SharedInvitationRequest("rejected", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = "eve@example.test"))
        delivered(rejected.id)
        assertEquals(SharedInvitationStatus.PENDING, rejected.status)
        error(409) { shared(a).invite(SharedInvitationRequest("duplicate", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = "eve@example.test")) }
        jdbc.update("UPDATE accounts SET email_verified=true,enrollment_status='APPROVED' WHERE id=?", eve.account.userId)
        val eveMail = sent.single { it.allRecipients.any { address -> address.toString() == "eve@example.test" } }
        val eveToken = Regex("#invitation=([A-Za-z0-9_-]{43})").find(plainText(eveMail))!!.groupValues[1]
        shared(eve).reject(SharedInvitationToken(eveToken))
        error(410) { shared(eve).accept(SharedInvitationAccept(eveToken, "rejected-accept")) }
        assertEquals(SharedInvitationStatus.REJECTED, shared(a).invitations(id).single { it.id == rejected.id }.status)
        jdbc.update("UPDATE accounts SET enabled=false WHERE id=?", eve.account.userId)
        error(403) { shared(a).invite(SharedInvitationRequest("disabled", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = eve.account.email)) }
        error(401) { shared(eve).preview(SharedInvitationToken(eveToken)) }
        jdbc.update("UPDATE accounts SET enabled=true WHERE id=?", eve.account.userId)
        val newEveInvite = shared(a).invite(SharedInvitationRequest("after-rejection", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = eve.account.email))
        delivered(newEveInvite.id)
        assertEquals(SharedInvitationStatus.ACCEPTED, newEveInvite.status)
        // SMTP failure never rolls back an automatically granted membership.
        org.mockito.Mockito.doThrow(org.springframework.mail.MailSendException("synthetic failure")).`when`(mail).send(org.mockito.ArgumentMatchers.any(jakarta.mail.internet.MimeMessage::class.java))
        val listInvite = shared(a).invite(SharedInvitationRequest("mail-fails", SharedInvitationType.EMAIL,
            privateReference = SharedPrivateReference(SharedResourceType.SHOPPING_LIST, 1), recipientEmail = c.account.email))
        delivered(listInvite.id)
        assertEquals("FAILED", jdbc.queryForObject("SELECT delivery FROM resource_invitations WHERE id=?", String::class.java, listInvite.id))
        assertEquals(SharedRole.EDITOR, shared(c).get(listInvite.resourceId).role)
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM resource_invitations WHERE token_hash=?", Long::class.java, token(link))!!)
    }

    @Test fun invitationLifecycle() = runBlocking<Unit> {
        val first = shared(a).invite(SharedInvitationRequest("editor", SharedInvitationType.EMAIL,
            privateReference = SharedPrivateReference(SharedResourceType.DIET, 1), recipientEmail = b.account.email))
        delivered(first.id)
        val id = first.resourceId
        val editorLink = shared(b).invite(SharedInvitationRequest("editor-link", SharedInvitationType.LINK, resourceId = id))
        val ownerLink = shared(a).invite(SharedInvitationRequest("owner-link", SharedInvitationType.LINK, resourceId = id))
        assertEquals(listOf(editorLink.id), shared(b).invitations(id).map { it.id })
        error(404) { shared(b).resend(ownerLink.id) }
        error(404) { shared(b).revokeInvitation(ownerLink.id) }
        jdbc.update("UPDATE accounts SET enabled=false WHERE id=?", b.account.userId)
        error(403) { shared(c).accept(SharedInvitationAccept(token(editorLink), "disabled-inviter")) }
        error(404) { shared(c).get(id) }
        assertEquals(SharedRole.OWNER, shared(a).get(id).role)
        jdbc.update("UPDATE accounts SET enabled=true,permissions='WORKSPACE_READ,SHOPPING_WRITE' WHERE id=?", b.account.userId)
        error(403) { shared(c).accept(SharedInvitationAccept(token(editorLink), "no-diet-permission")) }
        error(404) { shared(c).get(id) }
        jdbc.update("UPDATE accounts SET permissions='DIETS_WRITE,SHOPPING_WRITE' WHERE id=?", b.account.userId)
        error(403) { shared(c).accept(SharedInvitationAccept(token(editorLink), "no-read-permission")) }
        error(404) { shared(c).get(id) }
        jdbc.update("UPDATE accounts SET permissions='WORKSPACE_READ,DIETS_WRITE,SHOPPING_WRITE,PROFILE_WRITE,BACKUP_MANAGE',email_verified=false,enrollment_status='PENDING_EMAIL' WHERE id=?", b.account.userId)
        error(403) { shared(c).accept(SharedInvitationAccept(token(editorLink), "unready-inviter")) }
        error(404) { shared(c).get(id) }
        jdbc.update("UPDATE accounts SET email_verified=true,enrollment_status='APPROVED' WHERE id=?", b.account.userId)
        shared(c).accept(SharedInvitationAccept(token(editorLink), "join"))
        jdbc.update("UPDATE accounts SET enabled=false WHERE id=?", b.account.userId)
        assertEquals(SharedRole.EDITOR, shared(c).get(id).role)
        assertTrue(shared(c).accept(SharedInvitationAccept(token(editorLink), "join")).accessGranted)
        jdbc.update("UPDATE accounts SET enabled=true WHERE id=?", b.account.userId)
        val another = shared(b).invite(SharedInvitationRequest("editor-pending", SharedInvitationType.LINK, resourceId = id))
        shared(a).member(id, b.account.userId, SharedMemberRequest(SharedRole.VIEWER))
        assertEquals(SharedInvitationStatus.REVOKED, shared(a).invitations(id).single { it.id == another.id }.status)
        assertEquals(SharedRole.EDITOR, shared(c).get(id).role) // Earlier access survives the inviter's demotion.
        shared(a).revoke(id, c.account.userId)
        error(404) { shared(c).get(id) }
        shared(b).preferences(id, SharedPreferencesRequest(0, SharedPreferencesDto(active = true)))
        shared(a).member(id, b.account.userId, SharedMemberRequest(SharedRole.EDITOR))
        val leavingPending = shared(b).invite(SharedInvitationRequest("before-leave", SharedInvitationType.LINK, resourceId = id))
        shared(b).leave(id)
        assertEquals(SharedInvitationStatus.REVOKED, shared(a).invitations(id).single { it.id == leavingPending.id }.status)
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM resource_preferences WHERE resource_id=? AND account_id=?", Long::class.java, id, b.account.userId)!!)
        assertEquals(SharedInvitationStatus.PENDING, shared(a).invitations(id).single { it.id == ownerLink.id }.status)
        shared(c).accept(SharedInvitationAccept(token(ownerLink), "rejoin"))
        val pending = shared(c).invite(SharedInvitationRequest("before-private", SharedInvitationType.LINK, resourceId = id))
        val ownerPrefs = shared(a).preferences(id)
        shared(a).makePrivate(id)
        assertEquals(ownerPrefs, shared(a).preferences(id))
        assertEquals(SharedInvitationStatus.REVOKED, shared(a).invitations(id).single { it.id == pending.id }.status)
        error(404) { shared(c).get(id) }
        // Bob owns a list shared with Alice and edits Alice's resource before deleting his account.
        user(b).putWorkspace(WorkspacePutRequest(0, "bob-private", snapshot()))
        val bobList = shared(b).invite(SharedInvitationRequest("bob-list", SharedInvitationType.EMAIL,
            privateReference = SharedPrivateReference(SharedResourceType.SHOPPING_LIST, 1), recipientEmail = a.account.email))
        delivered(bobList.id)
        val rejoin = shared(a).invite(SharedInvitationRequest("bob-rejoin", SharedInvitationType.EMAIL, resourceId = id, recipientEmail = b.account.email))
        delivered(rejoin.id)
        val current = shared(b).get(id)
        shared(b).operations(id, request(current.revision, update(id, "name" to JsonPrimitive("Bob's contribution"))))
        val bobPending = shared(b).invite(SharedInvitationRequest("bob-pending", SharedInvitationType.LINK, resourceId = id))
        val summary = shared(b).deletionSummary()
        assertEquals(1, summary.diets); assertEquals(1, summary.shoppingLists)
        error(409) { shared(b).deleteAccount(SharedAccountDeletionRequest(false, summary.confirmationVersion, currentPassword = password)) }
        error(400) { shared(b).deleteAccount(SharedAccountDeletionRequest(true, summary.confirmationVersion, currentPassword = "wrong")) }
        assertEquals(SharedRole.OWNER, shared(b).get(bobList.resourceId).role)
        val bobWorkspace = user(b).getWorkspace()
        user(b).putWorkspace(WorkspacePutRequest(bobWorkspace.version, "new-private-diet", bobWorkspace.snapshot.copy(
            diets = bobWorkspace.snapshot.diets + CloudDiet(2, "bob-new-diet", "New diet"))))
        val beforeNewResource = shared(b).deletionSummary()
        shared(b).invite(SharedInvitationRequest("last-bob-diet", SharedInvitationType.LINK,
            privateReference = SharedPrivateReference(SharedResourceType.DIET, 2)))
        error(409) { shared(b).deleteAccount(SharedAccountDeletionRequest(true, beforeNewResource.confirmationVersion, currentPassword = password)) }
        val confirmed = shared(b).deletionSummary()
        shared(b).deleteAccount(SharedAccountDeletionRequest(true, confirmed.confirmationVersion, currentPassword = password))
        error(401) { user(b).me() }
        error(404) { shared(a).get(bobList.resourceId) }
        assertEquals(JsonPrimitive("Bob's contribution"), shared(a).get(id).entities.single { it.id == id }.fields["name"])
        assertEquals(1, shared(a).members(id).size)
        error(404) { shared(c).preview(SharedInvitationToken(token(bobPending))) }
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM accounts WHERE id=?", Long::class.java, b.account.userId)!!)
        assertNotNull(jdbc.queryForObject("SELECT deleted_at FROM shared_resources WHERE id=?", Long::class.java, bobList.resourceId))
        assertEquals(2, user(a).getWorkspace().snapshot.items.size) // Other owners' private lists survive.
        val adminSummary = shared(a).deletionSummary()
        error(409) { shared(a).deleteAccount(SharedAccountDeletionRequest(true, adminSummary.confirmationVersion, currentPassword = password)) }
        // Google-only accounts reuse the verified identity and one-time sign-in challenge.
        jdbc.update("UPDATE accounts SET password_hash=NULL,google_subject='carol-subject' WHERE id=?", c.account.userId)
        val challenge = user(c).googleChallenge()
        val jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("delete-google")
            .header("alg", "RS256").subject("carol-subject").issuer("https://accounts.google.com")
            .audience(listOf("test-client")).expiresAt(java.time.Instant.now().plusSeconds(120))
            .claim("email_verified", true).claim("email", c.account.email).claim("nonce", challenge.nonce).build()
        org.mockito.Mockito.`when`(googleJwt.decode("delete-google")).thenReturn(jwt)
        val carolSummary = shared(c).deletionSummary()
        shared(c).deleteAccount(SharedAccountDeletionRequest(true, carolSummary.confirmationVersion, googleIdToken = "delete-google"))
        error(401) { user(c).me() }
    }
}
