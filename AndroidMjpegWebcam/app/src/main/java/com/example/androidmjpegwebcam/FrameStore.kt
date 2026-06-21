package com.example.androidmjpegwebcam

class FrameStore {
    private val lock = Object()
    private var latestJpeg: ByteArray? = null

    fun update(jpeg: ByteArray) {
        if (jpeg.isEmpty()) return
        synchronized(lock) {
            latestJpeg = jpeg
            lock.notifyAll()
        }
    }

    fun waitForFrame(): ByteArray {
        synchronized(lock) {
            while (latestJpeg == null) {
                lock.wait()
            }
            return latestJpeg!!
        }
    }
}
