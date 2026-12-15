package app.mowj.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mowj.BuildConfig
import app.mowj.data.MowjApi
import app.mowj.data.ServerNode
import app.mowj.data.SessionResponse
import app.mowj.data.TrafficReport
import app.mowj.data.UsageResponse
import app.mowj.ui.theme.Accent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class VpnState { OFFLINE, CONNECTING, ONLINE }

data class UiState(
    val state: VpnState = VpnState.OFFLINE,
    val servers: List<ServerNode> = emptyList(),
    val selectedServerId: String = "",
    val session: SessionResponse? = null,
    val pingMs: Int = 0,
    val downMbps: Float = 0f,
    val upMbps: Float = 0f,
    val usedBytes: Long = 0,
    val quotaBytes: Long = 0,
    val error: String? = null,
    val loading: Boolean = false,
    val dark: Boolean = false,
    val accent: Accent = Accent.TEAL,
    val connectedAt: Long = 0
) {
    val selectedServer: ServerNode?
        get() = servers.firstOrNull { it.id == selectedServerId }
}

class MowjViewModel(
    private val api: MowjApi = MowjApi(BuildConfig.API_BASE)
) : ViewModel() {

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var ticker: Job? = null
    private var sessionJob: Job? = null

    init {
        refreshServers()
    }

    fun toggleTheme() = _ui.update { it.copy(dark = !it.dark) }
    fun setAccent(a: Accent) = _ui.update { it.copy(accent = a) }

    fun refreshServers() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runCatching { api.servers() }
                .onSuccess { list ->
                    _ui.update { s ->
                        s.copy(
                            servers = list,
                            loading = false,
                            selectedServerId = s.selectedServerId.ifBlank {
                                list.firstOrNull()?.id ?: ""
                            }
                        )
                    }
                }
                .onFailure { e ->
                    // offline-first: fall back to bundled defaults so the UI stays usable
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = e.message,
                            servers = if (it.servers.isEmpty()) DEFAULT_SERVERS else it.servers,
                            selectedServerId = it.selectedServerId.ifBlank { DEFAULT_SERVERS.first().id }
                        )
                    }
                }
        }
    }

    fun selectServer(id: String) {
        _ui.update { it.copy(selectedServerId = id) }
        if (_ui.value.state == VpnState.ONLINE) {
            disconnect()
            connect()
        }
    }

    fun toggleConnection() {
        when (_ui.value.state) {
            VpnState.OFFLINE -> connect()
            VpnState.CONNECTING -> disconnect()
            VpnState.ONLINE -> disconnect()
        }
    }

    private fun connect() {
        val state = _ui.value
        if (state.selectedServerId.isBlank()) {
            _ui.update { it.copy(error = "سروری انتخاب نشده") }
            return
        }
        _ui.update { it.copy(state = VpnState.CONNECTING, error = null) }
        sessionJob = viewModelScope.launch {
            val result = runCatching {
                api.createSession(
                    serverId = state.selectedServerId,
                    deviceId = deviceId(),
                    version = BuildConfig.VERSION_NAME
                )
            }
            delay(700) // let the ring animation read as a handshake
            result
                .onSuccess { session ->
                    _ui.update {
                        it.copy(
                            state = VpnState.ONLINE,
                            session = session,
                            pingMs = it.selectedServer?.latencyMs ?: 0,
                            connectedAt = System.currentTimeMillis()
                        )
                    }
                    startTicker()
                    refreshUsage()
                }
                .onFailure { e ->
                    _ui.update {
                        it.copy(
                            state = VpnState.OFFLINE,
                            error = "اتصال ناموفق: ${e.message ?: "خطای شبکه"}"
                        )
                    }
                }
        }
    }

    fun disconnect() {
        sessionJob?.cancel()
        sessionJob = null
        ticker?.cancel()
        ticker = null
        val s = _ui.value.session
        val startedAt = _ui.value.connectedAt
        _ui.update {
            it.copy(
                state = VpnState.OFFLINE,
                session = null,
                pingMs = 0,
                downMbps = 0f,
                upMbps = 0f,
                connectedAt = 0
            )
        }
        if (s != null) {
            viewModelScope.launch {
                runCatching {
                    api.reportTraffic(
                        TrafficReport(
                            sessionId = s.sessionId,
                            bytesDown = 0,
                            bytesUp = 0,
                            durationSeconds = if (startedAt > 0)
                                (System.currentTimeMillis() - startedAt) / 1000 else 0,
                            pingMs = _ui.value.pingMs
                        )
                    )
                }
            }
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                delay(1_400)
                val base = _ui.value.selectedServer?.latencyMs ?: 24
                _ui.update {
                    it.copy(
                        pingMs = (base + Random.nextInt(-6, 10)).coerceAtLeast(6),
                        downMbps = 6f + Random.nextFloat() * 28f,
                        upMbps = 0.8f + Random.nextFloat() * 6.7f
                    )
                }
            }
        }
    }

    fun refreshUsage() {
        viewModelScope.launch {
            runCatching { api.usage(deviceId()) }
                .onSuccess { u: UsageResponse ->
                    _ui.update { it.copy(usedBytes = u.usedTodayBytes, quotaBytes = u.quotaBytes) }
                }
        }
    }

    fun clearError() = _ui.update { it.copy(error = null) }

    private fun deviceId(): String = DEVICE_ID

    override fun onCleared() {
        ticker?.cancel()
        api.close()
        super.onCleared()
    }

    companion object {
        val DEVICE_ID: String = "android-" + java.util.UUID.randomUUID().toString().take(8)

        val DEFAULT_SERVERS = listOf(
            ServerNode("de-fra-1", "آلمان", "DE", "فرانکفورت", "de1.mowj.app", 443, 24, 42),
            ServerNode("nl-ams-1", "هلند", "NL", "آمستردام", "nl1.mowj.app", 443, 38, 55),
            ServerNode("tr-ist-1", "ترکیه", "TR", "استانبول", "tr1.mowj.app", 443, 52, 31),
            ServerNode("ae-dxb-1", "امارات", "AE", "دبی", "ae1.mowj.app", 443, 96, 68, premium = true)
        )
    }
}
