package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberTextMuted
import kotlinx.coroutines.delay

/**
 * Vollbild-Ladebild-Animation mit dem hochgeladenen DJ-CYBERPANTHER-RADIO-Introvideo.
 * Schaltet automatisch nach Videoende (oder per „Überspringen“-Button) in den Live-Player.
 */
@Composable
fun IntroSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFinished by rememberUpdatedState(onFinished)
    var hasFinished by remember { mutableStateOf(false) }
    var isVideoReady by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    val finishOnce: () -> Unit = remember {
        {
            if (!hasFinished) {
                hasFinished = true
                currentOnFinished()
            }
        }
    }

    val videoUri = remember(context.packageName) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.intro_splash}")
    }

    // Sicherheits-Timeout, falls ein Emulator-Decoder hängt
    LaunchedEffect(Unit) {
        delay(12_500L)
        finishOnce()
    }

    DisposableEffect(lifecycleOwner, videoViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { videoViewRef?.pause() }
                Lifecycle.Event.ON_RESUME -> if (!hasFinished) runCatching { videoViewRef?.start() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF05060D),
                        Color(0xFF08070E),
                        Color(0xFF040712),
                    ),
                ),
            ),
    ) {
        // Subtiles Cyan/Magenta-Studio-Leuchten hinter dem 16:9-Introvideo
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CyberCyan.copy(alpha = 0.14f),
                            CyberMagenta.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        // Obere Status-Pille
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 24.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(CyberCyan),
            )
            Text(
                text = "DJ CYBERPANTHER RADIO • LIVE INTRO",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = CyberCyan,
            )
        }

        // Zentriertes 16:9-Video ohne Beschnitt des Logos/Schriftzugs
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF05060D)),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setZOrderOnTop(false)
                            setMediaController(null)
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                isVideoReady = true
                                start()
                            }
                            setOnCompletionListener {
                                finishOnce()
                            }
                            setOnErrorListener { _, _, _ ->
                                finishOnce()
                                true
                            }
                            setVideoURI(videoUri)
                            videoViewRef = this
                        }
                    },
                    update = { view ->
                        videoViewRef = view
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (!isVideoReady) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .widthIn(max = 180.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp)),
                        color = CyberCyan,
                        trackColor = Color(0xFF1A2038),
                    )
                    Text(
                        text = "Sender wird gestartet …",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberTextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Text(
                    text = "100% WERBEFREI • LIVE SCHWEIZ-VERKEHR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = CyberTextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Überspringen-Button mit barrierefreiem 48dp Touch-Target
        Surface(
            onClick = finishOnce,
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCC11162B),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("skip_intro_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Überspringen",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Intro überspringen",
                    tint = CyberCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
