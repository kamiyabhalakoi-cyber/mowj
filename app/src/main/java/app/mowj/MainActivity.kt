package app.mowj

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mowj.ui.MowjScreen
import app.mowj.ui.MowjViewModel
import app.mowj.ui.theme.MowjTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val vm: MowjViewModel = viewModel()
            val state by vm.ui.collectAsStateWithLifecycle()
            MowjTheme(dark = state.dark, accent = state.accent) {
                MowjScreen(vm = vm)
            }
        }
    }
}
