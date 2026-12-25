package com.example.game.graphics

import com.example.game.data.BlockType
import com.example.game.world.SkyblockWorld
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Builds face-culled voxel vertex buffers (position xyz, uv, shade, glow).
 * Stride = 7 floats per vertex (28 bytes).
 */
class VoxelMeshData(
    val opaqueBuffer: FloatBuffer,
    val opaqueVertexCount: Int,
    val transparentBuffer: FloatBuffer,
    val transparentVertexCount: Int,
)

object VoxelMeshBuilder {
    const val FLOATS_PER_VERTEX = 7 // x, y, z, u, v, shade, glow
    private const val TILE_UV = 1f / PixelTextureAtlas.GRID_COUNT
    private const val UV_INSET = 0.002f

    fun build(world: SkyblockWorld): VoxelMeshData {
        val opaque = FloatArrayList(4096)
        val trans = FloatArrayList(2048)

        val entries = world.blocks.entries.toList()
        for ((key, id) in entries) {
            val type = BlockType.fromId(id)
            if (type == BlockType.AIR) continue
            val pos = world.unpack(key)
            val x = pos.x
            val y = pos.y
            val z = pos.z

            if (type.isCrossMesh) {
                emitCrossMesh(trans, x, y, z, type.tileSide, type.lightGlow)
                continue
            }

            val target = if (type.isOpaque) opaque else trans
            val yMin = y.toFloat()
            val yMax = when {
                type.isSlab -> y + 0.5f
                type.isLiquid -> y + 0.88f
                else -> y + 1.0f
            }
            val xMin = if (type == BlockType.CACTUS) x + 0.0625f else x.toFloat()
            val xMax = if (type == BlockType.CACTUS) x + 0.9375f else x + 1.0f
            val zMin = if (type == BlockType.CACTUS) z + 0.0625f else z.toFloat()
            val zMax = if (type == BlockType.CACTUS) z + 0.9375f else z + 1.0f
            val frontTile = if (type.tileFront >= 0) type.tileFront else type.tileSide
            val glow = type.lightGlow

            // +Y Top
            if (shouldRenderFace(world, type, x, y + 1, z, isTopFace = true)) {
                val ao0 = cornerAO(world, x, y + 1, z, -1, 0, -1, type)
                val ao1 = cornerAO(world, x, y + 1, z, -1, 0, 1, type)
                val ao2 = cornerAO(world, x, y + 1, z, 1, 0, 1, type)
                val ao3 = cornerAO(world, x, y + 1, z, 1, 0, -1, type)
                emitQuad(
                    target, type.tileTop, 1.0f, glow,
                    xMin, yMax, zMin, ao0,
                    xMin, yMax, zMax, ao1,
                    xMax, yMax, zMax, ao2,
                    xMax, yMax, zMin, ao3,
                )
            }
            // -Y Bottom
            if (shouldRenderFace(world, type, x, y - 1, z)) {
                emitQuad(
                    target, type.tileBottom, 0.55f, glow,
                    xMin, yMin, zMax, 1f,
                    xMin, yMin, zMin, 1f,
                    xMax, yMin, zMin, 1f,
                    xMax, yMin, zMax, 1f,
                )
            }
            // +Z Front (South)
            if (shouldRenderFace(world, type, x, y, z + 1)) {
                emitQuad(
                    target, frontTile, 0.86f, glow,
                    xMin, yMax, zMax, 1f,
                    xMin, yMin, zMax, 0.90f,
                    xMax, yMin, zMax, 0.90f,
                    xMax, yMax, zMax, 1f,
                )
            }
            // -Z Back (North)
            if (shouldRenderFace(world, type, x, y, z - 1)) {
                emitQuad(
                    target, type.tileSide, 0.80f, glow,
                    xMax, yMax, zMin, 1f,
                    xMax, yMin, zMin, 0.90f,
                    xMin, yMin, zMin, 0.90f,
                    xMin, yMax, zMin, 1f,
                )
            }
            // +X Right (East)
            if (shouldRenderFace(world, type, x + 1, y, z)) {
                emitQuad(
                    target, type.tileSide, 0.76f, glow,
                    xMax, yMax, zMax, 1f,
                    xMax, yMin, zMax, 0.90f,
                    xMax, yMin, zMin, 0.90f,
                    xMax, yMax, zMin, 1f,
                )
            }
            // -X Left (West)
            if (shouldRenderFace(world, type, x - 1, y, z)) {
                emitQuad(
                    target, type.tileSide, 0.72f, glow,
                    xMin, yMax, zMin, 1f,
                    xMin, yMin, zMin, 0.90f,
                    xMin, yMin, zMax, 0.90f,
                    xMin, yMax, zMax, 1f,
                )
            }
        }

        return VoxelMeshData(
            opaqueBuffer = opaque.toFloatBuffer(),
            opaqueVertexCount = opaque.size / FLOATS_PER_VERTEX,
            transparentBuffer = trans.toFloatBuffer(),
            transparentVertexCount = trans.size / FLOATS_PER_VERTEX,
        )
    }

    private fun shouldRenderFace(
        world: SkyblockWorld,
        self: BlockType,
        nx: Int, ny: Int, nz: Int,
        isTopFace: Boolean = false,
    ): Boolean {
        if (self.isSlab && isTopFace) return true
        if (self == BlockType.CACTUS) return true
        val neighbor = world.getBlock(nx, ny, nz)
        if (neighbor == BlockType.AIR) return true
        if (neighbor.isCrossMesh) return true
        if (self.isLiquid && neighbor == self) return false
        if (self == BlockType.ICE && neighbor == BlockType.ICE) return false
        if (self == BlockType.OAK_LEAVES && neighbor == BlockType.OAK_LEAVES) return true
        return !neighbor.isOpaque
    }

    private fun cornerAO(
        world: SkyblockWorld,
        x: Int, y: Int, z: Int,
        dx: Int, dy: Int, dz: Int,
        self: BlockType,
    ): Float {
        if (self.isLiquid || self.lightGlow > 0f) return 1f
        val side1 = if (world.getBlock(x + dx, y + dy, z).isOpaque) 1 else 0
        val side2 = if (world.getBlock(x, y + dy, z + dz).isOpaque) 1 else 0
        val corner = if (world.getBlock(x + dx, y + dy, z + dz).isOpaque) 1 else 0
        val occ = if (side1 == 1 && side2 == 1) 3 else side1 + side2 + corner
        return when (occ) {
            0 -> 1.0f
            1 -> 0.86f
            2 -> 0.72f
            else -> 0.60f
        }
    }

    private fun emitQuad(
        out: FloatArrayList,
        tileIdx: Int,
        faceShade: Float,
        glow: Float,
        x0: Float, y0: Float, z0: Float, ao0: Float,
        x1: Float, y1: Float, z1: Float, ao1: Float,
        x2: Float, y2: Float, z2: Float, ao2: Float,
        x3: Float, y3: Float, z3: Float, ao3: Float,
    ) {
        val col = tileIdx % PixelTextureAtlas.GRID_COUNT
        val row = tileIdx / PixelTextureAtlas.GRID_COUNT
        val u0 = col * TILE_UV + UV_INSET
        val v0 = row * TILE_UV + UV_INSET
        val u1 = (col + 1) * TILE_UV - UV_INSET
        val v1 = (row + 1) * TILE_UV - UV_INSET

        // Triangle 1: 0-1-2
        out.addVertex(x0, y0, z0, u0, v0, faceShade * ao0, glow)
        out.addVertex(x1, y1, z1, u0, v1, faceShade * ao1, glow)
        out.addVertex(x2, y2, z2, u1, v1, faceShade * ao2, glow)
        // Triangle 2: 0-2-3
        out.addVertex(x0, y0, z0, u0, v0, faceShade * ao0, glow)
        out.addVertex(x2, y2, z2, u1, v1, faceShade * ao2, glow)
        out.addVertex(x3, y3, z3, u1, v0, faceShade * ao3, glow)
    }

    private fun emitCrossMesh(
        out: FloatArrayList,
        x: Int, y: Int, z: Int,
        tileIdx: Int,
        glow: Float,
    ) {
        val col = tileIdx % PixelTextureAtlas.GRID_COUNT
        val row = tileIdx / PixelTextureAtlas.GRID_COUNT
        val u0 = col * TILE_UV + UV_INSET
        val v0 = row * TILE_UV + UV_INSET
        val u1 = (col + 1) * TILE_UV - UV_INSET
        val v1 = (row + 1) * TILE_UV - UV_INSET

        val pad = 0.12f
        val x0 = x + pad; val x1 = x + 1f - pad
        val z0 = z + pad; val z1 = z + 1f - pad
        val y0 = y.toFloat(); val y1 = y + 0.92f
        val s = 0.95f

        // Plane 1
        out.addVertex(x0, y1, z0, u0, v0, s, glow)
        out.addVertex(x0, y0, z0, u0, v1, s, glow)
        out.addVertex(x1, y0, z1, u1, v1, s, glow)
        out.addVertex(x0, y1, z0, u0, v0, s, glow)
        out.addVertex(x1, y0, z1, u1, v1, s, glow)
        out.addVertex(x1, y1, z1, u1, v0, s, glow)

        // Plane 2
        out.addVertex(x0, y1, z1, u0, v0, s, glow)
        out.addVertex(x0, y0, z1, u0, v1, s, glow)
        out.addVertex(x1, y0, z0, u1, v1, s, glow)
        out.addVertex(x0, y1, z1, u0, v0, s, glow)
        out.addVertex(x1, y0, z0, u1, v1, s, glow)
        out.addVertex(x1, y1, z0, u1, v0, s, glow)
    }

    private class FloatArrayList(initialCapacity: Int) {
        private var data = FloatArray(initialCapacity)
        var size = 0
            private set

        private fun ensure(extra: Int) {
            if (size + extra > data.size) {
                var newCap = data.size * 2
                while (newCap < size + extra) newCap *= 2
                data = data.copyOf(newCap)
            }
        }

        fun addVertex(x: Float, y: Float, z: Float, u: Float, v: Float, shade: Float, glow: Float) {
            ensure(7)
            val s = size
            data[s] = x
            data[s + 1] = y
            data[s + 2] = z
            data[s + 3] = u
            data[s + 4] = v
            data[s + 5] = shade
            data[s + 6] = glow
            size = s + 7
        }

        fun toFloatBuffer(): FloatBuffer {
            val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
            val fb = bb.asFloatBuffer()
            fb.put(data, 0, size)
            fb.position(0)
            return fb
        }
    }
}
