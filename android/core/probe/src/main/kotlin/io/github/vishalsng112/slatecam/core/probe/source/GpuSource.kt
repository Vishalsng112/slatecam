package io.github.vishalsng112.slatecam.core.probe.source

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.GLES20
import io.github.vishalsng112.slatecam.core.probe.model.EglCapabilitiesInfo
import io.github.vishalsng112.slatecam.core.probe.model.GlesInfo
import io.github.vishalsng112.slatecam.core.probe.model.GpuCapabilitiesInfo

object GpuSource {

    data class Snapshot(
        val gles: GlesInfo?,
        val capabilities: GpuCapabilitiesInfo?,
        val egl: EglCapabilitiesInfo?,
    )

    fun read(warnings: MutableList<String>): Snapshot {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) {
            warnings += "GPU/EGL collection failed: no EGL display"
            return Snapshot(null, null, null)
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
            warnings += "GPU/EGL collection failed: eglInitialize"
            return Snapshot(null, null, null)
        }

        val eglExtensions = splitExtensions(
            EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS),
        ).toSet()
        val eglVersion = EGL14.eglQueryString(display, EGL14.EGL_VERSION)
            ?.takeIf { it.isNotBlank() }
            ?: "${version[0]}.${version[1]}"
        val eglVendor = EGL14.eglQueryString(display, EGL14.EGL_VENDOR)
            ?.takeIf { it.isNotBlank() }
            ?: "unknown"
        val tenBitWindow = hasTenBitWindowConfig(display)
        val egl = EglCapabilitiesInfo(
            version = eglVersion,
            vendor = eglVendor,
            extensions = eglExtensions.sorted(),
            glColorspace = "EGL_KHR_gl_colorspace" in eglExtensions,
            tenBitWindowConfig = tenBitWindow,
        )

        val gles = collectGles(display)
        if (gles == null) {
            warnings += "GPU/EGL collection failed: no GLES context"
            return Snapshot(null, null, egl)
        }
        val glesExtensions = gles.extensions.toSet()
        val capabilities = GpuCapabilitiesInfo(
            floatRenderTargets = "GL_EXT_color_buffer_float" in glesExtensions,
            halfFloatRenderTargets = "GL_EXT_color_buffer_half_float" in glesExtensions,
            bt2020Linear = "EGL_EXT_gl_colorspace_bt2020_linear" in eglExtensions,
            bt2020Pq = "EGL_EXT_gl_colorspace_bt2020_pq" in eglExtensions,
            bt2020Hlg = "EGL_EXT_gl_colorspace_bt2020_hlg" in eglExtensions,
            tenBitConfig = tenBitWindow,
        )
        return Snapshot(gles, capabilities, egl)
    }

    private fun collectGles(display: EGLDisplay): GlesInfo? {
        val attributes = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val chosen = EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0)
        val config = if (chosen && count[0] > 0) configs[0] else null
        if (config == null) return null

        val surface = EGL14.eglCreatePbufferSurface(
            display,
            config,
            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
            0,
        )
        if (surface == EGL14.EGL_NO_SURFACE) return null
        val context = EGL14.eglCreateContext(
            display,
            config,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
            0,
        )
        if (context == EGL14.EGL_NO_CONTEXT) {
            EGL14.eglDestroySurface(display, surface)
            return null
        }
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
            EGL14.eglDestroyContext(display, context)
            EGL14.eglDestroySurface(display, surface)
            return null
        }
        return try {
            val maxTexture = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTexture, 0)
            val maxRenderbuffer = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_RENDERBUFFER_SIZE, maxRenderbuffer, 0)
            GlesInfo(
                version = glString(GLES20.GL_VERSION),
                vendor = glString(GLES20.GL_VENDOR),
                renderer = glString(GLES20.GL_RENDERER),
                shadingLanguageVersion = glString(GLES20.GL_SHADING_LANGUAGE_VERSION),
                extensions = splitExtensions(GLES20.glGetString(GLES20.GL_EXTENSIONS)),
                maxTextureSize = maxTexture[0],
                maxRenderbufferSize = maxRenderbuffer[0],
            )
        } finally {
            EGL14.eglMakeCurrent(
                display,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT,
            )
            EGL14.eglDestroyContext(display, context)
            EGL14.eglDestroySurface(display, surface)
        }
    }

    private fun hasTenBitWindowConfig(display: EGLDisplay): Boolean {
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 10,
            EGL14.EGL_GREEN_SIZE, 10,
            EGL14.EGL_BLUE_SIZE, 10,
            EGL14.EGL_ALPHA_SIZE, 2,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_COLOR_BUFFER_TYPE, EGL14.EGL_RGB_BUFFER,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val chosen = EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0)
        return chosen && count[0] > 0 && configs[0] != null
    }

    private fun glString(name: Int): String =
        GLES20.glGetString(name)?.takeIf { it.isNotBlank() } ?: "unknown"

    private fun splitExtensions(value: String?): List<String> =
        value?.split(' ')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.sorted()
            ?: emptyList()
}
