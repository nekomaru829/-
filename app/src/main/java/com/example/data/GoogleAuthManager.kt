package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.MutableContextWrapper
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import android.util.Log
import com.example.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class GoogleAuthOutcome {
    data class SignedIn(
        val email: String,
        val displayName: String,
        val photoUrl: String,
        val idToken: String
    ) : GoogleAuthOutcome()

    data class FallbackToDirectAuth(val reason: String) : GoogleAuthOutcome()
    data class Error(val message: String) : GoogleAuthOutcome()
}

sealed class GoogleScopeAuthOutcome {
    data class Authorized(val accessToken: String) : GoogleScopeAuthOutcome()
    data class NeedsResolution(val intentSender: IntentSender) : GoogleScopeAuthOutcome()
    data class Error(val message: String) : GoogleScopeAuthOutcome()
}

class GoogleAuthManager(private val context: Context) {

    private val credentialManager = CredentialManager.create(context)

    companion object {
        const val SCOPE_CALENDAR_READONLY = "https://www.googleapis.com/auth/calendar.readonly"
        const val SCOPE_CALENDAR_EVENTS = "https://www.googleapis.com/auth/calendar.events"
        const val SCOPE_TASKS = "https://www.googleapis.com/auth/tasks"
        const val SCOPE_OPENID = "openid"
        const val SCOPE_EMAIL = "email"
        const val SCOPE_PROFILE = "profile"

        internal fun generateSecureNonce(): String {
            val nonceBytes = ByteArray(32)
            SecureRandom().nextBytes(nonceBytes)
            return Base64.encodeToString(
                nonceBytes,
                Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING
            )
        }

        internal fun isUserManualCancellation(throwable: Throwable): Boolean {
            val msg = collectThrowableText(throwable)
            if (msg.contains("reauth", ignoreCase = true)) return false
            if (msg.contains("28444") || msg.contains("DEVELOPER_ERROR", ignoreCase = true)) return false
            return (throwable is GetCredentialCancellationException &&
                (msg.contains("cancelled by the user", ignoreCase = true) ||
                    msg.contains("canceled by the user", ignoreCase = true)))
        }

        internal fun shouldFallbackToDirectAuthorization(throwable: Throwable): Boolean {
            if (isUserManualCancellation(throwable)) return false
            val msg = collectThrowableText(throwable)
            return throwable is NoCredentialException ||
                msg.contains("Account reauth failed", ignoreCase = true) ||
                msg.contains("reauth", ignoreCase = true) ||
                msg.contains("No matching credentials", ignoreCase = true) ||
                msg.contains("16]")
        }

        internal fun formatFriendlyAuthError(throwable: Throwable): String {
            val msg = collectThrowableText(throwable)
            val apiStatus = (throwable as? ApiException)?.statusCode

            return when {
                msg.contains("Account reauth failed", ignoreCase = true) ||
                    msg.contains("reauth", ignoreCase = true) -> {
                    "端末に入っているGoogleアカウントの再ログインが必要です（エラー16）。\n" +
                        "スマホやエミュレータの「設定」→「Google（またはパスワードとアカウント）」か「Playストア」を開いてGoogleアカウントに入り直してから、もう一度お試しください。"
                }

                isUserManualCancellation(throwable) -> {
                    "Googleログインがキャンセルされました。"
                }

                msg.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                    (apiStatus == 8 && msg.contains("UNREGISTERED", ignoreCase = true)) -> {
                    "このアプリのSHA-1がGoogle Cloudに未登録です（エラー8）。\n" +
                        "下の「SHA-1をコピー」を押して、Google CloudのAndroid用OAuthクライアントに貼り付けてください。"
                }

                apiStatus == 10 ||
                    msg.contains("28444") ||
                    msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    msg.contains("10:") -> {
                    val shortDetail = throwable.localizedMessage?.take(120).orEmpty()
                    val detailLine = if (shortDetail.isNotBlank()) "\n(詳細: $shortDetail)" else ""
                    "Google側のアプリ設定が一致していません（エラー10）。Google CloudのAndroid用OAuthクライアントにパッケージ名とSHA-1が正しく登録されているか確認してください。$detailLine"
                }

                msg.contains("access_denied", ignoreCase = true) ||
                    msg.contains("403") -> {
                    "アクセスが許可されませんでした。Google Cloudの「テストユーザー」にご自身のGmailアドレスが追加されているか確認してください。"
                }

                throwable is NoCredentialException ||
                    msg.contains("No matching credentials", ignoreCase = true) -> {
                    "端末に有効なGoogleアカウントが見つかりませんでした。端末の「設定」からGoogleアカウントを追加してください。"
                }

                apiStatus == 7 || msg.contains("network", ignoreCase = true) -> {
                    "通信エラーが発生しました。ネット接続を確認してもう一度お試しください。"
                }

                else -> {
                    val raw = throwable.localizedMessage?.takeIf { it.isNotBlank() } ?: "認証に失敗しました"
                    "Google連携に失敗しました: $raw"
                }
            }
        }

        private fun collectThrowableText(throwable: Throwable): String {
            val sb = StringBuilder()
            var cur: Throwable? = throwable
            var depth = 0
            while (cur != null && depth < 5) {
                sb.append(cur::class.java.simpleName)
                    .append(": ")
                    .append(cur.message.orEmpty())
                    .append('\n')
                cur = cur.cause
                depth++
            }
            return sb.toString()
        }
    }

    suspend fun signInWithGoogle(activity: Activity, webClientId: String): GoogleAuthOutcome {
        val resolvedClientId = webClientId.trim().ifBlank {
            runCatching { context.getString(R.string.default_web_client_id) }.getOrDefault("")
        }
        if (resolvedClientId.isBlank()) {
            return GoogleAuthOutcome.FallbackToDirectAuth(
                "Web Client ID未設定のため直接Googleカレンダー認可へ進みます"
            )
        }

        return try {
            val googleSignInOption = GetSignInWithGoogleOption.Builder(resolvedClientId)
                .setNonce(generateSecureNonce())
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleSignInOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activity
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
                // Link Firebase Auth session with the Google ID token (never anonymous auth)
                runCatching {
                    val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
                    Firebase.auth.signInWithCredential(firebaseCred).await()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    Log.w("Auth", "Firebase credential link skipped: ${err.message}", err)
                }
                GoogleAuthOutcome.SignedIn(
                    email = googleIdCredential.id,
                    displayName = googleIdCredential.displayName ?: googleIdCredential.id,
                    photoUrl = googleIdCredential.profilePictureUri?.toString().orEmpty(),
                    idToken = googleIdCredential.idToken
                )
            } else {
                GoogleAuthOutcome.FallbackToDirectAuth("Google ID認証情報を直接認可へ切り替えました")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            when {
                isUserManualCancellation(e) -> GoogleAuthOutcome.Error(formatFriendlyAuthError(e))
                shouldFallbackToDirectAuthorization(e) -> GoogleAuthOutcome.FallbackToDirectAuth(formatFriendlyAuthError(e))
                else -> GoogleAuthOutcome.Error(formatFriendlyAuthError(e))
            }
        } catch (e: Exception) {
            when {
                isUserManualCancellation(e) -> {
                    GoogleAuthOutcome.Error(formatFriendlyAuthError(e))
                }
                shouldFallbackToDirectAuthorization(e) -> {
                    GoogleAuthOutcome.FallbackToDirectAuth(formatFriendlyAuthError(e))
                }
                else -> {
                    GoogleAuthOutcome.Error(formatFriendlyAuthError(e))
                }
            }
        }
    }

    suspend fun authorizeCalendarAndTasks(activity: Activity): GoogleScopeAuthOutcome {
        return try {
            val requestedScopes = listOf(
                Scope(SCOPE_CALENDAR_EVENTS),
                Scope(SCOPE_TASKS),
                Scope(SCOPE_OPENID),
                Scope(SCOPE_EMAIL),
                Scope(SCOPE_PROFILE)
            )
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(requestedScopes)
                .build()

            val authResult = suspendCancellableCoroutine { cont ->
                Identity.getAuthorizationClient(activity)
                    .authorize(authRequest)
                    .addOnSuccessListener { result -> cont.resume(result) }
                    .addOnFailureListener { exc -> cont.resumeWithException(exc) }
            }

            if (authResult.hasResolution()) {
                val pendingIntent = authResult.pendingIntent
                if (pendingIntent != null) {
                    GoogleScopeAuthOutcome.NeedsResolution(pendingIntent.intentSender)
                } else {
                    GoogleScopeAuthOutcome.Error("Googleの許可画面を開けませんでした。")
                }
            } else {
                val token = authResult.accessToken
                if (!token.isNullOrBlank()) {
                    GoogleScopeAuthOutcome.Authorized(token)
                } else {
                    GoogleScopeAuthOutcome.Error("アクセストークンを取得できませんでした。")
                }
            }
        } catch (e: Exception) {
            GoogleScopeAuthOutcome.Error(formatFriendlyAuthError(e))
        }
    }

    fun extractAuthorizationOutcome(
        activity: Activity,
        data: Intent?
    ): GoogleScopeAuthOutcome {
        if (data == null) {
            return GoogleScopeAuthOutcome.Error("カレンダーのアクセス許可がキャンセルされました。")
        }
        return try {
            val result = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                GoogleScopeAuthOutcome.Authorized(token)
            } else {
                GoogleScopeAuthOutcome.Error("カレンダーのアクセストークンが空でした。")
            }
        } catch (e: Exception) {
            GoogleScopeAuthOutcome.Error(formatFriendlyAuthError(e))
        }
    }

    /**
     * Silently refreshes the Google OAuth access token for already-granted Calendar & Tasks scopes
     * without showing any UI dialog or signing the user out.
     */
    suspend fun trySilentAccessTokenRefresh(): String? = runCatching {
        val requestedScopes = listOf(
            Scope(SCOPE_CALENDAR_EVENTS),
            Scope(SCOPE_TASKS),
            Scope(SCOPE_OPENID),
            Scope(SCOPE_EMAIL),
            Scope(SCOPE_PROFILE)
        )
        val authRequest = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()
        val authResult = suspendCancellableCoroutine { cont ->
            Identity.getAuthorizationClient(context)
                .authorize(authRequest)
                .addOnSuccessListener { result -> cont.resume(result) }
                .addOnFailureListener { exc -> cont.resumeWithException(exc) }
        }
        if (authResult.hasResolution()) {
            // Try minimal scopes as fallback if user originally granted only Calendar+Tasks
            val minRequest = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(SCOPE_CALENDAR_EVENTS), Scope(SCOPE_TASKS)))
                .build()
            val minResult = suspendCancellableCoroutine { cont ->
                Identity.getAuthorizationClient(context)
                    .authorize(minRequest)
                    .addOnSuccessListener { result -> cont.resume(result) }
                    .addOnFailureListener { exc -> cont.resumeWithException(exc) }
            }
            if (minResult.hasResolution()) null else minResult.accessToken?.takeIf { it.isNotBlank() }
        } else {
            authResult.accessToken?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
            }
        }
    }
}
