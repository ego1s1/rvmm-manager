package com.sciencekadard.rvmm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sciencekadard.rvmm.data.InstallEvents
import com.sciencekadard.rvmm.data.Notifier
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sciencekadard.rvmm.ui.AppRoot
import com.sciencekadard.rvmm.ui.AppViewModel
import com.sciencekadard.rvmm.ui.theme.RVMMTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                InstallEvents.confirmations.collect { requests ->
                    val confirmation = requests.firstOrNull() ?: return@collect
                    val request = confirmation.request
                    InstallEvents.dismiss(request.sessionId)
                    Notifier.clearConfirmation(this@MainActivity, request.sessionId)
                    try {
                        startActivity(confirmation.intent)
                    } catch (_: Exception) {
                        InstallEvents.failConfirmation(this@MainActivity, request)
                    }
                }
            }
        }
        setContent {
            val viewModel: AppViewModel = viewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            RVMMTheme(settings = state.settings) {
                AppRoot(viewModel = viewModel)
            }
        }
    }
}
