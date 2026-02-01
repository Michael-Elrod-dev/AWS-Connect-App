package com.mselrod.awsconnect.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mselrod.awsconnect.data.AwsCredentials
import com.mselrod.awsconnect.data.CredentialsManager
import com.mselrod.awsconnect.data.EC2Instance
import com.mselrod.awsconnect.data.EC2Service
import com.mselrod.awsconnect.data.InstanceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MainUiState(
    val hasCredentials: Boolean = false,
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val instances: List<EC2Instance> = emptyList(),
    val error: String? = null,
    val actionMessage: String? = null,
    val isAppInForeground: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val credentialsManager = CredentialsManager(application)
    private var ec2Service: EC2Service? = null
    private var pollingJob: Job? = null

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        checkCredentials()
        startPollingIfNeeded()
    }

    private fun startPollingIfNeeded() {
        viewModelScope.launch {
            uiState.collect { state ->
                val hasTransitionalInstances = state.instances.any { instance ->
                    instance.state in listOf(
                        InstanceState.PENDING,
                        InstanceState.STOPPING,
                        InstanceState.SHUTTING_DOWN,
                        InstanceState.INITIALIZING
                    )
                }

                val shouldPoll = hasTransitionalInstances && state.isAppInForeground

                if (shouldPoll && pollingJob?.isActive != true) {
                    pollingJob = viewModelScope.launch(Dispatchers.IO) {
                        while (true) {
                            delay(1000)
                            loadInstancesInternal()
                        }
                    }
                } else if (!shouldPoll && pollingJob?.isActive == true) {
                    pollingJob?.cancel()
                    pollingJob = null
                }
            }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        _uiState.value = _uiState.value.copy(isAppInForeground = inForeground)
    }

    private fun checkCredentials() {
        val hasCredentials = credentialsManager.hasCredentials()
        _uiState.value = _uiState.value.copy(hasCredentials = hasCredentials)

        if (hasCredentials) {
            credentialsManager.getCredentials()?.let { credentials ->
                ec2Service = EC2Service(credentials)
            }
        }
    }

    fun saveCredentials(accessKeyId: String, secretAccessKey: String, region: String) {
        val credentials = AwsCredentials(
            accessKeyId = accessKeyId.trim(),
            secretAccessKey = secretAccessKey.trim(),
            region = region.trim().lowercase()
        )
        credentialsManager.saveCredentials(credentials)
        ec2Service = EC2Service(credentials)
        _uiState.value = _uiState.value.copy(hasCredentials = true)
    }

    fun clearCredentials() {
        pollingJob?.cancel()
        pollingJob = null
        credentialsManager.clearCredentials()
        ec2Service = null
        _uiState.value = MainUiState(hasCredentials = false)
    }

    fun loadInstances() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            loadInstancesInternal()
        }
    }

    private suspend fun loadInstancesInternal() {
        val service = ec2Service ?: return

        service.listInstances()
            .onSuccess { instances ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoadedOnce = true,
                    instances = instances
                        .filter { it.state != InstanceState.TERMINATED }
                        .sortedBy { it.name.lowercase() }
                )
            }
            .onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasLoadedOnce = true,
                    error = error.message ?: "Failed to load instances"
                )
            }
    }

    fun startInstance(instanceId: String) {
        performAction(instanceId, "Starting") { service ->
            service.startInstance(instanceId)
        }
    }

    fun stopInstance(instanceId: String) {
        performAction(instanceId, "Stopping") { service ->
            service.stopInstance(instanceId)
        }
    }

    fun rebootInstance(instanceId: String) {
        performAction(instanceId, "Rebooting") { service ->
            service.rebootInstance(instanceId)
        }
    }

    private fun performAction(
        instanceId: String,
        actionName: String,
        action: suspend (EC2Service) -> Result<Unit>
    ) {
        val service = ec2Service ?: return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(actionMessage = "$actionName instance...")

            action(service)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(actionMessage = "$actionName initiated")
                    delay(2000)
                    loadInstancesInternal()
                    _uiState.value = _uiState.value.copy(actionMessage = null)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        actionMessage = null,
                        error = error.message ?: "$actionName failed"
                    )
                }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
