package vn.edu.hcmute.androidchat.backend.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.time.Clock
import java.util.Date

@Serializable enum class MessageAudience { FRIENDS, EVERYONE }
@Serializable enum class CallAudience { FRIENDS, CONTACTS, EVERYONE }
@Serializable enum class BlockChannel { MESSAGES, CALLS }
@Serializable enum class DiscoverySource { SEARCH, PHONE, QR, COMMON_GROUP, CONTACT_CARD }
@Serializable data class CommunicationPrivacy(
 val readReceipts:Boolean=true,
 val messages:MessageAudience=MessageAudience.EVERYONE,
 val calls:CallAudience=CallAudience.EVERYONE,
 val qrRequests:Boolean=true,
 val commonGroupRequests:Boolean=true,
 val contactCardRequests:Boolean=true
)
@Serializable data class PrivacyPatch(
 val readReceipts:Boolean?=null,val messages:MessageAudience?=null,val calls:CallAudience?=null,
 val qrRequests:Boolean?=null,val commonGroupRequests:Boolean?=null,val contactCardRequests:Boolean?=null
)
@Serializable data class AvatarHistory(val items:List<String>)
@Serializable data class ResolveProfileRequest(val payload:String)
@Serializable data class ResolvedProfile(val user:PublicUser,val source:DiscoverySource,val discoveryToken:String?)
@Serializable data class ContactCardResponse(val payload:String)
internal val privacyJson=Json { ignoreUnknownKeys=true; encodeDefaults=true }

internal class UserPrivacyService(private val repo:AuthRepository,private val config:AppConfig,private val clock:Clock) {
 fun settings(id:Long):CommunicationPrivacy {
  val user=repo.findUserById(id)?:throw UserNotFoundException()
  return privacyJson.decodeFromString(user.privacySettings)
 }
 fun patch(id:Long,patch:PrivacyPatch):CommunicationPrivacy {
  val fields=privacyJson.encodeToJsonElement(patch).jsonObject.filterValues {it !is JsonNull}
  if(fields.isEmpty()) throw AuthValidationException("Provide a privacy preference")
  repo.mergePrivacy(id,JsonObject(fields).toString())
  return settings(id)
 }
 fun blocked(first:Long,second:Long,channel:BlockChannel)=repo.isChannelBlockedBetween(first,second,channel)
 fun canMessage(sender:Long,target:Long):Boolean {
  if(repo.findUserById(target)==null || blocked(sender,target,BlockChannel.MESSAGES))return false
  return settings(target).messages==MessageAudience.EVERYONE || repo.areFriends(sender,target)
 }
 fun canCall(caller:Long,target:Long):Boolean {
  if(repo.findUserById(target)==null || blocked(caller,target,BlockChannel.CALLS))return false
  return when(settings(target).calls) {
   CallAudience.EVERYONE -> true
   CallAudience.FRIENDS -> repo.areFriends(caller,target)
   CallAudience.CONTACTS -> repo.areFriends(caller,target) || repo.hasPriorDirectContact(target,caller)
  }
 }
 fun changeBlock(owner:Long,target:Long,channel:BlockChannel,blocked:Boolean) {
  if(owner<=0 || target<=0 || owner==target)throw AuthValidationException("Invalid block target")
  if(repo.findUserById(target)==null)throw UserNotFoundException()
  repo.setChannelBlock(owner,target,channel,blocked)
 }
 fun blocks(owner:Long,channel:BlockChannel)=BlockedUsersResponse(repo.listChannelBlocks(owner,channel).map {it.toPublicUser()})
 fun issueDiscovery(viewer:Long,target:Long,source:DiscoverySource):String = JWT.create()
  .withIssuer(config.jwtIssuer).withAudience("android-chat-discovery").withSubject(target.toString())
  .withClaim("viewer",viewer).withClaim("source",source.name)
  .withExpiresAt(Date.from(clock.instant().plusSeconds(600))).sign(Algorithm.HMAC256(config.jwtSecret))
 fun verifyFriendSource(viewer:Long,target:Long,source:DiscoverySource?,proof:String?) {
  val prefs=settings(target)
  if(proof==null) {
   if(source!=null || !prefs.qrRequests || !prefs.commonGroupRequests || !prefs.contactCardRequests)
    throw AuthValidationException("A verified discovery source is required")
   return // Legacy compatibility only while no new source restriction is selected.
  }
  val verified=runCatching {JWT.require(Algorithm.HMAC256(config.jwtSecret)).withIssuer(config.jwtIssuer)
   .withAudience("android-chat-discovery").build().verify(proof)}.getOrElse {throw AuthValidationException("Invalid or expired discovery proof")}
  if(verified.subject!=target.toString() || verified.getClaim("viewer").asLong()!=viewer)
   throw AuthValidationException("Discovery proof belongs to another viewer or target")
  val actual=runCatching {DiscoverySource.valueOf(verified.getClaim("source").asString())}.getOrElse {throw AuthValidationException("Invalid discovery source")}
  if(source!=null && actual!=source)throw AuthValidationException("Discovery source mismatch")
  val allowed=when(actual) {
   DiscoverySource.QR -> prefs.qrRequests
   DiscoverySource.COMMON_GROUP -> prefs.commonGroupRequests && repo.haveCommonGroup(viewer,target)
   DiscoverySource.CONTACT_CARD -> prefs.contactCardRequests
   DiscoverySource.SEARCH -> true
   DiscoverySource.PHONE -> repo.findUserById(target)?.let {it.phoneDiscoverable && it.phoneVerifiedAt!=null}==true
  }
  if(!allowed)throw UserBlockedException()
 }
 fun resolve(viewer:Long,payload:String):ResolvedProfile {
  if(payload.length>4096)throw AuthValidationException("Invalid profile identifier")
  val uri=runCatching {java.net.URI(payload.trim())}.getOrElse {throw AuthValidationException("Invalid profile identifier")}
  if(uri.scheme!="androidchat" || uri.query!=null || uri.fragment!=null || uri.userInfo!=null || uri.port!=-1)
   throw AuthValidationException("Invalid profile identifier")
  val value=uri.path?.removePrefix("/").orEmpty()
  val source:DiscoverySource
  val target:Long
  when(uri.host) {
   "profile" -> {target=value.toLongOrNull()?.takeIf {it>0}?:throw AuthValidationException("Invalid profile ID");source=DiscoverySource.QR}
   "card" -> {
    val card=runCatching {JWT.require(Algorithm.HMAC256(config.jwtSecret)).withIssuer(config.jwtIssuer)
     .withAudience("android-chat-contact-card").build().verify(value)}.getOrElse {throw AuthValidationException("Invalid contact card")}
    target=card.subject.toLongOrNull()?:throw AuthValidationException("Invalid contact card");source=DiscoverySource.CONTACT_CARD
   }
   else -> throw AuthValidationException("Unknown profile identifier")
  }
  val user=repo.findUserById(target)?:throw UserNotFoundException()
  if(viewer!=target && repo.isBlockedBetween(viewer,target))throw UserNotFoundException()
  val prefs=settings(target)
  val enabled=if(source==DiscoverySource.QR)prefs.qrRequests else prefs.contactCardRequests
  return ResolvedProfile(user.toPublicUser(),source,if(enabled)issueDiscovery(viewer,target,source)else null)
 }
 fun commonGroupProof(viewer:Long,target:Long):ResolvedProfile {
  val user=repo.findUserById(target)?:throw UserNotFoundException()
  if(!settings(target).commonGroupRequests || !repo.haveCommonGroup(viewer,target) || repo.isBlockedBetween(viewer,target))throw UserBlockedException()
  return ResolvedProfile(user.toPublicUser(),DiscoverySource.COMMON_GROUP,issueDiscovery(viewer,target,DiscoverySource.COMMON_GROUP))
 }
 fun card(owner:Long):ContactCardResponse {
  settings(owner)
  val token=JWT.create().withIssuer(config.jwtIssuer).withAudience("android-chat-contact-card").withSubject(owner.toString())
   .withExpiresAt(Date.from(clock.instant().plusSeconds(86400))).sign(Algorithm.HMAC256(config.jwtSecret))
  return ContactCardResponse("androidchat://card/$token")
 }
}
