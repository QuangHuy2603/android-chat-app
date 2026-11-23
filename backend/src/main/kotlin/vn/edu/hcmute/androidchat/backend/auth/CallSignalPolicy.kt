package vn.edu.hcmute.androidchat.backend.auth

import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.edu.hcmute.androidchat.backend.chat.CallSignalPayload
import vn.edu.hcmute.androidchat.backend.common.DatabaseManager

/** Adapts the existing Android WS-first protocol to durable, authorized direct call sessions. */
internal class CallSignalPolicy(private val database:DatabaseManager,private val privacy:UserPrivacyService) {
 suspend fun authorize(actor:Long,signal:CallSignalPayload):Boolean = withContext(Dispatchers.IO) {
  database.withConnection {connection ->
   val members=connection.prepareStatement("SELECT user_id FROM conversation_members WHERE conversation_id=? AND left_at IS NULL").use {q ->
    q.setLong(1,signal.conversationId);q.executeQuery().use {r ->buildSet {while(r.next())add(r.getLong(1))}}
   }
   if(actor !in members || signal.targetUserId?.let {it !in members || it==actor}==true)return@withConnection false
   val type=connection.prepareStatement("SELECT type FROM conversations WHERE id=?").use {q ->q.setLong(1,signal.conversationId);q.executeQuery().use {r ->if(r.next())r.getString(1)else null}}
   val kind=signal.signalType.uppercase()
   // Preserve the shipped mesh group-call contract, strictly on a real GROUP conversation.
   if(type=="GROUP" && signal.callId=="group-${signal.conversationId}")
    return@withConnection kind in setOf("GROUP_JOIN","GROUP_LEAVE","OFFER","ANSWER","ICE_CANDIDATE","END")
   if(type!="DIRECT" || members.size!=2 || runCatching {UUID.fromString(signal.callId).toString()==signal.callId}.getOrDefault(false).not())return@withConnection false
   val peer=(members-actor).single()
   val autoCommit=connection.autoCommit
   connection.autoCommit=false
   try {
    if(kind=="INVITE") {
     if(!privacy.canCall(actor,peer)) {connection.rollback();return@withConnection false}
     val media=signal.sdpOrCandidate?.lowercase()
     if(media !in setOf("audio","video")) {connection.rollback();return@withConnection false}
     connection.prepareStatement("""
      INSERT INTO call_sessions(call_id,conversation_id,caller_id,callee_id,media,mode,state,participant_ids,active_participant_ids)
      VALUES(?,?,?,?,?,'DIRECT','RINGING',jsonb_build_array(?::bigint,?::bigint),jsonb_build_array(?::bigint))
      ON CONFLICT(call_id) DO NOTHING
     """.trimIndent()).use {q ->q.setString(1,signal.callId);q.setLong(2,signal.conversationId);q.setLong(3,actor);q.setLong(4,peer);q.setString(5,media);q.setLong(6,actor);q.setLong(7,peer);q.setLong(8,actor);q.executeUpdate()}
    }
    val allowed=connection.prepareStatement("SELECT caller_id,callee_id,conversation_id,mode,state FROM call_sessions WHERE call_id=? FOR UPDATE").use {q ->
     q.setString(1,signal.callId)
     q.executeQuery().use {r ->
      if(!r.next() || r.getLong("conversation_id")!=signal.conversationId || r.getString("mode")!="DIRECT")false
      else {
       val caller=r.getLong("caller_id");val callee=r.getLong("callee_id");val state=r.getString("state")
       if(setOf(caller,callee)!=members || state in setOf("ENDED","DECLINED"))false
       else if(kind !in setOf("END","DECLINE") && !privacy.canCall(caller,callee))false
       else when(kind) {
        "INVITE" ->actor==caller && state=="RINGING"
        "OFFER" ->actor==caller && state in setOf("RINGING","ACCEPTED")
        "ACCEPT","ANSWER" ->actor==callee && (kind=="ACCEPT" || state=="ACCEPTED")
        "DECLINE" ->actor==callee && state=="RINGING"
        "END","ICE_CANDIDATE" ->true
        else ->false
       }
      }
     }
    }
    if(allowed) {
     val next=when(kind){"ACCEPT"->"ACCEPTED";"DECLINE"->"DECLINED";"END"->"ENDED";else->null}
     if(next!=null)connection.prepareStatement("UPDATE call_sessions SET state=?,updated_at=NOW(),active_participant_ids=CASE WHEN ?='ACCEPTED' THEN participant_ids ELSE '[]'::jsonb END WHERE call_id=?").use {q ->q.setString(1,next);q.setString(2,next);q.setString(3,signal.callId);q.executeUpdate()}
     connection.commit()
    }else connection.rollback()
    allowed
   }catch(failure:Exception){connection.rollback();throw failure}finally{connection.autoCommit=autoCommit}
  }
 }
}
