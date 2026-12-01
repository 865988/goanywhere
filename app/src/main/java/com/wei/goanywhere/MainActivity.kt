package com.wei.goanywhere

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wei.goanywhere.core.util.SystemPermissionHelper
import com.wei.goanywhere.data.repository.SettingsRepository
import com.wei.goanywhere.ui.navigation.GoNavHost
import com.wei.goanywhere.ui.theme.GoTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GoTheme {
                var startAtMap by remember { mutableStateOf<Boolean?>(null) }

                LaunchedEffect(Unit) {
                    val settings = settingsRepository.settingsFlow.first()
                    startAtMap = settings.agreementAccepted &&
                        SystemPermissionHelper.hasLocationPermission(this@MainActivity)
                }

                when (val ready = startAtMap) {
                    null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    else -> GoNavHost(startAtMap = ready)
                }
            }
        }
    }
}
