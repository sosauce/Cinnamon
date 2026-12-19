@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.core.ui.components.dialogs

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.NumberLookup
import com.sosauce.cinnamon.core.applock.AppLockManager
import com.sosauce.cinnamon.core.ui.components.DefaultContactIcon
import com.sosauce.cinnamon.core.utils.beautifyNumber
import com.sosauce.cinnamon.features.phone.domain.CallConfirmation
import org.koin.compose.koinInject

@Composable
fun CallConfirmationDialog(confirmation: CallConfirmation) {
    val activity = LocalActivity.current
    val lock = koinInject<AppLockManager>()
    val locked by lock.isLocked.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateAsState()

    LifecycleStartEffect(confirmation) {
        onStopOrDispose {
            if (activity?.isChangingConfigurations != true) confirmation.cancel()
        }
    }
    if (locked) {
        LaunchedEffect(confirmation) { confirmation.cancel() }
        return
    }

    val prompt = confirmation.prompt.collectAsStateWithLifecycle().value ?: return
    if (state != Lifecycle.State.RESUMED) return

    val lookup = koinInject<NumberLookup>()
    val contact by produceState<Pair<String?, String?>?>(null, prompt) {
        value = try {
            lookup.fetchContactInfo(prompt.number, fullQuality = false)
        } catch (_: SecurityException) {
            null
        }
    }
    val number = prompt.number.beautifyNumber()
    val name = contact?.first?.takeIf { it.isNotBlank() && it != number && it != prompt.number }

    AlertDialog(
        onDismissRequest = prompt::dismiss,
        icon = {
            DefaultContactIcon(
                firstLetter = name?.firstOrNull(),
                contactPfp = contact?.second?.toUri(),
                size = 64.dp
            )
        },
        title = { Text(stringResource(R.string.confirm_call_to, name ?: number)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (name != null) Text(number, style = MaterialTheme.typography.bodyLarge)
                prompt.simLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
            }
        },
        dismissButton = {
            TextButton(onClick = prompt::dismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!lock.isLocked.value && lifecycle.currentState == Lifecycle.State.RESUMED) prompt.confirm()
                },
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.call))
            }
        }
    )
}
