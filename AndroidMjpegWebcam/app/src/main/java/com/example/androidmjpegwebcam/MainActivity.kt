package com.example.androidmjpegwebcam

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.media.Image
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.util.Size
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var infoText: TextView
    private var camera: Camera? = null
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val frameStore = FrameStore()
    private var server: MjpegHttpServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        previewView = PreviewView(this)
        infoText = TextView(this).apply {
            textSize = 16f
            setPadding(20, 20, 20, 20)
            movementMethod = ScrollingMovementMethod()
        }

        val zoomOutButton = Button(this).apply {
            text = "-"
            setOnClickListener { zoomOut() }
        }

        val zoomInButton = Button(this).apply {
            text = "+"
            setOnClickListener { zoomIn() }
        }

        val zoomControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(zoomOutButton)
            addView(zoomInButton)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(previewView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ))
            addView(zoomControls, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            addView(infoText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(layout)

        if (hasCameraPermission()) {
            startAll()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
        }
    }

    private fun startAll() {
        startCamera()
        server = MjpegHttpServer(8080, frameStore).also { it.start() }
        val ip = getLocalIpAddress() ?: "手机IP"
        infoText.text = """
            服务已启动
            浏览器测试:
            http://$ip:8080/

            MJPEG视频流:
            http://$ip:8080/video

            OpenCV读取这个URL即可。
            注意：手机和电脑必须在同一个Wi-Fi/局域网。
        """.trimIndent()
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .setTargetResolution(Size(640, 480))
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(640, 480))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    val jpeg = imageProxyToJpeg(imageProxy, jpegQuality = 70)
                    frameStore.update(jpeg)
                } catch (_: Exception) {
                } finally {
                    imageProxy.close()
                }
            }

            val selector = CameraSelector.DEFAULT_BACK_CAMERA
            cameraProvider.unbindAll()
            camera = cameraProvider.bindToLifecycle(this, selector, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun zoomIn() {
        val activeCamera = camera ?: return
        val zoomState = activeCamera.cameraInfo.zoomState.value ?: return
        val targetZoom = (zoomState.zoomRatio * 1.2f).coerceAtMost(zoomState.maxZoomRatio)
        activeCamera.cameraControl.setZoomRatio(targetZoom)
    }

    private fun zoomOut() {
        val activeCamera = camera ?: return
        val zoomState = activeCamera.cameraInfo.zoomState.value ?: return
        val targetZoom = (zoomState.zoomRatio / 1.2f).coerceAtLeast(zoomState.minZoomRatio)
        activeCamera.cameraControl.setZoomRatio(targetZoom)
    }

    private fun imageProxyToJpeg(imageProxy: ImageProxy, jpegQuality: Int): ByteArray {
        val image = imageProxy.image ?: return ByteArray(0)
        val nv21 = yuv420888ToNv21(image)
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)

        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), jpegQuality, out)
        return out.toByteArray()
    }

    private fun yuv420888ToNv21(image: Image): ByteArray {
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 2
        val nv21 = ByteArray(ySize + uvSize)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        copyPlane(yPlane.buffer, yPlane.rowStride, yPlane.pixelStride, width, height, nv21, 0, 1)

        var offset = ySize
        val chromaHeight = height / 2
        val chromaWidth = width / 2
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        for (row in 0 until chromaHeight) {
            for (col in 0 until chromaWidth) {
                val vuIndexV = row * vPlane.rowStride + col * vPlane.pixelStride
                val vuIndexU = row * uPlane.rowStride + col * uPlane.pixelStride
                nv21[offset++] = vBuffer.get(vuIndexV)
                nv21[offset++] = uBuffer.get(vuIndexU)
            }
        }
        return nv21
    }

    private fun copyPlane(
        buffer: java.nio.ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int,
        output: ByteArray,
        outputOffset: Int,
        outputPixelStride: Int
    ) {
        var outOffset = outputOffset
        for (row in 0 until height) {
            var inOffset = row * rowStride
            for (col in 0 until width) {
                output[outOffset] = buffer.get(inOffset)
                outOffset += outputPixelStride
                inOffset += pixelStride
            }
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startAll()
        } else {
            infoText.text = "需要摄像头权限。"
        }
    }

    private fun getLocalIpAddress(): String? {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        for (intf in interfaces) {
            val addrs = intf.inetAddresses
            for (addr in addrs) {
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress
                }
            }
        }
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.stop()
        cameraExecutor.shutdown()
    }
}
