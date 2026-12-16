package com.luspicy.music

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.max
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/** Toca o vídeo de abertura e, no preto do final, revela o app que está por baixo. */
@Composable
fun TelaBoot(onTerminar: () -> Unit) {
    val context = LocalContext.current
    var videoAcabou by remember { mutableStateOf(false) }
    val opacidade = remember { Animatable(1f) }
    val player = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    // Se o vídeo falhar em algum aparelho, o app não fica preso nesta tela.
    LaunchedEffect(Unit) {
        delay(3000)
        videoAcabou = true
    }

    LaunchedEffect(videoAcabou) {
        if (videoAcabou) {
            opacidade.animateTo(0f, tween(durationMillis = 350))
            onTerminar()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { alpha = opacidade.value }
            .background(if (videoAcabou) Color.Black else colorResource(R.color.amarelo_boot))
            // Bloqueia toques no app enquanto o boot está na frente.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Preenche a tela mantendo a proporção 9:16 (corta só as bordas amarelas).
        val largura = max(maxWidth, maxHeight * (9f / 16f))
        if (!videoAcabou) {
            Box(modifier = Modifier.requiredSize(largura, largura * (16f / 9f))) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    val superficie = Surface(st)
                                    runCatching {
                                        context.resources.openRawResourceFd(R.raw.boot).use {
                                            player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                                        }
                                        player.setSurface(superficie)
                                        superficie.release()
                                        player.setOnPreparedListener { it.start() }
                                        player.setOnCompletionListener { videoAcabou = true }
                                        player.setOnErrorListener { _, _, _ ->
                                            videoAcabou = true
                                            true
                                        }
                                        player.prepareAsync()
                                    }.onFailure { videoAcabou = true }
                                }

                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture) = true
                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    }
                )
            }
        }
    }
}
