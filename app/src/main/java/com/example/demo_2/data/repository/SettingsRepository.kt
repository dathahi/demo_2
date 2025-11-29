package com.example.demo_2.data.repository

import com.example.demo_2.data.model.Resource
import com.example.demo_2.data.model.ThresholdSettings
import com.example.demo_2.data.source.FirebaseDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class SettingsRepository(
    private val dataSource: FirebaseDataSource = FirebaseDataSource()
) {

    suspend fun getThresholdSettings(): Resource<ThresholdSettings> {
        return try {
            val settings = dataSource.getThresholdSettings()
            Resource.Success(settings)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Lỗi tải cài đặt")
        }
    }

    suspend fun updateThresholdSettings(settings: ThresholdSettings): Resource<Unit> {
        return try {
            dataSource.updateThresholdSettings(settings)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Lỗi lưu cài đặt")
        }
    }

    fun observeThresholdSettings(): Flow<Resource<ThresholdSettings>> {
        return dataSource.observeThresholdSettings()
            .map<ThresholdSettings, Resource<ThresholdSettings>> { Resource.Success(it) }
            .catch { emit(Resource.Error(it.message ?: "Unknown error")) }
    }
}
