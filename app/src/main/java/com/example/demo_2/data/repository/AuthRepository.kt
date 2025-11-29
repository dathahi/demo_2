package com.example.demo_2.data.repository

import android.util.Log
import com.example.demo_2.data.model.Resource
import com.example.demo_2.data.model.User
import com.example.demo_2.data.source.FirebaseDataSource
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AuthRepository(
    private val dataSource: FirebaseDataSource = FirebaseDataSource()
) {

    companion object {
        private const val TAG = "AuthRepository"
    }

    val currentUser: User?
        get() = dataSource.currentUser?.let {
            User(
                id = it.uid,
                email = it.email ?: "",
                displayName = it.displayName
            )
        }

    // Email/Password login
    suspend fun login(email: String, password: String): Resource<User> {
        return try {
            Log.d(TAG, "Attempting login for: $email")

            val found = dataSource.checkUserCredentials(email, password)

            if (found) {
                val firebaseUser = dataSource.signInAnonymously()
                val user = User(
                    id = firebaseUser.uid,
                    email = email
                )
                Log.d(TAG, "Login successful")
                Resource.Success(user)
            } else {
                Log.d(TAG, "Invalid credentials")
                Resource.Error("Sai tên đăng nhập hoặc mật khẩu")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Login error: ${e.message}", e)
            Resource.Error(e.message ?: "Lỗi kết nối")
        }
    }

    // Register
    suspend fun register(email: String, password: String): Resource<User> {
        return try {
            Log.d(TAG, "Attempting registration for: $email")

            // Check if email exists
            val exists = dataSource.isEmailExists(email)
            if (exists) {
                return Resource.Error("Email đã được sử dụng")
            }

            // Register user
            val userId = dataSource.registerUser(email, password)
            Log.d(TAG, "Registration successful")

            Resource.Success(User(id = userId, email = email))
        } catch (e: Exception) {
            Log.e(TAG, "Registration error: ${e.message}", e)
            Resource.Error(e.message ?: "Lỗi đăng ký")
        }
    }

    // Google Sign In
    suspend fun signInWithGoogle(account: GoogleSignInAccount): Resource<User> {
        return try {
            Log.d(TAG, "Attempting Google sign-in")

            val firebaseUser = dataSource.signInWithGoogle(account.idToken!!)
            val user = User(
                id = firebaseUser.uid,
                email = firebaseUser.email ?: "",
                displayName = firebaseUser.displayName
            )

            Log.d(TAG, "Google sign-in successful")
            Resource.Success(user)
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in error: ${e.message}", e)
            Resource.Error(e.message ?: "Lỗi đăng nhập Google")
        }
    }

    // Logout
    fun logout() {
        Log.d(TAG, "Logging out")
        dataSource.signOut()
    }

    // Auth state flow
    fun getAuthStateFlow(): Flow<User?> {
        return dataSource.observeAuthState().map { firebaseUser ->
            firebaseUser?.let {
                User(
                    id = it.uid,
                    email = it.email ?: "",
                    displayName = it.displayName
                )
            }
        }
    }
}
