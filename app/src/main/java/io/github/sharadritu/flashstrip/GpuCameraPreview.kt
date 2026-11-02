package io.github.sharadritu.flashstrip

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Camera textures stay on the GPU. No bitmap copies, JPEG encoding, or Compose frame state. */
internal class GpuCameraPreview(
    private val context: Context,
    private val main: Executor,
    private val onFailure: () -> Unit,
) : SurfaceProcessor, AutoCloseable {
    private val thread = HandlerThread("FlashstripPreviewGL").apply { start() }
    private val handler = Handler(thread.looper)
    private val executor = Executor { task -> if (!handler.post(task)) task.run() }
    private val closed = AtomicBoolean(false)
    private var finishing = false
    private var failed = false
    private val style = AtomicReference(PreviewStyle(Look.Original, 1f))
    private val inputs = mutableSetOf<Input>()
    private var currentInput: Input? = null
    private val outputs = linkedMapOf<SurfaceOutput, Output>()
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var parking: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private val uniforms = mutableMapOf<String, Int>()
    private val quad =
        ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 0f, 0f, 1f, -1f, 1f, 0f, -1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f))
            position(0)
        }
    val effect: CameraEffect = object : CameraEffect(PREVIEW, executor, this, { fail() }) {}

    fun update(look: Look, strength: Float) {
        val current = style.get()
        if (current.look != look || current.strength != strength)
            style.set(PreviewStyle(look, strength))
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (closed.get() || finishing) {
            request.willNotProvideSurface()
            return
        }
        var input: Input? = null
        try {
            initialize()
            current(parking)
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR,
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR,
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE,
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE,
            )
            val texture =
                SurfaceTexture(ids[0]).apply {
                    setDefaultBufferSize(request.resolution.width, request.resolution.height)
                }
            val created = Input(ids[0], texture, Surface(texture))
            input = created
            inputs.add(created)
            currentInput = created
            texture.setOnFrameAvailableListener(
                {
                    if (!closed.get() && !finishing && !created.queued) {
                        created.queued = true
                        handler.post {
                            created.queued = false
                            if (!closed.get() && !finishing && created in inputs) render(created)
                        }
                    }
                },
                handler,
            )
            request.provideSurface(created.surface, executor) {
                inputs.remove(created)
                if (currentInput === created) currentInput = null
                created.texture.setOnFrameAvailableListener(null)
                created.surface.release()
                created.texture.release()
                if (
                    display != EGL14.EGL_NO_DISPLAY &&
                        EGL14.eglMakeCurrent(display, parking, parking, eglContext)
                ) {
                    GLES20.glDeleteTextures(1, intArrayOf(created.id), 0)
                }
                releaseIfFinished()
            }
        } catch (_: Exception) {
            // If it was never handed to CameraX, no result callback owns these resources.
            input?.let {
                inputs.remove(it)
                it.surface.release()
                it.texture.release()
                if (display != EGL14.EGL_NO_DISPLAY)
                    GLES20.glDeleteTextures(1, intArrayOf(it.id), 0)
            }
            request.willNotProvideSurface()
            fail()
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (closed.get() || finishing) {
            surfaceOutput.close()
            return
        }
        try {
            initialize()
            val surface = surfaceOutput.getSurface(executor) { removeOutput(surfaceOutput) }
            val window =
                EGL14.eglCreateWindowSurface(
                    display,
                    requireNotNull(config),
                    surface,
                    intArrayOf(EGL14.EGL_NONE),
                    0,
                )
            check(window != EGL14.EGL_NO_SURFACE) { "Cannot create preview window" }
            outputs[surfaceOutput] = Output(window, FloatArray(16))
        } catch (_: Exception) {
            surfaceOutput.close()
            fail()
        }
    }

    private fun render(input: Input) {
        try {
            current(parking)
            input.texture.updateTexImage()
            input.texture.getTransformMatrix(input.matrix)
            if (currentInput !== input) return
            val selected = style.get()
            for ((target, output) in outputs.toMap()) {
                current(output.window)
                target.updateTransformMatrix(output.matrix, input.matrix)
                GLES20.glViewport(0, 0, target.size.width, target.size.height)
                GLES20.glUseProgram(program)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, input.id)
                GLES20.glUniform1i(uniform("uCamera"), 0)
                GLES20.glUniformMatrix4fv(uniform("uTextureMatrix"), 1, false, output.matrix, 0)
                GLES20.glUniformMatrix3fv(uniform("uColorMatrix"), 1, false, selected.matrix, 0)
                GLES20.glUniform3fv(uniform("uColorOffset"), 1, selected.offset, 0)
                GLES20.glUniform2f(
                    uniform("uSize"),
                    target.size.width.toFloat(),
                    target.size.height.toFloat(),
                )
                GLES20.glUniform4f(
                    uniform("uDetail"),
                    selected.look.detailEdge.toFloat(),
                    selected.look.levels.toFloat(),
                    selected.look.fringing,
                    if (selected.look.scanlines) 1f else 0f,
                )
                GLES20.glUniform4f(
                    uniform("uLens"),
                    selected.look.softness,
                    selected.look.edgeBlur,
                    selected.look.glow,
                    selected.look.vignette,
                )
                GLES20.glUniform4f(
                    uniform("uFilm"),
                    selected.look.grain,
                    selected.look.curve.ordinal.toFloat(),
                    selected.strength,
                    if (selected.look == Look.Original) 1f else 0f,
                )
                val position = GLES20.glGetAttribLocation(program, "aPosition")
                val uv = GLES20.glGetAttribLocation(program, "aUv")
                quad.position(0)
                GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 16, quad)
                quad.position(2)
                GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, 16, quad)
                GLES20.glEnableVertexAttribArray(position)
                GLES20.glEnableVertexAttribArray(uv)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "Preview draw failed" }
                if (!EGL14.eglSwapBuffers(display, output.window)) removeOutput(target)
            }
        } catch (_: Exception) {
            fail()
        }
    }

    private fun initialize() {
        if (program != 0) return
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(
            display != EGL14.EGL_NO_DISPLAY &&
                EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 0),
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(
            EGL14.eglChooseConfig(
                display,
                intArrayOf(
                    EGL14.EGL_RED_SIZE,
                    8,
                    EGL14.EGL_GREEN_SIZE,
                    8,
                    EGL14.EGL_BLUE_SIZE,
                    8,
                    EGL14.EGL_ALPHA_SIZE,
                    8,
                    EGL14.EGL_RENDERABLE_TYPE,
                    EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE,
                    EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_NONE,
                ),
                0,
                configs,
                0,
                1,
                count,
                0,
            ) && count[0] > 0,
        )
        config = requireNotNull(configs[0])
        eglContext =
            EGL14.eglCreateContext(
                display,
                config,
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                0,
            )
        check(eglContext != EGL14.EGL_NO_CONTEXT)
        parking =
            EGL14.eglCreatePbufferSurface(
                display,
                config,
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
                0,
            )
        check(parking != EGL14.EGL_NO_SURFACE)
        current(parking)
        val vertex = compile(GLES20.GL_VERTEX_SHADER, "shaders/camera.vert")
        var fragment = 0
        try {
            fragment = compile(GLES20.GL_FRAGMENT_SHADER, "shaders/camera.frag")
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertex)
            GLES20.glAttachShader(program, fragment)
            GLES20.glLinkProgram(program)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { GLES20.glGetProgramInfoLog(program) }
        } finally {
            GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
        }
    }

    private fun compile(type: Int, asset: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(
            shader,
            context.assets.open(asset).bufferedReader().use { it.readText() },
        )
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val message = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error(message)
        }
        return shader
    }

    private fun uniform(name: String) =
        uniforms.getOrPut(name) { GLES20.glGetUniformLocation(program, name) }

    private fun current(surface: EGLSurface) {
        check(EGL14.eglMakeCurrent(display, surface, surface, eglContext))
    }

    private fun removeOutput(target: SurfaceOutput) {
        outputs.remove(target)?.let {
            EGL14.eglMakeCurrent(display, parking, parking, eglContext)
            EGL14.eglDestroySurface(display, it.window)
        }
        target.close()
    }

    private fun fail() {
        if (failed) return
        failed = true
        finish()
        main.execute { if (!closed.get()) onFailure() }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) executor.execute { finish() }
    }

    private fun finish() {
        finishing = true
        outputs.keys.toList().forEach(::removeOutput)
        releaseIfFinished()
    }

    private fun releaseIfFinished() {
        if (!finishing || inputs.isNotEmpty()) return
        if (display != EGL14.EGL_NO_DISPLAY) {
            if (eglContext != EGL14.EGL_NO_CONTEXT && parking != EGL14.EGL_NO_SURFACE) {
                if (EGL14.eglMakeCurrent(display, parking, parking, eglContext) && program != 0)
                    GLES20.glDeleteProgram(program)
            }
            EGL14.eglMakeCurrent(
                display,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT,
            )
            if (parking != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, parking)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
            EGL14.eglReleaseThread()
            EGL14.eglTerminate(display)
            display = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            parking = EGL14.EGL_NO_SURFACE
            program = 0
        }
        thread.quitSafely()
    }

    private data class Input(
        val id: Int,
        val texture: SurfaceTexture,
        val surface: Surface,
        val matrix: FloatArray = FloatArray(16),
        var queued: Boolean = false,
    )

    private data class Output(val window: EGLSurface, val matrix: FloatArray)

    private class PreviewStyle(val look: Look, val strength: Float) {
        private val colors = look.color.matrix(strength)
        val matrix =
            floatArrayOf(
                colors[0],
                colors[5],
                colors[10],
                colors[1],
                colors[6],
                colors[11],
                colors[2],
                colors[7],
                colors[12],
            )
        val offset = floatArrayOf(colors[4] / 255f, colors[9] / 255f, colors[14] / 255f)
    }
}
