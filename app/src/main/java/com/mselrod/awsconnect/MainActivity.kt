package com.mselrod.awsconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mselrod.awsconnect.ui.MainViewModel
import com.mselrod.awsconnect.ui.screens.InstanceListScreen
import com.mselrod.awsconnect.ui.screens.SetupScreen
import com.mselrod.awsconnect.ui.theme.AWSConnectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AWSConnectTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                            Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                if (uiState.hasCredentials) {
                    InstanceListScreen(
                        instances = uiState.instances,
                        isLoading = uiState.isLoading,
                        hasLoadedOnce = uiState.hasLoadedOnce,
                        error = uiState.error,
                        actionMessage = uiState.actionMessage,
                        onRefresh = viewModel::loadInstances,
                        onStartInstance = viewModel::startInstance,
                        onStopInstance = viewModel::stopInstance,
                        onRebootInstance = viewModel::rebootInstance,
                        onClearError = viewModel::clearError,
                        onLogout = viewModel::clearCredentials
                    )
                } else {
                    SetupScreen(
                        onSaveCredentials = viewModel::saveCredentials
                    )
                }
            }
        }
    }
}
