package app.mowj

import android.content.Intent
import android.graphics.Color
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mowj.ui.MowjScreen
import app.mowj.ui.MowjViewModel
import app.mowj.ui.theme.MowjTheme

class MainActivity : ComponentActivity() {

    private lateinit var vm: MowjViewModel

    /**
     * The system VPN consent dialog. On OK we connect straight away, so
     * tapping the orb the first time doesn't require a second tap.
     */
    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) vm.startTunnel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            vm = viewModel()
            val state by vm.ui.collectAsStateWithLifecycle()
            MowjTheme(dark = state.dark, accent = state.accent) {
                MowjScreen(vm = vm, requestConsent = ::requestVpnConsent)
            }
        }

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** a vless:// / vmess:// / ss:// link was tapped in another app */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.dataString ?: return
        val scheme = intent.data?.scheme?.lowercase() ?: return
        if (scheme in setOf("vless", "vmess", "trojan", "ss", "socks", "mowj")) {
            vm.importText(data)
        }
    }

    /** Shows the Android VPN consent prompt if the app doesn't have it yet. */
    private fun requestVpnConsent() {
        val intent = VpnService.prepare(this)
        if (intent != null) consentLauncher.launch(intent) else vm.startTunnel()
    }
}
