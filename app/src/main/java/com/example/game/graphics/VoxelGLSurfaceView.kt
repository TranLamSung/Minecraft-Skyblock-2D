package com.example.game.graphics

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Custom GLSurfaceView exposing smooth multi-touch look dragging on the screen
 * and keyboard support (WASD, Space, Shift) for emulator/desktop testing.
 */
class VoxelGLSurfaceView(
    context: Context,
    bridge: VoxelRenderBridge,
    private val onLookDelta: (dx: Float, dy: Float) -> Unit,
    private val onKeyInput: (keyCode: Int, isDown: Boolean) -> Unit,
) : GLSurfaceView(context) {

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(VoxelGLRenderer(bridge))
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) {
                    activePointerId = event.getPointerId(idx)
                    lastTouchX = event.getX(idx)
                    lastTouchY = event.getY(idx)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        val x = event.getX(idx)
                        val y = event.getY(idx)
                        val dx = x - lastTouchX
                        val dy = y - lastTouchY
                        if (abs(dx) < 220f && abs(dy) < 220f) {
                            onLookDelta(dx, dy)
                        }
                        lastTouchX = x
                        lastTouchY = y
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                if (event.getPointerId(idx) == activePointerId) {
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        onKeyInput(keyCode, true)
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        onKeyInput(keyCode, false)
        return super.onKeyUp(keyCode, event)
    }
}
