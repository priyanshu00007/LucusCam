package com.example.ui.screens

import android.media.PlaybackParams
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.OptionChip
import com.example.ui.state.CameraViewModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun VideoPlayerScreen(
    viewModel: CameraViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val item = state.activeVideoItem

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var durationMs by remember { mutableLongStateOf(item?.durationMs?.coerceAtLeast(1000L) ?: 1000L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var trimStartFrac by remember(item?.uri) { mutableFloatStateOf(0f) }
    var trimEndFrac by remember(item?.uri) { mutableFloatStateOf(1f) }
    var trimMode by remember { mutableStateOf(false) }

    LaunchedEffect(videoViewRef, isPlaying) {
        while (true) {
            val vv = videoViewRef
            if (vv != null && vv.isPlaying) {
                positionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
                val endLimit = (trimEndFrac * durationMs).toLong()
                if (trimMode && positionMs >= endLimit) {
                    vv.seekTo((trimStartFrac * durationMs).toInt())
                }
            }
            delay(120)
        }
    }

    LaunchedEffect(videoViewRef, playbackSpeed) {
        val vv = videoViewRef ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                // Apply speed via MediaPlayer stored on tag when prepared
                (vv.tag as? android.media.MediaPlayer)?.let { mp ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("video_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = IvoryWhite)
                }
                Column {
                    Text(
                        text = item?.displayName ?: "Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryWhite,
                        maxLines = 1
                    )
                    Text(
                        text = "${formatMs(positionMs)} / ${formatMs(durationMs)} · ${String.format(Locale.US, "%.2g×", playbackSpeed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShutterGold
                    )
                }
            }

            Row {
                IconButton(
                    onClick = { trimMode = !trimMode },
                    modifier = Modifier.testTag("video_trim_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = "Trim video",
                        tint = if (trimMode) ShutterGold else IvoryWhite
                    )
                }
                if (item != null) {
                    IconButton(
                        onClick = { viewModel.shareItem(item) },
                        modifier = Modifier.testTag("video_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share video", tint = IvoryWhite)
                    }
                }
            }
        }

        // Video Canvas
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0A0A0D))
                .clickable {
                    val vv = videoViewRef ?: return@clickable
                    if (vv.isPlaying) {
                        vv.pause()
                        isPlaying = false
                    } else {
                        vv.start()
                        isPlaying = true
                    }
                }
        ) {
            if (item != null) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(item.uri)
                            setOnPreparedListener { mp ->
                                tag = mp
                                mp.isLooping = true
                                durationMs = mp.duration.toLong().coerceAtLeast(1000L)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && playbackSpeed != 1f) {
                                    try {
                                        mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                    } catch (_: Exception) {
                                    }
                                }
                                start()
                                isPlaying = true
                            }
                            videoViewRef = this
                        }
                    },
                    update = { vv ->
                        if (vv.tag != null && vv.isPlaying != isPlaying) {
                            if (isPlaying) vv.start() else vv.pause()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (!isPlaying) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play video",
                            tint = ShutterGold,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            state.toastMessage?.let { msg ->
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .border(0.6.dp, ShutterGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Controls & Trim Studio
        Surface(
            color = CharcoalSurface,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Playback Speed Selector (ideal for reviewing Slo-Mo!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25f to "0.25×", 0.5f to "0.5×", 1.0f to "1×", 1.5f to "1.5×").forEach { (spd, lbl) ->
                            OptionChip(lbl, playbackSpeed == spd) { playbackSpeed = spd }
                        }
                    }
                    IconButton(
                        onClick = {
                            val vv = videoViewRef ?: return@IconButton
                            if (vv.isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier
                            .background(ShutterGold, CircleShape)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ObsidianBlack
                        )
                    }
                }

                // Seek Scrubber OR Lossless Trim Range Slider
                if (trimMode) {
                    val startMs = (trimStartFrac * durationMs).toLong()
                    val endMs = (trimEndFrac * durationMs).toLong()
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "TRIM RANGE · ${formatMs(startMs)} → ${formatMs(endMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShutterGold
                        )
                        Text(
                            text = "LEN ${formatMs((endMs - startMs).coerceAtLeast(0L))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverLabel
                        )
                    }
                    RangeSlider(
                        value = trimStartFrac..trimEndFrac,
                        onValueChange = { range ->
                            trimStartFrac = range.start.coerceIn(0f, range.endInclusive - 0.05f)
                            trimEndFrac = range.endInclusive.coerceIn(trimStartFrac + 0.05f, 1f)
                            videoViewRef?.seekTo((trimStartFrac * durationMs).toInt())
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = ShutterGold,
                            activeTrackColor = ShutterGold,
                            inactiveTrackColor = HairlineBorder
                        )
                    )
                    Button(
                        onClick = { viewModel.trimActiveVideo(startMs, endMs) },
                        enabled = !state.isTrimmingVideo && (endMs - startMs) >= 300L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ShutterGold,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("save_trimmed_video_button")
                    ) {
                        if (state.isTrimmingVideo) {
                            CircularProgressIndicator(
                                color = ObsidianBlack,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Trimming...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Lossless Trim", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Slider(
                        value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toInt()
                            videoViewRef?.seekTo(target)
                            positionMs = target.toLong()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = ShutterGold,
                            activeTrackColor = ShutterGold,
                            inactiveTrackColor = HairlineBorder
                        )
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}
