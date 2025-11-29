package com.example.demo_2.data.source


import android.util.Log
import com.example.demo_2.data.model.SensorData
import com.example.demo_2.data.model.ThresholdSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.*
import com.google.firebase.database.database
import com.google.firebase.Firebase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Single source of truth for Firebase operations
 * Handles all Firebase Database and Auth operations
 */
class FirebaseDataSource(
    private val databaseUrl: String = "https://fir-ad53c-default-rtdb.asia-southeast1.firebasedatabase.app/"
) {

    companion object {
        private const val TAG = "FirebaseDataSource"

        // Database paths
        private const val PATH_LOGIN = "login"
        private const val PATH_SENSOR = "sensor"
        private const val PATH_SETTINGS = "setting"

        // Sensor fields
        private const val FIELD_TEMPERATURE = "temperature"
        private const val FIELD_HUMIDITY = "humidity"
        private const val FIELD_TIMESTAMP = "timestamp"

        // Settings fields
        private const val FIELD_THRESHOLD_TEMP = "thresholdTemp"
        private const val FIELD_THRESHOLD_HUM = "thresholdHum"

        // Login fields
        private const val FIELD_USERNAME = "username"
        private const val FIELD_PASSWORD = "password"
    }

    // Firebase instances
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val database: DatabaseReference = Firebase.database(databaseUrl).reference

    // References
    private val loginRef: DatabaseReference = database.child(PATH_LOGIN)
    private val sensorRef: DatabaseReference = database.child(PATH_SENSOR)
    private val settingsRef: DatabaseReference = database.child(PATH_SETTINGS)

    // ============ AUTH OPERATIONS ============

    /**
     * Get current authenticated user
     */
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Check if user credentials exist in database
     */
    suspend fun checkUserCredentials(email: String, password: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            loginRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var found = false

                    for (child in snapshot.children) {
                        val dbEmail = child.child(FIELD_USERNAME).getValue(String::class.java)
                        val dbPassword = child.child(FIELD_PASSWORD).getValue(String::class.java)

                        if (email == dbEmail && password == dbPassword) {
                            found = true
                            break
                        }
                    }

                    if (continuation.isActive) {
                        continuation.resume(found)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, "checkUserCredentials failed: ${error.message}")
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            Exception("Database error: ${error.message}")
                        )
                    }
                }
            })
        }
    }

    /**
     * Check if email already exists
     */
    suspend fun isEmailExists(email: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            loginRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var exists = false

                    for (child in snapshot.children) {
                        val dbEmail = child.child(FIELD_USERNAME).getValue(String::class.java)
                        if (email == dbEmail) {
                            exists = true
                            break
                        }
                    }

                    if (continuation.isActive) {
                        continuation.resume(exists)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, "isEmailExists failed: ${error.message}")
                    if (continuation.isActive) {
                        continuation.resume(false)
                    }
                }
            })
        }
    }

    /**
     * Register new user
     */
    suspend fun registerUser(email: String, password: String): String {
        val newUserRef = loginRef.push()
        val userData = mapOf(
            FIELD_USERNAME to email,
            FIELD_PASSWORD to password
        )

        newUserRef.setValue(userData).await()
        return newUserRef.key ?: throw Exception("Failed to generate user ID")
    }

    /**
     * Sign in anonymously (for simple email/password auth)
     */
    suspend fun signInAnonymously(): FirebaseUser {
        val result = auth.signInAnonymously().await()
        return result.user ?: throw Exception("Anonymous sign-in failed")
    }

    /**
     * Sign in with Google
     */
    suspend fun signInWithGoogle(idToken: String): FirebaseUser {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        return result.user ?: throw Exception("Google sign-in failed")
    }

    /**
     * Sign out
     */
    fun signOut() {
        auth.signOut()
    }

    /**
     * Observe auth state changes
     */
    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // ============ SENSOR DATA OPERATIONS ============

    /**
     * Observe sensor data in real-time
     */
    fun observeSensorData(): Flow<SensorData> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val temperature = snapshot.child(FIELD_TEMPERATURE)
                        .getValue(Float::class.java) ?: 0f
                    val humidity = snapshot.child(FIELD_HUMIDITY)
                        .getValue(Float::class.java) ?: 0f
                    val timestamp = snapshot.child(FIELD_TIMESTAMP)
                        .getValue(Long::class.java) ?: 0L

                    val sensorData = SensorData(temperature, humidity, timestamp)
                    trySend(sensorData)

                    Log.d(TAG, "Sensor data updated: $sensorData")
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing sensor data: ${e.message}")
                    close(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "observeSensorData cancelled: ${error.message}")
                close(Exception("Database error: ${error.message}"))
            }
        }

        sensorRef.addValueEventListener(listener)
        awaitClose { sensorRef.removeEventListener(listener) }
    }

    /**
     * Get sensor data once
     */
    suspend fun getSensorData(): SensorData {
        return suspendCancellableCoroutine { continuation ->
            sensorRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    try {
                        val temperature = snapshot.child(FIELD_TEMPERATURE)
                            .getValue(Float::class.java) ?: 0f
                        val humidity = snapshot.child(FIELD_HUMIDITY)
                            .getValue(Float::class.java) ?: 0f
                        val timestamp = snapshot.child(FIELD_TIMESTAMP)
                            .getValue(Long::class.java) ?: 0L

                        if (continuation.isActive) {
                            continuation.resume(SensorData(temperature, humidity, timestamp))
                        }
                    } catch (e: Exception) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            Exception("Database error: ${error.message}")
                        )
                    }
                }
            })
        }
    }

    /**
     * Write sensor data (for testing purposes)
     */
    suspend fun writeSensorData(data: SensorData) {
        val dataMap = mapOf(
            FIELD_TEMPERATURE to data.temperature,
            FIELD_HUMIDITY to data.humidity,
            FIELD_TIMESTAMP to data.timestamp
        )
        sensorRef.setValue(dataMap).await()
        Log.d(TAG, "Sensor data written: $data")
    }

    // ============ SETTINGS OPERATIONS ============

    /**
     * Get threshold settings
     */
    suspend fun getThresholdSettings(): ThresholdSettings {
        return suspendCancellableCoroutine { continuation ->
            settingsRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    try {
                        val tempThreshold = snapshot.child(FIELD_THRESHOLD_TEMP)
                            .getValue(Float::class.java) ?: 25f
                        val humThreshold = snapshot.child(FIELD_THRESHOLD_HUM)
                            .getValue(Float::class.java) ?: 50f

                        if (continuation.isActive) {
                            continuation.resume(
                                ThresholdSettings(tempThreshold, humThreshold)
                            )
                        }
                    } catch (e: Exception) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            Exception("Database error: ${error.message}")
                        )
                    }
                }
            })
        }
    }

    /**
     * Update threshold settings
     */
    suspend fun updateThresholdSettings(settings: ThresholdSettings) {
        val updates = mapOf(
            FIELD_THRESHOLD_TEMP to settings.temperatureThreshold,
            FIELD_THRESHOLD_HUM to settings.humidityThreshold
        )
        settingsRef.updateChildren(updates).await()
        Log.d(TAG, "Settings updated: $settings")
    }

    /**
     * Observe threshold settings in real-time
     */
    fun observeThresholdSettings(): Flow<ThresholdSettings> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val tempThreshold = snapshot.child(FIELD_THRESHOLD_TEMP)
                        .getValue(Float::class.java) ?: 25f
                    val humThreshold = snapshot.child(FIELD_THRESHOLD_HUM)
                        .getValue(Float::class.java) ?: 50f

                    trySend(ThresholdSettings(tempThreshold, humThreshold))
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing settings: ${e.message}")
                    close(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "observeThresholdSettings cancelled: ${error.message}")
                close(Exception("Database error: ${error.message}"))
            }
        }

        settingsRef.addValueEventListener(listener)
        awaitClose { settingsRef.removeEventListener(listener) }
    }

    // ============ UTILITY OPERATIONS ============

    /**
     * Test database connection
     */
    suspend fun testConnection(): Boolean {
        return try {
            database.child("connection_test")
                .setValue(System.currentTimeMillis())
                .await()
            Log.d(TAG, "✅ Database connection test successful")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Database connection test failed: ${e.message}")
            false
        }
    }

    /**
     * Enable offline persistence
     */
    fun enableOfflinePersistence() {
        try {
            Firebase.database(databaseUrl).setPersistenceEnabled(true)
            Log.d(TAG, "Offline persistence enabled")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to enable offline persistence: ${e.message}")
        }
    }

    /**
     * Get database reference for custom operations
     */
    fun getDatabaseReference(): DatabaseReference = database

    /**
     * Get specific path reference
     */
    fun getReference(path: String): DatabaseReference = database.child(path)
}