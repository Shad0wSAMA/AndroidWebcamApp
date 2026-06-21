import cv2

# Replace this with the address shown by the Android app.
URL = "http://192.168.1.100:8080/video"

cap = cv2.VideoCapture(URL)

if not cap.isOpened():
    raise RuntimeError(
        "Could not open the video stream. Confirm that the phone and computer "
        "are on the same Wi-Fi network and check the URL."
    )

while True:
    ret, frame = cap.read()
    if not ret:
        print("Could not read a frame; retrying...")
        continue

    # Example image processing: grayscale conversion and edge detection.
    gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
    edges = cv2.Canny(gray, 80, 160)

    cv2.imshow("Android Camera", frame)
    cv2.imshow("Edges", edges)

    if cv2.waitKey(1) & 0xFF == ord("q"):
        break

cap.release()
cv2.destroyAllWindows()
