@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.setup

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sosauce.cinnamon.R

@Composable
fun SetupNotificationsScreen(
    onFinish: () -> Unit
) {
    val context = LocalContext.current

    SetupStep(
        icon = R.drawable.notification_settings,
        title = stringResource(R.string.notifications),
        description = stringResource(R.string.notifications_setup_desc),
        shape = MaterialShapes.Cookie9Sided,
        buttonText = stringResource(R.string.open_notification_settings),
        onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            )
        },
        onSkip = onFinish,
        skipText = R.string.finish
    )
}
