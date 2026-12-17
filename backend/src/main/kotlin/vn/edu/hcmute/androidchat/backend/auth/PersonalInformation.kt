package vn.edu.hcmute.androidchat.backend.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable enum class FieldVisibility { PUBLIC, FRIENDS, ONLY_ME }
@Serializable data class PersonalField(val value: String? = null, val visibility: FieldVisibility = FieldVisibility.ONLY_ME)
@Serializable data class PersonalInformation(
    val livingPlace: PersonalField = PersonalField(),
    val hometown: PersonalField = PersonalField(),
    val birthDate: PersonalField = PersonalField(),
    val relationshipStatus: PersonalField = PersonalField(),
    val gender: PersonalField = PersonalField(),
    val workplace: PersonalField = PersonalField(),
    val occupation: PersonalField = PersonalField()
) {
    fun validated(today: LocalDate = LocalDate.now(java.time.ZoneOffset.UTC)): PersonalInformation {
        fun text(field: PersonalField): PersonalField {
            val value = field.value?.trim()?.takeIf { it.isNotEmpty() }
            if (value != null && (value.length > 160 || value.any { it.isISOControl() }))
                throw AuthValidationException("Personal fields must contain at most 160 printable characters")
            return field.copy(value = value)
        }
        val result = copy(livingPlace=text(livingPlace), hometown=text(hometown), birthDate=text(birthDate),
            relationshipStatus=text(relationshipStatus), gender=text(gender), workplace=text(workplace), occupation=text(occupation))
        result.birthDate.value?.let {
            val date = runCatching { LocalDate.parse(it) }.getOrNull()
                ?: throw AuthValidationException("Birth date must be a valid ISO date")
            if (date > today || date.year < 1900) throw AuthValidationException("Birth date is outside the supported range")
        }
        if (result.relationshipStatus.value !in setOf(null,"SINGLE","IN_RELATIONSHIP","MARRIED","OTHER"))
            throw AuthValidationException("Unknown relationship status")
        if (result.gender.value !in setOf(null,"MALE","FEMALE","OTHER")) throw AuthValidationException("Unknown gender")
        return result
    }
    fun visibleTo(owner: Boolean, friend: Boolean): PersonalInformation {
        fun filter(f: PersonalField) = if (owner || f.visibility == FieldVisibility.PUBLIC ||
            (friend && f.visibility == FieldVisibility.FRIENDS)) f else PersonalField()
        return copy(livingPlace=filter(livingPlace),hometown=filter(hometown),birthDate=filter(birthDate),
            relationshipStatus=filter(relationshipStatus),gender=filter(gender),workplace=filter(workplace),occupation=filter(occupation))
    }
}
internal val personalJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }

@Serializable data class OtherUserProfile(val user: PublicUser, val personalInformation: PersonalInformation, val canMessage: Boolean = true)
