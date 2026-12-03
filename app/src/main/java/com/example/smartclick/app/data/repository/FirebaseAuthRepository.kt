package com.example.smartclick.app.data.repository

import android.util.Log
import com.example.smartclick.BuildConfig
import com.example.smartclick.app.domain.model.AuthError
import com.example.smartclick.app.domain.model.AuthResult
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import com.example.smartclick.app.domain.repository.IAuthRepository
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuth.AuthStateListener
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class FirebaseAuthRepository @Inject constructor() : IAuthRepository {
    override val isAvailable: Boolean = true
    private val firebaseAuth: FirebaseAuth by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        FirebaseAuth.getInstance()
    }
    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.Guest)
    @Volatile private var listenerRegistered = false
    private var authStateListener: AuthStateListener? = null

    override val authState: StateFlow<AuthState>
        get() {
            ensureAuthStateListener()
            return mutableAuthState
        }

    private fun ensureAuthStateListener() {
        if (listenerRegistered) return
        synchronized(this) {
            if (listenerRegistered) return
            val listener = AuthStateListener { auth ->
                mutableAuthState.value = AuthState.fromUser(auth.currentUser?.toAuthUser())
            }
            authStateListener = listener
            mutableAuthState.value = AuthState.fromUser(firebaseAuth.currentUser?.toAuthUser())
            firebaseAuth.addAuthStateListener(listener)
            listenerRegistered = true
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult<AuthUser> {
        if (idToken.isBlank()) return AuthResult.Failure(AuthError.InvalidCredentials)
        return performAuthAction {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            firebaseAuth.signInWithCredential(credential).awaitTask().user?.toAuthUser()
                ?: throw IllegalStateException("Missing authenticated user")
        }
    }

    override suspend fun signUpEmail(email: String, password: String): AuthResult<AuthUser> =
        performAuthAction {
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                .awaitTask().user?.toAuthUser()
                ?: throw IllegalStateException("Missing authenticated user")
        }

    override suspend fun signInEmail(email: String, password: String): AuthResult<AuthUser> =
        performAuthAction {
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                .awaitTask().user?.toAuthUser()
                ?: throw IllegalStateException("Missing authenticated user")
        }

    override suspend fun sendPasswordReset(email: String): AuthResult<Unit> = performAuthAction {
        firebaseAuth.sendPasswordResetEmail(email.trim()).awaitTask()
        Unit
    }

    override suspend fun signOut(): AuthResult<Unit> = performAuthAction {
        firebaseAuth.signOut()
        Unit
    }.also { result ->
        if (result is AuthResult.Success) mutableAuthState.value = AuthState.Guest
    }

    override suspend fun deleteAccount(): AuthResult<Unit> = performAuthAction {
        val user = firebaseAuth.currentUser ?: throw IllegalStateException("No authenticated user")
        user.delete().awaitTask()
        Unit
    }.also { result ->
        if (result is AuthResult.Success) mutableAuthState.value = AuthState.Guest
    }

    override suspend fun login(userId: String) {
        // Kept for the existing Settings caller. Firebase accounts must be provider-authenticated.
    }

    private suspend fun <T> performAuthAction(action: suspend () -> T): AuthResult<T> {
        mutableAuthState.value = AuthState.Loading
        return try {
            val value = action()
            AuthResult.Success(value).also { mutableAuthState.value = AuthState.fromUser(firebaseAuth.currentUser?.toAuthUser()) }
        } catch (exception: CancellationException) {
            mutableAuthState.value = authStateAfterFailure(firebaseAuth.currentUser?.toAuthUser())
            throw exception
        } catch (exception: Exception) {
            val error = mapFirebaseAuthException(exception)
            if (BuildConfig.DEBUG && exception is com.google.firebase.auth.FirebaseAuthException) {
                Log.d("AuthDebug", exception.errorCode)
            }
            mutableAuthState.value = authStateAfterFailure(firebaseAuth.currentUser?.toAuthUser())
            AuthResult.Failure(error)
        }
    }

    private fun FirebaseUser.toAuthUser() = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        providers = providerData.mapNotNull { it.providerId }.filter { it != "firebase" }.toSet()
    )

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
                continuation.resume(task.result)
            } else {
                continuation.resumeWithException(task.exception ?: IllegalStateException("Authentication failed"))
            }
        }
    }
}

internal fun authStateAfterFailure(currentUser: AuthUser?): AuthState = AuthState.fromUser(currentUser)
