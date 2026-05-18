# Hero Pose Challenge

Android에서 최대 4명의 사람을 동시에 감지하고, 실시간 카메라 화면 위에 Skeleton Overlay를 그리는 채용 과제 제출용 프로젝트입니다.

이 프로젝트는 단순히 샘플 코드를 붙인 앱이 아니라, 과제 요구사항인 **다중 인원 Pose Detection**, **실시간 처리**, **Android 카메라 파이프라인**, **온디바이스 추론**, **실기기 실행 검증**까지 한 번에 확인할 수 있도록 구성했습니다.

## 과제 요구사항 대응

| 요구사항 | 구현 내용 |
| --- | --- |
| Android 앱 | Java 기반 네이티브 Android 프로젝트 |
| 최대 4인 동시 Pose Detection | MoveNet MultiPose 결과 중 confidence 상위 4명 렌더링 |
| 사람 움직임 실시간 detect | CameraX `ImageAnalysis`로 프레임 분석 |
| Skeleton Overlay 출력 | 커스텀 `PoseOverlay` View에서 keypoint, joint line, bounding box 렌더링 |
| 빌드 가능 코드 제출 | Gradle wrapper 포함, `./gradlew assembleDebug` 검증 완료 |

## 핵심 구현

- `CameraX`로 실시간 카메라 프리뷰와 분석 프레임을 분리했습니다.
- `TensorFlow Lite MoveNet MultiPose Lightning` 모델을 앱 assets에 포함해 네트워크 없이 온디바이스로 추론합니다.
- 모델 출력 `[1, 6, 56]`을 파싱해 사람별 17개 keypoint와 person score를 추출합니다.
- 최대 6명까지 나오는 모델 결과를 score 기준으로 정렬하고, 과제 요구에 맞게 상위 4명만 표시합니다.
- 프론트 카메라 미러링과 프리뷰 `FILL_CENTER` 스케일을 고려해 overlay 좌표계를 보정했습니다.
- FPS, latency, 감지 인원 수를 화면 상단에 표시해 실시간 동작 상태를 바로 확인할 수 있습니다.
- Flip/Pause 컨트롤을 넣어 실기기 테스트가 쉽도록 했습니다.

## 기술 선택 이유

ML Kit Pose Detection은 일반적으로 단일 인물 중심의 사용 사례에 적합합니다. 이번 과제는 “최대 4인 동시 Pose Detection”이 핵심이므로, 다중 인물 검출을 직접 지원하는 **MoveNet MultiPose**를 선택했습니다.

CameraX는 Android 카메라 호환성을 확보하면서 프리뷰와 분석 파이프라인을 안정적으로 구성할 수 있어 과제 앱에 적합했습니다. UI는 별도 프레임워크 없이 Android View 기반으로 구현해, 평가자가 앱 구조를 빠르게 읽고 빌드할 수 있게 했습니다.

## 주요 파일

| 파일 | 역할 |
| --- | --- |
| `app/src/main/java/com/herochallenge/pose/MainActivity.java` | 카메라 권한, CameraX 바인딩, 분석 루프, UI 상태 관리 |
| `app/src/main/java/com/herochallenge/pose/MovenetPoseDetector.java` | TFLite 모델 로딩, 입력 전처리, 추론 결과 파싱 |
| `app/src/main/java/com/herochallenge/pose/PoseOverlay.java` | Skeleton, keypoint, bounding box overlay 렌더링 |
| `app/src/main/java/com/herochallenge/pose/CameraFrameConverter.java` | CameraX YUV 프레임을 Bitmap으로 변환 |
| `app/src/main/assets/movenet_multipose_lightning.tflite` | 온디바이스 MoveNet MultiPose 모델 |

## 실행 방법

Android Studio에서 프로젝트를 열거나, 터미널에서 아래 명령어를 실행하면 됩니다.

```bash
./gradlew assembleDebug
```

생성되는 APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

앱 실행 시 카메라 권한을 허용하면 바로 실시간 Pose Detection이 시작됩니다.

## 검증 결과

- `./gradlew assembleDebug` 빌드 성공
- Android 실기기 설치 및 실행 확인
- 카메라 프리뷰, FPS 표시, skeleton overlay 동작 확인
- 최근 실행 로그 기준 앱 크래시 없음

테스트 환경에서는 약 10 FPS 내외로 동작했습니다. 실제 성능은 기기 성능, 조명, 카메라 해상도, 화면 내 인원 수에 따라 달라질 수 있습니다.

## 제가 이 과제로 보여드리고 싶은 점

이 과제에서 가장 중요하게 본 것은 “보이는 결과물”뿐 아니라, 실시간 앱에서 문제가 생기기 쉬운 지점들을 끝까지 닫는 것이었습니다.

- 요구사항을 읽고 단일 인물 모델이 아닌 다중 인물 모델을 선택했습니다.
- 카메라 프레임, 모델 입력, overlay 좌표계가 서로 어긋나지 않도록 변환 흐름을 분리했습니다.
- 모델 추론과 UI 업데이트를 분리해 메인 스레드 부담을 줄였습니다.
- 빌드 가능한 Gradle 프로젝트, 포함된 모델 asset, 실기기 검증까지 제출 가능한 상태로 마무리했습니다.

짧은 과제 안에서도 제품 코드처럼 읽히는 구조, 실행 가능한 결과물, 기술 선택의 이유를 함께 남기려 했습니다.

## 개선 가능 지점

실제 서비스 수준으로 확장한다면 다음 작업을 우선 적용하겠습니다.

- YUV 프레임을 Bitmap/JPEG 변환 없이 직접 전처리해 latency 개선
- NNAPI 또는 GPU Delegate 적용 옵션 추가
- keypoint smoothing으로 skeleton 흔들림 감소
- 여러 사람 간 ID tracking 추가
- 테스트용 샘플 영상 기반 regression test 구성
