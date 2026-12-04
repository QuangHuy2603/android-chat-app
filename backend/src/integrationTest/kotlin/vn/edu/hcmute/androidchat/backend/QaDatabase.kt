package vn.edu.hcmute.androidchat.backend

internal fun requireIsolatedQaDatabase(url: String) {
    require(url in setOf(
        "jdbc:postgresql://127.0.0.1:55484/android_chat_qa",
        "jdbc:postgresql://127.0.0.1:25484/android_chat_qa"
    )) { "Only the isolated loopback QA database is permitted" }
}
