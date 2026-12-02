package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.example.core.configureAppCheck
import com.example.ui.FmaApp
import com.example.ui.viewmodel.MainAppViewModel
import com.example.ui.viewmodel.PlanningViewModel
import com.example.ui.viewmodel.SettingsSecurityViewModel

class MainActivity : FragmentActivity() {

    private val mainViewModel: MainAppViewModel by viewModels()
    private val planningViewModel: PlanningViewModel by viewModels()
    private val settingsSecurityViewModel: SettingsSecurityViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            FmaApp(
                mainVm = mainViewModel,
                planVm = planningViewModel,
                secVm = settingsSecurityViewModel
            )
        }
    }

    override fun onStart() {
        super.onStart()
        settingsSecurityViewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        settingsSecurityViewModel.onAppBackgrounded()
    }
}
