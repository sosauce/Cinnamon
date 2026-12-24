@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.core.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.core.ui.components.CuteHero
import com.sosauce.cinnamon.core.utils.appVersion
import com.sosauce.cinnamon.core.utils.safeStartActivity
import com.sosauce.nekobites.animations.AnimatedFab
import com.sosauce.nekobites.components.Spacer

@Composable
fun CrashScreen(
    crashLog: String,
    onClose: () -> Unit
) {

    val context = LocalContext.current
    val chooseEmailClientLabel = stringResource(R.string.choose_email_client)

    Scaffold(
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp)
            ) {
                AnimatedFab(
                    onClick = onClose,
                    icon = R.drawable.close,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 4.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(50)
                        )
                        .padding(10.dp)
                ) {
                    Button(
                        onClick = {
                            val text =
                                "Device information: \n SDK v${Build.VERSION.SDK_INT} \n ${Build.MANUFACTURER} ${Build.MODEL} \n\n ${crashLog.lineSequence().firstOrNull()}"
                            val mailtoUri = "mailto:".toUri()
                                .buildUpon()
                                .appendQueryParameter("to", "sosauce_dev@protonmail.com")
                                .appendQueryParameter(
                                    "subject",
                                    "[Crash] Cinnamon v${context.appVersion}"
                                )
                                .appendQueryParameter("body", text)
                                .build()

                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = mailtoUri
                            }

                            context.safeStartActivity(
                                Intent.createChooser(
                                    emailIntent,
                                    chooseEmailClientLabel
                                )
                            )
                            onClose()


                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = contentColorFor(MaterialTheme.colorScheme.secondaryContainer)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .size(
                                IconButtonDefaults.mediumContainerSize(
                                    IconButtonDefaults.IconButtonWidthOption.Wide
                                )
                            )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.email),
                            contentDescription = null
                        )
                        Spacer(5.dp)
                        Text(stringResource(R.string.email))
                    }
                    Button(
                        onClick = {
                            openIssue(
                                context = context,
                                subject = "[Crash] v${context.appVersion}",
                                log = "${crashLog.lineSequence().firstOrNull()}"
                            )
                            onClose()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = contentColorFor(MaterialTheme.colorScheme.primaryContainer)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .size(
                                IconButtonDefaults.mediumContainerSize(
                                    IconButtonDefaults.IconButtonWidthOption.Wide
                                )
                            )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.github),
                            contentDescription = null
                        )
                        Spacer(5.dp)
                        Text(stringResource(R.string.github))
                    }
                }
            }
        }
    ) { pv ->

        LazyColumn(
            contentPadding = pv + PaddingValues(horizontal = 5.dp)
        ) {
            item {
                CuteHero(
                    icon = R.drawable.warning,
                    title = stringResource(R.string.crash_title),
                    description = stringResource(R.string.crash_subtitle),
                    backgroundColor = MaterialTheme.colorScheme.errorContainer,
                    size = 150.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 16.dp)
                )
            }
            item {
                Box(
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.surfaceContainer,
                            RoundedCornerShape(24.dp)
                        )
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = crashLog,
                        modifier = Modifier.padding(15.dp)
                    )
                }
            }
        }

    }
}

private fun openIssue(
    context: Context,
    subject: String,
    log: String
) {
    val url = "https://github.com/sosauce/Cinnamon/issues/new".toUri()
        .buildUpon()
        .appendQueryParameter("title", subject)
        .appendQueryParameter("body", """
            $log

            **Device:** ${Build.MANUFACTURER} ${Build.MODEL}
            **Android:** ${Build.VERSION.RELEASE}
        """.trimIndent())
        .appendQueryParameter("labels", "bug")
        .build()


    val intent = Intent(Intent.ACTION_VIEW, url)
    context.safeStartActivity(intent)
}


@Preview
@Composable
private fun CrashScreenPreview() {
    CinnamonTheme {
        CrashScreen(
            "java.lang.IllegalStateException: Cursor window allocation of 2048 kb failed.\n\tat android.database.CursorWindow.<init>(CursorWindow.java:140)\n\tat android.database.AbstractWindowedCursor.clearOrCreateWindow(AbstractWindowedCursor.java:198)\n\tat android.database.sqlite.SQLiteCursor.fillWindow(SQLiteCursor.java:139)\n\tat android.database.sqlite.SQLiteCursor.getCount(SQLiteCursor.java:132)\n\tat android.database.CursorWrapper.getCount(CursorWrapper.java:57)\n\tat com.sosauce.cinnamon.features.contacts.data.repository.ContactsRepository.getContactDetailsOnce(ContactsRepository.kt:72)\n\tat kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)\n\tat kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:100)\n\tat kotlinx.coroutines.scheduling.CoroutineScheduler.runSafely(CoroutineScheduler.kt:586)\n\tat kotlinx.coroutines.scheduling.CoroutineScheduler\$Worker.executeTask(CoroutineScheduler.kt:807)\n\tat kotlinx.coroutines.scheduling.CoroutineScheduler\$Worker.runWorker(CoroutineScheduler.kt:717)\n\tat kotlinx.coroutines.scheduling.CoroutineScheduler\$Worker.run(CoroutineScheduler.kt:704)",
            {}
        )
    }
}