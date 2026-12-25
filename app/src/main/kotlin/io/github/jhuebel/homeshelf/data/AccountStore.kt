package io.github.jhuebel.homeshelf.data

import android.content.Context
import kotlinx.serialization.json.Json

/** Where saved accounts live. The app's private storage is not backed up (allowBackup is off). */
interface AccountStore {
    fun load(): AccountData
    fun save(data: AccountData)
}

class PrefsAccountStore(context: Context) : AccountStore {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): AccountData =
        prefs.getString("data", null)?.let { runCatching { json.decodeFromString<AccountData>(it) }.getOrNull() }
            ?: AccountData()

    override fun save(data: AccountData) {
        prefs.edit().putString("data", json.encodeToString(AccountData.serializer(), data)).apply()
    }
}

class MemoryAccountStore : AccountStore {
    private var data = AccountData()
    override fun load() = data
    override fun save(data: AccountData) { this.data = data }
}

fun AccountData.upsert(account: Account) =
    AccountData(lastId = account.id, accounts = accounts.filter { it.id != account.id } + account)

fun AccountData.remove(id: String) =
    AccountData(lastId = if (lastId == id) "" else lastId, accounts = accounts.filter { it.id != id })
