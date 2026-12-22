package com.ericksv.gastos

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ericksv.gastos.data.wantsAdd
import com.ericksv.gastos.domain.AppLock
import com.ericksv.gastos.ui.AppViewModel
import com.ericksv.gastos.ui.GastosRoot
import com.ericksv.gastos.ui.GastosTheme
import com.ericksv.gastos.ui.LocalLockControl
import com.ericksv.gastos.ui.LockControl
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity(), LockControl {
    private val viewModel: AppViewModel by viewModels { AppViewModel.Factory }
    private val settings by lazy { (application as GastosApp).settings }

    override val locked = MutableStateFlow(false)
    /** Se pidió abrir Anotar desde el recordatorio o el widget. */
    private val openAdd = MutableStateFlow(false)
    private var firstOpen = true
    private var leftAt = 0L
    private var asking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Al girar el teléfono o cambiar a modo oscuro, Android rehace la pantalla: no es una apertura nueva.
        // Si Android cerró la app mientras estaba fuera, se cuenta el tiempo desde que salió.
        if (savedInstanceState != null) {
            firstOpen = false
            locked.value = savedInstanceState.getBoolean(LOCKED)
            leftAt = savedInstanceState.getLong(LEFT_AT)
            if (leftAt > SystemClock.elapsedRealtime()) firstOpen = true
        }
        openAdd.value = intent.wantsAdd()
        setContent {
            CompositionLocalProvider(LocalLockControl provides this) {
                GastosTheme { GastosRoot(viewModel, openAdd) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsAdd()) openAdd.value = true
    }

    override fun onStart() {
        super.onStart()
        val enabled = settings.state.value.lock && availability() == LockControl.Availability.READY
        // Solo se pide la huella sola en el momento de bloquear. Si la persona la cancela, queda el botón Desbloquear:
        // volver de la ventana del PIN también pasa por aquí, y pedirla otra vez no la dejaría salir.
        val lockNow = !locked.value && AppLock.shouldLock(enabled, firstOpen, SystemClock.elapsedRealtime() - leftAt)
        if (lockNow) locked.value = true
        firstOpen = false
        // Sin la huella activada no se esconde nada en las apps recientes.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!settings.state.value.lock)
        viewModel.onAppOpened()
        if (lockNow) unlock()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(LOCKED, locked.value)
        outState.putLong(LEFT_AT, if (isChangingConfigurations) SystemClock.elapsedRealtime() else leftAt)
    }

    override fun onStop() {
        super.onStop()
        // La ventana del PIN también detiene la app; eso no cuenta como salir.
        if (!isChangingConfigurations && !asking) leftAt = SystemClock.elapsedRealtime()
    }

    override fun availability(): LockControl.Availability = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.P -> LockControl.Availability.OLD_ANDROID
        BiometricManager.from(this).canAuthenticate(KINDS) == BiometricManager.BIOMETRIC_SUCCESS -> LockControl.Availability.READY
        else -> LockControl.Availability.NO_SCREEN_LOCK
    }

    override fun unlock() = ask("Desbloquear Mis gastos") { locked.value = false }

    override fun confirm(onConfirmed: () -> Unit) = ask("Confirma que eres tú", onConfirmed)

    private fun ask(title: String, onSuccess: () -> Unit) {
        if (asking || availability() != LockControl.Availability.READY) return
        asking = true
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    asking = false
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { asking = false }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Con tu huella, rostro o el bloqueo de pantalla")
            .setAllowedAuthenticators(KINDS)
            .build()
        prompt.authenticate(info)
    }

    companion object {
        const val OPEN = "abrir"
        private const val LOCKED = "bloqueada"
        private const val LEFT_AT = "salio"
        const val ADD = "anotar"
        private const val KINDS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        fun openAdd(context: Context): Intent = Intent(context, MainActivity::class.java)
            .putExtra(OPEN, ADD)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
