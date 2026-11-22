package vn.edu.hcmute.androidchat.feature.contacts.model

import java.text.Collator
import java.util.Locale
import vn.edu.hcmute.androidchat.feature.auth.model.User

fun orderedFriends(users: List<User>): List<User> {
    val collator = Collator.getInstance(Locale.forLanguageTag("vi")).apply { strength = Collator.PRIMARY }
    return users.distinctBy(User::id).sortedWith { a, b ->
        collator.compare(a.displayName.ifBlank { a.username }, b.displayName.ifBlank { b.username })
            .takeIf { it != 0 }
            ?: a.username.lowercase(Locale.ROOT).compareTo(b.username.lowercase(Locale.ROOT)).takeIf { it != 0 }
            ?: a.id.compareTo(b.id)
    }
}
