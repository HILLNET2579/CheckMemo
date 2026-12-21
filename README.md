# CheckMemo
메모와 체크 항목을 홈 화면 위젯에서 바로 관리하는 안드로이드 앱입니다.

요구 스팩: Android 12 이상

## 바로 설치하기

최신버전: [Releases](https://github.com/HILLNET2579/CheckMemo/releases/latest)

1. 휴대폰에서 이 파일을 내려받아 눌러 설치 ("출처를 알 수 없는 앱" 설치 허용 필요)
   - 개인용 테스트 서명이라 Play 프로텍트 경고가 뜰 수 있습니다. '무시하고 설치' 눌러 진행 가능합니다.
2. 앱을 열고 **홈 화면에 위젯 추가**를 누르거나, 홈 화면을 길게 눌러 위젯 목록에서 '체크 메모'를 추가
3. 아래 사용방법 따라 자유롭게 사용

## 사용 방법

- **＋**: 입력창 버튼. 맨 위에서 *일반 메모* 또는 *체크리스트* 성택
  - 체크리스트는 *기본(☐/☑)*, *있음/없음*, *커스텀* 중 1택
  - 커스텀은 체크했을 때와 해제했을 때 보여 줄 글자를 직접 입력(최대 6자)
  - 이전 입력이 저장되어 다음에 ＋를 누르면 마지막 선택 표시
- **체크 항목 누르기**: 체크와 해제 토글
  - 체크와 해제는 기본 체크박스 또는 선택한 텍스트가 각각 표시
- **연필 버튼**: 편집 모드 전환
  - ✕: 삭제, ↑↓: 순서 바꾸기
  - 글자를 누르면 기존 내용이 채워진 입력창 표시
  - 맨 위의 *되돌리기*로 삭제나 수정을 취소 가능
  - 팔레트 버튼으로 테마(아이보리, 화이트, 세이지, 블루) 전환
  - ✓ 버튼으로 편집 저장 및 편집 모드 마침

## 데이터

메모는 이 앱 안에만 저장됩니다. 앱을 지우면 메모도 함께 지워집니다.

## 직접 빌드하기 (Android Studio)

1. [Android Studio](https://developer.android.com/studio)를 설치
2. Android Studio에서 **Open**을 누르고 이 저장소 폴더를 열기
3. 아래쪽에서 Gradle 동기화(sync)가 끝날 때까지 대기. 처음에는 필요한 도구를 내려받아 몇 분 소요
4. 메뉴에서 **Build → Build App Bundle(s) / APK(s) → Build APK(s)** 를 클릭
5. 결과물은 `app/build/outputs/apk/debug/app-debug.apk`

명령줄에서는 `./gradlew assembleDebug`로 빌드 가능. 이때 `local.properties`에 Android SDK 경로(`sdk.dir=...`) 필요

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

## Notice
해당 프로젝트는 클로드를 활용하야 제작되었습니다
