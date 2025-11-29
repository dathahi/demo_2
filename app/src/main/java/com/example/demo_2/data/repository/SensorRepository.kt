package com.example.demo_2.data.repository

import com.example.demo_2.data.model.Resource
import com.example.demo_2.data.model.SensorData
import com.example.demo_2.data.source.FirebaseDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class SensorRepository(
    private val dataSource: FirebaseDataSource = FirebaseDataSource()
) {

    fun getSensorDataFlow(): Flow<Resource<SensorData>> {
        return dataSource.observeSensorData()
            .map<SensorData, Resource<SensorData>> { Resource.Success(it) }
            .catch { emit(Resource.Error(it.message ?: "Unknown error")) }
    }

    suspend fun getSensorData(): Resource<SensorData> {
        return try {
            val data = dataSource.getSensorData()
            Resource.Success(data)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to get sensor data")
        }
    }
}
