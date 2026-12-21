# CheckMemo
memo widget with special check icon

체크 메모: 메모와 체크 항목을 홈 화면 위젯에서 바로 관리하는 안드로이드 앱이에요. Android 12 이상에서 동작해요.

## 바로 설치하기

빌드된 APK는 [`release/CheckMemo-1.0.apk`](release/CheckMemo-1.0.apk)에 있어요.

1. 휴대폰에서 이 파일을 내려받아 눌러 설치해요. "출처를 알 수 없는 앱" 허용을 물으면 허용해요.
   - 개인용 테스트 서명이라 Play 프로텍트 경고가 뜰 수 있어요. '무시하고 설치'를 누르면 돼요.
2. 앱을 열고 **홈 화면에 위젯 추가**를 누르거나, 홈 화면을 길게 눌러 위젯 목록에서 '체크 메모'를 추가해요.

## 직접 빌드하기 (Android Studio)

1. [Android Studio](https://developer.android.com/studio)를 설치해요.
2. Android Studio에서 **Open**을 누르고 이 저장소 폴더를 열어요.
3. 아래쪽에서 Gradle 동기화(sync)가 끝날 때까지 기다려요. 처음에는 필요한 도구를 내려받느라 몇 분 걸려요.
4. 메뉴에서 **Build → Build App Bundle(s) / APK(s) → Build APK(s)** 를 눌러요.
5. 결과물은 `app/build/outputs/apk/debug/app-debug.apk`에 생겨요.

명령줄에서는 `./gradlew assembleDebug`로 빌드할 수 있어요. 이때 `local.properties`에 Android SDK 경로(`sdk.dir=...`)가 있어야 해요.

## 쓰는 방법

- **＋**: 입력창이 열려요. 맨 위에서 *일반 메모* 또는 *체크리스트*를 골라요.
  - 체크리스트는 *기본(☐/☑)*, *있음/없음*, *커스텀* 중에서 고를 수 있어요.
  - 커스텀은 체크했을 때와 해제했을 때 보여 줄 글자를 직접 적어요. 최대 6자까지 쓸 수 있어요.
  - 다음에 ＋를 누르면 지난번에 고른 유형으로 열려요.
- **체크 항목 누르기**: 체크와 해제가 바로 바뀌어요.
- **연필 버튼**: 편집 모드로 들어가요.
  - ✕ 삭제, ↑↓ 순서 바꾸기를 할 수 있어요.
  - 글자를 누르면 기존 내용이 채워진 입력창이 열려요.
  - 맨 위의 *되돌리기*로 삭제나 수정을 취소해요.
  - 팔레트 버튼으로 테마(아이보리, 화이트, 세이지, 블루)를 바꿔요.
  - ✓ 버튼으로 편집 모드를 끝내요.

## 데이터

메모는 이 앱 안에만 저장돼요. 앱을 지우면 메모도 함께 지워져요.

## 프로젝트 구성

- `app/src/main/java/com/checkmemo/widget/`
  - `MemoWidget.java`: 위젯 화면과 탭 처리
  - `AddActivity.java`: 입력창
  - `ActionActivity.java`: 편집 모드에서 행을 눌렀을 때 거쳐 가는 보이지 않는 화면
  - `Store.java`: 저장
  - `Th.java`: 테마
  - `MainActivity.java`: 앱 첫 화면
- `app/src/main/res/`: 레이아웃, 아이콘, 테마 색상 (`values/colors.xml`은 낮, `values-night/colors.xml`은 다크 모드)
- `release/`: 빌드된 APK
