# Android MJPEG Webcam

Turn an Android phone into a lightweight wireless MJPEG camera for browsers, OpenCV, and other video-processing clients.

The app runs entirely on the phone: it captures frames from the rear camera, compresses them as JPEG images, and serves them through a built-in HTTP server. No cloud service or desktop companion application is required.

## Features

- Live MJPEG streaming over the local network
- Browser preview page
- Three selectable stream resolutions
- Three selectable JPEG quality levels
- On-screen preview zoom from 0.5× to 3.0×
- Quick stream-address popup
- CameraX frame capture with latest-frame backpressure
- Multiple simultaneous HTTP clients

## How It Works

1. CameraX captures frames from the rear camera in `YUV_420_888` format.
2. Each frame is converted to NV21 and compressed into a JPEG image.
3. The most recent JPEG is kept in memory, replacing older frames when processing falls behind.
4. The embedded HTTP server sends the JPEG sequence as a `multipart/x-mixed-replace` MJPEG stream.
5. A browser, OpenCV, or another MJPEG-compatible client connects directly to the phone over the local network.

The server sends frames at approximately 25 FPS. Actual resolution may vary slightly if the device camera does not support the selected size exactly.

## Stream Modes

### Resolution

| Mode | Requested resolution |
| --- | --- |
| Smooth | 640 × 360 |
| Standard | 960 × 540 |
| HD | 1280 × 720 |

The default is **Standard**. Changing the resolution restarts the CameraX preview and analysis pipeline.

### JPEG Quality

| Mode | JPEG quality |
| --- | ---: |
| Smooth | 40 |
| Standard | 65 |
| HD | 85 |

The default is **Standard**. Lower quality uses less bandwidth; higher quality preserves more image detail.

> The zoom buttons currently scale the on-screen preview only. They do not crop or zoom the MJPEG frames sent to clients.

## Requirements

- Android 7.0 (API 24) or newer
- A rear-facing camera
- The phone and receiving device connected to the same Wi-Fi or local network
- Camera permission granted to the app
- A network that allows devices to communicate with each other

## Quick Start

### 1. Install the APK

A prebuilt release APK is available at [`release/app-release.apk`](release/app-release.apk).

Install it with ADB:

```bash
adb install release/app-release.apk
```

To replace an existing installation while keeping its app data, use:

```bash
adb install -r release/app-release.apk
```

You can also copy the APK to the phone and open it there. Android may ask you to allow installation from that source.

### 2. Start the Camera Server

1. Connect the phone and receiving device to the same Wi-Fi network.
2. Open **Android MJPEG Webcam**.
3. Allow camera access when prompted.
4. Keep the app open; the camera and HTTP server start automatically.
5. Tap the information button in the lower-right corner to view the phone IP address and stream URL.

Use the controls below the preview to adjust preview zoom, JPEG quality, and stream resolution. Quality and resolution settings cycle through the three available modes.

### 3. Open the Stream

Replace `PHONE_IP` with the address shown by the app.

Browser preview:

```text
http://PHONE_IP:3588/
```

Raw MJPEG stream:

```text
http://PHONE_IP:3588/video
```

For example:

```text
http://192.168.1.100:3588/video
```

## Use with OpenCV

Install OpenCV for Python:

```bash
pip install opencv-python
```

Create a client script and replace the example IP address with the one shown by the app:

```python
import cv2

stream_url = "http://192.168.1.100:3588/video"
capture = cv2.VideoCapture(stream_url)

if not capture.isOpened():
    raise RuntimeError("Could not open the MJPEG stream")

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

Press **Q** to close the preview window.

## Build from Source

The Android project is located in [`AndroidMjpegWebcam`](AndroidMjpegWebcam).

### Android Studio

1. Open the `AndroidMjpegWebcam` directory in Android Studio.
2. Allow Gradle to sync and download dependencies.
3. Connect an Android device with USB debugging enabled.
4. Select the `app` configuration and click **Run**.

### Command Line

From the Android project directory, build a debug APK with the included Gradle Wrapper.

Windows:

```powershell
cd AndroidMjpegWebcam
.\gradlew.bat assembleDebug
```

macOS or Linux:

```bash
cd AndroidMjpegWebcam
./gradlew assembleDebug
```

The debug APK is generated under:

```text
AndroidMjpegWebcam/app/build/outputs/apk/debug/
```

The project currently uses Android Gradle Plugin 9.2.1, Gradle 9.4.1, CameraX 1.5.0, compile SDK 36.1, target SDK 36, and minimum SDK 24.

## Troubleshooting

### The preview page does not open

- Confirm that both devices are connected to the same local network.
- Use the phone IP shown in the app, not `localhost` or the computer IP.
- Confirm that the URL uses port `3588`.
- Disable VPNs that route or isolate local traffic.
- Avoid guest Wi-Fi networks with client isolation enabled.
- Keep the app open; the server stops when the activity is destroyed.

### The stream is slow or unstable

- Select a lower resolution or JPEG quality mode.
- Move both devices closer to the Wi-Fi access point.
- Try a less congested network.
- Remember that MJPEG sends complete JPEG images continuously and uses more bandwidth than inter-frame codecs such as H.264.

### OpenCV cannot read the stream

- Test the browser preview page first.
- Verify that the URL ends with `/video`.
- Confirm that the phone IP has not changed since the client was configured.
- Check whether a firewall or access-point setting blocks port `3588`.

## Security

The HTTP server has no authentication or encryption. Anyone who can reach the phone on port `3588` can view the stream. Use the app only on a trusted local network and close it when streaming is no longer needed.

Video is served directly from the phone and is not uploaded to a cloud service by this project.

## Project Layout

```text
AndroidMjpegWebcam/
├── app/                  Android application module
├── gradle/               Version catalog and Gradle Wrapper files
├── gradlew               Gradle Wrapper for macOS and Linux
└── gradlew.bat           Gradle Wrapper for Windows
release/
└── app-release.apk       Prebuilt release APK
```
