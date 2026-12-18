package com.sosauce.cinnamon.features.incall.presentation

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.CallAudioState
import android.telephony.PhoneNumberUtils
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.MainActivity
import com.sosauce.cinnamon.core.datastore.rememberProximitySensorInCall
import com.sosauce.cinnamon.core.ui.CinnamonTheme
import com.sosauce.cinnamon.core.ui.components.dialogs.SimPickerDialog
import com.sosauce.cinnamon.core.utils.APP_PACKAGE
import com.sosauce.cinnamon.core.utils.createDefaultDialerIntent
import com.sosauce.cinnamon.features.incall.presentation.components.PostCallSheet
import com.sosauce.nekobites.helpers.ObserveAsEvents
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

class CallActivity : ComponentActivity() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setLockScreenFlags()
        enableEdgeToEdge()

        setContent {
            val callViewModel = koinViewModel<CallingViewModel>()
            val callUiState by callViewModel.state.collectAsStateWithLifecycle()
            val simPicker by callViewModel.simPicker.collectAsStateWithLifecycle()
            val hasScratchpadNote = callViewModel.scratchpad.text.isNotBlank()
            var savedToContact by remember { mutableStateOf(false) }
            val clipboard = LocalClipboard.current
            val scope = rememberCoroutineScope()

            // The calling state is still ENDED from the previous call until the call from the intent
            // is launched, don't finish meanwhile or the SIM picker would never show up
            var awaitingIntentCall by remember { mutableStateOf(intent.action == Intent.ACTION_CALL) }
            LaunchedEffect(callUiState.callState, simPicker) {
                if (callUiState.callState != CallUiState.ENDED || simPicker != null) {
                    awaitingIntentCall = false
                }
            }
            val dialerRoleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val number = intent.data?.schemeSpecificPart

                if (result.resultCode == RESULT_OK && number != null) {
                    callViewModel.handleCallAction(CallAction.LaunchCall(number))
                } else {
                    finishAndRemoveTask()
                }
            }

            ObserveAsEvents(callViewModel.events) { event ->
                when (event) {
                    is CallEvents.RequestDefaultDialer -> try {
                        dialerRoleLauncher.launch(createDefaultDialerIntent())
                    } catch (_: ActivityNotFoundException) {
                        // didn't get the dialer role, too bad!
                        finishAndRemoveTask()
                    }

                    is CallEvents.NoCallToShow -> finishAndRemoveTask()

                    is CallEvents.ScratchpadSavedToContact -> {
                        savedToContact = event.saved
                        Toast.makeText(
                            this@CallActivity,
                            if (event.saved) R.string.saved_to_contact_notes else R.string.couldnt_save_to_contact_notes,
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    is CallEvents.OpenTextComposer -> {
                        startActivity(
                            Intent(
                                Intent.ACTION_SENDTO,
                                Uri.fromParts("smsto", PhoneNumberUtils.normalizeNumber(event.number), null),
                                this@CallActivity,
                                MainActivity::class.java
                            ).putExtra("sms_body", event.note)
                        )
                        finish()
                    }
                }
            }

            LaunchedEffect(intent) {
                if (intent.action == Intent.ACTION_CALL) {
                    val number = intent.data?.schemeSpecificPart
                    if (number != null) {
                        callViewModel.handleCallAction(CallAction.LaunchCall(number))
                    } else {
                        finishAndRemoveTask()
                    }
                }
            }

            val proximitySensorEnabled by rememberProximitySensorInCall()
            val useProximitySensor = proximitySensorEnabled &&
                    (callUiState.callState == CallUiState.DIALING || callUiState.callState == CallUiState.ONGOING) &&
                    callUiState.currentAudioRoute.type == CallAudioState.ROUTE_EARPIECE

            DisposableEffect(useProximitySensor) {
                val wakeLock = if (useProximitySensor) acquireProximityWakeLock() else null
                onDispose {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
                    }
                }
            }

            val isPostCall = callUiState.callState == CallUiState.ENDED && hasScratchpadNote

            LaunchedEffect(callUiState, simPicker, awaitingIntentCall, isPostCall) {
                if (callUiState.callState == CallUiState.ENDED && simPicker == null && !awaitingIntentCall && !isPostCall) {
                    finishAndRemoveTask()
                }
            }



            CinnamonTheme {

                simPicker?.let { picker ->
                    SimPickerDialog(
                        state = picker,
                        onPickSim = { callViewModel.handleCallAction(CallAction.PickSim(it)) },
                        onDismissRequest = {
                            callViewModel.handleCallAction(CallAction.DismissSimPicker)
                            if (callUiState.callState == CallUiState.ENDED) finishAndRemoveTask()
                        }
                    )
                }

                if (simPicker == null && !awaitingIntentCall) {
                    CallScreen(
                        onCallAction = callViewModel::handleCallAction,
                        callUiState = callUiState,
                        scratchpad = callViewModel.scratchpad
                    )
                }

                if (isPostCall) {
                    PostCallSheet(
                        scratchpad = callViewModel.scratchpad,
                        canSaveToContact = callUiState.contactId != -1L && !savedToContact,
                        canText = callUiState.number.isNotBlank(),
                        onSaveToContact = { callViewModel.handleCallAction(CallAction.SaveScratchpadToContact) },
                        onTextIt = { callViewModel.handleCallAction(CallAction.TextScratchpad) },
                        onCopy = {
                            val note = callViewModel.scratchpad.text.toString().trim()
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(note, note)))
                            }
                            Toast.makeText(this@CallActivity, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                        },
                        onDone = { callViewModel.handleCallAction(CallAction.FinishPostCall(keepNote = true)) },
                        onDiscard = { callViewModel.handleCallAction(CallAction.FinishPostCall(keepNote = false)) }
                    )
                }
            }
        }
    }


    private fun acquireProximityWakeLock(): PowerManager.WakeLock? {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        if (!powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return null

        return powerManager.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "${APP_PACKAGE}:proximity_wake_lock"
        ).apply {
            setReferenceCounted(false)
            acquire(10*60*1000L /*10 minutes*/)
        }
    }

    private fun setLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        or WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                        or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).requestDismissKeyguard(this, null)

        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        powerManager.newWakeLock(PowerManager.FULL_WAKE_LOCK, "${APP_PACKAGE}:full_wake_lock")
            .acquire(5000L)
    }
}