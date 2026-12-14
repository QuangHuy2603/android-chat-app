package vn.edu.hcmute.androidchat.feature.chat.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpTransport
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.chat.data.*
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.groups.model.GroupRole

data class DirectGroup(val conversation:ConversationUiModel,val joined:Boolean,val canAdd:Boolean)
data class DirectInfoState(
    val conversationId:Long=0,val settings:DirectConversationSettings=DirectConversationSettings(),
    val groups:List<DirectGroup> = emptyList(),val messages:List<MessageUiModel> = emptyList(),
    val blockMessages:Boolean=false,val blockCalls:Boolean=false,val loading:Boolean=false,
    val busy:Boolean=false,val error:Boolean=false,val passwordError:Boolean=false,
    val hasMoreMedia:Boolean=true
)

/** UI19 orchestration uses existing authenticated repositories; no synthetic conversation data. */
class DirectInfoViewModel(
    private val baseUrl:String,private val tokens:AuthTokenProvider,private val transport:AuthHttpTransport,
    private val api:ChatApiService,private val preferences:DirectConversationStore,
    private val cache:ChatLocalCache?=null,private val onHistoryCleared:(Long,Long)->Unit={_,_->}
):ViewModel() {
    private val mutable=MutableStateFlow(DirectInfoState())
    val state=mutable.asStateFlow()
    private var owner=0L;private var peer=0L;private var generation=0
    private var cursor:String?=null
    private var job:Job?=null
    private suspend fun token()=tokens.accessToken()?:error("No session")
    private suspend fun request(method:String,path:String,body:JSONObject?=null):JSONObject {
        var r=transport.execute(method,path,body?.toString(),token())
        if(r.statusCode==401)r=transport.execute(method,path,body?.toString(),tokens.refreshAfterUnauthorized()?:error("Session expired"))
        check(r.statusCode in 200..299)
        return if(r.body.isBlank())JSONObject()else JSONObject(r.body)
    }
    fun open(ownerId:Long,peerId:Long,conversationId:Long) {
        job?.cancel();generation++;owner=ownerId;peer=peerId;cursor=null
        mutable.value=DirectInfoState(conversationId,preferences.get(owner,conversationId))
        refresh()
    }
    fun openVisibility(ownerId: Long, conversationId: Long) {
        require(ownerId > 0 && conversationId > 0)
        job?.cancel()
        generation++
        owner = ownerId
        peer = 0
        cursor = null
        mutable.value = DirectInfoState(conversationId, preferences.get(ownerId, conversationId))
    }
    fun refresh()=run {
        val t=token();val groups=mutableListOf<DirectGroup>();var next:String?=null
        do {
            val page=api.listConversations(baseUrl,t,next,100).getOrThrow()
            for(c in page.items.filter {it.type==ConversationType.GROUP}) {
                val members=api.listGroupMembers(baseUrl,t,c.id).getOrThrow()
                val own=members.firstOrNull {it.userId==owner}?:continue
                groups+=DirectGroup(c,members.any {it.userId==peer},own.role==GroupRole.OWNER || own.role==GroupRole.ADMIN)
            }
            next=page.nextCursor.takeIf {page.hasMore};check(!page.hasMore || next!=null)
        }while(next!=null)
        suspend fun blocked(channel:String):Boolean {
            val a=request("GET","/users/me/blocks/$channel").getJSONArray("items")
            return (0 until a.length()).any {a.getJSONObject(it).getLong("id")==peer}
        }
        val bm=blocked("messages");val bc=blocked("calls")
        mutable.update {it.copy(groups=groups,blockMessages=bm,blockCalls=bc)}
    }
    fun deleteHistory(onDone:()->Unit) {
        val id=mutable.value.conversationId
        val expected=generation
        run {
            withContext(NonCancellable) {
                val cutoff=api.clearHistory(baseUrl,token(),id).getOrThrow()
                onHistoryCleared(id,cutoff)
                cache?.clearConversation(id,cutoff)
            }
            if(expected==generation) {
                mutable.update {it.copy(messages=emptyList(),hasMoreMedia=false)}
                updateSettings {it.copy(deleted=false)}
                onDone()
            }
        }
    }
    fun updateSettings(change:(DirectConversationSettings)->DirectConversationSettings) {
        val s=change(mutable.value.settings);preferences.set(owner,mutable.value.conversationId,s)
        mutable.update {it.copy(settings=s)}
    }
    fun hide(password:String,onDone:()->Unit)=run {
        val expected = generation
        // Server verifies the JWT owner, not an email or peer ID supplied by the client.
        val verified=request("POST","/auth/verify-password",JSONObject().put("password",password)).optBoolean("verified",false)
        currentCoroutineContext().ensureActive()
        if (expected != generation) return@run
        if(verified){updateSettings {it.copy(hidden=true)};onDone()}else mutable.update {it.copy(passwordError=true)}
    }
    fun clearPasswordError(){mutable.update {it.copy(passwordError=false,error=false)}}
    fun blocks(messages:Boolean,calls:Boolean,onDone:()->Unit)=run {
        // Each endpoint is independent. Refresh confirmed values even if a partial request fails.
        try {
            if(messages!=mutable.value.blockMessages) {
                request(if(messages)"POST"else"DELETE","/users/$peer/block/messages")
                mutable.update {it.copy(blockMessages=messages)}
            }
            if(calls!=mutable.value.blockCalls) {
                request(if(calls)"POST"else"DELETE","/users/$peer/block/calls")
                mutable.update {it.copy(blockCalls=calls)}
            }
            onDone()
        }catch(e:Exception){throw e}
    }
    fun addGroups(ids:Set<Long>,onDone:()->Unit)=run {
        val eligible=mutable.value.groups.filter {it.canAdd && !it.joined}.map {it.conversation.id}.toSet()
        check(ids.isNotEmpty() && eligible.containsAll(ids))
        for(id in ids) {
            api.addGroupMembers(baseUrl,token(),id,listOf(peer)).getOrThrow()
            mutable.update {s->s.copy(groups=s.groups.map {if(it.conversation.id==id)it.copy(joined=true)else it})}
        }
        onDone()
    }
    fun loadMedia()=run {
        val s=mutable.value;if(!s.hasMoreMedia)return@run
        val page=api.listMessages(baseUrl,token(),s.conversationId,owner,cursor,100).getOrThrow()
        cursor=page.nextCursor
        mutable.update {it.copy(messages=(it.messages+page.items.filter {m->m.conversationId==s.conversationId && !m.isRecalled}).distinctBy {m->m.localId},hasMoreMedia=page.hasMore && cursor!=null)}
    }
    private fun run(action:suspend()->Unit) {
        if(mutable.value.busy)return
        val expected=generation
        mutable.update {it.copy(busy=true,error=false)}
        job=viewModelScope.launch {
            try{action()}catch(c:CancellationException){throw c}catch(_:Exception){if(expected==generation)mutable.update {it.copy(error=true)}}
            finally{if(expected==generation)mutable.update {it.copy(busy=false)}}
        }
    }
}
