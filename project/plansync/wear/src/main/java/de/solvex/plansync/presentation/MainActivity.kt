package de.solvex.plansync.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import de.solvex.plansync.data.WearPlanRepository

class MainActivity : ComponentActivity() {
    private var shiftIdToView by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        shiftIdToView = intent.getStringExtra("view_shift_id")
        setContent {
            WearApp(
                initialShiftId = shiftIdToView,
                viewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        require(modelClass == WearPlanViewModel::class.java)
                        return modelClass.cast(WearPlanViewModel(WearPlanRepository(applicationContext)))!!
                    }
                }),
                onShiftViewHandled = { shiftIdToView = null }
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shiftIdToView = intent.getStringExtra("view_shift_id")
    }
}
