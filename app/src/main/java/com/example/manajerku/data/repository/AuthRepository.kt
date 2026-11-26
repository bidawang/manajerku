package com.example.manajerku.data.repository

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.manajerku.data.model.UserProfile
import com.example.manajerku.utils.Resource
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface AuthRepository {
    val authState: Flow<UserProfile?>
    fun getCurrentUser(): UserProfile?
    suspend fun signInWithGoogle(context: Context, serverClientId: String): Resource<UserProfile>
    suspend fun signOut()
}

class AuthRepositoryImpl(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : AuthRepository {

    override val authState: Flow<UserProfile?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.toUserProfile())
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    override fun getCurrentUser(): UserProfile? {
        return firebaseAuth.currentUser?.toUserProfile()
    }

    override suspend fun signInWithGoogle(context: Context, serverClientId: String): Resource<UserProfile> {
        return try {
            val trimmedClientId = serverClientId.trim()
            if (trimmedClientId.isBlank() ||
                trimmedClientId.contains("sampleclientid") ||
                trimmedClientId.startsWith("123456789012")
            ) {
                return Resource.Error(
                    "Web Client ID belum dikonfigurasi. Harap masukkan Web Client ID asli dari Firebase Console ke res/values/strings.xml (default_web_client_id)."
                )
            }

            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(trimmedClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = context
            )

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken

                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = firebaseAuth.signInWithCredential(authCredential).await()
                val firebaseUser = authResult.user

                if (firebaseUser != null) {
                    val profile = firebaseUser.toUserProfile()
                    saveUserToFirestore(profile)
                    Resource.Success(profile)
                } else {
                    Resource.Error("Autentikasi Firebase gagal: Pengguna kosong.")
                }
            } else {
                Resource.Error("Tipe kredensial tidak dikenali.")
            }
        } catch (e: GetCredentialCancellationException) {
            Resource.Error("Login dibatalkan oleh pengguna.")
        } catch (e: NoCredentialException) {
            Resource.Error(
                "Tidak ditemukan akun atau kredensial Google yang valid untuk aplikasi ini. " +
                "Pastikan Web Client ID & SHA-1 debug keystore sudah didaftarkan di Firebase Console, " +
                "dan akun Google di perangkat memiliki koneksi internet aktif."
            )
        } catch (e: GetCredentialException) {
            Resource.Error("Gagal mengambil akun Google: ${e.localizedMessage ?: e.message}")
        } catch (e: Exception) {
            Resource.Error("Terjadi kesalahan saat login: ${e.localizedMessage ?: e.message}", e)
        }
    }

    override suspend fun signOut() {
        firebaseAuth.signOut()
    }

    private suspend fun saveUserToFirestore(user: UserProfile) {
        try {
            val userDoc = firestore.collection("users")
                .document(user.uid)
                .collection("settings")
                .document("profile")

            val data = mapOf(
                "uid" to user.uid,
                "displayName" to user.displayName,
                "email" to user.email,
                "photoUrl" to user.photoUrl,
                "lastLoginAt" to System.currentTimeMillis()
            )
            userDoc.set(data, SetOptions.merge()).await()
        } catch (_: Exception) {
            // Keep going even if profile write to firestore fails momentarily
        }
    }

    private fun FirebaseUser.toUserProfile(): UserProfile {
        return UserProfile(
            uid = uid,
            displayName = displayName.orEmpty().ifBlank { "Pengguna Manajerku" },
            email = email.orEmpty(),
            photoUrl = photoUrl?.toString().orEmpty(),
            lastLoginAt = System.currentTimeMillis()
        )
    }
}
