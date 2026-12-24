@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.features.messaging.presentation.conversation.components.bottombar

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.sosauce.cinnamon.R
import com.sosauce.cinnamon.app.providers.ComposeFileProvider
import com.sosauce.cinnamon.core.utils.toMediaTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
 import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.zIndex
import com.sosauce.nekobites.animations.AnimatedDrawable
import com.sosauce.nekobites.animations.AnimatedDrawableFile
import com.sosauce.nekobites.animations.bouncySpec

private const val MAX_VOICE_DURATION_MS = 5 * 60 * 1000L
private const val MIN_VOICE_DURATION_MS = 500L
private const val WAVEFORM_BARS = 42
private const val AMPLITUDE_POLL_MS = 50L
private const val PLAYBACK_POLL_MS = 100L

data class VoiceClip(
    val uri: Uri,
    val file: File,
    val durationMs: Long,
    val amplitudes: List<Float>
)

@Stable
class VoiceRecorder(private val context: Context) {
    var isRecording by mutableStateOf(false)
        private set
    var isLocked by mutableStateOf(false)
        private set
    var isLockArmed by mutableStateOf(false)
        private set
    var isCancelArmed by mutableStateOf(false)
        private set
    var elapsedMs by mutableLongStateOf(0L)
        private set
    /** Only the latest bars, for the live waveform. */
    var amplitudes by mutableStateOf<List<Float>>(emptyList())
        private set
    var preview by mutableStateOf<VoiceClip?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var playbackPositionMs by mutableLongStateOf(0L)
        private set

    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAt = 0L
    private var player: ExoPlayer? = null
    private val samples = ArrayList<Float>()

    fun start() {
        if (isRecording) return
        val file = File(context.cacheDir, "audio")
            .apply { mkdirs() }
            .let { File.createTempFile("mms_audio_", ".m4a", it) }
        val recorder = createMediaRecorder(file) ?: run {
            file.delete()
            return
        }
        // Only drop the old clip once the new recording really started
        discardPreview()
        mediaRecorder = recorder
        outputFile = file
        startedAt = SystemClock.elapsedRealtime()
        resetRecordingState()
        isRecording = true
    }

    private fun createMediaRecorder(file: File): MediaRecorder? {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        } catch (_: Exception) {
            recorder.release()
            null
        }
    }

    fun tick() {
        if (!isRecording) return
        elapsedMs = SystemClock.elapsedRealtime() - startedAt
        val raw = (mediaRecorder?.maxAmplitude ?: 0) / 32767f
        samples.add(sqrt(raw.coerceIn(0f, 1f)).coerceIn(0.06f, 1f))
        amplitudes = samples.takeLast(WAVEFORM_BARS)
        if (elapsedMs >= MAX_VOICE_DURATION_MS) stop()
    }

    fun lock() {
        isLocked = true
        isLockArmed = false
        isCancelArmed = false
    }

    fun armLock(armed: Boolean) {
        if (!isRecording || isLocked) return
        isLockArmed = armed
        if (armed) isCancelArmed = false
    }

    fun armCancel(armed: Boolean) {
        isCancelArmed = armed
    }

    fun stop() {
        val recorder = mediaRecorder ?: return
        val file = outputFile
        val duration = SystemClock.elapsedRealtime() - startedAt
        val stopped = runCatching { recorder.stop() }.isSuccess
        recorder.release()
        mediaRecorder = null
        outputFile = null
        isRecording = false

        if (!stopped || file == null || duration < MIN_VOICE_DURATION_MS || file.length() == 0L) {
            file?.delete()
        } else {
            preview = VoiceClip(
                uri = ComposeFileProvider.getUri(context, file),
                file = file,
                durationMs = duration,
                // toList() = own copy, so clearing samples can't wipe it
                amplitudes = samples.toWaveform().toList()
            )
        }
        resetRecordingState()
    }

    fun cancel() {
        mediaRecorder?.let {
            runCatching { it.stop() }
            it.release()
        }
        mediaRecorder = null
        outputFile?.delete()
        outputFile = null
        isRecording = false
        resetRecordingState()
    }

    private fun resetRecordingState() {
        isLocked = false
        isLockArmed = false
        isCancelArmed = false
        elapsedMs = 0
        samples.clear()
        amplitudes = emptyList()
    }

    fun togglePlayback() {
        val clip = preview ?: return
        val exo = player ?: createPlayer(clip).also { player = it }
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0)
            exo.play()
        } else if (exo.playWhenReady) {
            exo.pause()
        } else {
            exo.play()
        }
        isPlaying = exo.playWhenReady
    }

    private fun createPlayer(clip: VoiceClip) =
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setMediaItem(MediaItem.fromUri(clip.uri))
            prepare()
        }

    fun tickPlayback() {
        val exo = player ?: return
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.pause()
            exo.seekTo(0)
            isPlaying = false
            playbackPositionMs = 0
        } else {
            isPlaying = exo.playWhenReady
            playbackPositionMs = exo.currentPosition
        }
    }

    fun discardPreview() {
        preview?.file?.delete()
        clearPreview()
    }

    fun consumePreview() = clearPreview()

    private fun clearPreview() {
        player?.release()
        player = null
        preview = null
        isPlaying = false
        playbackPositionMs = 0
    }

    fun release() {
        if (isRecording) cancel()
        clearPreview()
    }
}

@Composable
fun rememberVoiceRecorder(): VoiceRecorder {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context.applicationContext) }
    DisposableEffect(recorder) {
        onDispose { recorder.release() }
    }
    LaunchedEffect(recorder.isRecording) {
        while (recorder.isRecording) {
            recorder.tick()
            delay(AMPLITUDE_POLL_MS.milliseconds)
        }
    }
    LaunchedEffect(recorder.isPlaying) {
        while (recorder.isPlaying) {
            recorder.tickPlayback()
            delay(PLAYBACK_POLL_MS.milliseconds)
        }
    }
    return recorder
}

@Composable
fun VoiceMicButton(
    hasPermission: Boolean,
    isRecording: Boolean,
    lockArmed: Boolean,
    onRequestPermission: () -> Unit,
    onStart: () -> Unit,
    onLockArmedChange: (Boolean) -> Unit,
    onCancelArmedChange: (Boolean) -> Unit,
    onRelease: (canceled: Boolean, lock: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentStart by rememberUpdatedState(onStart)
    val currentLockArmedChange by rememberUpdatedState(onLockArmedChange)
    val currentCancelArmedChange by rememberUpdatedState(onCancelArmedChange)
    val currentRelease by rememberUpdatedState(onRelease)

    val container = MaterialTheme.colorScheme.primary
    val recordLabel = stringResource(R.string.record_voice_message)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .padding(2.dp)
                .clip(CircleShape)
                .background(container)
                .semantics {
                    role = Role.Button
                    onClick(label = recordLabel) {
                        if (!hasPermission) onRequestPermission() else {
                            onStart()
                            onRelease(false, true)
                        }
                        true
                    }
                }
                .pointerInput(hasPermission) {
                    if (!hasPermission) return@pointerInput
                    val cancelThreshold = 90.dp.toPx()
                    val lockThreshold = 70.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        currentStart()
                        var drag = Offset.Zero
                        var canceled = false
                        var armed = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUp()) {
                                change.consume()
                                break
                            }
                            drag += change.positionChange()
                            val nowArmed = drag.y < -lockThreshold
                            if (nowArmed != armed) {
                                armed = nowArmed
                                currentLockArmedChange(armed)
                            }
                            if (!armed) {
                                val nowCanceled = drag.x < -cancelThreshold
                                if (nowCanceled != canceled) {
                                    canceled = nowCanceled
                                    currentCancelArmedChange(canceled)
                                }
                            }
                            change.consume()
                        }
                        currentRelease(canceled, armed)
                    }
                }
                .clickable(enabled = !hasPermission, onClick = onRequestPermission)
        ) {
            Icon(
                painter = painterResource(R.drawable.mic_filled),
                contentDescription = recordLabel,
                tint = contentColorFor(container)
            )
        }

        AnimatedVisibility(
            visible = isRecording,
            enter = scaleIn(bouncySpec()) + fadeIn(bouncySpec()),
            exit = scaleOut(bouncySpec()) + fadeOut(bouncySpec()),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            val badgeContainer by animateColorAsState(
                targetValue = if (lockArmed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = bouncySpec()
            )
            Surface(
                shape = CircleShape,
                color = badgeContainer,
                modifier = Modifier
                    .offset(y = (-16).dp)
                    .size(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    AnimatedContent(
                        targetState = lockArmed,
                        transitionSpec = {
                            (scaleIn() + fadeIn() togetherWith scaleOut() + fadeOut())
                                .using(SizeTransform(clip = false))
                        }
                    ) { armed ->
                        Icon(
                            painter = painterResource(
                                if (armed) R.drawable.lock_filled else R.drawable.lock_open
                            ),
                            contentDescription = null,
                            tint = contentColorFor(badgeContainer),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordingIndicator(
    elapsedMs: () -> Long,
    amplitudes: () -> List<Float>,
    cancelArmed: Boolean,
    lockArmed: Boolean,
    locked: Boolean,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "recording_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "recording_dot"
    )

    val currentElapsed by rememberUpdatedState(elapsedMs)
    val timeText by remember { derivedStateOf { currentElapsed().toMediaTime() } }

    Row(
        modifier = modifier.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier
                .size(10.dp)
                .graphicsLayer { alpha = pulse }
                .background(MaterialTheme.colorScheme.error, CircleShape)
        )
        Text(
            text = timeText,
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1
        )
        LiveWaveform(
            amplitudes = amplitudes,
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
        Text(
            text = stringResource(
                when {
                    cancelArmed -> R.string.release_to_cancel
                    locked -> R.string.tap_to_stop_recording
                    lockArmed -> R.string.release_to_lock
                    else -> R.string.slide_to_cancel
                }
            ),
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = when {
                cancelArmed -> MaterialTheme.colorScheme.error
                lockArmed -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
    }
}

@Composable
fun VoicePreview(
    clip: VoiceClip,
    isPlaying: Boolean,
    positionMs: () -> Long,
    onTogglePlayback: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentPosition by rememberUpdatedState(positionMs)

    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onTogglePlayback,
            shapes = IconButtonDefaults.shapes()
        ) {
            AnimatedDrawable(
                drawable = AnimatedDrawableFile.PLAY,
                atEnd = isPlaying
            )
        }
        Column(Modifier.weight(1f)) {
            Waveform(
                amplitudes = clip.amplitudes,
                progress = {
                    if (clip.durationMs > 0) {
                        (currentPosition().toFloat() / clip.durationMs).coerceIn(0f, 1f)
                    } else 0f
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
        }
        IconButton(
            onClick = onDiscard,
            shapes = IconButtonDefaults.shapes()
        ) {
            Icon(
                painter = painterResource(R.drawable.delete_filled),
                contentDescription = stringResource(R.string.delete_recording),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun StopRecordingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.stop_recording)

    FilledIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = description }
    ) {
        Box(
            Modifier
                .size(16.dp)
                .background(MaterialTheme.colorScheme.onPrimary, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun LiveWaveform(
    amplitudes: () -> List<Float>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val currentAmplitudes by rememberUpdatedState(amplitudes)
    val shift = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { currentAmplitudes() }.collectLatest {
            shift.snapTo(1f)
            shift.animateTo(0f, tween(AMPLITUDE_POLL_MS.toInt(), easing = LinearEasing))
        }
    }
    Canvas(modifier) {
        val bars = currentAmplitudes()
        // Fixed slot width, newest bar on the right
        val step = size.width / WAVEFORM_BARS
        val barWidth = (step * 0.55f).coerceAtMost(4.dp.toPx())
        val corner = CornerRadius(barWidth / 2)
        val firstSlot = WAVEFORM_BARS - bars.size
        clipRect {
            bars.forEachIndexed { index, amplitude ->
                val barHeight = (amplitude * size.height).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        x = (firstSlot + index + shift.value) * step + (step - barWidth) / 2,
                        y = (size.height - barHeight) / 2
                    ),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
private fun Waveform(
    amplitudes: List<Float>,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
) {
    Canvas(modifier) {
        drawWaveform(amplitudes, progress(), activeColor, inactiveColor)
    }
}

private fun DrawScope.drawWaveform(
    amplitudes: List<Float>,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color
) {
    if (amplitudes.isEmpty()) return
    val step = size.width / amplitudes.size
    val barWidth = (step * 0.55f).coerceAtMost(4.dp.toPx())
    val minHeight = 2.dp.toPx()
    val corner = CornerRadius(barWidth / 2)
    amplitudes.forEachIndexed { index, amplitude ->
        val barHeight = (amplitude * size.height).coerceAtLeast(minHeight)
        val color = if ((index + 1f) / amplitudes.size <= progress) activeColor else inactiveColor
        drawRoundRect(
            color = color,
            topLeft = Offset(
                x = index * step + (step - barWidth) / 2,
                y = (size.height - barHeight) / 2
            ),
            size = Size(barWidth, barHeight),
            cornerRadius = corner
        )
    }
}

private fun List<Float>.toWaveform(bars: Int = WAVEFORM_BARS): List<Float> {
    if (size <= bars) return this
    val bucketSize = size.toFloat() / bars
    return List(bars) { index ->
        val start = (index * bucketSize).toInt()
        val end = ((index + 1) * bucketSize).toInt().coerceAtMost(size)
        subList(start, end).maxOrNull() ?: 0f
    }
}