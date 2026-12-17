package vn.edu.hcmute.androidchat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider

data class OtherProfile(val user:User,val fields:Map<String,PersonalField>,val canMessage:Boolean=true)
fun interface OtherProfileRepository { suspend fun fetch(peerUserId:Long):OtherProfile }
class RemoteOtherProfileRepository(private val transport:AuthHttpTransport,private val tokens:AuthTokenProvider):OtherProfileRepository {
    override suspend fun fetch(peerUserId:Long):OtherProfile {
        val token=tokens.accessToken()?:throw AuthHttpException(401)
        val response=transport.execute("GET","/users/$peerUserId/profile",bearerToken=token)
        if(response.statusCode !in 200..299) throw AuthHttpException(response.statusCode)
        val json=JSONObject(response.body);val u=json.getJSONObject("user")
        check(u.getLong("id")==peerUserId)
        fun optional(key:String)=u.optString(key).takeUnless { it.isBlank() || it=="null" }
        val user=User(peerUserId,null,u.getString("username"),u.getString("displayName"),avatarUrl=optional("avatarUrl"),bio=optional("bio"))
        val info=json.getJSONObject("personalInformation")
        val fields=personalFieldKeys.associateWith { key -> val field=info.optJSONObject(key)
            PersonalField(field?.optString("value")?.takeUnless { it=="null" }.orEmpty()) }
        val canMessage=json.optBoolean("canMessage",true)
        return OtherProfile(user,fields,canMessage=canMessage)
    }
}
data class OtherProfileState(val peerId:Long?=null,val loading:Boolean=false,val profile:OtherProfile?=null,val failed:Boolean=false,val discoveryToken:String?=null,val friendRequestAllowed:Boolean=true)
class OtherUserProfileViewModel(private val repository:OtherProfileRepository,private val dispatcher:CoroutineDispatcher=Dispatchers.Main.immediate):ViewModel() {
    private val mutable=MutableStateFlow(OtherProfileState());val state=mutable.asStateFlow()
    private var job:Job?=null
    private var generation=0L
    fun open(peerId:Long,ownerId:Long,discoveryToken:String?=null,friendRequestAllowed:Boolean=true) {
        clear()
        if(peerId<=0 || peerId==ownerId) { mutable.value=OtherProfileState(failed=true);return }
        val version=generation
        mutable.value=OtherProfileState(peerId=peerId,loading=true,discoveryToken=discoveryToken,friendRequestAllowed=friendRequestAllowed)
        job=viewModelScope.launch(dispatcher) {
            try {
                val profile=repository.fetch(peerId)
                ensureActive()
                if(version==generation) mutable.value=OtherProfileState(peerId=peerId,profile=profile,discoveryToken=discoveryToken,friendRequestAllowed=friendRequestAllowed)
            } catch(cancel:CancellationException) { throw cancel }
            catch(_:Exception) { if(version==generation) mutable.value=OtherProfileState(peerId=peerId,failed=true,discoveryToken=discoveryToken,friendRequestAllowed=friendRequestAllowed) }
        }
    }
    fun onScreenDeparture(forCall: Boolean) { if (!forCall) clear() }
    fun clear() { generation++;job?.cancel();job=null;mutable.value=OtherProfileState() }
    override fun onCleared() { clear() }
}
