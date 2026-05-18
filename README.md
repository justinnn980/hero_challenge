# Hero Pose Challenge

Android sample app for real-time multi-person pose detection. It uses CameraX for live camera frames and TensorFlow Lite MoveNet MultiPose Lightning for skeleton overlay rendering.

## Features

- Live Android camera preview
- Up to 4 people drawn at once from the MoveNet MultiPose model
- 17 COCO body keypoints and skeleton edges
- Front/back camera switching
- On-screen FPS, latency, and detection count
- Fully on-device inference; no video frames are uploaded

## Tech Stack

- Java
- CameraX
- TensorFlow Lite
- MoveNet MultiPose Lightning

## Build

1. Open this folder in Android Studio.
2. Make sure `app/src/main/assets/movenet_multipose_lightning.tflite` exists.
3. Run:

```bash
./gradlew assembleDebug
```

The app requests camera permission on launch. Stand 3-6 ft from the camera for best detection quality.

## Model

The app expects the TensorFlow Lite model asset at:

```text
app/src/main/assets/movenet_multipose_lightning.tflite
```

The model output shape is `[1, 6, 56]`; this sample sorts detections by person confidence and renders the top 4.
