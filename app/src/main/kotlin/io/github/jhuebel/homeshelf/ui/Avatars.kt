package io.github.jhuebel.homeshelf.ui

import io.github.jhuebel.homeshelf.R

/** The pictures a user can choose from, 1-based like [io.github.jhuebel.homeshelf.data.Account.avatarNumber]. */
object Avatars {
    private val all = listOf(
    R.drawable.avatar_01,
    R.drawable.avatar_02,
    R.drawable.avatar_03,
    R.drawable.avatar_04,
    R.drawable.avatar_05,
    R.drawable.avatar_06,
    R.drawable.avatar_07,
    R.drawable.avatar_08,
    R.drawable.avatar_09,
    R.drawable.avatar_10,
    R.drawable.avatar_11,
    R.drawable.avatar_12,
    R.drawable.avatar_13,
    R.drawable.avatar_14,
    R.drawable.avatar_15,
    R.drawable.avatar_16,
    R.drawable.avatar_17,
    R.drawable.avatar_18,
    R.drawable.avatar_19,
    R.drawable.avatar_20,
    R.drawable.avatar_21,
    R.drawable.avatar_22,
    R.drawable.avatar_23,
    R.drawable.avatar_24,
    R.drawable.avatar_25,
    R.drawable.avatar_26,
    R.drawable.avatar_27,
    R.drawable.avatar_28,
    R.drawable.avatar_29,
    R.drawable.avatar_30,
    )
    fun of(number: Int): Int = all[(number - 1).coerceIn(0, all.size - 1)]
    val addUser = R.drawable.add_user
}
