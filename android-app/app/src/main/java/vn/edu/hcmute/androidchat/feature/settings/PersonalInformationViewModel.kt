package vn.edu.hcmute.androidchat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpTransport
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider

data class PersonalField(val value: String = "", val visibility: String = "ONLY_ME")
data class PersonalInfoState(val saved: Map<String,PersonalField> = emptyMap(), val draft: Map<String,PersonalField> = emptyMap(),
    val loading: Boolean = true, val saving: Boolean = false, val failed: Boolean = false, val savedSuccessfully: Boolean = false)
val personalFieldKeys = listOf("livingPlace","hometown","birthDate","relationshipStatus","gender","workplace","occupation")
class PersonalInformationViewModel(private val transport: AuthHttpTransport, private val tokens: AuthTokenProvider, private val dispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Main.immediate): ViewModel() {
    private val mutable = MutableStateFlow(PersonalInfoState())
    val state = mutable.asStateFlow()
    init { load() }
    fun load() {
        mutable.value=mutable.value.copy(loading=true,failed=false)
        viewModelScope.launch(dispatcher) {
            try {
                val info = request("GET")
                mutable.value=PersonalInfoState(saved=info,draft=info,loading=false)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { mutable.value=mutable.value.copy(loading=false,failed=true) }
        }
    }
    fun edit(key: String, value: PersonalField) {
        if(key !in personalFieldKeys) return
        if(!mutable.value.saving) mutable.value=mutable.value.copy(draft=mutable.value.draft+(key to value),failed=false,savedSuccessfully=false)
    }
    fun discard() { mutable.value=mutable.value.copy(draft=mutable.value.saved,savedSuccessfully=false,failed=false) }
    fun save() {
        val before=mutable.value
        if(before.loading || before.saving || before.draft.values.any { it.value.length>160 }) return
        mutable.value=before.copy(saving=true,failed=false)
        viewModelScope.launch(dispatcher) {
            try {
                val changed=personalFieldKeys.filter {before.draft[it]!=before.saved[it]}
                require(changed.size==1) { "Save exactly one field" }
                val result=request("PATCH",before.draft,changed.single())
                mutable.value=PersonalInfoState(saved=result,draft=result,loading=false,savedSuccessfully=true)
            } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch(_: Exception) { mutable.value=mutable.value.copy(saving=false,failed=true) }
        }
    }
    private suspend fun request(method: String, fields: Map<String,PersonalField>?=null, key:String?=null): Map<String,PersonalField> {
        val body=fields?.let { values -> JSONObject().apply { personalFieldKeys.forEach { key ->
            val field=values[key]?:PersonalField()
            put(key,JSONObject().put("value",field.value.ifBlank { null }?:JSONObject.NULL).put("visibility",field.visibility))
        } }.toString() }
        val actualBody=if(key!=null) {
            val field=fields?.get(key)?:PersonalField()
            JSONObject().put("value",field.value.ifBlank {null}?:JSONObject.NULL).put("visibility",field.visibility).toString()
        } else body
        val token=tokens.accessToken()?:error("No session")
        val response=transport.execute(method,"/users/me/personal-information"+(key?.let {"/$it"}?:""),actualBody,token)
        check(response.statusCode in 200..299)
        val json=JSONObject(response.body)
        return personalFieldKeys.associateWith { key -> val f=json.optJSONObject(key)
            PersonalField(f?.optString("value","")?.takeUnless { it=="null" }.orEmpty(),f?.optString("visibility","ONLY_ME")?:"ONLY_ME") }
    }
}
