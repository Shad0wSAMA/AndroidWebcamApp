package com.example.androidmjpegwebcam

import java.io.BufferedOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import kotlin.concurrent.thread

class MjpegHttpServer(
    private val port: Int,
    private val frameStore: FrameStore
) {
    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null
    private val clients = Executors.newCachedThreadPool()

    fun start() {
        running = true
        thread(name = "mjpeg-http-server") {
            serverSocket = ServerSocket(port)
            while (running) {
                try {
                    val socket = serverSocket!!.accept()
                    clients.execute { handleClient(socket) }
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
        clients.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val input = s.getInputStream().bufferedReader()
            val firstLine = input.readLine() ?: return
            while (true) {
                val line = input.readLine() ?: break
                if (line.isEmpty()) break
            }

            val out = BufferedOutputStream(s.getOutputStream())

            if (firstLine.contains("GET /video")) {
                writeMjpegStream(out)
            } else {
                val html = """
                    <html>
                    <head><title>Android MJPEG Webcam</title></head>
                    <body>
                    <h2>Android MJPEG Webcam</h2>
                    <p>OpenCV URL: <code>/video</code></p>
                    <img src="/video" style="max-width:100%;height:auto;" />
                    </body>
                    </html>
                """.trimIndent().toByteArray()

                out.write("HTTP/1.1 200 OK\r\n".toByteArray())
                out.write("Content-Type: text/html; charset=utf-8\r\n".toByteArray())
                out.write("Content-Length: ${html.size}\r\n\r\n".toByteArray())
                out.write(html)
                out.flush()
            }
        }
    }

    private fun writeMjpegStream(out: BufferedOutputStream) {
        out.write("HTTP/1.1 200 OK\r\n".toByteArray())
        out.write("Cache-Control: no-cache\r\n".toByteArray())
        out.write("Pragma: no-cache\r\n".toByteArray())
        out.write("Connection: close\r\n".toByteArray())
        out.write("Content-Type: multipart/x-mixed-replace; boundary=frame\r\n\r\n".toByteArray())
        out.flush()

        while (running) {
            val jpeg = frameStore.waitForFrame()
            out.write("--frame\r\n".toByteArray())
            out.write("Content-Type: image/jpeg\r\n".toByteArray())
            out.write("Content-Length: ${jpeg.size}\r\n\r\n".toByteArray())
            out.write(jpeg)
            out.write("\r\n".toByteArray())
            out.flush()

            Thread.sleep(40) // 大约25 FPS；想更省电可改成 66 = 15 FPS
        }
    }
}
