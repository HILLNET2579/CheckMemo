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

- **위젯의 빈 곳**: 누르면 앱 열기 (일반 메모는 눌러도 반응 없음)
- **위젯 제목**: 문서 선택창. 위젯마다 다른 문서를 고르거나 새 문서를 만들 수 있음
  - 문서 이름 변경과 삭제는 앱에서 진행
- **앱에서 문서 관리**
  - 문서나 항목을 왼쪽으로 밀면 삭제, 오른쪽으로 밀면 수정. 설정(톱니바퀴)의 *스와이프 설정*에서 동작과 미는 거리 변경
  - 문서 안에서 맨 위의 이름을 누르면 그 자리에서 이름 변경
  - 항목의 글자를 누르면 바로 수정, 연필 버튼을 누르면 종류와 D-day까지 수정
  - 항목을 꾹 누르거나, 누른 채 아래로 밀거나, 왼쪽 세 줄 아이콘을 끌어 순서 변경. 꾹 누르는 시간은 설정의 *반응 속도*에서 변경
  - 항목의 연필과 휴지통 버튼은 설정의 *항목 버튼 표시*에서 각각 숨기기
  - 설정의 *내보내기*로 모든 문서를 파일로 저장하고 *불러오기*로 합치거나 바꾸기
- **＋**: 입력창 버튼. 맨 위에서 *일반 메모* 또는 *체크리스트* 성택
  - 체크리스트는 *기본(☐/☑)*, *있음/없음*, *커스텀* 중 1택
  - 커스텀은 체크했을 때와 해제했을 때 보여 줄 글자를 직접 입력(최대 6자)
  - 이전 입력이 저장되어 다음에 ＋를 누르면 마지막 선택 표시
- **D-day**: 입력창의 *고급 → D-day*에서 목표일을 고르면 남은 일수(D-3, D-DAY, D+2)를 표시. 일반 메모는 글자 왼쪽의 상자, 체크 항목은 오른쪽의 흐린 글자
  - *목표일 다음 날 자동 삭제*를 켜면 다음 날 자동으로 삭제. *되돌리기*로 복구 가능
  - 날짜가 바뀐 뒤 표시가 갱신되기까지 최대 1시간 정도 걸릴 수 있음
- **체크 항목 누르기**: 체크와 해제 토글
  - 체크와 해제는 기본 체크박스 또는 선택한 텍스트가 각각 표시
- **연필 버튼**: 편집 모드 전환
  - 휴지통: 삭제, ↑↓: 순서 바꾸기
  - 글자를 누르면 기존 내용이 채워진 입력창 표시
  - 맨 위의 *되돌리기*로 삭제나 수정을 취소 가능
  - 팔레트 버튼으로 테마 설정. 프리셋(아이보리, 화이트, 세이지, 블루) 또는 커스텀(배경, 글자, 강조 색을 팔레트나 색상 코드로 지정)
  - 테마 설정은 앱의 설정에서도 열 수 있음
  - ✓ 버튼으로 편집 저장 및 편집 모드 마침

## 데이터

메모는 이 앱 안에 저장됩니다. 동기화를 켜지 않은 상태에서 앱을 지우면 메모도 함께 지워집니다.

앱의 **설정 → 드라이브 동기화**를 연결하면 내 드라이브의 앱 전용 숨김 공간에도 저장되고, 같은 계정을 연결한 기기끼리 메모를 공유합니다.

- 앱은 이 전용 공간 외의 드라이브 파일에 접근할 수 없습니다.
- 같은 항목을 여러 기기에서 고치면 마지막에 고친 내용이 남습니다. 기기 시계가 틀리면 순서가 바뀔 수 있습니다.
- 테마와 위젯별 문서 선택은 기기마다 따로 저장됩니다.
- 직접 빌드한 앱에서 동기화를 쓰려면 [구글 드라이브 설정](docs/google-drive-setup.md)이 필요합니다.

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
  - `DocPickActivity.java`: 문서 선택창
  - `ThemeActivity.java`: 테마 설정창
  - `MemoActivity.java`, `ScreenActivity.java`: 화면들이 함께 쓰는 색과 부품
  - `Store.java`: 저장
  - `State.java`: 저장되는 데이터와 그 변경 (`DDay.java`: 목표일, `Palette.java`: 커스텀 색)
  - `SyncWorker.java`, `DriveClient.java`, `Merge.java`: 동기화
  - `Th.java`: 테마
  - `MainActivity.java`: 앱 첫 화면 (문서 관리)
  - `DocActivity.java`: 앱에서 문서 하나를 수정하는 화면
  - `MenuActivity.java`: 설정 화면. 스와이프, 항목 버튼 표시, 반응 속도, 내보내기와 불러오기 (`Backup.java`: 파일 내용)
  - `RowList.java`: 밀기와 끌기가 되는 목록
  - `SyncActivity.java`: 드라이브 동기화 창
- `app/src/test/`: 단위 테스트. `./gradlew testDebugUnitTest`로 실행
- `app/src/main/res/`: 레이아웃, 아이콘, 테마 색상 (`values/colors.xml`은 낮, `values-night/colors.xml`은 다크 모드)
- `release/`: 빌드된 APK

## Notice
해당 프로젝트는 클로드를 활용하여 제작되었습니다

## 글꼴
앱 화면은 [Pretendard](https://github.com/orioncactus/pretendard) 1.3.9를 씁니다 (SIL Open Font License 1.1, `app/src/main/assets/pretendard-license.txt`). 위젯은 안드로이드 제한 때문에 시스템 글꼴로 표시됩니다.
