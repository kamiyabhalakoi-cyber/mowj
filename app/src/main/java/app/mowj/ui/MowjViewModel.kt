package app.mowj.ui

import android.app.Application
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.mowj.config.LinkParser
import app.mowj.config.Profile
import app.mowj.config.ProfileStore
import app.mowj.config.RoutingMode
import app.mowj.config.Subscription
import app.mowj.config.SubscriptionFetcher
import app.mowj.config.formatBytes
import app.mowj.ui.theme.Accent
import app.mowj.vpn.MowjVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VpnState { OFFLINE, CONNECTING, ONLINE }

data class UiState(
    val state: VpnState = VpnState.OFFLINE,
    val profiles: List<Profile> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val activeId: String = "",
    val routingMode: RoutingMode = RoutingMode.GLOBAL,
    val bypassPrivate: Boolean = true,
    val pingMs: Int = 0,
    val downBytes: Long = 0,
    val upBytes: Long = 0,
    val error: String? = null,
    val note: String? = null,
    val busy: Boolean = false,
    val dark: Boolean = false,
    val accent: Accent = Accent.TEAL,
    val connectedAt: Long = 0,
    val showConfigs: Boolean = false
) {
    val active: Profile? get() = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
    val downText: String get() = formatBytes(downBytes)
    val upText: String get() = formatBytes(upBytes)
}

class MowjViewModel(app: Application) : AndroidViewModel(app) {

    private val store = ProfileStore(app.applicationContext)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var statsJob: Job? = null

    init {
        val d = store.load()
        _ui.update {
            it.copy(
                profiles = d.profiles,
                subscriptions = d.subscriptions,
                activeId = d.activeId,
                routingMode = runCatching { RoutingMode.valueOf(d.routingMode) }
                    .getOrDefault(RoutingMode.GLOBAL),
                bypassPrivate = d.bypassPrivate
            )
        }
    }

    fun toggleTheme() = _ui.update { it.copy(dark = !it.dark) }
    fun setAccent(a: Accent) = _ui.update { it.copy(accent = a) }
    fun showConfigs(show: Boolean) =
        _ui.update { it.copy(showConfigs = show, error = null, note = null) }

    fun clearMessages() = _ui.update { it.copy(error = null, note = null) }

    /* --------------------------- profiles --------------------------- */

    fun importText(text: String) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null, note = null) }
            val res = withContext(Dispatchers.Default) { LinkParser.parseBlob(text) }
            if (res.profiles.isEmpty()) {
                _ui.update {
                    it.copy(
                        busy = false,
                        error = res.errors.firstOrNull()?.let { e -> "هیچ کانفیگی خوانده نشد — $e" }
                            ?: "هیچ کانفیگ معتبری پیدا نشد"
                    )
                }
                return@launch
            }
            val updated = withContext(Dispatchers.IO) { store.addProfiles(res.profiles) }
            _ui.update {
                it.copy(
                    busy = false,
                    profiles = updated.profiles,
                    activeId = updated.activeId,
                    note = "${res.profiles.size} کانفیگ اضافه شد" +
                        if (res.errors.isNotEmpty()) " (${res.errors.size} مورد نامعتبر)" else ""
                )
            }
        }
    }

    fun importSubscription(url: String) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null, note = null) }
            val fetched = withContext(Dispatchers.IO) { SubscriptionFetcher.fetch(url) }
            fetched.onFailure { e ->
                _ui.update { it.copy(busy = false, error = "دریافت اشتراک ناموفق: ${e.message}") }
            }.onSuccess { f ->
                val parsed = withContext(Dispatchers.Default) { LinkParser.parseBlob(f.body) }
                if (parsed.profiles.isEmpty()) {
                    _ui.update { it.copy(busy = false, error = "اشتراک خالی یا نامعتبر بود") }
                    return@onSuccess
                }
                val subId = LinkParser.newId()
                val labelled = parsed.profiles.map { it.copy(subscriptionId = subId) }
                val sub = Subscription(
                    id = subId,
                    name = f.title.ifBlank { url.removePrefix("https://").take(24) },
                    url = url,
                    lastFetch = System.currentTimeMillis(),
                    count = labelled.size
                )
                val updated = withContext(Dispatchers.IO) {
                    store.replaceSubscription(subId, labelled, sub)
                }
                _ui.update {
                    it.copy(
                        busy = false,
                        profiles = updated.profiles,
                        subscriptions = updated.subscriptions,
                        activeId = updated.activeId,
                        note = "${labelled.size} کانفیگ از اشتراک اضافه شد" +
                            f.quota?.let { q -> " · ${formatBytes(q.used)} از ${formatBytes(q.total)}" }
                                .orEmpty()
                    )
                }
            }
        }
    }

    fun refreshSubscription(sub: Subscription) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null, note = null) }
            val fetched = withContext(Dispatchers.IO) { SubscriptionFetcher.fetch(sub.url) }
            fetched.onFailure { e ->
                val updated = withContext(Dispatchers.IO) {
                    store.addSubscription(sub.copy(error = e.message ?: "خطا"))
                }
                _ui.update {
                    it.copy(
                        busy = false,
                        subscriptions = updated.subscriptions,
                        error = "به‌روزرسانی ناموفق: ${e.message}"
                    )
                }
            }.onSuccess { f ->
                val parsed = withContext(Dispatchers.Default) { LinkParser.parseBlob(f.body) }
                val labelled = parsed.profiles.map { it.copy(subscriptionId = sub.id) }
                val newSub = sub.copy(
                    lastFetch = System.currentTimeMillis(),
                    count = labelled.size,
                    error = ""
                )
                val updated = withContext(Dispatchers.IO) {
                    store.replaceSubscription(sub.id, labelled, newSub)
                }
                _ui.update {
                    it.copy(
                        busy = false,
                        profiles = updated.profiles,
                        subscriptions = updated.subscriptions,
                        activeId = updated.activeId,
                        note = "به‌روزرسانی شد · ${labelled.size} کانفیگ"
                    )
                }
            }
        }
    }

    fun selectProfile(p: Profile) {
        val updated = store.setActive(p.id)
        _ui.update { it.copy(activeId = updated.activeId, profiles = updated.profiles) }
        if (_ui.value.state != VpnState.OFFLINE) {
            stopTunnel()
            startTunnel()
        }
    }

    fun deleteProfile(p: Profile) {
        val updated = store.removeProfile(p.id)
        _ui.update { it.copy(profiles = updated.profiles, activeId = updated.activeId) }
    }

    fun deleteSubscription(id: String) {
        val updated = store.removeSubscription(id)
        _ui.update {
            it.copy(
                profiles = updated.profiles,
                subscriptions = updated.subscriptions,
                activeId = updated.activeId
            )
        }
    }

    fun setRouting(mode: RoutingMode) {
        val d = store.load()
        store.setPreferences(
            routingMode = mode.name,
            bypassPrivate = d.bypassPrivate,
            dns = d.dnsServers,
            perAppBypass = d.perAppBypass
        )
        _ui.update { it.copy(routingMode = mode) }
        if (_ui.value.state == VpnState.ONLINE) {
            stopTunnel(); startTunnel()
        }
    }

    fun setBypassPrivate(on: Boolean) {
        val d = store.load()
        store.setPreferences(
            routingMode = d.routingMode,
            bypassPrivate = on,
            dns = d.dnsServers,
            perAppBypass = d.perAppBypass
        )
        _ui.update { it.copy(bypassPrivate = on) }
        if (_ui.value.state == VpnState.ONLINE) {
            stopTunnel(); startTunnel()
        }
    }

    /* ---------------------------- tunnel ---------------------------- */

    /** Non-null when Android still needs the user's VPN consent dialog. */
    fun needsConsent(): Intent? = VpnService.prepare(getApplication())

    fun toggleConnection() {
        when (_ui.value.state) {
            VpnState.OFFLINE -> startTunnel()
            else -> stopTunnel()
        }
    }

    fun startTunnel() {
        val s = _ui.value
        if (s.profiles.isEmpty()) {
            _ui.update { it.copy(error = "اول یک کانفیگ اضافه کنید", showConfigs = true) }
            return
        }
        if (needsConsent() != null) {
            _ui.update { it.copy(error = "اجازهٔ VPN داده نشده") }
            return
        }
        _ui.update { it.copy(state = VpnState.CONNECTING, error = null, downBytes = 0, upBytes = 0) }
        val ctx = getApplication<Application>()
        ctx.startForegroundService(
            Intent(ctx, MowjVpnService::class.java).setAction(MowjVpnService.ACTION_START)
        )

        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            var waited = 0
            while (waited < 20_000) {
                delay(400)
                waited += 400
                if (MowjVpnService.running) {
                    _ui.update {
                        it.copy(state = VpnState.ONLINE, connectedAt = MowjVpnService.connectedSince)
                    }
                    break
                }
                if (MowjVpnService.lastError.isNotBlank()) {
                    _ui.update { it.copy(state = VpnState.OFFLINE, error = MowjVpnService.lastError) }
                    return@launch
                }
            }
            if (!MowjVpnService.running && _ui.value.state == VpnState.CONNECTING) {
                _ui.update { it.copy(state = VpnState.OFFLINE, error = "تونل بالا نیامد") }
            }
        }
    }

    fun stopTunnel() {
        statsJob?.cancel()
        val ctx = getApplication<Application>()
        ctx.startService(
            Intent(ctx, MowjVpnService::class.java).setAction(MowjVpnService.ACTION_STOP)
        )
        _ui.update {
            it.copy(state = VpnState.OFFLINE, pingMs = 0, connectedAt = 0, downBytes = 0, upBytes = 0)
        }
    }

    /** Called by the screen each second while online, to refresh counters. */
    fun tickStats() {
        if (_ui.value.state != VpnState.ONLINE) return
        if (!MowjVpnService.running) {
            _ui.update { it.copy(state = VpnState.OFFLINE, error = "اتصال قطع شد") }
            return
        }
        _ui.update {
            it.copy(
                downBytes = MowjVpnService.rxBytes,
                upBytes = MowjVpnService.txBytes,
                pingMs = MowjVpnService.pingMs
            )
        }
    }

    override fun onCleared() {
        statsJob?.cancel()
        super.onCleared()
    }
}
