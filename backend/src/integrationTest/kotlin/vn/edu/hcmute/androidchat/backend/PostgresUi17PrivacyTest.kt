package vn.edu.hcmute.androidchat.backend

import kotlin.test.*
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import vn.edu.hcmute.androidchat.backend.auth.*
import vn.edu.hcmute.androidchat.backend.common.*
import vn.edu.hcmute.androidchat.backend.chat.*

class PostgresUi17PrivacyTest {
 @Test fun atomicFieldsChannelBlocksAndVerifiedSourcesPersist() = runBlocking {
  val url=requireNotNull(System.getenv("QA_DB_URL"))
  require(url=="jdbc:postgresql://127.0.0.1:55484/android_chat_qa")
  val config=AppConfig("test",18080,url,"postgres",requireNotNull(System.getenv("QA_DB_PASSWORD")),"ui17-test-secret-not-production","test","test")
  DatabaseManager(config).use {db ->
   db.initIfConfigured();val repo=PostgresAuthRepository(db);val service=AuthService(repo,config);val now=Instant.now()
   val key="ui17"+UUID.randomUUID().toString().replace("-","").take(12)
   val a=repo.createUser("$key-a@example.invalid","${key}a","UI17 A","not-login-hash",now)
   val b=repo.createUser("$key-b@example.invalid","${key}b","UI17 B","not-login-hash",now)
   val c=repo.createUser("$key-c@example.invalid","${key}c","UI17 C","not-login-hash",now)
   assertEquals(CommunicationPrivacy(),service.privacy.settings(b.id))
   service.patchPersonalField(b.id,"hometown",PersonalField("QA home",FieldVisibility.PUBLIC))
   service.patchPersonalField(b.id,"workplace",PersonalField("QA work",FieldVisibility.ONLY_ME))
   assertEquals("QA home",repo.readPersonalInformation(b.id).hometown.value)
   assertNull(service.personalInformation(b.id,a.id).workplace.value)
   assertFailsWith<AuthValidationException> {service.patchPersonalField(b.id,"birthDate",PersonalField("2999-01-01"))}
   assertEquals("QA home",repo.readPersonalInformation(b.id).hometown.value)
   service.privacy.patch(b.id,PrivacyPatch(messages=MessageAudience.FRIENDS,calls=CallAudience.CONTACTS,readReceipts=false,qrRequests=false))
   assertFalse(service.privacy.canMessage(a.id,b.id));assertFalse(service.privacy.canCall(a.id,b.id))
   val proof=service.searchUsers(key,null,30,a.id).items.first {it.id==b.id}.discoveryToken!!
   assertFailsWith<AuthValidationException> {service.privacy.verifyFriendSource(a.id,b.id,null,null)}
   assertFailsWith<AuthValidationException> {service.privacy.verifyFriendSource(c.id,b.id,null,proof)}
   assertFailsWith<AuthValidationException> {service.privacy.verifyFriendSource(a.id,c.id,null,proof)}
   assertFailsWith<AuthValidationException> {service.privacy.verifyFriendSource(a.id,b.id,DiscoverySource.QR,proof)}
   assertNull(service.privacy.resolve(a.id,"androidchat://profile/${b.id}").discoveryToken)
   assertFailsWith<UserBlockedException> {service.privacy.commonGroupProof(a.id,b.id)}
   assertFailsWith<AuthValidationException> {service.privacy.resolve(a.id,"https://example.invalid/${b.id}")}
   val card=service.privacy.card(b.id)
   val resolved=service.privacy.resolve(a.id,card.payload)
   assertEquals(b.id,resolved.user.id);assertNull(resolved.user.email);assertNull(resolved.user.normalizedPhone)
   service.privacy.verifyFriendSource(a.id,b.id,DiscoverySource.CONTACT_CARD,resolved.discoveryToken)
   service.privacy.patch(b.id,PrivacyPatch(contactCardRequests=false))
   assertFailsWith<UserBlockedException> {service.privacy.verifyFriendSource(a.id,b.id,DiscoverySource.CONTACT_CARD,resolved.discoveryToken)}
   val invite=service.createFriendRequest(a.id,CreateFriendRequestRequest(b.id,discoveryToken=proof))
   service.acceptFriendRequest(invite.id.toLong(),b.id)
   assertTrue(service.privacy.canMessage(a.id,b.id));assertTrue(service.privacy.canCall(a.id,b.id))
   service.privacy.changeBlock(b.id,a.id,BlockChannel.MESSAGES,true)
   assertFalse(service.privacy.canMessage(a.id,b.id));assertTrue(service.privacy.canCall(a.id,b.id))
   service.privacy.changeBlock(b.id,a.id,BlockChannel.CALLS,true)
   service.privacy.changeBlock(b.id,a.id,BlockChannel.MESSAGES,false)
   assertTrue(service.privacy.canMessage(a.id,b.id));assertFalse(service.privacy.canCall(a.id,b.id))
   assertEquals(listOf(a.id),service.listFriends(b.id).items.map {it.id})
   assertEquals(b.id,service.otherUserProfile(b.id,a.id).user.id)
   assertTrue(service.searchUsers(key,null,30,a.id).items.any {it.id==b.id})
   assertTrue(service.listBlockedUsers(b.id).items.isEmpty())
   assertTrue(service.privacy.blocks(b.id,BlockChannel.MESSAGES).items.isEmpty())
   assertEquals(listOf(a.id),service.privacy.blocks(b.id,BlockChannel.CALLS).items.map {it.id})
   repo.blockUser(b.id,c.id,now)
   assertTrue(repo.isChannelBlockedBetween(b.id,c.id,BlockChannel.MESSAGES))
   assertTrue(repo.isChannelBlockedBetween(b.id,c.id,BlockChannel.CALLS))
   service.privacy.changeBlock(b.id,c.id,BlockChannel.CALLS,false)
   assertTrue(repo.isChannelBlockedBetween(b.id,c.id,BlockChannel.MESSAGES))
   assertFalse(repo.isChannelBlockedBetween(b.id,c.id,BlockChannel.CALLS))
   service.updateProfile(b.id,UpdateProfileRequest(bio="QA line one\nQA line two\n"))
   assertEquals("QA line one\nQA line two\n",service.currentUser(b.id).bio)
   assertFailsWith<AuthValidationException> {service.updateProfile(b.id,UpdateProfileRequest(avatarUrl="/users/avatars/avatar-${a.id}-1.jpg"))}
   assertTrue(service.avatarHistory(b.id).items.isEmpty())
   val chat=PostgresChatRepository(requireNotNull(db.dataSource))
   val conversation=chat.getOrCreateDirectConversation(a.id,b.id,now.toString())
   val sent=chat.saveMessage(a.id,MessageSendPayload(UUID.randomUUID().toString(),conversation.id,content="UI17 receipt synthetic"),now.toString()).created!!
   assertTrue(chat.saveReceipt(b.id,conversation.id,sent.id,"READ",now.toString()) is GroupOpResult.Ok)
   assertNotEquals("READ",chat.listMessages(a.id,conversation.id)!!.items.first {it.id==sent.id}.deliveryStatus)
   service.privacy.patch(b.id,PrivacyPatch(readReceipts=true))
   assertEquals("READ",chat.listMessages(a.id,conversation.id)!!.items.first {it.id==sent.id}.deliveryStatus)
   service.privacy.patch(b.id,PrivacyPatch(readReceipts=false))
   val calls=vn.edu.hcmute.androidchat.backend.media.CallSessionRegistry(dataSource=db.dataSource,isBlockedBetween={caller,target -> !service.privacy.canCall(caller,target)},isConversationMember={conv,who -> who in chat.activeMemberIds(conv)})
   assertFails {calls.groupInvite(a.id,vn.edu.hcmute.androidchat.backend.media.GroupCallInviteRequest(conversation.id,listOf(b.id)))}
   service.privacy.changeBlock(b.id,a.id,BlockChannel.CALLS,false)
   val policy=CallSignalPolicy(db,service.privacy)
   val legacyId=UUID.randomUUID().toString()
   fun signal(kind:String,from:Long=a.id)=CallSignalPayload(conversation.id,legacyId,kind,targetUserId=if(from==a.id)b.id else a.id,sdpOrCandidate=if(kind=="INVITE")"AUDIO" else null)
   assertFalse(policy.authorize(a.id,signal("OFFER")))
   assertTrue(policy.authorize(a.id,signal("INVITE")))
   assertFalse(policy.authorize(b.id,signal("INVITE",b.id)))
   assertFalse(policy.authorize(a.id,signal("ANSWER")))
   assertTrue(policy.authorize(b.id,signal("ACCEPT",b.id)))
   assertTrue(policy.authorize(b.id,signal("ANSWER",b.id)))
   service.privacy.changeBlock(b.id,a.id,BlockChannel.CALLS,true)
   assertFalse(policy.authorize(a.id,signal("OFFER")))
   assertTrue(policy.authorize(a.id,signal("END")))
   assertFalse(policy.authorize(a.id,signal("INVITE")))
   assertFalse(policy.authorize(a.id,CallSignalPayload(conversation.id,"group-${conversation.id}","GROUP_JOIN",sdpOrCandidate="VIDEO")))
   val group=(chat.createGroupConversation(a.id,"UI17 group compatibility",listOf(b.id,c.id),now.toString()) as GroupOpResult.Ok).value
   assertTrue(policy.authorize(a.id,CallSignalPayload(group.id,"group-${group.id}","GROUP_JOIN",sdpOrCandidate="VIDEO")))
   assertFalse(policy.authorize(999999,CallSignalPayload(group.id,"group-${group.id}","GROUP_JOIN",sdpOrCandidate="VIDEO")))
   val expired=UserPrivacyService(repo,config,java.time.Clock.offset(java.time.Clock.systemUTC(),java.time.Duration.ofMinutes(-20)))
       .issueDiscovery(a.id,b.id,DiscoverySource.SEARCH)
   assertFailsWith<AuthValidationException> {service.privacy.verifyFriendSource(a.id,b.id,null,expired)}
   val restored=AuthService(PostgresAuthRepository(db),config)
   assertFalse(restored.privacy.settings(b.id).readReceipts)
   assertEquals("QA work",restored.personalInformation(b.id,b.id).workplace.value)
  }
 }
}
