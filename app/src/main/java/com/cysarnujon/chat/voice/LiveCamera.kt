package com.cysarnujon.chat.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import androidx.core.content.ContextCompat

/**
 * Câmera ao vivo na chamada (Lista 4, item 13): ele liga,
 * aponta pro ambiente (TV, aparelho) e ela enxerga os
 * quadros na chamada ao vivo. Só com ele ligando, sem
 * gravar nada: quadros JPEG vão direto pra sessão e são
 * descartados. Camera2 puro, sem dependência nova.
 */
object LiveCamera {

    @Volatile
    var running: Boolean = false
        private set

    private var thread: HandlerThread? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var lastFrameAt = 0L

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    /** Começa a capturar; [onFrame] recebe JPEG base64. */
    @Synchronized
    fun start(
        context: Context,
        onFrame: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (running) return
        if (!hasPermission(context)) {
            onError("Sem permissão de câmera.")
            return
        }
        try {
            val manager = context.getSystemService(
                Context.CAMERA_SERVICE
            ) as CameraManager
            val cameraId = manager.cameraIdList
                .firstOrNull { id ->
                    manager.getCameraCharacteristics(id).get(
                        CameraCharacteristics.LENS_FACING
                    ) == CameraCharacteristics.LENS_FACING_BACK
                } ?: manager.cameraIdList.firstOrNull()
            if (cameraId == null) {
                onError("Nenhuma câmera encontrada.")
                return
            }
            val bgThread = HandlerThread("live-camera")
                .apply { start() }
            thread = bgThread
            val handler = Handler(bgThread.looper)
            val imageReader = ImageReader.newInstance(
                640, 480, ImageFormat.JPEG, 2
            )
            reader = imageReader
            imageReader.setOnImageAvailableListener({ r ->
                val image = try {
                    r.acquireLatestImage()
                } catch (_: Exception) {
                    null
                } ?: return@setOnImageAvailableListener
                try {
                    val now = System.currentTimeMillis()
                    // ~1 quadro por segundo basta pra ela
                    // enxergar sem estourar a sessão.
                    if (now - lastFrameAt >= 1000L) {
                        lastFrameAt = now
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        onFrame(
                            Base64.encodeToString(
                                bytes, Base64.NO_WRAP
                            )
                        )
                    }
                } catch (_: Exception) {
                    // Quadro perdido: o próximo vem.
                } finally {
                    image.close()
                }
            }, handler)
            @Suppress("MissingPermission")
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        device = camera
                        try {
                            @Suppress("DEPRECATION")
                            camera.createCaptureSession(
                                listOf(imageReader.surface),
                                object :
                                    CameraCaptureSession
                                    .StateCallback() {
                                    override fun onConfigured(
                                        s: CameraCaptureSession
                                    ) {
                                        session = s
                                        try {
                                            val request = camera
                                                .createCaptureRequest(
                                                    CameraDevice
                                                        .TEMPLATE_PREVIEW
                                                )
                                            request.addTarget(
                                                imageReader.surface
                                            )
                                            s.setRepeatingRequest(
                                                request.build(),
                                                null, handler
                                            )
                                            running = true
                                        } catch (e: Exception) {
                                            onError(
                                                "Não consegui " +
                                                    "ligar a câmera."
                                            )
                                            stop()
                                        }
                                    }

                                    override fun onConfigureFailed(
                                        s: CameraCaptureSession
                                    ) {
                                        onError(
                                            "Não consegui ligar " +
                                                "a câmera."
                                        )
                                        stop()
                                    }
                                },
                                handler
                            )
                        } catch (e: Exception) {
                            onError(
                                "Não consegui ligar a câmera."
                            )
                            stop()
                        }
                    }

                    override fun onDisconnected(
                        camera: CameraDevice
                    ) {
                        stop()
                    }

                    override fun onError(
                        camera: CameraDevice,
                        error: Int
                    ) {
                        onError("A câmera deu erro.")
                        stop()
                    }
                },
                handler
            )
        } catch (e: Exception) {
            onError("Não consegui ligar a câmera.")
            stop()
        }
    }

    @Synchronized
    fun stop() {
        running = false
        try {
            session?.close()
        } catch (_: Exception) {
        }
        session = null
        try {
            device?.close()
        } catch (_: Exception) {
        }
        device = null
        try {
            reader?.close()
        } catch (_: Exception) {
        }
        reader = null
        try {
            thread?.quitSafely()
        } catch (_: Exception) {
        }
        thread = null
    }
}
