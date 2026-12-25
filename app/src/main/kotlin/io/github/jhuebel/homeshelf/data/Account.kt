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
    val pinSalt: String = "",
    val pinHash: String = "",
    val pinFails: Int = 0,
    val pinLockUntil: Long = 0,
    /** "grid" or "list", and 4, 5 or 6 columns: how the library is laid out for this user. */
    val libraryView: String = "grid",
    val gridColumns: Int = 6,
) {
    /** The chosen picture, or one picked from the name so different users start different. */
    val avatarNumber: Int
        get() = if (avatar in 1..AVATAR_COUNT) avatar else username.sumOf { it.code } % AVATAR_COUNT + 1

    companion object {
        const val AVATAR_COUNT = 30

        fun makeId(userId: String, localUrl: String, remoteUrl: String) =
            userId + "@" + remoteUrl.ifEmpty { localUrl }
    }
}

@Serializable
data class AccountData(val lastId: String = "", val accounts: List<Account> = emptyList())
