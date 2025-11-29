package com.example.demo_2.ui.screens.monitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.demo_2.data.model.Resource
import com.example.demo_2.data.model.SensorData
import com.example.demo_2.data.repository.AuthRepository
import com.example.demo_2.data.repository.SensorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MonitorUiState(
    val sensorData: SensorData = SensorData(),
    val isConnected: Boolean = false,
    val error: String? = null
)

class MonitorViewModel(
    private val sensorRepository: SensorRepository = SensorRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MonitorUiState())
    val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

    init {
        observeSensorData()
    }

    private fun observeSensorData() {
        viewModelScope.launch {
            sensorRepository.getSensorDataFlow().collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.value = _uiState.value.copy(
                            sensorData = resource.data,
                            isConnected = true,
                            error = null
                        )
                    }
                    is Resource.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isConnected = false,
                            error = resource.message
                        )
                    }
                    is Resource.Loading -> {}
                }
            }
        }
    }

    fun logout() {
        authRepository.logout()
    }
}