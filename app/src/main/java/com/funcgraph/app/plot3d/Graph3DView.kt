package com.funcgraph.app.plot3d

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.funcgraph.app.R

data class Camera3D(val pitch: Float = 28f, val yaw: Float = -32f, val zoom: Float = 1f)

@Composable
fun Graph3DView(
    mesh: Mesh3D, dark: Boolean, camera: Camera3D, autoRotate: Boolean, onCamera: (Camera3D) -> Unit,
    modifier: Modifier = Modifier
) {
    val owner = LocalLifecycleOwner.current
    var view by remember { mutableStateOf<GraphGLView?>(null) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(owner, view) {
        val gl = view
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) { gl?.activate() }
            override fun onPause(owner: LifecycleOwner) { gl?.deactivate() }
        }
        if (gl != null) {
            owner.lifecycle.addObserver(observer)
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) gl.activate() else gl.deactivate()
        }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            gl?.deactivate()
        }
    }
    Box(modifier) {
        AndroidView(
            factory = { context ->
                GraphGLView(context) { failed = it }.also { view = it }
            },
            modifier = Modifier.fillMaxSize(),
            onReset = null,
            onRelease = { it.deactivate() },
            update = { it.update(mesh, dark, camera, autoRotate, onCamera) }
        )
        if (failed) Text(
            stringResource(R.string.gl_error), Modifier.align(Alignment.Center).padding(16.dp),
            color = MaterialTheme.colorScheme.error
        )
    }
}

private class GraphGLView(context: Context, error: (Boolean) -> Unit) : GLSurfaceView(context) {
    private val surface = SurfaceRenderer { failed -> post { error(failed) } }
    private var active = true
    private var camera = Camera3D()
    private var mesh: Mesh3D? = null
    private var dark = false
    private var auto = false
    private var fingers = 0
    private var notifyCamera: (Camera3D) -> Unit = {}
    private val spin = object : Runnable {
        override fun run() {
            if (!active || !auto) return
            if (fingers == 0) change(camera.copy(yaw = (camera.yaw + 0.46f) % 360f))
            postOnAnimation(this)
        }
    }
    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor
            if (factor.isFinite() && factor > 0f) change(camera.copy(zoom = (camera.zoom * factor).coerceIn(0.35f, 4.5f)))
            return true
        }
    }).apply { isQuickScaleEnabled = false }
    private val gesture = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(event: MotionEvent) = true
        override fun onScroll(first: MotionEvent?, current: MotionEvent, dx: Float, dy: Float): Boolean {
            if (fingers == 1 && !pinch.isInProgress) {
                change(camera.copy(pitch = (camera.pitch - 0.42f * dy) % 360f, yaw = (camera.yaw - 0.42f * dx) % 360f))
            }
            return true
        }

        override fun onDoubleTap(event: MotionEvent): Boolean {
            change(Camera3D())
            return true
        }
    }).apply { setIsLongpressEnabled(false) }

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 0, 16, 0)
        setPreserveEGLContextOnPause(false)
        setRenderer(surface)
        renderMode = RENDERMODE_WHEN_DIRTY
        isClickable = true
    }

    fun update(mesh: Mesh3D, dark: Boolean, camera: Camera3D, rotate: Boolean, onCamera: (Camera3D) -> Unit) {
        notifyCamera = onCamera
        if (this.mesh !== mesh || this.dark != dark) {
            this.mesh = mesh
            this.dark = dark
            queueEvent { surface.update(mesh, dark) }
            if (active) requestRender()
        }
        if (this.camera != camera) change(camera, notify = false)
        if (auto != rotate) {
            auto = rotate
            removeCallbacks(spin)
            if (active && auto) postOnAnimation(spin)
        }
    }

    fun activate() {
        if (active) return
        active = true
        onResume()
        requestRender()
        if (auto) postOnAnimation(spin)
    }

    fun deactivate() {
        if (!active) return
        active = false
        fingers = 0
        removeCallbacks(spin)
        queueEvent { surface.release() }
        onPause()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        fingers = event.pointerCount
        pinch.onTouchEvent(event)
        gesture.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            fingers = 0
            parent?.requestDisallowInterceptTouchEvent(false)
            if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun change(value: Camera3D, notify: Boolean = true) {
        if (camera == value) return
        camera = value
        queueEvent {
            surface.pitch = value.pitch
            surface.yaw = value.yaw
            surface.zoom = value.zoom
        }
        if (active) requestRender()
        if (notify) notifyCamera(value)
    }
}
