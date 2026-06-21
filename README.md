# Android MJPEG Webcam

Turn an Android phone into a simple wireless webcam for a browser, OpenCV, or any client that can read an MJPEG stream.

The app captures frames from the phone's rear camera, converts them to JPEG images, and serves them over a small HTTP server running directly on the phone. No cloud service or desktop companion application is required.

## How It Works

1. CameraX captures the rear-camera preview at a target resolution of 640 × 480.
2. Each `YUV_420_888` frame is converted to NV21 and compressed as a JPEG at quality 70.
3. The latest JPEG is stored in memory.
4. The built-in HTTP server sends those JPEGs as a `multipart/x-mixed-replace` MJPEG stream.
5. A browser, OpenCV, or another MJPEG-compatible client connects to the phone over the local network.

The stream is served at approximately 25 FPS on:

```text
http://PHONE_IP:8080/video
```

The root page provides a simple browser preview:

```text
http://PHONE_IP:8080/
```

## Requirements

- An Android device running Android 6.0 (API 23) or newer
- A rear-facing camera
- The phone and receiving device connected to the same Wi-Fi or local network
- Camera permission granted to the app
- Android Studio for building from source, or ADB for installing the included APK

## Quick Start

### 1. Install the App

An APK is included at [`release/PhoneWebcam.apk`](release/PhoneWebcam.apk). Install it with ADB:

```bash
adb install release/PhoneWebcam.apk
```

You can also copy the APK to the phone and open it there. Android may ask you to allow installation from that source.

### 2. Start the Webcam

1. Connect the phone and computer to the same Wi-Fi network.
2. Open **Android MJPEG Webcam**.
3. Allow camera access when prompted.
4. Keep the app open. The camera and HTTP server start automatically.
5. Note the IP address shown in the app, for example `192.168.1.100`.

Use the **+** and **-** buttons to control camera zoom.

### 3. View the Stream

Open this address in a browser, replacing the example IP with the address shown by the app:

```text
http://192.168.1.100:8080/
```

To access the raw MJPEG stream directly, use:

```text
http://192.168.1.100:8080/video
```

## Use with OpenCV

Install Python and OpenCV:

```bash
pip install opencv-python
```

Open [`AndroidMjpegWebcam/opencv_client.py`](AndroidMjpegWebcam/opencv_client.py), change `URL` to the address shown by the Android app, then run:

```bash
python AndroidMjpegWebcam/opencv_client.py
```

The example displays the original camera feed and a Canny edge-detection view. Press **Q** to close the windows.

A minimal OpenCV client looks like this:

```python
import cv2

capture = cv2.VideoCapture("http://192.168.1.100:8080/video")

while True:
    success, frame = capture.read()
    if not success:
        continue

    cv2.imshow("Android Webcam", frame)
    if cv2.waitKey(1) & 0xFF == ord("q"):
        break

capture.release()
cv2.destroyAllWindows()
```

## Build from Source

1. Open the [`AndroidMjpegWebcam`](AndroidMjpegWebcam) directory in Android Studio.
2. Allow Gradle to sync and download the Android dependencies.
3. Connect an Android device with USB debugging enabled.
4. Select the `app` configuration and click **Run**.

The project uses Kotlin, CameraX 1.5.0, a minimum SDK of 23, and a target SDK of 36.

## Troubleshooting

### The page does not open

- Confirm that both devices are on the same local network.
- Use the phone IP shown in the app, not `localhost` or the computer's IP.
- Check that port `8080` is not blocked by client isolation, a VPN, or firewall rules.
- Some guest Wi-Fi networks prevent devices from communicating with each other.
- Keep the app in the foreground; the server stops when the activity is destroyed.

### The stream is slow or unstable

- Move both devices closer to the Wi-Fi access point.
- Disconnect from a VPN or mobile-data-only connection.
- Try a less congested network.
- MJPEG sends complete JPEG images continuously, so it uses more bandwidth than codecs such as H.264.

### OpenCV cannot open the stream

- Test the root preview page in a browser first.
- Verify that the URL ends with `/video`.
- Confirm that the IP address in `opencv_client.py` matches the current phone IP.

## Security Notes

The server has no authentication or encryption. Anyone who can reach the phone on port `8080` can view the stream. Use it only on a trusted local network, and close the app when streaming is no longer needed. The stream is local HTTP traffic and is not uploaded to a cloud service by this project.

## Project Layout

```text
AndroidMjpegWebcam/
├── app/                  Android application source
├── opencv_client.py      Example desktop OpenCV client
└── README.md             Link to this documentation
release/
└── PhoneWebcam.apk       Prebuilt Android APK
```
