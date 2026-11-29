package com.joonsby.travelmate.feature.trips.chat

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * 말풍선 안에서 소리 없이 반복 재생하는 동영상 (iOS InlineVideoPlayer, 설정의 동영상 자동 재생).
 * 화면 밖으로 나가 목록에서 빠지면 멈추고 놓는다. 앱이 뒤로 가면 잠시 멈춘다. 꽉 채우도록 가운데를 잘라 그린다.
 * onRendering: 첫 장면이 그려지면 (그 전까지는 부르는 쪽이 첫 장면 이미지를 깔아 둔다)
 */
@Composable
internal fun InlineVideoPlayer(url: String, modifier: Modifier = Modifier, onRendering: () -> Unit = {}) {
    val rendered by rememberUpdatedState(onRendering)
    val holder = remember(url) { InlinePlayerHolder() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, holder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> holder.pause()
                Lifecycle.Event.ON_START -> holder.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            holder.release()
        }
    }
    AndroidView(
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        holder.start(url, Surface(texture), this@apply) { rendered() }
                    }
                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = holder.fit(this@apply)
                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        holder.release()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier,
    )
}

private class InlinePlayerHolder {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var prepared = false
    private var paused = false
    private var videoWidth = 0
    private var videoHeight = 0

    fun start(url: String, surface: Surface, view: TextureView, onRendering: () -> Unit) {
        release()
        this.surface = surface
        val player = MediaPlayer()
        this.player = player
        try {
            player.setSurface(surface)
            player.setDataSource(url)
            player.isLooping = true
            player.setVolume(0f, 0f)
            player.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                fit(view)
            }
            player.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onRendering()
                false
            }
            player.setOnPreparedListener {
                prepared = true
                if (!paused) it.start()
            }
            player.setOnErrorListener { _, _, _ -> true }
            player.prepareAsync()
        } catch (_: Exception) {
            release()
        }
    }

    /** 가운데를 잘라 꽉 채운다 (TextureView 는 기본으로 늘려 그린다). */
    fun fit(view: TextureView) {
        val vw = view.width.toFloat()
        val vh = view.height.toFloat()
        if (vw <= 0f || vh <= 0f || videoWidth <= 0 || videoHeight <= 0) return
        val scale = maxOf(vw / videoWidth, vh / videoHeight)
        val matrix = Matrix().apply { setScale(videoWidth * scale / vw, videoHeight * scale / vh, vw / 2, vh / 2) }
        view.setTransform(matrix)
    }

    fun pause() {
        paused = true
        runCatching { player?.takeIf { prepared && it.isPlaying }?.pause() }
    }

    fun resume() {
        paused = false
        runCatching { player?.takeIf { prepared }?.start() }
    }

    fun release() {
        player?.let { runCatching { it.release() } }
        player = null
        prepared = false
        surface?.release()
        surface = null
    }
}
