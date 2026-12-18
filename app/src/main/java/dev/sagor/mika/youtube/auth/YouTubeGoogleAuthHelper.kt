package dev.sagor.mika.youtube.auth

import android.content.Context
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dev.sagor.mika.youtube.model.Account
import java.security.SecureRandom
import java.util.Base64

sealed interface YouTubeGoogleAuthResult {
    data class Success(val account: Account) : YouTubeGoogleAuthResult
    data object Cancelled : YouTubeGoogleAuthResult
    data class FallbackToProfileForm(val reason: String) : YouTubeGoogleAuthResult
}

object YouTubeGoogleAuthHelper {

    suspend fun requestGoogleSignIn(context: Context): YouTubeGoogleAuthResult {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isEmpty()) {
            return YouTubeGoogleAuthResult.FallbackToProfileForm(
                "Sign in with your Google details to sync playlists and history on this device."
            )
        }
        return try {
            val credentialManager = CredentialManager.create(context)
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
                .setNonce(generateNonce())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(
                context = context,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                val email = googleId.id.trim()
                val displayName = googleId.displayName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: email.substringBefore('@').ifBlank { "Google User" }
                val avatarUrl = googleId.profilePictureUri?.toString().orEmpty()
                YouTubeGoogleAuthResult.Success(
                    Account(
                        isSignedIn = true,
                        name = displayName,
                        email = email,
                        avatarUrl = avatarUrl
                    )
                )
            } else {
                YouTubeGoogleAuthResult.FallbackToProfileForm(
                    "Enter your account details to continue."
                )
            }
        } catch (_: GetCredentialCancellationException) {
            YouTubeGoogleAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            YouTubeGoogleAuthResult.FallbackToProfileForm(
                "No Google account available on device. Enter your account details below."
            )
        } catch (_: GetCredentialException) {
            YouTubeGoogleAuthResult.FallbackToProfileForm(
                "Google credential provider unavailable. Enter your account details below."
            )
        } catch (_: Throwable) {
            YouTubeGoogleAuthResult.FallbackToProfileForm(
                "Enter your account details to continue."
            )
        }
    }

    suspend fun clearGoogleSignIn(context: Context) {
        runCatching {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    private fun generateNonce(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
