package com.example.engine

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun ZombieGameSurface(
    simulation: GameSimulation,
    aimSensitivity: Float,
    invertY: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(simulation) { ZombieGlRenderer(simulation) }
    val glView = remember(simulation) {
        object : GLSurfaceView(context) {
            private var lastX = 0f
            private var lastY = 0f
            private var activePointerId = MotionEvent.INVALID_POINTER_ID

            init {
                setEGLContextClientVersion(3)
                setRenderer(renderer)
                renderMode = RENDERMODE_CONTINUOUSLY
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activePointerId = event.getPointerId(0)
                        lastX = event.x
                        lastY = event.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val idx = event.findPointerIndex(activePointerId)
                        if (idx >= 0) {
                            val nx = event.getX(idx)
                            val ny = event.getY(idx)
                            val dx = (nx - lastX) * 0.22f * aimSensitivity
                            val dy = (ny - lastY) * 0.18f * aimSensitivity * (if (invertY) 1f else -1f)
                            simulation.addLookDelta(dx, dy)
                            lastX = nx
                            lastY = ny
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
