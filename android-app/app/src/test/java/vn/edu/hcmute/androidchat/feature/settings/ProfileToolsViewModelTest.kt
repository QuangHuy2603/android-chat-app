package vn.edu.hcmute.androidchat.feature.settings

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileToolsViewModelTest {
 private class Transport:AuthHttpTransport {
  var patchBody:JSONObject?=null
  var failure=false
  var gate:CompletableDeferred<Unit>?=null
  var writes=0
  var prefs=JSONObject("""{"readReceipts":true,"messages":"EVERYONE","calls":"EVERYONE","qrRequests":true,"commonGroupRequests":true,"contactCardRequests":true}""")
  override suspend fun execute(method:String,path:String,body:String?,bearerToken:String?):AuthHttpResponse {
   if(method=="PATCH") {writes++;gate?.await();if(failure)return AuthHttpResponse(503,"{}");patchBody=JSONObject(body!!);patchBody!!.keys().forEach {prefs.put(it,patchBody!!.get(it))}}
   return AuthHttpResponse(200,if(path=="/users/me/privacy")prefs.toString() else """{"items":[]}""")
  }
 }
 private val tokens=object:AuthTokenProvider {override suspend fun accessToken()="unit-token";override suspend fun refreshAfterUnauthorized():String?=null}
 @Test fun qrResolutionRetainsServerDiscoveryProofWithTheResolvedUser()=runTest {
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try {
   val transport=object:AuthHttpTransport {
    override suspend fun execute(method:String,path:String,body:String?,bearerToken:String?)=AuthHttpResponse(200,
     """{"user":{"id":20,"username":"peer","displayName":"Peer"},"source":"QR","discoveryToken":"signed-proof"}""")
   }
   val vm=ProfileToolsViewModel(transport,tokens)
   var result:vn.edu.hcmute.androidchat.feature.auth.model.User?=null
   vm.resolveUser("androidchat://profile/20") {result=it}
   advanceUntilIdle()
   assertEquals(20L,result!!.id);assertEquals("signed-proof",result!!.discoveryToken)
  }finally{Dispatchers.resetMain()}
 }
 @Test fun patchSendsOneTypedPreferenceAndFailureRetainsAcknowledgedState()=runTest {
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try {
   val api=Transport();val vm=ProfileToolsViewModel(api,tokens);vm.load();advanceUntilIdle()
   assertEquals("EVERYONE",vm.state.value.privacy["messages"])
   api.failure=true;vm.patch("readReceipts","false");advanceUntilIdle()
   assertTrue(vm.state.value.failed);assertEquals("true",vm.state.value.privacy["readReceipts"])
   api.failure=false;vm.patch("readReceipts","false");advanceUntilIdle()
   assertEquals(setOf("readReceipts"),api.patchBody!!.keys().asSequence().toSet())
   assertEquals(false,api.patchBody!!.get("readReceipts"))
   assertEquals("false",vm.state.value.privacy["readReceipts"])
   assertEquals("EVERYONE",vm.state.value.privacy["messages"])
  }finally{Dispatchers.resetMain()}
 }
 @Test fun secondTapCannotStartAnotherPrivacyWrite()=runTest {
  Dispatchers.setMain(StandardTestDispatcher(testScheduler))
  try {
   val api=Transport();val vm=ProfileToolsViewModel(api,tokens);vm.load();advanceUntilIdle()
   api.gate=CompletableDeferred();vm.patch("messages","FRIENDS");vm.patch("calls","FRIENDS");runCurrent()
   assertEquals(1,api.writes);assertTrue(vm.state.value.loading)
   api.gate!!.complete(Unit);advanceUntilIdle()
   assertEquals("FRIENDS",vm.state.value.privacy["messages"]);assertEquals("EVERYONE",vm.state.value.privacy["calls"])
  }finally{Dispatchers.resetMain()}
 }
 @Test fun qrPayloadContainsOnlyStablePositiveAccountIdentifier() {
  assertEquals("androidchat://profile/123",vn.edu.hcmute.androidchat.feature.settings.ui.profileQrPayload(123))
  assertThrows(IllegalArgumentException::class.java){vn.edu.hcmute.androidchat.feature.settings.ui.profileQrPayload(0)}
 }
}
