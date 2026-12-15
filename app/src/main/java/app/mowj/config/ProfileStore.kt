package app.mowj.config

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** A remote subscription the user added. */
@kotlinx.serialization.Serializable
data class Subscription(
    val id: String,
    val name: String,
    val url: String,
    val lastFetch: Long = 0L,
    val count: Int = 0,
    val error: String = ""
)

/** Everything the store persists. */
@kotlinx.serialization.Serializable
data class StoreData(
    val profiles: List<Profile> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val activeId: String = "",
    val routingMode: String = "GLOBAL",
    val bypassPrivate: Boolean = true,
    val dnsServers: List<String> = listOf("1.1.1.1", "8.8.8.8"),
    val perAppBypass: List<String> = emptyList()
)

/**
 * Persists profiles and subscriptions as JSON in the app's private dir.
 * Deliberately a plain file so it survives app restarts and can be
 * backed up by the user.
 */
class ProfileStore(context: Context) {

    private val file = File(context.filesDir, "profiles.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun load(): StoreData = runCatching {
        if (!file.exists()) return StoreData()
        json.decodeFromString<StoreData>(file.readText())
    }.getOrDefault(StoreData())

    fun save(data: StoreData) {
        runCatching {
            val tmp = File(file.parentFile, "profiles.json.tmp")
            tmp.writeText(json.encodeToString(data))
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    /* ------------------------- convenience ------------------------- */

    fun addProfiles(newOnes: List<Profile>): StoreData {
        val cur = load()
        // de-dupe on endpoint+credential so re-importing a sub doesn't duplicate
        val keys = cur.profiles.map { it.dedupeKey() }.toMutableSet()
        val fresh = newOnes.filter { keys.add(it.dedupeKey()) }
        val updated = cur.copy(
            profiles = cur.profiles + fresh,
            activeId = cur.activeId.ifBlank { fresh.firstOrNull()?.id.orEmpty() }
        )
        save(updated)
        return updated
    }

    fun removeProfile(id: String): StoreData {
        val cur = load()
        val left = cur.profiles.filterNot { it.id == id }
        val updated = cur.copy(
            profiles = left,
            activeId = if (cur.activeId == id) left.firstOrNull()?.id.orEmpty() else cur.activeId
        )
        save(updated)
        return updated
    }

    fun setActive(id: String): StoreData {
        val cur = load()
        val updated = cur.copy(activeId = id)
        save(updated)
        return updated
    }

    fun replaceSubscription(subId: String, profiles: List<Profile>, sub: Subscription): StoreData {
        val cur = load()
        val kept = cur.profiles.filterNot { it.subscriptionId == subId }
        val updated = cur.copy(
            profiles = kept + profiles,
            subscriptions = cur.subscriptions.filterNot { it.id == subId } + sub,
            activeId = if (cur.profiles.any { it.id == cur.activeId && it.subscriptionId == subId })
                profiles.firstOrNull()?.id ?: cur.activeId
            else cur.activeId
        )
        save(updated)
        return updated
    }

    fun addSubscription(sub: Subscription): StoreData {
        val cur = load()
        val updated = cur.copy(subscriptions = cur.subscriptions.filterNot { it.id == sub.id } + sub)
        save(updated)
        return updated
    }

    fun removeSubscription(subId: String): StoreData {
        val cur = load()
        val updated = cur.copy(
            subscriptions = cur.subscriptions.filterNot { it.id == subId },
            profiles = cur.profiles.filterNot { it.subscriptionId == subId }
        )
        save(updated)
        return updated
    }

    fun setPreferences(
        routingMode: String,
        bypassPrivate: Boolean,
        dns: List<String>,
        perAppBypass: List<String>
    ): StoreData {
        val cur = load()
        val updated = cur.copy(
            routingMode = routingMode,
            bypassPrivate = bypassPrivate,
            dnsServers = dns,
            perAppBypass = perAppBypass
        )
        save(updated)
        return updated
    }

    fun active(): Profile? {
        val d = load()
        return d.profiles.firstOrNull { it.id == d.activeId } ?: d.profiles.firstOrNull()
    }
}

/** Stable identity for de-duplication. */
fun Profile.dedupeKey(): String = listOf(protocol, host, port, credential, transport, tls).joinToString("|")
