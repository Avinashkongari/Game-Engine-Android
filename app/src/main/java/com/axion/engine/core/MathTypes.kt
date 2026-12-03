package com.axion.engine.core

import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

@JsonClass(generateAdapter = true)
data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)

    fun lengthSquared(): Float = x * x + y * y + z * z
    fun length(): Float = sqrt(lengthSquared())

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val ONE = Vec3(1f, 1f, 1f)
        val UP = Vec3(0f, 1f, 0f)
        val RIGHT = Vec3(1f, 0f, 0f)
        val FORWARD = Vec3(0f, 0f, -1f)
    }
}

@JsonClass(generateAdapter = true)
data class TransformData(
    val position: Vec3 = Vec3.ZERO,
    val rotation: Vec3 = Vec3.ZERO, // Euler angles in degrees (pitch X, yaw Y, roll Z)
    val scale: Vec3 = Vec3.ONE
) {
    companion object {
        val IDENTITY = TransformData()
    }
}

data class ColorRgb(val r: Float, val g: Float, val b: Float) {
    fun toHex(): String {
        val ri = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val gi = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val bi = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", ri, gi, bi)
    }

    /** Convert sRGB [0..1] to linear RGB for Filament PBR lighting. */
    fun toLinear(): FloatArray {
        return floatArrayOf(srgbToLinear(r), srgbToLinear(g), srgbToLinear(b))
    }

    companion object {
        private fun srgbToLinear(c: Float): Float {
            val v = c.coerceIn(0f, 1f)
            return if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055) / 1.055), 2.4).toFloat()
        }

        fun fromHex(hex: String, fallback: ColorRgb = ColorRgb(0.75f, 0.78f, 0.84f)): ColorRgb {
            val cleaned = hex.trim().removePrefix("#")
            if (cleaned.length != 6 && cleaned.length != 8) return fallback
            return try {
                val offset = if (cleaned.length == 8) 2 else 0
                val r = cleaned.substring(offset, offset + 2).toInt(16) / 255f
                val g = cleaned.substring(offset + 2, offset + 4).toInt(16) / 255f
                val b = cleaned.substring(offset + 4, offset + 6).toInt(16) / 255f
                ColorRgb(r, g, b)
            } catch (_: NumberFormatException) {
                fallback
            }
        }
    }
}

/**
 * Column-major 4x4 matrix utilities matching OpenGL & Google Filament conventions.
 * Allocation-conscious helpers support writing directly into reusable FloatArray(16) buffers.
 */
object Mat4Math {
    private const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()

    fun composeTrs(transform: TransformData, out: FloatArray = FloatArray(16)): FloatArray {
        val rx = transform.rotation.x * DEG_TO_RAD
        val ry = transform.rotation.y * DEG_TO_RAD
        val rz = transform.rotation.z * DEG_TO_RAD

        val cx = cos(rx); val sx = sin(rx)
        val cy = cos(ry); val sy = sin(ry)
        val cz = cos(rz); val sz = sin(rz)

        // Rotation order: R = Ry * Rx * Rz (intrinsic YXZ, standard game-engine Euler order)
        val r00 = cy * cz + sy * sx * sz
        val r01 = -cy * sz + sy * sx * cz
        val r02 = sy * cx

        val r10 = cx * sz
        val r11 = cx * cz
        val r12 = -sx

        val r20 = -sy * cz + cy * sx * sz
        val r21 = sy * sz + cy * sx * cz
        val r22 = cy * cx

        val scaleX = transform.scale.x
        val scaleY = transform.scale.y
        val scaleZ = transform.scale.z

        // Column 0
        out[0] = r00 * scaleX
        out[1] = r10 * scaleX
        out[2] = r20 * scaleX
        out[3] = 0f

        // Column 1
        out[4] = r01 * scaleY
        out[5] = r11 * scaleY
        out[6] = r21 * scaleY
        out[7] = 0f

        // Column 2
        out[8] = r02 * scaleZ
        out[9] = r12 * scaleZ
        out[10] = r22 * scaleZ
        out[11] = 0f

        // Column 3 (Translation)
        out[12] = transform.position.x
        out[13] = transform.position.y
        out[14] = transform.position.z
        out[15] = 1f

        return out
    }

    /** Forward direction (-Z) transformed by Euler rotation degrees (YXZ). */
    fun forwardFromEuler(rotationDeg: Vec3): Vec3 {
        val m = composeTrs(TransformData(rotation = rotationDeg))
        return Vec3(-m[8], -m[9], -m[10]).normalized()
    }

    /** Up direction (+Y) transformed by Euler rotation degrees (YXZ). */
    fun upFromEuler(rotationDeg: Vec3): Vec3 {
        val m = composeTrs(TransformData(rotation = rotationDeg))
        return Vec3(m[4], m[5], m[6]).normalized()
    }

    /** Right direction (+X) transformed by Euler rotation degrees (YXZ). */
    fun rightFromEuler(rotationDeg: Vec3): Vec3 {
        val m = composeTrs(TransformData(rotation = rotationDeg))
        return Vec3(m[0], m[1], m[2]).normalized()
    }

    fun lookAt(eye: Vec3, center: Vec3, up: Vec3, out: FloatArray = FloatArray(16)): FloatArray {
        val f = (center - eye).normalized()
        var s = f.cross(up)
        if (s.lengthSquared() < 1e-6f) {
            s = f.cross(Vec3(0f, 0f, 1f))
        }
        s = s.normalized()
        val u = s.cross(f)

        out[0] = s.x;  out[4] = s.y;  out[8] = s.z;   out[12] = -s.dot(eye)
        out[1] = u.x;  out[5] = u.y;  out[9] = u.z;   out[13] = -u.dot(eye)
        out[2] = -f.x; out[6] = -f.y; out[10] = -f.z; out[14] = f.dot(eye)
        out[3] = 0f;   out[7] = 0f;   out[11] = 0f;   out[15] = 1f
        return out
    }

    fun perspective(
        fovYDegrees: Float,
        aspect: Float,
        near: Float,
        far: Float,
        out: FloatArray = FloatArray(16)
    ): FloatArray {
        val f = 1f / tan((fovYDegrees * DEG_TO_RAD) * 0.5f)
        val rangeInv = 1f / (near - far)
        out.fill(0f)
        out[0] = f / aspect.coerceAtLeast(0.01f)
        out[5] = f
        out[10] = (far + near) * rangeInv
        out[11] = -1f
        out[14] = 2f * far * near * rangeInv
        return out
    }

    fun multiply(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(16)): FloatArray {
        val tmp = FloatArray(16)
        for (col in 0..3) {
            val colOffset = col * 4
            for (row in 0..3) {
                tmp[colOffset + row] =
                    a[row] * b[colOffset] +
                    a[4 + row] * b[colOffset + 1] +
                    a[8 + row] * b[colOffset + 2] +
                    a[12 + row] * b[colOffset + 3]
            }
        }
        System.arraycopy(tmp, 0, out, 0, 16)
        return out
    }

    fun invert(m: FloatArray): FloatArray? {
        val inv = FloatArray(16)
        inv[0] = m[5] * m[10] * m[15] - m[5] * m[11] * m[14] - m[9] * m[6] * m[15] +
            m[9] * m[7] * m[14] + m[13] * m[6] * m[11] - m[13] * m[7] * m[10]
        inv[4] = -m[4] * m[10] * m[15] + m[4] * m[11] * m[14] + m[8] * m[6] * m[15] -
            m[8] * m[7] * m[14] - m[12] * m[6] * m[11] + m[12] * m[7] * m[10]
        inv[8] = m[4] * m[9] * m[15] - m[4] * m[11] * m[13] - m[8] * m[5] * m[15] +
            m[8] * m[7] * m[13] + m[12] * m[5] * m[11] - m[12] * m[7] * m[9]
        inv[12] = -m[4] * m[9] * m[14] + m[4] * m[10] * m[13] + m[8] * m[5] * m[14] -
            m[8] * m[6] * m[13] - m[12] * m[5] * m[10] + m[12] * m[6] * m[9]

        inv[1] = -m[1] * m[10] * m[15] + m[1] * m[11] * m[14] + m[9] * m[2] * m[15] -
            m[9] * m[3] * m[14] - m[13] * m[2] * m[11] + m[13] * m[3] * m[10]
        inv[5] = m[0] * m[10] * m[15] - m[0] * m[11] * m[14] - m[8] * m[2] * m[15] +
            m[8] * m[3] * m[14] + m[12] * m[2] * m[11] - m[12] * m[3] * m[10]
        inv[9] = -m[0] * m[9] * m[15] + m[0] * m[11] * m[13] + m[8] * m[1] * m[15] -
            m[8] * m[3] * m[13] - m[12] * m[1] * m[11] + m[12] * m[3] * m[9]
        inv[13] = m[0] * m[9] * m[14] - m[0] * m[10] * m[13] - m[8] * m[1] * m[14] +
            m[8] * m[2] * m[13] + m[12] * m[1] * m[10] - m[12] * m[2] * m[9]

        inv[2] = m[1] * m[6] * m[15] - m[1] * m[7] * m[14] - m[5] * m[2] * m[15] +
            m[5] * m[3] * m[14] + m[13] * m[2] * m[7] - m[13] * m[3] * m[6]
        inv[6] = -m[0] * m[6] * m[15] + m[0] * m[7] * m[14] + m[4] * m[2] * m[15] -
            m[4] * m[3] * m[14] - m[12] * m[2] * m[7] + m[12] * m[3] * m[6]
        inv[10] = m[0] * m[5] * m[15] - m[0] * m[7] * m[13] - m[4] * m[1] * m[15] +
            m[4] * m[3] * m[13] + m[12] * m[1] * m[7] - m[12] * m[3] * m[5]
        inv[14] = -m[0] * m[5] * m[14] + m[0] * m[6] * m[13] + m[4] * m[1] * m[14] -
            m[4] * m[2] * m[13] - m[12] * m[1] * m[6] + m[12] * m[2] * m[5]

        inv[3] = -m[1] * m[6] * m[11] + m[1] * m[7] * m[10] + m[5] * m[2] * m[11] -
            m[5] * m[3] * m[10] - m[9] * m[2] * m[7] + m[9] * m[3] * m[6]
        inv[7] = m[0] * m[6] * m[11] - m[0] * m[7] * m[10] - m[4] * m[2] * m[11] +
            m[4] * m[3] * m[10] + m[8] * m[2] * m[7] - m[8] * m[3] * m[6]
        inv[11] = -m[0] * m[5] * m[11] + m[0] * m[7] * m[9] + m[4] * m[1] * m[11] -
            m[4] * m[3] * m[9] - m[8] * m[1] * m[7] + m[8] * m[3] * m[5]
        inv[15] = m[0] * m[5] * m[10] - m[0] * m[6] * m[9] - m[4] * m[1] * m[10] +
            m[4] * m[2] * m[9] + m[8] * m[1] * m[6] - m[8] * m[2] * m[5]

        val det = m[0] * inv[0] + m[1] * inv[4] + m[2] * inv[8] + m[3] * inv[12]
        if (abs(det) < 1e-8f) return null
        val invDet = 1f / det
        for (i in 0..15) inv[i] *= invDet
        return inv
    }

    fun transformPoint(m: FloatArray, p: Vec3): Vec3 {
        val x = m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12]
        val y = m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13]
        val z = m[2] * p.x + m[6] * p.y + m[10] * p.z + m[14]
        val w = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]
        return if (abs(w) > 1e-6f) Vec3(x / w, y / w, z / w) else Vec3(x, y, z)
    }

    fun transformDirection(m: FloatArray, d: Vec3): Vec3 {
        val x = m[0] * d.x + m[4] * d.y + m[8] * d.z
        val y = m[1] * d.x + m[5] * d.y + m[9] * d.z
        val z = m[2] * d.x + m[6] * d.y + m[10] * d.z
        return Vec3(x, y, z)
    }

    /**
     * Packs an orthonormal right-handed Tangent-Bitangent-Normal frame into a unit quaternion (x,y,z,w)
     * matching Filament's VertexAttribute.TANGENTS format without requiring JNI in JVM unit tests.
     */
    fun packTangentQuaternion(normal: Vec3, out: FloatArray) {
        val n = normal.normalized()
        val ref = if (abs(n.y) < 0.99f) Vec3(0f, 1f, 0f) else Vec3(1f, 0f, 0f)
        val t = ref.cross(n).normalized()
        val b = n.cross(t).normalized()

        // 3x3 rotation matrix with columns T, B, N
        val m00 = t.x; val m01 = b.x; val m02 = n.x
        val m10 = t.y; val m11 = b.y; val m12 = n.y
        val m20 = t.z; val m21 = b.z; val m22 = n.z

        val trace = m00 + m11 + m22
        var qx: Float; var qy: Float; var qz: Float; var qw: Float
        if (trace > 0f) {
            val s = sqrt(trace + 1f) * 2f
            qw = 0.25f * s
            qx = (m21 - m12) / s
            qy = (m02 - m20) / s
            qz = (m10 - m01) / s
        } else if (m00 > m11 && m00 > m22) {
            val s = sqrt(1f + m00 - m11 - m22) * 2f
            qw = (m21 - m12) / s
            qx = 0.25f * s
            qy = (m01 + m10) / s
            qz = (m02 + m20) / s
        } else if (m11 > m22) {
            val s = sqrt(1f + m11 - m00 - m22) * 2f
            qw = (m02 - m20) / s
            qx = (m01 + m10) / s
            qy = 0.25f * s
            qz = (m12 + m21) / s
        } else {
            val s = sqrt(1f + m22 - m00 - m11) * 2f
            qw = (m10 - m01) / s
            qx = (m02 + m20) / s
            qy = (m12 + m21) / s
            qz = 0.25f * s
        }

        val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-6f)
        qx /= len; qy /= len; qz /= len; qw /= len
        // Ensure positive w (Filament convention for positive orientation)
        if (qw < 0f) {
            qx = -qx; qy = -qy; qz = -qz; qw = -qw
        }
        out[0] = qx
        out[1] = qy
        out[2] = qz
        out[3] = qw
    }
}
