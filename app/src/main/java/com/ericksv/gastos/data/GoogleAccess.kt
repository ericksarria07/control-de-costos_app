package com.ericksv.gastos.data

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Permiso de Google para la carpeta privada de la app. La contraseña solo la ve Google, y el acceso temporal
 * se pide en cada uso, sin guardarlo. [email] indica la cuenta con la que se inició sesión.
 */
class GoogleAccess(context: Context, private val email: () -> String?) : Access {
    private val client = Identity.getAuthorizationClient(context)

    /** Ventana de Google para elegir cuenta y dar permiso, o directamente el acceso si no hace falta preguntar. */
    sealed interface Start {
        class Ask(val window: PendingIntent) : Start
        class Ready(val token: String) : Start
    }

    suspend fun start(): Start {
        val request = request().setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT).build()
        val result = client.authorize(request).result()
        result.pendingIntent?.takeIf { result.hasResolution() }?.let { return Start.Ask(it) }
        return Start.Ready(result.accessToken ?: throw AccountException(CopyProblem.SIGN_IN))
    }

    /** Respuesta de la ventana; null si la persona la cerró. */
    fun finish(answer: Intent?): String? = try {
        client.getAuthorizationResultFromIntent(answer).accessToken
    } catch (e: ApiException) {
        if (e.statusCode in CANCELLED) null else throw e.translated()
    }

    override suspend fun token(): String {
        val account = email() ?: throw AccountException(CopyProblem.SIGN_IN)
        val result = client.authorize(request().setAccount(Account(account, "com.google")).build()).result()
        return result.accessToken?.takeIf { !result.hasResolution() } ?: throw AccountException(CopyProblem.SIGN_IN)
    }

    override suspend fun expired(token: String) {
        client.clearToken(ClearTokenRequest.builder().setToken(token).build()).result()
    }

    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(PRIVATE_FOLDER)))

    private suspend fun <T> Task<T>.result(): T = suspendCancellableCoroutine { waiting ->
        addOnCompleteListener {
            val error = it.exception
            when {
                it.isSuccessful -> waiting.resume(it.result)
                it.isCanceled -> waiting.cancel()
                else -> waiting.resumeWithException((error as? ApiException)?.translated() ?: IOException(error))
            }
        }
    }

    private fun ApiException.translated(): Exception = when (statusCode) {
        CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT, CommonStatusCodes.INTERNAL_ERROR -> IOException(this)
        CommonStatusCodes.DEVELOPER_ERROR -> AccountException(CopyProblem.SETUP)
        CommonStatusCodes.SIGN_IN_REQUIRED, CommonStatusCodes.RESOLUTION_REQUIRED, CommonStatusCodes.INVALID_ACCOUNT ->
            AccountException(CopyProblem.SIGN_IN)
        else -> AccountException(CopyProblem.OTHER)
    }

    /** Acceso recién concedido, antes de saber a qué cuenta pertenece. */
    class Fresh(private val token: String) : Access {
        override suspend fun token() = token
        override suspend fun expired(token: String) = Unit
    }

    private companion object {
        const val PRIVATE_FOLDER = "https://www.googleapis.com/auth/drive.appdata"
        val CANCELLED = setOf(CommonStatusCodes.CANCELED, 12501)
    }
}
