import cv2

# 改成你手机App界面显示的地址
URL = "http://192.168.1.100:8080/video"

cap = cv2.VideoCapture(URL)

if not cap.isOpened():
    raise RuntimeError("打不开视频流。确认手机和电脑在同一Wi-Fi，并检查URL。")

while True:
    ret, frame = cap.read()
    if not ret:
        print("读取失败，正在重试...")
        continue

    # 示例图像处理：灰度 + 边缘检测
    gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
    edges = cv2.Canny(gray, 80, 160)

    cv2.imshow("Android Camera", frame)
    cv2.imshow("Edges", edges)

    if cv2.waitKey(1) & 0xFF == ord("q"):
        break

cap.release()
cv2.destroyAllWindows()
