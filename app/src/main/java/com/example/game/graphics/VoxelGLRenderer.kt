package com.example.game.graphics

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.game.world.BlockPos
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class BreakParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    var life: Float,
    val size: Float = 0.09f,
)

/**
 * Callback provider driven by the game engine on each GL frame.
 */
interface VoxelRenderBridge {
    fun onFrameStep(dt: Float)
    fun isTitleMode(): Boolean
    fun getCameraState(): CameraState
    fun getDayTime(): Float // 0..1 (0.0 dawn, 0.25 noon, 0.5 dusk, 0.75 midnight)
    fun getCurrentMeshVersion(): Int
    fun buildLatestMesh(): VoxelMeshData
    fun getTargetBlock(): BlockPos?
    fun getMiningProgress(): Float
    fun drainNewParticles(out: MutableList<BreakParticle>)
}

data class CameraState(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val pitchDeg: Float,
    val isCrouching: Boolean,
)

/**
 * High-performance OpenGL ES 2.0 voxel renderer with:
 * - Nearest-neighbor 16x16 pixel-art texture atlas
 * - Face-culled opaque & translucent passes
 * - Day/Night sky cycle, fog, Sun & Moon cubes, drifting voxel clouds
 * - Block highlight wireframe, 10-stage mining crack overlay, 3D break particles
 */
class VoxelGLRenderer(private val bridge: VoxelRenderBridge) : GLSurfaceView.Renderer {

    private var texturedProgram = 0
    private var colorProgram = 0
    private var atlasTextureId = 0

    // Textured shader handles
    private var tPos = 0
    private var tUv = 0
    private var tShade = 0
    private var tGlow = 0
    private var tMvp = 0
    private var tTex = 0
    private var tAmbient = 0
    private var tFogColor = 0
    private var tAlphaCut = 0
    private var tAlphaMul = 0

    // Color shader handles
    private var cPos = 0
    private var cMvp = 0
    private var cColor = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var meshData: VoxelMeshData? = null
    private var uploadedMeshVersion = -1
    private var lastFrameNanos = 0L
    private var titleOrbitAngle = 0.6f
    private var cloudOffset = 0f

    private val particles = mutableListOf<BreakParticle>()
    private val unitCubeBuffer: FloatBuffer by lazy { createUnitCubeBuffer() }
    private val wireframeBuffer: FloatBuffer by lazy { createWireframeCubeBuffer() }
    private val crackBuffer = ByteBuffer.allocateDirect(6 * 6 * 7 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val cloudPositions = List(14) { i ->
        Triple(
            ((i * 19) % 56) - 22f,
            13.5f + (i % 3) * 1.4f,
            ((i * 29) % 52) - 24f,
        )
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        texturedProgram = createProgram(TEXTURED_VERT, TEXTURED_FRAG)
        tPos = GLES20.glGetAttribLocation(texturedProgram, "aPos")
        tUv = GLES20.glGetAttribLocation(texturedProgram, "aUv")
        tShade = GLES20.glGetAttribLocation(texturedProgram, "aShade")
        tGlow = GLES20.glGetAttribLocation(texturedProgram, "aGlow")
        tMvp = GLES20.glGetUniformLocation(texturedProgram, "uMvp")
        tTex = GLES20.glGetUniformLocation(texturedProgram, "uTex")
        tAmbient = GLES20.glGetUniformLocation(texturedProgram, "uAmbient")
        tFogColor = GLES20.glGetUniformLocation(texturedProgram, "uFogColor")
        tAlphaCut = GLES20.glGetUniformLocation(texturedProgram, "uAlphaCut")
        tAlphaMul = GLES20.glGetUniformLocation(texturedProgram, "uAlphaMul")

        colorProgram = createProgram(COLOR_VERT, COLOR_FRAG)
        cPos = GLES20.glGetAttribLocation(colorProgram, "aPos")
        cMvp = GLES20.glGetUniformLocation(colorProgram, "uMvp")
        cColor = GLES20.glGetUniformLocation(colorProgram, "uColor")

        atlasTextureId = uploadAtlasTexture()
        uploadedMeshVersion = -1
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.1f, 160f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        bridge.onFrameStep(dt)
        cloudOffset = (cloudOffset + dt * 0.65f) % 64f

        // Rebuild mesh if world changed
        val currentVersion = bridge.getCurrentMeshVersion()
        if (currentVersion != uploadedMeshVersion) {
            meshData = bridge.buildLatestMesh()
            uploadedMeshVersion = currentVersion
        }

        // Day/Night atmosphere calculation
        val dayTime = bridge.getDayTime()
        val sky = computeSkyColors(dayTime)
        GLES20.glClearColor(sky.r, sky.g, sky.b, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Setup camera matrix
        if (bridge.isTitleMode()) {
            titleOrbitAngle += dt * 0.22f
            val targetX = 1.0f
            val targetY = 1.2f
            val targetZ = 0.8f
            val radius = 11.5f
            val camX = targetX + cos(titleOrbitAngle) * radius
            val camZ = targetZ + sin(titleOrbitAngle) * radius
            val camY = 5.4f + sin(titleOrbitAngle * 0.7f) * 0.7f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, targetX, targetY, targetZ, 0f, 1f, 0f)
        } else {
            val cam = bridge.getCameraState()
            val yawRad = Math.toRadians(cam.yawDeg.toDouble())
            val pitchRad = Math.toRadians(cam.pitchDeg.toDouble())
            val lookX = (cos(pitchRad) * sin(yawRad)).toFloat()
            val lookY = sin(pitchRad).toFloat()
            val lookZ = (-cos(pitchRad) * cos(yawRad)).toFloat()
            Matrix.setLookAtM(
                viewMatrix, 0,
                cam.x, cam.y, cam.z,
                cam.x + lookX, cam.y + lookY, cam.z + lookZ,
                0f, 1f, 0f,
            )
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw Sun, Moon, Stars & Clouds
        drawCelestials(dayTime, sky)

        // Draw voxel world
        val mesh = meshData
        if (mesh != null) {
            GLES20.glUseProgram(texturedProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTextureId)
            GLES20.glUniform1i(tTex, 0)
            GLES20.glUniformMatrix4fv(tMvp, 1, false, vpMatrix, 0)
            GLES20.glUniform1f(tAmbient, sky.ambient)
            GLES20.glUniform3f(tFogColor, sky.r, sky.g, sky.b)

            // Opaque pass
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glCullFace(GLES20.GL_BACK)
            GLES20.glUniform1f(tAlphaCut, 0.0f)
            GLES20.glUniform1f(tAlphaMul, 1.0f)
            drawTexturedBuffer(mesh.opaqueBuffer, mesh.opaqueVertexCount)

            // Translucent / cutout pass (leaves, water, lava, ice, cross meshes)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glUniform1f(tAlphaCut, 0.15f)
            GLES20.glUniform1f(tAlphaMul, 1.0f)
            drawTexturedBuffer(mesh.transparentBuffer, mesh.transparentVertexCount)
        }

        // Draw block highlight wireframe & mining cracks (in gameplay mode)
        if (!bridge.isTitleMode()) {
            val target = bridge.getTargetBlock()
            if (target != null) {
                drawHighlightWireframe(target)
                val progress = bridge.getMiningProgress()
                if (progress > 0.02f) {
                    val stage = (progress * 9.99f).toInt().coerceIn(0, 9)
                    drawCrackOverlay(target, stage)
                }
            }
        }

        // Update & draw 3D break particles
        bridge.drainNewParticles(particles)
        updateAndDrawParticles(dt)
    }

    private fun drawCelestials(dayTime: Float, sky: SkyColorInfo) {
        GLES20.glUseProgram(colorProgram)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(false)

        val angle = (dayTime * 2.0 * PI).toFloat()
        val sunX = cos(angle) * 58f
        val sunY = sin(angle) * 58f
        val sunZ = -18f

        // Sun
        drawSolidCube(sunX, sunY, sunZ, 6.2f, 1.0f, 0.94f, 0.56f, 1.0f)
        // Moon (opposite)
        drawSolidCube(-sunX, -sunY, -sunZ, 5.0f, 0.88f, 0.92f, 1.0f, 0.95f)

        // Subtle stars during dusk/night
        if (sky.ambient < 0.65f) {
            val starAlpha = ((0.65f - sky.ambient) / 0.38f).coerceIn(0f, 0.9f)
            val rng = Random(77)
            for (i in 0 until 24) {
                val sx = (rng.nextFloat() - 0.5f) * 95f
                val sy = 14f + rng.nextFloat() * 44f
                val sz = (rng.nextFloat() - 0.5f) * 95f
                drawSolidCube(sx, sy, sz, 0.55f, 1f, 1f, 0.95f, starAlpha)
            }
        }

        // Drifting voxel clouds
        val cloudShade = (0.48f + sky.ambient * 0.52f).coerceIn(0.35f, 1f)
        for ((cx, cy, cz) in cloudPositions) {
            var x = cx + cloudOffset
            if (x > 34f) x -= 64f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, cy, cz)
            Matrix.scaleM(modelMatrix, 0, 5.2f, 0.85f, 3.2f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(cColor, cloudShade, cloudShade, (cloudShade + 0.03f).coerceAtMost(1f), 0.78f)
            unitCubeBuffer.position(0)
            GLES20.glEnableVertexAttribArray(cPos)
            GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 0, unitCubeBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }

        GLES20.glDepthMask(true)
    }

    private fun drawSolidCube(x: Float, y: Float, z: Float, scale: Float, r: Float, g: Float, b: Float, a: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(cColor, r, g, b, a)
        unitCubeBuffer.position(0)
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 0, unitCubeBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawHighlightWireframe(pos: BlockPos) {
        GLES20.glUseProgram(colorProgram)
        GLES20.glLineWidth(3.5f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x + 0.5f, pos.y + 0.5f, pos.z + 0.5f)
        Matrix.scaleM(modelMatrix, 0, 1.012f, 1.012f, 1.012f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(cColor, 0.08f, 0.08f, 0.1f, 0.88f)
        wireframeBuffer.position(0)
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 0, wireframeBuffer)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 24)
    }

    private fun drawCrackOverlay(pos: BlockPos, stage: Int) {
        val tile = PixelTextureAtlas.CRACK_TILE_BASE + stage
        val col = tile % PixelTextureAtlas.GRID_COUNT
        val row = tile / PixelTextureAtlas.GRID_COUNT
        val step = 1f / PixelTextureAtlas.GRID_COUNT
        val u0 = col * step + 0.002f
        val v0 = row * step + 0.002f
        val u1 = (col + 1) * step - 0.002f
        val v1 = (row + 1) * step - 0.002f
        val e = 0.006f
        val x0 = pos.x - e; val x1 = pos.x + 1f + e
        val y0 = pos.y - e; val y1 = pos.y + 1f + e
        val z0 = pos.z - e; val z1 = pos.z + 1f + e

        crackBuffer.position(0)
        fun q(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
        ) {
            crackBuffer.put(ax).put(ay).put(az).put(u0).put(v0).put(1f).put(0f)
            crackBuffer.put(bx).put(by).put(bz).put(u0).put(v1).put(1f).put(0f)
            crackBuffer.put(cx).put(cy).put(cz).put(u1).put(v1).put(1f).put(0f)
            crackBuffer.put(ax).put(ay).put(az).put(u0).put(v0).put(1f).put(0f)
            crackBuffer.put(cx).put(cy).put(cz).put(u1).put(v1).put(1f).put(0f)
            crackBuffer.put(dx).put(dy).put(dz).put(u1).put(v0).put(1f).put(0f)
        }
        q(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0)
        q(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1)
        q(x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1)
        q(x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0)
        q(x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0)
        q(x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1)
        crackBuffer.position(0)

        GLES20.glUseProgram(texturedProgram)
        GLES20.glUniformMatrix4fv(tMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(tAmbient, 1.0f)
        GLES20.glUniform1f(tAlphaCut, 0.1f)
        GLES20.glUniform1f(tAlphaMul, 0.92f)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        drawTexturedBuffer(crackBuffer, 36)
    }

    private fun updateAndDrawParticles(dt: Float) {
        if (particles.isEmpty()) return
        GLES20.glUseProgram(colorProgram)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            p.vy -= 14f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            val alpha = (p.life * 2f).coerceIn(0f, 1f)
            drawSolidCube(p.x, p.y, p.z, p.size, p.r, p.g, p.b, alpha)
        }
    }

    private fun drawTexturedBuffer(buffer: FloatBuffer, vertexCount: Int) {
        if (vertexCount <= 0) return
        val stride = VoxelMeshBuilder.FLOATS_PER_VERTEX * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(tPos)
        GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(tUv)
        GLES20.glVertexAttribPointer(tUv, 2, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(5)
        GLES20.glEnableVertexAttribArray(tShade)
        GLES20.glVertexAttribPointer(tShade, 1, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(tGlow)
        GLES20.glVertexAttribPointer(tGlow, 1, GLES20.GL_FLOAT, false, stride, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private data class SkyColorInfo(val r: Float, val g: Float, val b: Float, val ambient: Float)

    private fun computeSkyColors(dayTime: Float): SkyColorInfo {
        val elev = sin(dayTime * 2.0 * PI).toFloat() // -1 midnight .. +1 noon
        val dayFactor = ((elev + 0.18f) / 0.65f).coerceIn(0f, 1f)
        val sunsetFactor = (1f - kotlin.math.abs(elev) * 3.2f).coerceIn(0f, 1f)

        val nightR = 0.05f; val nightG = 0.08f; val nightB = 0.18f
        val dayR = 0.44f; val dayG = 0.72f; val dayB = 0.96f
        val duskR = 0.92f; val duskG = 0.48f; val duskB = 0.30f

        var r = nightR + (dayR - nightR) * dayFactor
        var g = nightG + (dayG - nightG) * dayFactor
        var b = nightB + (dayB - nightB) * dayFactor

        r = r + (duskR - r) * sunsetFactor * 0.55f
        g = g + (duskG - g) * sunsetFactor * 0.45f
        b = b + (duskB - b) * sunsetFactor * 0.4f

        val ambient = 0.30f + dayFactor * 0.70f
        return SkyColorInfo(r, g, b, ambient)
    }

    private fun uploadAtlasTexture(): Int {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, PixelTextureAtlas.getAtlasBitmap(), 0)
        return texIds[0]
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun createUnitCubeBuffer(): FloatBuffer {
        val verts = floatArrayOf(
            // Front
            -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f,
            -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
            // Back
            0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f,
            0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f,
            // Left
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f,
            // Right
            0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f,
            0.5f, -0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f,
            // Top
            -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f,
            -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f,
            // Bottom
            -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f,
            -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f,
        )
        return ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }

    private fun createWireframeCubeBuffer(): FloatBuffer {
        val h = 0.5f
        val lines = floatArrayOf(
            // Bottom ring
            -h, -h, -h, h, -h, -h,
            h, -h, -h, h, -h, h,
            h, -h, h, -h, -h, h,
            -h, -h, h, -h, -h, -h,
            // Top ring
            -h, h, -h, h, h, -h,
            h, h, -h, h, h, h,
            h, h, h, -h, h, h,
            -h, h, h, -h, h, -h,
            // Vertical edges
            -h, -h, -h, -h, h, -h,
            h, -h, -h, h, h, -h,
            h, -h, h, h, h, h,
            -h, -h, h, -h, h, h,
        )
        return ByteBuffer.allocateDirect(lines.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(lines); position(0)
        }
    }

    companion object {
        fun spawnParticlesForBlock(x: Int, y: Int, z: Int, colorInt: Int, count: Int = 10): List<BreakParticle> {
            val r = Color.red(colorInt) / 255f
            val g = Color.green(colorInt) / 255f
            val b = Color.blue(colorInt) / 255f
            val rng = Random.Default
            return List(count) {
                BreakParticle(
                    x = x + 0.2f + rng.nextFloat() * 0.6f,
                    y = y + 0.2f + rng.nextFloat() * 0.6f,
                    z = z + 0.2f + rng.nextFloat() * 0.6f,
                    vx = (rng.nextFloat() - 0.5f) * 3.8f,
                    vy = 1.6f + rng.nextFloat() * 2.8f,
                    vz = (rng.nextFloat() - 0.5f) * 3.8f,
                    r = r, g = g, b = b,
                    life = 0.35f + rng.nextFloat() * 0.35f,
                )
            }
        }

        private const val TEXTURED_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute float aShade;
            attribute float aGlow;
            varying vec2 vUv;
            varying float vShade;
            varying float vGlow;
            varying float vDepth;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vUv = aUv;
                vShade = aShade;
                vGlow = aGlow;
                vDepth = gl_Position.z;
            }
        """

        private const val TEXTURED_FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uAmbient;
            uniform vec3 uFogColor;
            uniform float uAlphaCut;
            uniform float uAlphaMul;
            varying vec2 vUv;
            varying float vShade;
            varying float vGlow;
            varying float vDepth;
            void main() {
                vec4 tex = texture2D(uTex, vUv);
                if (tex.a < uAlphaCut) discard;
                float light = max(uAmbient, vGlow) * vShade;
                vec3 lit = tex.rgb * light;
                float fogFactor = clamp((vDepth - 36.0) / 52.0, 0.0, 0.85);
                vec3 finalColor = mix(lit, uFogColor, fogFactor);
                gl_FragColor = vec4(finalColor, tex.a * uAlphaMul);
            }
        """

        private const val COLOR_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val COLOR_FRAG = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """
    }
}
