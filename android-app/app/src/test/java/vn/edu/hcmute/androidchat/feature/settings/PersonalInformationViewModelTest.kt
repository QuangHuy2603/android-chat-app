package vn.edu.hcmute.androidchat.feature.settings
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Test
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
@OptIn(ExperimentalCoroutinesApi::class)
class PersonalInformationViewModelTest {
    private class Transport:AuthHttpTransport {
        var mutations=0; var failure=false; var getFailure=false; var lastPath=""; var lastBody="";val persisted=org.json.JSONObject(); var pending:CompletableDeferred<Unit>?=null
        override suspend fun execute(method:String,path:String,body:String?,bearerToken:String?):AuthHttpResponse {
            if(method=="GET" && getFailure) return AuthHttpResponse(503,"{}")
            if(method=="PATCH") {
                mutations++;lastPath=path;lastBody=body!!; pending?.await(); if(failure) return AuthHttpResponse(500,"{}")
                persisted.put(path.substringAfterLast('/'),org.json.JSONObject(body))
            }
            return AuthHttpResponse(200,persisted.toString())
        }
    }
    private val tokens=object:AuthTokenProvider {
        override suspend fun accessToken()="test-token"
        override suspend fun refreshAfterUnauthorized():String?=null
    }
    @Test fun draftAndPrivacyDoNotMutateUntilSaveAndDiscardRestoresSaved()=runTest {
        val api=Transport();val vm=PersonalInformationViewModel(api,tokens,StandardTestDispatcher(testScheduler));advanceUntilIdle()
        vm.edit("hometown",PersonalField("QA hometown","FRIENDS"));assertEquals(0,api.mutations)
        vm.discard();assertEquals("",vm.state.value.draft["hometown"]!!.value)
        vm.edit("occupation",PersonalField("QA role","ONLY_ME"));vm.save();advanceUntilIdle()
        assertEquals(1,api.mutations);assertEquals("QA role",vm.state.value.saved["occupation"]!!.value)
        assertEquals("/users/me/personal-information/occupation",api.lastPath)
        assertEquals(setOf("value","visibility"),org.json.JSONObject(api.lastBody).keys().asSequence().toSet())
        assertFalse(org.json.JSONObject(api.lastBody).has("hometown"))
    }
    @Test fun failedSaveRetainsDraftAndDuplicateTapIsIgnored()=runTest {
        val api=Transport();val vm=PersonalInformationViewModel(api,tokens,StandardTestDispatcher(testScheduler));advanceUntilIdle()
        vm.edit("workplace",PersonalField("QA draft","PUBLIC"));api.failure=true;api.pending=CompletableDeferred()
        vm.save();vm.save();runCurrent();assertEquals(1,api.mutations)
        api.pending!!.complete(Unit);advanceUntilIdle();assertTrue(vm.state.value.failed)
        assertEquals("QA draft",vm.state.value.draft["workplace"]!!.value);assertFalse(vm.state.value.savedSuccessfully)
        api.failure=false;vm.save();advanceUntilIdle();assertTrue(vm.state.value.savedSuccessfully)
    }
    @Test fun retryReloadWithSavedFieldsPerformsGetWithoutPatch()=runTest {
        val api=Transport();val vm=PersonalInformationViewModel(api,tokens,StandardTestDispatcher(testScheduler));advanceUntilIdle()
        assertTrue(vm.state.value.saved.isNotEmpty())
        api.getFailure=true;vm.load();advanceUntilIdle();assertTrue(vm.state.value.failed)
        api.getFailure=false;vm.load();advanceUntilIdle()
        assertFalse(vm.state.value.failed);assertFalse(vm.state.value.loading);assertEquals(0,api.mutations)
    }

}
