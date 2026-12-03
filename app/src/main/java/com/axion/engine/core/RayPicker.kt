package com.axion.engine.core

import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class Ray(val origin: Vec3, val direction: Vec3)

/**
 * Exact 3D ray-casting picker for tapping objects in the Filament viewport.
 * Transforms world rays into each object's local space for tight OBB / sphere intersection.
 */
object RayPicker {

    fun screenPointToRay(
        touchX: Float,
        touchY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        eyePosition: Vec3,
        targetPosition: Vec3,
        fovYDegrees: Float,
        nearClip: Float = 0.1f,
        farClip: Float = 200f
    ): Ray? {
        if (viewportWidth <= 1f || viewportHeight <= 1f) return null
        val aspect = viewportWidth / viewportHeight
        val view = Mat4Math.lookAt(eyePosition, targetPosition, Vec3.UP)
        val proj = Mat4Math.perspective(fovYDegrees, aspect, nearClip, farClip)
        val viewProj = Mat4Math.multiply(proj, view)
        val invViewProj = Mat4Math.invert(viewProj) ?: return null

        val ndcX = (2f * touchX / viewportWidth) - 1f
        val ndcY = 1f - (2f * touchY / viewportHeight)

        val nearWorld = Mat4Math.transformPoint(invViewProj, Vec3(ndcX, ndcY, -1f))
        val farWorld = Mat4Math.transformPoint(invViewProj, Vec3(ndcX, ndcY, 1f))
        val dir = (farWorld - nearWorld).normalized()
        return Ray(origin = eyePosition, direction = dir)
    }

    fun pickObject(ray: Ray, objects: List<SceneObject>): SceneObject? {
        var bestObject: SceneObject? = null
        var bestDistance = Float.MAX_VALUE

        for (obj in objects) {
            if (!obj.visible) continue
            val hitT = intersectObject(ray, obj)
            if (hitT != null && hitT > 0f && hitT < bestDistance) {
                bestDistance = hitT
                bestObject = obj
            }
        }
        return bestObject
    }

    private fun intersectObject(ray: Ray, obj: SceneObject): Float? {
        val effectiveScale = when (obj.type) {
            SceneObjectType.DIRECTIONAL_LIGHT, SceneObjectType.CAMERA -> Vec3(0.75f, 0.75f, 0.75f)
            else -> Vec3(
                if (abs(obj.transform.scale.x) < 0.05f) 0.05f else obj.transform.scale.x,
                if (abs(obj.transform.scale.y) < 0.05f) 0.05f else obj.transform.scale.y,
                if (abs(obj.transform.scale.z) < 0.05f) 0.05f else obj.transform.scale.z
            )
        }
        val model = Mat4Math.composeTrs(
            obj.transform.copy(scale = effectiveScale)
        )
        val invModel = Mat4Math.invert(model) ?: return null

        val localOrigin = Mat4Math.transformPoint(invModel, ray.origin)
        val localDir = Mat4Math.transformDirection(invModel, ray.direction)
        val localDirLen = localDir.length()
        if (localDirLen < 1e-6f) return null
        val normLocalDir = localDir * (1f / localDirLen)

        val localT = when (obj.type) {
            SceneObjectType.SPHERE -> intersectUnitSphere(localOrigin, normLocalDir)
            SceneObjectType.PLANE -> intersectLocalAabb(
                localOrigin, normLocalDir,
                Vec3(-2.5f, -0.08f, -2.5f),
                Vec3(2.5f, 0.08f, 2.5f)
            )
            SceneObjectType.CUBE -> intersectLocalAabb(
                localOrigin, normLocalDir,
                Vec3(-0.5f, -0.5f, -0.5f),
                Vec3(0.5f, 0.5f, 0.5f)
            )
            SceneObjectType.DIRECTIONAL_LIGHT, SceneObjectType.CAMERA -> intersectUnitSphere(
                localOrigin, normLocalDir, radius = 0.55f
            )
        } ?: return null

        val localHit = localOrigin + normLocalDir * localT
        val worldHit = Mat4Math.transformPoint(model, localHit)
        return (worldHit - ray.origin).length()
    }

    private fun intersectUnitSphere(origin: Vec3, dir: Vec3, radius: Float = 0.5f): Float? {
        val b = origin.dot(dir)
        val c = origin.dot(origin) - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null
        val sqrtDisc = kotlin.math.sqrt(disc)
        val t1 = -b - sqrtDisc
        if (t1 > 0.001f) return t1
        val t2 = -b + sqrtDisc
        return if (t2 > 0.001f) t2 else null
    }

    private fun intersectLocalAabb(origin: Vec3, dir: Vec3, minB: Vec3, maxB: Vec3): Float? {
        var tMin = 0.001f
        var tMax = Float.MAX_VALUE

        fun slab(o: Float, d: Float, minV: Float, maxV: Float): Boolean {
            if (abs(d) < 1e-6f) {
                return o in minV..maxV
            }
            var t1 = (minV - o) / d
            var t2 = (maxV - o) / d
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            return tMin <= tMax
        }

        if (!slab(origin.x, dir.x, minB.x, maxB.x)) return null
        if (!slab(origin.y, dir.y, minB.y, maxB.y)) return null
        if (!slab(origin.z, dir.z, minB.z, maxB.z)) return null
        return tMin
    }
}
