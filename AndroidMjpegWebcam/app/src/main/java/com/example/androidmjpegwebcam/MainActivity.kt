package com.example.androidmjpegwebcam

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.media.Image
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.util.Size
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.*
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.Executors
import android.widget.Button
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy


class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var infoText: TextView

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val frameStore = FrameStore()
    private var server: MjpegHttpServer? = null

    private var zoomRatio = 1.0f

    private var jpegQuality = 65
    private val qualityModes = listOf(
        "流畅" to 40,
        "标准" to 65,
        "高清" to 85
    )
    private var qualityIndex = 1

    private val resolutionModes = listOf(
        "流畅 640x360" to Size(640, 360),
        "标准 960x540" to Size(960, 540),
        "高清 1280x720" to Size(1280, 720)
    )

    private var resolutionIndex = 1

    private var localIpText = "手机IP"

    @androidx.camera.core.ExperimentalGetImage
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        previewView = PreviewView(this)
        infoText = TextView(this).apply {
            textSize = 16f
            setPadding(20, 20, 20, 20)
            movementMethod = ScrollingMovementMethod()
        }


        val resolutionButton = Button(this).apply {
            text = "分辨率：标准 960x540"

            setOnClickListener {
                resolutionIndex = (resolutionIndex + 1) % resolutionModes.size
                val mode = resolutionModes[resolutionIndex]

                text = "分辨率：${mode.first}"

                infoText.text = "当前分辨率：${mode.first}"

                startCamera()
            }
        }

        val qualityButton = Button(this).apply {
            text = "画质：标准"

            setOnClickListener {
                qualityIndex = (qualityIndex + 1) % qualityModes.size

                val mode = qualityModes[qualityIndex]
                jpegQuality = mode.second

                text = "画质：${mode.first}"

                infoText.text = "当前画质：${mode.first}，JPEG质量：$jpegQuality"
            }
        }

        val zoomOutButton = Button(this).apply {
            text = "缩小"
            setOnClickListener {
                zoomRatio = (zoomRatio - 0.1f).coerceAtLeast(0.5f)
                previewView.scaleX = zoomRatio
                previewView.scaleY = zoomRatio
            }
        }

        val zoomInButton = Button(this).apply {
            text = "放大"
            setOnClickListener {
                zoomRatio = (zoomRatio + 0.1f).coerceAtMost(3.0f)
                previewView.scaleX = zoomRatio
                previewView.scaleY = zoomRatio
            }
        }

        val buttonLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER

            addView(zoomOutButton)
            addView(zoomInButton)
            addView(qualityButton)
            addView(resolutionButton)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            addView(
                previewView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )

            addView(
                buttonLayout,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            addView(
                infoText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val infoButton = Button(this).apply {
            text = "i"
            textSize = 10f
            minWidth = 0
            minHeight = 0
            setPadding(8, 0, 8, 0)
            alpha = 0.65f

            setOnClickListener {
                showIpPopup(this)
            }
        }

        val root = FrameLayout(this).apply {
            addView(layout)

            addView(
                infoButton,
                FrameLayout.LayoutParams(
                    70,
                    70,
                    Gravity.BOTTOM or Gravity.END
                ).apply {
                    setMargins(0, 0, 18, 18)
                }
            )
        }

        setContentView(root)

        if (hasCameraPermission()) {
            startAll()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                100
            )
        }

    }
    @androidx.camera.core.ExperimentalGetImage
    private fun startAll() {
        startCamera()
        server = MjpegHttpServer(3588, frameStore).also {
            it.start()
        }

        localIpText = getLocalIpAddress() ?: "手机IP"

        infoText.text = """
            服务已启动
            
            浏览器测试：
            http://$localIpText:3588/
            
            MJPEG 视频流：
            http://$localIpText:3588/video
            
            OpenCV 读取这个 URL 即可。
            手机和电脑必须连接同一个 Wi-Fi。
        """.trimIndent()
    }

    @androidx.camera.core.ExperimentalGetImage
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val selectedSize = resolutionModes[resolutionIndex].second

            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        selectedSize,
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    val jpeg = imageProxyToJpeg(
                        imageProxy,
                        jpegQuality = jpegQuality
                    )
                    frameStore.update(jpeg)
                } catch (_: Exception) {
                } finally {
                    imageProxy.close()
                }
            }

            val selector = CameraSelector.DEFAULT_BACK_CAMERA

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this,
                selector,
                preview,
                analysis
            )

        }, ContextCompat.getMainExecutor(this))
    }

    private fun showIpPopup(anchor: View) {
        val popupText = TextView(this).apply {
            text = """
            IP: $localIpText
            http://$localIpText:3588/video
        """.trimIndent()

            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(18, 12, 18, 12)
            setBackgroundColor(Color.argb(170, 0, 0, 0))
        }

        val popup = PopupWindow(
            popupText,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            true
        )

        popup.isOutsideTouchable = true
        popup.elevation = 8f
        popup.showAsDropDown(anchor, -260, -160)
    }

    @androidx.camera.core.ExperimentalGetImage
    private fun imageProxyToJpeg(
        imageProxy: ImageProxy,
        jpegQuality: Int
    ): ByteArray {
        val image = imageProxy.image ?: return ByteArray(0)

        val nv21 = yuv420888ToNv21(image)

        val yuvImage = YuvImage(
            nv21,
            ImageFormat.NV21,
            image.width,
            image.height,
            null
        )

        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(
            Rect(0, 0, image.width, image.height),
            jpegQuality,
            out
        )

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

        copyPlane(
            yPlane.buffer,
            yPlane.rowStride,
            yPlane.pixelStride,
            width,
            height,
            nv21,
            0,
            1
        )

        var offset = ySize

        val chromaHeight = height / 2
        val chromaWidth = width / 2

        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        for (row in 0 until chromaHeight) {
            for (col in 0 until chromaWidth) {
                val vIndex = row * vPlane.rowStride + col * vPlane.pixelStride
                val uIndex = row * uPlane.rowStride + col * uPlane.pixelStride

                nv21[offset++] = vBuffer.get(vIndex)
                nv21[offset++] = uBuffer.get(uIndex)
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

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    @androidx.camera.core.ExperimentalGetImage
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (
            requestCode == 100 &&
            grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        ) {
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