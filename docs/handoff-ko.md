# Sightline 한국어판 개발 인수인계

2026년 12월 27일 기준. 사용자는 토큰 사용량 때문에 개발을 잠시 멈추고 이 문서만 남기기로 했다. 다음 개발은 사용자가 재개를 요청할 때 시작한다.

## 제품 방향

카메라 설정을 잘 모르는 사람도 친구나 연인의 인물 사진을 쉽게 찍도록 돕는다. 앱을 열고 장면을 고르면 촬영 비율과 가이드가 맞춰지고, 촬영자가 지금 할 동작 한 가지를 한국어로 알려 주는 흐름을 목표로 한다.

사용자는 프로 카메라를 빼는 쪽을 선호한다. 다음 작업에서는 **첫 화면에서 프로 카메라라는 이름과 복잡한 조작을 걷어내고 인스타 구도를 바로 고르게 하는 안**을 우선한다. 현재 인스타 모드가 프로 카메라 내부에 있어 화면을 통째로 삭제하면 이번에 만든 기능과 촬영·암실 연결도 사라진다. 내부 촬영 기능을 재사용하고 수동 노출, RAW, 렌즈 정보 등은 기본 화면에서 숨기는 방향을 제안한다. 고급 기능의 영구 삭제 여부는 미정이다.

## 어디에서 이어갈까

- 맥 작업 폴더는 `/Users/minseong/study/sightline-ko`다. 현재 프로젝트의 Git 설정에서 확인한 [개인 포크](https://github.com/iamminseongKim/Sightline)와 [원본](https://github.com/Omar-Elwazeery/Sightline)을 각각 `origin`, `upstream`으로 사용한다. 이전 대화에 저장소 주소와 커밋 표기가 달라 실제 작업 전 `git remote -v`와 `git log -4 --oneline`으로 재확인한다.
- 현재 [feature/instagram-mode](https://github.com/iamminseongKim/Sightline/tree/feature/instagram-mode) 브랜치의 `1faeabb`에서 이어간다. 한국어와 성능 변경이 이미 포함돼 있다. `main`에는 병합 전이다.
- 앱은 Kotlin, Compose, CameraX, ML Kit, LiteRT, OpenGL ES를 사용한다. 사진 분석은 기기에서 수행한다. 앱 ID는 `com.sightline.app`, 버전은 2.2.2, 최소 API 26, 컴파일·대상 API 36이다.

## 현재 구현과 검증 범위

| 영역 | 동작과 확인할 점 |
| --- | --- |
| 한국어 | 첫 실행, 카메라, 코칭, 포즈, 암실, 평가, 알림을 번역했다. Android 13 이상은 앱별 언어 설정에서 한국어와 영어를 선택할 수 있다. 동적 안내는 원문에 따라 번역하므로 새 코칭 문구를 추가할 때 양쪽 언어를 확인한다. |
| 인스타 | 프로 카메라 상단의 ‘인스타’로 진입한다. 인물 4:5는 눈과 시선 여백, 전신 3:4는 머리와 발끝, 카페 1:1은 사물 두 개의 대각선 배치를 안내한다. 스토리와 릴스 표지는 9:16 사진에 글자·버튼 예상 영역을 표시한다. 음영은 참고용이다. RAW 사용 중에는 진입 전에 끄도록 안내한다. |
| 촬영 | 다섯 프리셋의 미리보기 비율과 한국어 안내, 종료 시 기존 3:4·삼분할 복귀를 폰에서 확인했다. 실제 셔터, 저장한 JPEG의 크기와 방향, 암실 내보내기, 인스타 업로드 결과는 미검증이다. |
| AI | 기존 실시간 구도 코치, 포즈 감지 및 추천이 있다. 인스타의 원과 선은 고정 가이드다. 관절과 가이드 간 거리를 계산해 실시간으로 지시하는 기능이 다음 목표다. |
| 성능 | 구도 계산, 프레임 버퍼 재사용, AI 호출 주기와 암실 곡선 캐시를 개선했다. 이전 인스타 빌드에서 단위 테스트 130개 통과, lint 오류 0개·경고 148개였다. |

### 실기기 성능 기록

한글화 버전과 성능 개선 버전을 후면 카메라에서 교대로 각 5회 실행했다. 실행당 약 4초 예열 후 8초 측정한 디버그 빌드 결과다. 분석 입력은 480×640이었다. 아래 값은 실행별 측정값의 중앙값이다.

| 항목 | 한글화 버전 | 성능 개선 버전 |
| --- | ---: | ---: |
| 구도 계산 | 51.02 ms | 30.25 ms |
| 분석 프레임 처리 전체 | 61.22 ms | 53.66 ms |
| 구도 계산 후 AI 결과 대기 | 2.64 ms | 19.95 ms |
| 분석 빈도 | 초당 7.53회 | 초당 7.57회 |
| 프로세스 CPU 사용률 (코어 합산) | 154.0% | 137.2% |
| 메모리 PSS | 338 MiB | 352 MiB |

미리보기는 일부 실행에서 약 30fps였다. AI 감지와 구도 계산은 동시에 진행되므로 대기 시간은 감지 전체 시간과 다르다. USB 충전 중 배터리 온도가 최초 연결 27.1°C에서 종료 후 38.4°C까지 올라갔다. 발열과 장면 변화의 영향을 받았고 배터리 소모량은 미측정이다. 위 수치는 인스타 모드 추가 전 기록이다. 이전 비교용 로그는 임시 빌드에만 있었고 현재 앱에서는 [실기기 추적 방법](performance-ko.md)을 따른다.

## 다음 개발 순서

1. **촬영 화면 단순화** — 첫 화면에서 구도 선택, 줌, 셔터, 갤러리를 바로 찾을 수 있게 한다. 기존 오버레이와 암실로 진입하는 경로, 첫 실행 권한 안내, 촬영 후 편집 흐름을 확인한다. 한국어 가이드에 있는 ‘프로 카메라’ 표현도 함께 고친다.
2. **전신 인생샷 코치** — 인스타 전신 선택 시 기존 ML Kit 포즈 감지를 켠다. 현재는 포즈 모드 또는 선택한 포즈 ID가 있을 때만 켜진다. 얼굴·발목의 신뢰도와 화면 내 위치를 확인하고 미리보기 중앙 크롭, 회전, 전면 좌우 반전을 반영한다. 발끝이 잘리면 ‘한 걸음 뒤로 가세요’, 정렬되면 ‘지금 찍으세요’처럼 한 번에 한 문장만 표시한다. 인식이 불안정할 때는 안내가 깜빡이지 않게 한다.
3. **촬영 결과 검증** — 사용자 동의하에 테스트 장면을 촬영해 미리보기와 저장본의 잘림, 방향, 가이드가 사진에 찍히는지 확인한다. 기존 JPEG 보정 경로는 비율 오차 5%까지 허용한다. 4:5, 3:4, 1:1, 9:16 각각의 실제 저장 치수를 검사한다.
4. **후속 후보** — 레퍼런스 사진 구도 따라 하기, 여행·여름·필름 느낌의 색보정 프리셋, 음성 코칭. AI 대기 시간과 메모리도 같은 기기에서 재측정한다.

## 코드 진입점

아래 경로는 `app/src/main/java/com/sightline/app/` 기준이다.

| 파일 | 확인할 부분 |
| --- | --- |
| `MainActivity.kt` | `HomeTab.PRO_CAM`이 기본 화면이다. 촬영 후 암실 이동과 하단 탭 복귀를 담당한다. |
| `camera/ProCameraScreen.kt`, `camera/ProCameraTopBars.kt`, `camera/ProCameraBottomDeck.kt` | 촬영 상태와 상하단 조작, 모드 전환 |
| `camera/InstagramGuide.kt`, `camera/ProCameraViewfinder.kt` | 프리셋, 안내선, 미리보기 크기와 오버레이 표시 조건 |
| `camera/ProCameraController.kt` | CameraX 바인딩, `CaptureAspect`, `ensureAspectCrop`, 셔터와 저장 |
| `ai/SceneAnalyzer.kt`, `ai/PoseAlignmentScorer.kt`, `ai/FramingCoachEngine.kt` | 관절 좌표, 포즈 비교, 촬영 안내 생성 |
| `ui/CoachHeadline.kt`, `ui/DisplayText.kt` | 동적 안내 번역. 고정 문구는 `app/src/main/res/values/strings.xml`과 `values-ko/strings.xml`에 함께 등록한다. |

## 맥에서 Android 빌드 및 USB 연동

이 맥에서는 프로젝트 안의 Android SDK를 사용한다. `local.properties`의 `sdk.dir`은 로컬 경로다. 이전 빌드는 JDK 21로 실행했고 Java 호환 수준은 17이다. 세션을 새로 열면 아래 명령으로 작업 위치와 ADB 경로를 잡는다.

```zsh
cd /Users/minseong/study/sightline-ko
git status -sb
git remote -v
export ANDROID_HOME="$PWD/.gradle/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
java -version
adb devices -l
```

- 문서 작성 시 삼성 SM-S948N, Android 17 한 대가 ADB에서 `device`로 표시됐고 앱 설치를 확인했다. 다시 연결할 때마다 현재 상태를 확인한다.
- 갤럭시에서 설정 → 휴대전화 정보 → 소프트웨어 정보 → 빌드번호 7번 터치 → 개발자 옵션 → USB 디버깅을 켠다. 맥에 데이터 케이블로 직접 연결하고 잠금을 푼 뒤 맥의 액세서리 연결과 폰의 USB 디버깅을 허용한다.
- 목록이 비면 케이블과 USB 포트를 확인하고 폰에서 파일 전송을 선택한다. `unauthorized`면 폰의 디버깅 승인 창을 확인한다. 여러 대면 아래 명령의 `adb` 뒤에 `-s 기기일련번호`를 넣는다.

### 빌드와 업데이트

```zsh
bash gradlew testDebugUnitTest assembleDebug lintDebug
adb shell getprop ro.product.model
adb shell pm path com.sightline.app
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.sightline.app/.MainActivity
```

`-r`은 기존 서명이 같은 앱의 데이터를 유지하며 업데이트한다. 서명 충돌 시 설치된 버전과 서명 키를 확인한다. 앱 삭제나 데이터 초기화는 편집 기록을 지울 수 있어 사용자 승인 후 진행한다. 앱 카메라는 ‘앱 사용 중에만 허용’을 선택한다. 기본 카메라 오버레이를 켤 때는 다른 앱 위에 표시와 화면 캡처 동의가 별도로 필요하다. 이전 폰 설치 승인은 인스타 모드 업데이트까지였고 실기기 테스트는 셔터를 누르지 않고 진행했다.

### 실기기 확인 명령

```zsh
adb shell dumpsys meminfo com.sightline.app | rg 'TOTAL PSS'
adb shell dumpsys gfxinfo com.sightline.app | rg 'Total frames rendered|Janky frames'
adb shell dumpsys battery | rg '^  (temperature|level):'
adb shell dumpsys thermalservice | rg 'Thermal Status'
adb shell am force-stop com.sightline.app
```

배터리 온도는 표시값을 10으로 나누면 °C다. `gfxinfo`는 앱 UI 렌더링 통계다. 카메라 미리보기 FPS는 SurfaceFlinger의 카메라 SurfaceView 표시 시각으로 별도 확인한다. 테스트가 끝나면 마지막 명령으로 앱을 종료한다.
