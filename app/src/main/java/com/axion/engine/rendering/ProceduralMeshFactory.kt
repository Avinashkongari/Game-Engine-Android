package com.axion.engine.rendering

import com.axion.engine.core.Mat4Math
import com.axion.engine.core.Vec3
import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.RenderableManager
import com.google.android.filament.VertexBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SharedMesh(
    val vertexBuffer: VertexBuffer,
    val indexBuffer: IndexBuffer,
    val boundingBox: Box,
    val primitiveType: RenderableManager.PrimitiveType
) {
    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vertexBuffer)
        engine.destroyIndexBuffer(indexBuffer)
    }
}

/**
 * Generates shared procedural GPU meshes once per engine instance so multiple scene objects
 * reuse identical VertexBuffer & IndexBuffer allocations (low RAM footprint on 6GB devices).
 */
object ProceduralMeshFactory {

    private const val LIT_STRIDE = (3 + 4) * Float.SIZE_BYTES // POSITION (3f) + TANGENTS quat (4f)
    private const val LINE_STRIDE = (3 + 4) * Float.SIZE_BYTES // POSITION (3f) + COLOR (4f)

    fun createCubeMesh(engine: Engine): SharedMesh {
        val positions = ArrayList<Vec3>(24)
        val normals = ArrayList<Vec3>(24)
        val indices = ArrayList<Short>(36)

        fun addFace(n: Vec3, v0: Vec3, v1: Vec3, v2: Vec3, v3: Vec3) {
            val base = positions.size.toShort()
            positions.add(v0); positions.add(v1); positions.add(v2); positions.add(v3)
            repeat(4) { normals.add(n) }
            indices.add(base); indices.add((base + 1).toShort()); indices.add((base + 2).toShort())
            indices.add(base); indices.add((base + 2).toShort()); indices.add((base + 3).toShort())
        }

        val h = 0.5f
        // Front (+Z)
        addFace(Vec3(0f, 0f, 1f), Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h))
        // Back (-Z)
        addFace(Vec3(0f, 0f, -1f), Vec3(h, -h, -h), Vec3(-h, -h, -h), Vec3(-h, h, -h), Vec3(h, h, -h))
        // Right (+X)
        addFace(Vec3(1f, 0f, 0f), Vec3(h, -h, h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(h, h, h))
        // Left (-X)
        addFace(Vec3(-1f, 0f, 0f), Vec3(-h, -h, -h), Vec3(-h, -h, h), Vec3(-h, h, h), Vec3(-h, h, -h))
        // Top (+Y)
        addFace(Vec3(0f, 1f, 0f), Vec3(-h, h, h), Vec3(h, h, h), Vec3(h, h, -h), Vec3(-h, h, -h))
        // Bottom (-Y)
        addFace(Vec3(0f, -1f, 0f), Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, -h, h), Vec3(-h, -h, h))

        return buildLitTriangleMesh(
            engine = engine,
            positions = positions,
            normals = normals,
            indices = indices,
            boundingBox = Box(0f, 0f, 0f, h, h, h)
        )
    }

    fun createSphereMesh(engine: Engine, rings: Int = 20, sectors: Int = 28): SharedMesh {
        val radius = 0.5f
        val positions = ArrayList<Vec3>((rings + 1) * (sectors + 1))
        val normals = ArrayList<Vec3>((rings + 1) * (sectors + 1))
        val indices = ArrayList<Short>(rings * sectors * 6)

        for (r in 0..rings) {
            val phi = (PI * r / rings).toFloat()
            val y = cos(phi)
            val sinPhi = sin(phi)
            for (s in 0..sectors) {
                val theta = (2.0 * PI * s / sectors).toFloat()
                val x = sinPhi * cos(theta)
                val z = sinPhi * sin(theta)
                val normal = Vec3(x, y, z).normalized()
                positions.add(normal * radius)
                normals.add(normal)
            }
        }

        val stride = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val i0 = (r * stride + s).toShort()
                val i1 = ((r + 1) * stride + s).toShort()
                val i2 = ((r + 1) * stride + s + 1).toShort()
                val i3 = (r * stride + s + 1).toShort()

                indices.add(i0); indices.add(i1); indices.add(i2)
                indices.add(i0); indices.add(i2); indices.add(i3)
            }
        }

        return buildLitTriangleMesh(
            engine = engine,
            positions = positions,
            normals = normals,
            indices = indices,
            boundingBox = Box(0f, 0f, 0f, radius, radius, radius)
        )
    }

    fun createPlaneMesh(engine: Engine, halfSize: Float = 2.5f): SharedMesh {
        val positions = listOf(
            Vec3(-halfSize, 0f, halfSize),
            Vec3(halfSize, 0f, halfSize),
            Vec3(halfSize, 0f, -halfSize),
            Vec3(-halfSize, 0f, -halfSize)
        )
        val normals = List(4) { Vec3(0f, 1f, 0f) }
        val indices = listOf<Short>(0, 1, 2, 0, 2, 3)

        return buildLitTriangleMesh(
            engine = engine,
            positions = positions,
            normals = normals,
            indices = indices,
            boundingBox = Box(0f, 0f, 0f, halfSize, 0.05f, halfSize)
        )
    }

    fun createGridLinesMesh(engine: Engine, halfExtent: Int = 12): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()

        fun addLine(a: Vec3, b: Vec3, r: Float, g: Float, bl: Float, alpha: Float = 1f) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(alpha)
            verts.add(b.x); verts.add(b.y); verts.add(b.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(alpha)
            idx.add(base); idx.add((base + 1).toShort())
        }

        val ext = halfExtent.toFloat()
        for (i in -halfExtent..halfExtent) {
            if (i == 0) continue // Origin axes rendered in createAxesLinesMesh
            val isMajor = i % 4 == 0
            val c = if (isMajor) 0.24f else 0.14f
            val f = i.toFloat()
            addLine(Vec3(f, 0f, -ext), Vec3(f, 0f, ext), c, c + 0.02f, c + 0.05f)
            addLine(Vec3(-ext, 0f, f), Vec3(ext, 0f, f), c, c + 0.02f, c + 0.05f)
        }

        return buildColoredLinesMesh(
            engine = engine,
            vertexFloats = verts,
            indices = idx,
            boundingBox = Box(0f, 0f, 0f, ext, 0.1f, ext)
        )
    }

    fun createAxesLinesMesh(engine: Engine, extent: Float = 12f): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()

        fun addLine(a: Vec3, b: Vec3, r: Float, g: Float, bl: Float) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(1f)
            verts.add(b.x); verts.add(b.y); verts.add(b.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(1f)
            idx.add(base); idx.add((base + 1).toShort())
        }

        // X Axis (Red)
        addLine(Vec3(-extent, 0.002f, 0f), Vec3(0f, 0.002f, 0f), 0.48f, 0.14f, 0.16f)
        addLine(Vec3(0f, 0.002f, 0f), Vec3(extent, 0.002f, 0f), 0.94f, 0.27f, 0.27f)
        // Y Axis (Green)
        addLine(Vec3(0f, 0f, 0f), Vec3(0f, 4.5f, 0f), 0.13f, 0.77f, 0.37f)
        // Z Axis (Blue)
        addLine(Vec3(0f, 0.002f, -extent), Vec3(0f, 0.002f, 0f), 0.14f, 0.26f, 0.54f)
        addLine(Vec3(0f, 0.002f, 0f), Vec3(0f, 0.002f, extent), 0.23f, 0.51f, 0.96f)

        return buildColoredLinesMesh(
            engine = engine,
            vertexFloats = verts,
            indices = idx,
            boundingBox = Box(0f, 2f, 0f, extent, 5f, extent)
        )
    }

    fun createSelectionWireframeMesh(engine: Engine): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val h = 0.54f
        val r = 0.22f; val g = 0.74f; val b = 0.97f // Precision cyan #38BDF8

        fun addEdge(a: Vec3, c: Vec3) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(r); verts.add(g); verts.add(b); verts.add(1f)
            verts.add(c.x); verts.add(c.y); verts.add(c.z)
            verts.add(r); verts.add(g); verts.add(b); verts.add(1f)
            idx.add(base); idx.add((base + 1).toShort())
        }

        val c000 = Vec3(-h, -h, -h); val c100 = Vec3(h, -h, -h)
        val c110 = Vec3(h, h, -h);   val c010 = Vec3(-h, h, -h)
        val c001 = Vec3(-h, -h, h);  val c101 = Vec3(h, -h, h)
        val c111 = Vec3(h, h, h);    val c011 = Vec3(-h, h, h)

        addEdge(c000, c100); addEdge(c100, c110); addEdge(c110, c010); addEdge(c010, c000)
        addEdge(c001, c101); addEdge(c101, c111); addEdge(c111, c011); addEdge(c011, c001)
        addEdge(c000, c001); addEdge(c100, c101); addEdge(c110, c111); addEdge(c010, c011)

        return buildColoredLinesMesh(engine, verts, idx, Box(0f, 0f, 0f, h, h, h))
    }

    fun createGizmoAxesMesh(engine: Engine): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val len = 1.35f
        val tip = 0.16f

        fun addLine(a: Vec3, b: Vec3, r: Float, g: Float, bl: Float) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(1f)
            verts.add(b.x); verts.add(b.y); verts.add(b.z)
            verts.add(r); verts.add(g); verts.add(bl); verts.add(1f)
            idx.add(base); idx.add((base + 1).toShort())
        }

        // X Axis + Arrow
        addLine(Vec3.ZERO, Vec3(len, 0f, 0f), 1f, 0.25f, 0.25f)
        addLine(Vec3(len, 0f, 0f), Vec3(len - tip, tip * 0.6f, 0f), 1f, 0.25f, 0.25f)
        addLine(Vec3(len, 0f, 0f), Vec3(len - tip, -tip * 0.6f, 0f), 1f, 0.25f, 0.25f)

        // Y Axis + Arrow
        addLine(Vec3.ZERO, Vec3(0f, len, 0f), 0.18f, 0.9f, 0.42f)
        addLine(Vec3(0f, len, 0f), Vec3(tip * 0.6f, len - tip, 0f), 0.18f, 0.9f, 0.42f)
        addLine(Vec3(0f, len, 0f), Vec3(-tip * 0.6f, len - tip, 0f), 0.18f, 0.9f, 0.42f)

        // Z Axis + Arrow
        addLine(Vec3.ZERO, Vec3(0f, 0f, len), 0.25f, 0.56f, 1f)
        addLine(Vec3(0f, 0f, len), Vec3(0f, tip * 0.6f, len - tip), 0.25f, 0.56f, 1f)
        addLine(Vec3(0f, 0f, len), Vec3(0f, -tip * 0.6f, len - tip), 0.25f, 0.56f, 1f)

        return buildColoredLinesMesh(engine, verts, idx, Box(0f, 0f, 0f, len, len, len))
    }

    fun createCameraIndicatorMesh(engine: Engine): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val r = 0.72f; val g = 0.86f; val b = 1.0f

        fun addLine(a: Vec3, c: Vec3, cr: Float = r, cg: Float = g, cb: Float = b) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(cr); verts.add(cg); verts.add(cb); verts.add(1f)
            verts.add(c.x); verts.add(c.y); verts.add(c.z)
            verts.add(cr); verts.add(cg); verts.add(cb); verts.add(1f)
            idx.add(base); idx.add((base + 1).toShort())
        }

        // Wireframe camera frustum pointing along -Z
        val apex = Vec3(0f, 0f, 0.2f)
        val fl = Vec3(-0.48f, 0.3f, -0.85f)
        val fr = Vec3(0.48f, 0.3f, -0.85f)
        val br = Vec3(0.48f, -0.3f, -0.85f)
        val bl = Vec3(-0.48f, -0.3f, -0.85f)

        addLine(apex, fl); addLine(apex, fr); addLine(apex, br); addLine(apex, bl)
        addLine(fl, fr); addLine(fr, br); addLine(br, bl); addLine(bl, fl)
        // Top orientation triangle
        addLine(Vec3(-0.18f, 0.34f, -0.85f), Vec3(0.18f, 0.34f, -0.85f), 0.22f, 0.74f, 0.97f)
        addLine(Vec3(-0.18f, 0.34f, -0.85f), Vec3(0f, 0.54f, -0.85f), 0.22f, 0.74f, 0.97f)
        addLine(Vec3(0.18f, 0.34f, -0.85f), Vec3(0f, 0.54f, -0.85f), 0.22f, 0.74f, 0.97f)

        return buildColoredLinesMesh(engine, verts, idx, Box(0f, 0f, -0.3f, 0.6f, 0.6f, 0.7f))
    }

    fun createLightIndicatorMesh(engine: Engine): SharedMesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val r = 0.99f; val g = 0.84f; val b = 0.22f

        fun addLine(a: Vec3, c: Vec3) {
            val base = (verts.size / 7).toShort()
            verts.add(a.x); verts.add(a.y); verts.add(a.z)
            verts.add(r); verts.add(g); verts.add(b); verts.add(1f)
            verts.add(c.x); verts.add(c.y); verts.add(c.z)
            verts.add(r); verts.add(g); verts.add(b); verts.add(1f)
            idx.add(base); idx.add((base + 1).toShort())
        }

        // Sun octahedron + forward light rays along -Z
        val s = 0.28f
        val px = Vec3(s, 0f, 0f); val nx = Vec3(-s, 0f, 0f)
        val py = Vec3(0f, s, 0f); val ny = Vec3(0f, -s, 0f)
        val pz = Vec3(0f, 0f, s); val nz = Vec3(0f, 0f, -s)
        addLine(px, py); addLine(py, nx); addLine(nx, ny); addLine(ny, px)
        addLine(pz, px); addLine(pz, py); addLine(pz, nx); addLine(pz, ny)
        addLine(nz, px); addLine(nz, py); addLine(nz, nx); addLine(nz, ny)

        // Direction rays pointing -Z
        addLine(Vec3(0f, 0f, -s), Vec3(0f, 0f, -1.25f))
        addLine(Vec3(0.22f, 0.22f, -0.2f), Vec3(0.22f, 0.22f, -1.0f))
        addLine(Vec3(-0.22f, 0.22f, -0.2f), Vec3(-0.22f, 0.22f, -1.0f))
        addLine(Vec3(0.22f, -0.22f, -0.2f), Vec3(0.22f, -0.22f, -1.0f))
        addLine(Vec3(-0.22f, -0.22f, -0.2f), Vec3(-0.22f, -0.22f, -1.0f))

        return buildColoredLinesMesh(engine, verts, idx, Box(0f, 0f, -0.4f, 0.6f, 0.6f, 0.9f))
    }

    private fun buildLitTriangleMesh(
        engine: Engine,
        positions: List<Vec3>,
        normals: List<Vec3>,
        indices: List<Short>,
        boundingBox: Box
    ): SharedMesh {
        val vertexCount = positions.size
        val vertexData = ByteBuffer.allocateDirect(vertexCount * LIT_STRIDE)
            .order(ByteOrder.nativeOrder())
        val tangentQuat = FloatArray(4)

        for (i in 0 until vertexCount) {
            val p = positions[i]
            val n = normals[i]
            Mat4Math.packTangentQuaternion(n, tangentQuat)
            vertexData.putFloat(p.x)
            vertexData.putFloat(p.y)
            vertexData.putFloat(p.z)
            vertexData.putFloat(tangentQuat[0])
            vertexData.putFloat(tangentQuat[1])
            vertexData.putFloat(tangentQuat[2])
            vertexData.putFloat(tangentQuat[3])
        }
        vertexData.flip()

        val vertexBuffer = VertexBuffer.Builder()
            .vertexCount(vertexCount)
            .bufferCount(1)
            .attribute(
                VertexBuffer.VertexAttribute.POSITION,
                0,
                VertexBuffer.AttributeType.FLOAT3,
                0,
                LIT_STRIDE
            )
            .attribute(
                VertexBuffer.VertexAttribute.TANGENTS,
                0,
                VertexBuffer.AttributeType.FLOAT4,
                3 * Float.SIZE_BYTES,
                LIT_STRIDE
            )
            .build(engine)
        vertexBuffer.setBufferAt(engine, 0, vertexData)

        val indexData = ByteBuffer.allocateDirect(indices.size * Short.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
        for (i in indices) indexData.putShort(i)
        indexData.flip()

        val indexBuffer = IndexBuffer.Builder()
            .indexCount(indices.size)
            .bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
        indexBuffer.setBuffer(engine, indexData)

        return SharedMesh(vertexBuffer, indexBuffer, boundingBox, RenderableManager.PrimitiveType.TRIANGLES)
    }

    private fun buildColoredLinesMesh(
        engine: Engine,
        vertexFloats: List<Float>,
        indices: List<Short>,
        boundingBox: Box
    ): SharedMesh {
        val vertexCount = vertexFloats.size / 7
        val vertexData = ByteBuffer.allocateDirect(vertexCount * LINE_STRIDE)
            .order(ByteOrder.nativeOrder())
        for (f in vertexFloats) vertexData.putFloat(f)
        vertexData.flip()

        val vertexBuffer = VertexBuffer.Builder()
            .vertexCount(vertexCount)
            .bufferCount(1)
            .attribute(
                VertexBuffer.VertexAttribute.POSITION,
                0,
                VertexBuffer.AttributeType.FLOAT3,
                0,
                LINE_STRIDE
            )
            .attribute(
                VertexBuffer.VertexAttribute.COLOR,
                0,
                VertexBuffer.AttributeType.FLOAT4,
                3 * Float.SIZE_BYTES,
                LINE_STRIDE
            )
            .build(engine)
        vertexBuffer.setBufferAt(engine, 0, vertexData)

        val indexData = ByteBuffer.allocateDirect(indices.size * Short.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
        for (i in indices) indexData.putShort(i)
        indexData.flip()

        val indexBuffer = IndexBuffer.Builder()
            .indexCount(indices.size)
            .bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
        indexBuffer.setBuffer(engine, indexData)

        return SharedMesh(vertexBuffer, indexBuffer, boundingBox, RenderableManager.PrimitiveType.LINES)
    }
}
