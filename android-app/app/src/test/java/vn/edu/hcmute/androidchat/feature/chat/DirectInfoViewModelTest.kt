package vn.edu.hcmute.androidchat.feature.chat

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel
import vn.edu.hcmute.androidchat.feature.groups.model.*

@OptIn(ExperimentalCoroutinesApi::class)
class DirectInfoViewModelTest {
 @Test fun historyIsClearedOnlyAfterServerConfirmationAndFailuresKeepScreenOpen()=runTest {
  var fail=true
  var closed=0
  val boundaries=mutableListOf<Pair<Long,Long>>()
  val clearApi=object:ChatApiService by api {
   override suspend fun clearHistory(baseUrl:String,accessToken:String,conversationId:Long):Result<Long> =
    if(fail)Result.failure(java.io.IOException("offline"))else Result.success(123)
  }
  val vm=DirectInfoViewModel("qa",tokens,transport,clearApi,store,onHistoryCleared={id,cutoff->boundaries+=id to cutoff})
  vm.open(1,2,10)
  vm.deleteHistory {closed++}
  assertEquals(0,closed);assertTrue(boundaries.isEmpty());assertTrue(vm.state.value.error)
  fail=false
  vm.deleteHistory {closed++}
  assertEquals(1,closed);assertEquals(listOf(10L to 123L),boundaries)
  assertFalse(store.get(1,10).deleted)
 }

 private val tokens=object:AuthTokenProvider {override suspend fun accessToken()="unit";override suspend fun refreshAfterUnauthorized()="unit"}
 private class Store:DirectConversationStore {
  val values=mutableMapOf<Pair<Long,Long>,DirectConversationSettings>()
  override fun get(owner:Long,id:Long)=values[owner to id]?:DirectConversationSettings()
  override fun set(owner:Long,id:Long,value:DirectConversationSettings){values[owner to id]=value}
 }
 private val store=Store()
 private var verified=false
 private val requests=mutableListOf<String>()
 private val transport=object:AuthHttpTransport {
  override suspend fun execute(method:String,path:String,body:String?,bearerToken:String?):AuthHttpResponse {
   requests+="$method $path"
   return AuthHttpResponse(200,if(path=="/auth/verify-password")"""{"verified":$verified}"""else """{"items":[]}""")
  }
 }
 private var groups=emptyList<ConversationUiModel>()
 private var members=emptyList<GroupMemberUiModel>()
 private val additions=mutableListOf<Long>()
 private var denied=false
 private val api=object:ChatApiService by OkHttpChatApiService() {
  override suspend fun listConversations(baseUrl:String,accessToken:String,cursor:String?,limit:Int)=Result.success(CursorPageResult(groups,null,false))
  override suspend fun listGroupMembers(baseUrl:String,accessToken:String,conversationId:Long)=if(denied)Result.failure(IllegalStateException("403"))else Result.success(members)
  override suspend fun addGroupMembers(baseUrl:String,accessToken:String,conversationId:Long,userIds:List<Long>):Result<List<GroupMemberUiModel>> {additions+=conversationId;return Result.success(members+GroupMemberUiModel(2,"Peer"))}
 }
 @Before fun before(){Dispatchers.setMain(UnconfinedTestDispatcher())}
 @After fun after(){Dispatchers.resetMain()}
 private fun newVm()=DirectInfoViewModel("qa",tokens,transport,api,store)
 @Test fun passwordFailureCannotHideAndOwnerSettingsStayIsolated()=runTest {
  val vm=newVm();vm.open(1,2,10);assertTrue(store.values.isEmpty())
  vm.hide("wrong"){};assertFalse(vm.state.value.settings.hidden);assertTrue(vm.state.value.passwordError)
  verified=true;vm.hide("correct"){};assertTrue(store.get(1,10).hidden)
  vm.updateSettings {it.copy(hidden=false,alias="Local")};assertFalse(store.get(1,10).hidden)
  assertEquals("",store.get(2,10).alias);assertFalse(store.get(1,11).hidden)
  vm.open(2,1,10);assertEquals("",vm.state.value.settings.alias)
 }
 @Test fun commonGroupsAndAddsRespectMembershipRoleDuplicateAndConfirmation()=runTest {
  groups=listOf(ConversationUiModel(30,ConversationType.GROUP,"Group",null,null))
  members=listOf(GroupMemberUiModel(1,"Owner",GroupRole.OWNER))
  val vm=newVm();vm.open(1,2,10);assertTrue(additions.isEmpty());assertEquals(0,vm.state.value.groups.count {it.joined})
  vm.addGroups(setOf(30)){};assertEquals(listOf(30L),additions);assertTrue(vm.state.value.groups.single().joined)
  vm.addGroups(setOf(30)){};assertEquals(1,additions.size);assertTrue(vm.state.value.error)
  members=listOf(GroupMemberUiModel(1,"Member",GroupRole.MEMBER));val memberVm=newVm();memberVm.open(1,2,10)
  memberVm.addGroups(setOf(30)){};assertEquals(1,additions.size);assertTrue(memberVm.state.value.error)
 }
 @Test fun failedMembershipNeverShowsCachedGroupsAndReadDoesNotMutate()=runTest {
  groups=listOf(ConversationUiModel(30,ConversationType.GROUP,"Private",null,null));members=listOf(GroupMemberUiModel(1,"Owner",GroupRole.OWNER),GroupMemberUiModel(2,"Peer"))
  val vm=newVm();vm.open(1,2,10);assertEquals(1,vm.state.value.groups.count {it.joined})
  denied=true;vm.open(1,2,11);assertTrue(vm.state.value.groups.isEmpty());assertTrue(vm.state.value.error)
  assertTrue(store.values.isEmpty());assertTrue(requests.all {it.startsWith("GET")})
 }
 @Test fun typedBlockWritesOnlyOnExplicitApplyAndOnlyChangedChannels()=runTest {
  val vm=newVm();vm.open(1,2,10);assertTrue(requests.all {it.startsWith("GET")})
  vm.blocks(false,true){};assertTrue(requests.contains("POST /users/2/block/calls"));assertFalse(requests.contains("POST /users/2/block/messages"))
  vm.blocks(false,false){};assertTrue(requests.contains("DELETE /users/2/block/calls"))
 }
}
