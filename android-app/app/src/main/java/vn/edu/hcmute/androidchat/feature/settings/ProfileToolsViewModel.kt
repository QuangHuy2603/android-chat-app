package vn.edu.hcmute.androidchat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpTransport
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.auth.model.User

data class ProfileToolsState(val privacy:Map<String,String> = emptyMap(),val history:List<String> = emptyList(),val blockedMessages:List<User> = emptyList(),val blockedCalls:List<User> = emptyList(),val loading:Boolean=false,val failed:Boolean=false)
class ProfileToolsViewModel(private val transport:AuthHttpTransport,private val tokens:AuthTokenProvider,private val onBlocksChanged:()->Unit={}):ViewModel() {
    private val mutable=MutableStateFlow(ProfileToolsState())
    val state=mutable.asStateFlow()
    private suspend fun request(method:String,path:String,body:JSONObject?=null):JSONObject {
        val owner=tokens.accessToken()?:error("No session")
        var response=transport.execute(method,path,body?.toString(),owner)
        if(response.statusCode==401) {
            val refreshed=tokens.refreshAfterUnauthorized()?:error("Session expired")
            response=transport.execute(method,path,body?.toString(),refreshed)
        }
        check(response.statusCode in 200..299)
        return if(response.body.isBlank())JSONObject()else JSONObject(response.body)
    }
    private fun privacy(json:JSONObject)=listOf("readReceipts","messages","calls","qrRequests","commonGroupRequests","contactCardRequests").associateWith {json.get(it).toString()}
    private fun users(json:JSONObject):List<User> {val a=json.getJSONArray("items");return (0 until a.length()).map {i -> val u=a.getJSONObject(i);User(u.getLong("id"),null,u.getString("username"),u.getString("displayName"),avatarUrl=u.optString("avatarUrl").takeUnless {it=="null" || it.isBlank()})}}
    fun load()=run {
        val prefs=privacy(request("GET","/users/me/privacy"))
        val history=request("GET","/users/me/avatar-history").getJSONArray("items").let {a ->(0 until a.length()).map {a.getString(it)}}
        val messages=users(request("GET","/users/me/blocks/messages"));val calls=users(request("GET","/users/me/blocks/calls"))
        mutable.value=ProfileToolsState(prefs,history,messages,calls)
    }
    fun patch(key:String,value:String)=run {
        val typed:Any=when(value){"true"->true;"false"->false;else->value}
        val prefs=privacy(request("PATCH","/users/me/privacy",JSONObject().put(key,typed)))
        mutable.update {it.copy(privacy=prefs)}
    }
    fun unblock(id:Long,channel:String)=run {request("DELETE","/users/$id/block/$channel");
        mutable.update {if(channel=="messages")it.copy(blockedMessages=it.blockedMessages.filter {u->u.id!=id})else it.copy(blockedCalls=it.blockedCalls.filter {u->u.id!=id})};onBlocksChanged()}
    fun resolve(payload:String,onResolved:(Long)->Unit) = resolveUser(payload) { onResolved(it.id) }
    fun resolveUser(payload:String,onResolved:(User)->Unit)=run {
        val result=request("POST","/users/resolve-profile",JSONObject().put("payload",payload))
        val u=result.getJSONObject("user")
        fun optional(json:JSONObject,key:String)=json.optString(key).takeIf {it.isNotBlank() && it!="null"}
        onResolved(User(u.getLong("id"),null,u.getString("username"),u.getString("displayName"),
            avatarUrl=optional(u,"avatarUrl"),bio=optional(u,"bio"),discoveryToken=optional(result,"discoveryToken")))
    }
    private fun run(action:suspend()->Unit) {
        if(mutable.value.loading)return
        mutable.update {it.copy(loading=true,failed=false)}
        viewModelScope.launch {try {action()}catch(cancel:CancellationException){throw cancel}catch(_:Exception){mutable.update {it.copy(failed=true)}}finally{mutable.update {it.copy(loading=false)}}}
    }
}
