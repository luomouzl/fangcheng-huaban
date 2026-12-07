package com.funcgraph.app.plot3d

import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

internal class SurfaceRenderer(private val reportError: (Boolean) -> Unit) : GLSurfaceView.Renderer {
    private val view = FloatArray(16)
    private val projection = FloatArray(16)
    private val model = FloatArray(16)
    private val modelView = FloatArray(16)
    private val mvp = FloatArray(16)
    private val bufferNames = IntArray(2)
    private var program = 0
    private var scene: Mesh3D? = null
    private var dark = false
    private var guideVertices = 0
    private var position = 0
    private var normal = 0
    private var color = 0
    private var transform = 0
    private var rotation = 0
    private var flat = 0
    var pitch = 28f
    var yaw = -32f
    var zoom = 1f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = 0
        bufferNames.fill(0)
        val newProgram = createProgram()
        if (newProgram == 0) {
            reportError(true)
            return
        }
        program = newProgram
        position = GL.glGetAttribLocation(program, "aPosition")
        normal = GL.glGetAttribLocation(program, "aNormal")
        color = GL.glGetAttribLocation(program, "aColor")
        transform = GL.glGetUniformLocation(program, "uMvp")
        rotation = GL.glGetUniformLocation(program, "uModel")
        flat = GL.glGetUniformLocation(program, "uFlat")
        if (listOf(position, normal, color, transform, rotation, flat).any { it < 0 }) {
            release()
            reportError(true)
            return
        }
        reportError(!allocateBuffers())
        GL.glEnable(GL.GL_DEPTH_TEST)
        GL.glDisable(GL.GL_CULL_FACE)
        Matrix.setIdentityM(projection, 0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GL.glViewport(0, 0, width, height)
        val aspect = width.coerceAtLeast(1).toFloat() / height.coerceAtLeast(1)
        val extent = maxOf(1f, 1f / aspect) * 8.9f
        Matrix.orthoM(projection, 0, -extent * aspect, extent * aspect, -extent, extent, 1f, 65f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (dark) GL.glClearColor(0.11f, 0.102f, 0.169f, 1f) else GL.glClearColor(0.979f, 0.969f, 1f, 1f)
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
        if (program == 0 || bufferNames.any { it == 0 }) return
        Matrix.setLookAtM(view, 0, 0f, 0f, 25f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, zoom, zoom, zoom)
        Matrix.multiplyMM(modelView, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, modelView, 0)

        GL.glUseProgram(program)
        GL.glUniformMatrix4fv(transform, 1, false, mvp, 0)
        GL.glUniformMatrix4fv(rotation, 1, false, model, 0)
        GL.glEnableVertexAttribArray(position)
        GL.glEnableVertexAttribArray(normal)
        GL.glEnableVertexAttribArray(color)
        bindAttributes(bufferNames[1])
        GL.glUniform1f(flat, 1f)
        GL.glLineWidth(1f)
        GL.glDrawArrays(GL.GL_LINES, 0, guideVertices - 6)
        GL.glLineWidth(2f)
        GL.glDrawArrays(GL.GL_LINES, guideVertices - 6, 6)
        scene?.let { mesh ->
            bindAttributes(bufferNames[0])
            GL.glUniform1f(flat, 0f)
            if (mesh.triangleVertices > 0) GL.glDrawArrays(GL.GL_TRIANGLES, 0, mesh.triangleVertices)
            GL.glUniform1f(flat, 1f)
            if (mesh.lineVertices > 0) GL.glDrawArrays(GL.GL_LINES, mesh.triangleVertices, mesh.lineVertices)
        }
        GL.glDisableVertexAttribArray(position)
        GL.glDisableVertexAttribArray(normal)
        GL.glDisableVertexAttribArray(color)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
    }

    fun update(mesh: Mesh3D, darkTheme: Boolean) {
        val sceneChanged = scene !== mesh
        val paletteChanged = dark != darkTheme
        scene = mesh
        dark = darkTheme
        if (program == 0) return
        if (bufferNames.any { it == 0 }) reportError(!allocateBuffers())
        else {
            if (sceneChanged && !upload(bufferNames[0], mesh.vertices)) reportError(true)
            if (paletteChanged && !uploadGuides()) reportError(true)
        }
    }

    /** 只在 GL 线程删除资源，恢复时由新上下文重新上传。 */
    fun release() {
        if (bufferNames.any { it != 0 }) GL.glDeleteBuffers(2, bufferNames, 0)
        bufferNames.fill(0)
        if (program != 0) GL.glDeleteProgram(program)
        program = 0
    }

    private fun allocateBuffers(): Boolean {
        GL.glGenBuffers(2, bufferNames, 0)
        if (bufferNames.any { it == 0 }) return false
        val mesh = scene
        return uploadGuides() && (mesh == null || upload(bufferNames[0], mesh.vertices))
    }

    private fun upload(name: Int, source: FloatBuffer): Boolean {
        val data = source.duplicate()
        data.position(0)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, name)
        GL.glBufferData(GL.GL_ARRAY_BUFFER, data.remaining() * Float.SIZE_BYTES, data, GL.GL_STATIC_DRAW)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
        val error = GL.glGetError()
        if (error != GL.GL_NO_ERROR) Log.e("FuncGraph.GL", "上传网格失败，错误码 $error")
        return error == GL.GL_NO_ERROR
    }

    private fun bindAttributes(buffer: Int) {
        val stride = FLOATS_PER_VERTEX * Float.SIZE_BYTES
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, buffer)
        GL.glVertexAttribPointer(position, 3, GL.GL_FLOAT, false, stride, 0)
        GL.glVertexAttribPointer(normal, 3, GL.GL_FLOAT, false, stride, 3 * Float.SIZE_BYTES)
        GL.glVertexAttribPointer(color, 3, GL.GL_FLOAT, false, stride, 6 * Float.SIZE_BYTES)
    }

    private fun uploadGuides(): Boolean {
        val data = ByteBuffer.allocateDirect(50 * FLOATS_PER_VERTEX * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        val grid = if (dark) floatArrayOf(0.32f, 0.29f, 0.43f) else floatArrayOf(0.85f, 0.81f, 0.95f)
        fun point(x: Float, y: Float, z: Float, rgb: FloatArray) {
            data.put(x).put(y).put(z).put(0f).put(0f).put(0f).put(rgb)
        }
        for (i in -5..5) {
            val p = i.toFloat()
            point(-5f, -5.04f, p, grid)
            point(5f, -5.04f, p, grid)
            point(p, -5.04f, -5f, grid)
            point(p, -5.04f, 5f, grid)
        }
        val pink = floatArrayOf(1f, 0.48f, 0.61f)
        val mint = floatArrayOf(0.18f, 0.77f, 0.63f)
        val blue = floatArrayOf(0.30f, 0.66f, 1f)
        point(-5.3f, -5f, 0f, pink)
        point(5.3f, -5f, 0f, pink)
        point(0f, -5f, 5.3f, mint)
        point(0f, -5f, -5.3f, mint)
        point(0f, -5f, 0f, blue)
        point(0f, 5.3f, 0f, blue)
        guideVertices = data.position() / FLOATS_PER_VERTEX
        data.limit(data.position())
        data.position(0)
        return upload(bufferNames[1], data)
    }

    private fun createProgram(): Int {
        val vertex = shader(GL.GL_VERTEX_SHADER, vertexSource)
        val fragment = shader(GL.GL_FRAGMENT_SHADER, fragmentSource)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GL.glDeleteShader(vertex)
            if (fragment != 0) GL.glDeleteShader(fragment)
            return 0
        }
        val result = GL.glCreateProgram()
        if (result != 0) {
            GL.glAttachShader(result, vertex)
            GL.glAttachShader(result, fragment)
            GL.glLinkProgram(result)
        }
        GL.glDeleteShader(vertex)
        GL.glDeleteShader(fragment)
        if (result == 0) return 0
        val status = IntArray(1)
        GL.glGetProgramiv(result, GL.GL_LINK_STATUS, status, 0)
        if (status[0] == GL.GL_TRUE) return result
        Log.e("FuncGraph.GL", GL.glGetProgramInfoLog(result))
        GL.glDeleteProgram(result)
        return 0
    }

    private fun shader(type: Int, source: String): Int {
        val shader = GL.glCreateShader(type)
        if (shader == 0) return 0
        GL.glShaderSource(shader, source)
        GL.glCompileShader(shader)
        val status = IntArray(1)
        GL.glGetShaderiv(shader, GL.GL_COMPILE_STATUS, status, 0)
        if (status[0] == GL.GL_TRUE) return shader
        Log.e("FuncGraph.GL", GL.glGetShaderInfoLog(shader))
        GL.glDeleteShader(shader)
        return 0
    }

    private companion object {
        val vertexSource = """
            #version 100
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying mediump vec3 vNormal;
            varying mediump vec3 vColor;
            void main() {
                gl_Position = uMvp * vec4(aPosition, 1.0);
                vNormal = (uModel * vec4(aNormal, 0.0)).xyz;
                vColor = aColor;
            }
        """.trimIndent()

        val fragmentSource = """
            #version 100
            precision mediump float;
            varying mediump vec3 vNormal;
            varying mediump vec3 vColor;
            uniform float uFlat;
            void main() {
                if (uFlat > 0.5) {
                    gl_FragColor = vec4(vColor, 1.0);
                    return;
                }
                // 糖果质感：环境光打底不发灰 + 柔和漫反射 + 一点高光
                vec3 n = normalize(vNormal);
                vec3 l = normalize(vec3(0.35, 0.8, 0.45));
                float diffuse = abs(dot(n, l));
                vec3 h = normalize(l + vec3(0.0, 0.0, 1.0));
                float specular = pow(abs(dot(n, h)), 28.0) * 0.32;
                vec3 color = vColor * (0.64 + 0.40 * diffuse) + vec3(specular);
                gl_FragColor = vec4(min(color, vec3(1.0)), 1.0);
            }
        """.trimIndent()
    }
}
