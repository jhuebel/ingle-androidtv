package io.github.jhuebel.homeshelf.data

import kotlinx.serialization.Serializable

/** A saved sign-in. Only addresses, names and the refresh token are kept, never a password. */
@Serializable
data class Account(
    val id: String,
    val userId: String,
    val username: String,
    val localUrl: String,
    val remoteUrl: String,
    val refreshToken: String,
    val libraryId: String = "",
    val avatar: Int = 0,
) {
    companion object {
        fun makeId(userId: String, localUrl: String, remoteUrl: String) =
            userId + "@" + remoteUrl.ifEmpty { localUrl }
    }
}

@Serializable
data class AccountData(val lastId: String = "", val accounts: List<Account> = emptyList())
