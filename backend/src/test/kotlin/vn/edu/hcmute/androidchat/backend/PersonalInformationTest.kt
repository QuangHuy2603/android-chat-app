package vn.edu.hcmute.androidchat.backend
import kotlin.test.*
import java.time.LocalDate
import vn.edu.hcmute.androidchat.backend.auth.*
class PersonalInformationTest {
    @Test fun eachFieldDefaultsPrivateAndFilteringNeverReturnsHiddenValues() {
        assertEquals(FieldVisibility.ONLY_ME,PersonalField().visibility)
        val info=PersonalInformation(livingPlace=PersonalField("public",FieldVisibility.PUBLIC),
            hometown=PersonalField("friends",FieldVisibility.FRIENDS),occupation=PersonalField("private"))
        assertEquals("private",info.visibleTo(true,false).occupation.value)
        assertEquals("friends",info.visibleTo(false,true).hometown.value)
        assertNull(info.visibleTo(false,true).occupation.value)
        assertNull(info.visibleTo(false,false).hometown.value)
        assertEquals("public",info.visibleTo(false,false).livingPlace.value)
        assertNull(info.visibleTo(false,false).occupation.value)
    }
    @Test fun invalidDatesEnumsAndOversizeAreRejectedAndEmptyClears() {
        for(date in listOf("2026-02-30","2099-01-01","not-a-date"))
            assertFails { PersonalInformation(birthDate=PersonalField(date)).validated(LocalDate.of(2026,11,21)) }
        assertFails { PersonalInformation(gender=PersonalField("guess")).validated() }
        assertFails { PersonalInformation(hometown=PersonalField("x".repeat(161))).validated() }
        assertNull(PersonalInformation(hometown=PersonalField("  ")).validated().hometown.value)
        assertEquals("2000-02-29",PersonalInformation(birthDate=PersonalField("2000-02-29")).validated().birthDate.value)
    }
}
