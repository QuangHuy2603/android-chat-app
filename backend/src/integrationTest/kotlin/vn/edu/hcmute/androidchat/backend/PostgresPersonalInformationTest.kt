package vn.edu.hcmute.androidchat.backend
import kotlin.test.*
import java.time.Instant
import java.util.UUID
import vn.edu.hcmute.androidchat.backend.auth.*
import vn.edu.hcmute.androidchat.backend.common.*
class PostgresPersonalInformationTest {
    @Test fun fieldsAndVisibilityPersistAndFollowCurrentFriendshipAndBlock() {
        val url=requireNotNull(System.getenv("QA_DB_URL"))
        require(url=="jdbc:postgresql://127.0.0.1:55484/android_chat_qa")
        val config=AppConfig("test",18080,url,"postgres",requireNotNull(System.getenv("QA_DB_PASSWORD")),"qa-test-secret-not-production","test","test")
        DatabaseManager(config).use { db ->
            db.initIfConfigured(); val repo=PostgresAuthRepository(db);val service=AuthService(repo,config);val now=Instant.now()
            val key="ui14"+UUID.randomUUID().toString().replace("-", "").take(12)
            val a=repo.createUser("$key-a@example.invalid","${key}a","UI14 repository A","not-login-hash",now)
            val b=repo.createUser("$key-b@example.invalid","${key}b","UI14 repository B","not-login-hash",now)
            val info=PersonalInformation(hometown=PersonalField("QA hometown",FieldVisibility.FRIENDS),occupation=PersonalField("QA private"))
            service.savePersonalInformation(a.id,info)
            assertEquals(info,PostgresAuthRepository(db).readPersonalInformation(a.id))
            assertNull(service.personalInformation(a.id,b.id).hometown.value)
            val request=repo.createFriendRequest(a.id,b.id,now)
            assertNull(service.personalInformation(a.id,b.id).hometown.value)
            repo.transitionFriendRequest(request.id,b.id,FriendRequestAction.ACCEPT,now)
            assertEquals("QA hometown",service.personalInformation(a.id,b.id).hometown.value)
            assertNull(service.personalInformation(a.id,b.id).occupation.value)
            val viewed=service.otherUserProfile(a.id,b.id)
            assertEquals(a.id,viewed.user.id);assertNull(viewed.user.email);assertNull(viewed.user.normalizedPhone)
            assertNull(viewed.personalInformation.occupation.value)
            repo.removeFriend(a.id,b.id)
            assertNull(service.personalInformation(a.id,b.id).hometown.value)
            repo.blockUser(a.id,b.id,now)
            assertFails {service.personalInformation(a.id,b.id)}
            assertEquals(info,service.personalInformation(a.id,a.id))
        }
    }
}
