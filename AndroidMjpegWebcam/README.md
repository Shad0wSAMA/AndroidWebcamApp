# Android MJPEG Webcam

Android 手机摄像头 -> 局域网 MJPEG HTTP 流 -> 电脑 OpenCV 读取。

手机端流地址：

```text
http://手机IP:8080/video
```

电脑端运行：

```bash
pip install opencv-python
python opencv_client.py
```
