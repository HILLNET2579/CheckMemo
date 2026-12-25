# 체크 메모 기능 추가 구현 계획

> **실행용 안내:** superpowers:subagent-driven-development 또는 superpowers:executing-plans로 작업 단위별로 진행한다.

**목표:** 문서, D-day, 커스텀 테마, 구글 드라이브 동기화를 추가한다.
**근거 문서:** `체크 메모.md`의 "추가할 기능". iOS와 데스크탑은 아직 미정이므로 제외한다.
**저장 위치:** 승인되면 이 계획을 `docs/2026-12-25-feature-plan.md`로 넣는 것이 첫 작업이다.
**구조:** JSON 상태를 다루는 순수 로직을 `State.java`로 분리해 PC에서 단위 테스트한다. `Store.java`는 불러오기와 저장만 맡는다.
**순서:** 문서 → D-day → 테마 → 동기화. 문서가 저장 구조를 바꾸므로 먼저 하고, 동기화는 구조가 굳은 뒤에 한다. 단계마다 따로 배포할 수 있다.

## 진행 상황 (2026-12-25)
- 작업 1~4와 화면 개편: 구현하고 에뮬레이터에서 확인함. 사용자가 직접 확인하는 중
- 작업 5(동기화): 코드와 단위 테스트까지 완료. **실제 계정 설정과 기기 간 확인은 배포 전 마지막 단계로 미룸**
- 첫 실행 튜토리얼: 할 일로만 기록함 (`체크 메모.md`)

## 확인이 필요한 결정 (답이 없으면 기본안대로)
1. 위젯마다 다른 문서를 표시한다. 편집 모드도 위젯별로 나눈다.
2. D-day는 별도 종류가 아니라 일반 메모와 체크 항목 모두에 붙이는 선택 옵션이다.
3. 자동 삭제된 항목도 "되돌리기"로 복구할 수 있다. 복구하면 자동 삭제는 꺼진다.
4. 커스텀 테마는 배경, 글자, 강조 3색을 고르고 나머지 색은 자동 계산한다. 다크 모드에서도 같은 색을 쓴다.
5. 위젯의 팔레트 버튼은 테마 순환 대신 테마 설정 화면을 연다.
6. 동기화 충돌은 항목별로 마지막에 수정한 쪽을 남긴다. 테마와 위젯별 문서 선택은 기기별로 둔다.

## 공통 제약
- Android 12(minSdk 31) 이상, Java 17, 현재 Gradle 8.9와 AGP 8.7.3을 유지한다. 버전 업그레이드는 섞지 않는다.
- 기존 사용자의 메모는 업데이트 후에도 그대로 보여야 한다.
- 새 화면은 지금처럼 XML 없이 코드로 만들고 `Th` 색상을 쓴다. 문구는 한국어, 화면은 미니멀하게.
- 새 라이브러리는 테스트용(JUnit, org.json)과 동기화용(play-services-auth, WorkManager)만 쓴다.
- 기능 브랜치에서 작업하고 작업 단위마다 커밋한다.

## 작업 1: 저장 구조 v2와 테스트 환경
- 파일: `State.java`, `app/src/test/java/com/checkmemo/widget/StateTest.java` 생성, `Store.java`, `app/build.gradle` 수정
- 구조: `{v:2, next, theme, docs:[{id, uid, name, mod, items, trash}]}`. 항목에 `uid`(UUID)와 `mod`(수정 시각 ms)를 추가한다. 순번 `id`는 기기끼리 겹치므로 동기화에는 `uid`를 쓴다.
- 제공: `State.migrate(JSONObject)`, `State.doc(JSONObject, long docId)`, `State.apply(JSONObject, long docId, String op, long itemId, long now)`
- [x] 실패하는 테스트 작성: v1 항목 3개와 휴지통이 "메모" 문서로 순서대로 이동, 두 번 변환해도 결과 동일, 빈 상태면 문서 1개, 토글·이동·삭제·되돌리기가 기존과 동일
- [x] 구현 후 `./gradlew testDebugUnitTest` 통과. 변환 전 원본은 `state_v1_backup` 키에 보관
- [x] JSON이 깨졌을 때 빈 상태로 덮어쓰지 않고 원본을 `state_broken` 키에 남기는지 테스트
- [x] 에뮬레이터에서 기존 앱 위에 덮어 설치해 메모 유지 확인, 커밋

## 작업 2: 문서 기능
- 파일: `DocPickActivity.java` 생성, `MemoWidget.java`, `AddActivity.java`, `ActionActivity.java`, `MainActivity.java`, `AndroidManifest.xml` 수정
- 위젯 제목에 문서 이름을 표시하고, 누르면 문서 선택과 "새 문서" 창을 연다. 이름 변경과 삭제는 앱 화면에서만 한다.
- 제공: `State.addDoc/renameDoc/deleteDoc`, `Store.widgetDoc(ctx, widgetId)`, `Store.setWidgetDoc(ctx, widgetId, docId)`
- 모든 위젯 인텐트에 `widgetId`를 넣고, data URI도 위젯마다 다르게 해 PendingIntent가 섞이지 않게 한다. `onDeleted`에서 위젯별 설정을 지운다.
- [x] 테스트: 추가, 이름 변경, 빈 이름 거부, 마지막 문서 삭제 거부, 표시 중인 문서를 삭제하면 첫 문서로 대체
- [x] 구현. 문서 삭제 전에는 항목 수를 알려 주는 확인 창을 띄운다
- [x] 에뮬레이터에서 위젯 2개에 다른 문서를 두고 추가·체크·편집이 서로 섞이지 않는지 확인, 커밋

## 작업 3: D-day와 자동 삭제
- 파일: `DDay.java`, `DDayTest.java` 생성, `State.java`, `AddActivity.java`, `MemoWidget.java`, `item.xml` 수정
- 항목에 `due`("yyyy-MM-dd")와 `autoDelete`를 추가한다. 입력창에 날짜 선택(`DatePickerDialog`)과 자동 삭제 스위치를 둔다.
- 제공: `DDay.label(LocalDate due, LocalDate today)`, `State.purgeExpired(JSONObject, LocalDate today, long now)`
- [x] 테스트: 3일 전 `D-3`, 당일 `D-DAY`, 2일 후 `D+2`, 연말과 윤년. 자동 삭제는 당일 유지, 다음 날 삭제, 꺼져 있으면 유지, 되돌린 항목은 다시 삭제되지 않음
- [x] 구현. 위젯을 그릴 때마다 만료 항목을 정리하고, `AlarmManager.setAndAllowWhileIdle`로 다음 자정에 갱신한다. 시간·시간대 변경 방송도 받는다. 절전 상태에서는 갱신이 조금 늦을 수 있다
- [x] 에뮬레이터 날짜를 바꾸고 재부팅해 표시와 삭제 확인, 커밋

## 작업 4: 테마 프리셋과 커스텀
- 파일: `Palette.java`, `PaletteTest.java`, `ThemeActivity.java`, 커스텀용 단색 drawable 생성, `Th.java`와 색을 쓰는 화면 수정
- 프리셋 4종은 유지한다. 커스텀은 색상 슬라이더와 `#RRGGBB` 입력, 미리보기를 제공한다.
- 제공: `Palette.derive(int ground, int ink, int accent)`가 soft, box, track, onAccent를 계산한다. 위젯에는 `setBackgroundTintList`로 적용한다.
- [x] 테스트: 밝은 강조색에는 검은 글자, 어두운 강조색에는 흰 글자, 잘못된 HEX 거부, 기존 `theme` 번호 유지
- [x] 구현. 배경과 글자의 대비가 4.5:1 미만이면 경고하되 저장은 허용한다
- [x] 에뮬레이터에서 프리셋과 커스텀을 라이트·다크 모드로 확인, 커밋

## 작업 4-1: 화면 개편 (추가 요청)
- [x] 메인 화면은 문서 관리만 두고, 위젯 추가 버튼은 하단에 고정
- [x] 테마 설정과 드라이브 동기화는 오른쪽 위 ☰ 메뉴로 이동
- [x] 앱에서 문서 생성, 삭제, 이름 변경, 내용 수정
- [x] D-day는 입력창의 고급 토글 안에 두고 별도 창에서 설정. 토글은 마지막 상태를 기억하고, 자동 삭제는 체크박스로 표시
- [x] 남은 일수는 상자 안에 표시. 체크 항목은 오른쪽, 일반 메모는 왼쪽
- [x] 커스텀 색상은 슬라이더 대신 컬러 팔레트로 선택. 색상 코드 입력은 유지

## 작업 4-2: 앱 문서 수정 화면 다듬기 (추가 요청)
- [x] 순서 변경은 항목을 꾹 누르거나 왼쪽 ≡ 아이콘을 끌어서. 위아래 화살표 제거
- [x] 글자를 누르면 그 자리에서 수정, 그 외 수정은 삭제 버튼 왼쪽의 연필 버튼
- [x] 문서 이름을 누르면 이름 변경. 문서 목록의 ⋮ 메뉴에서는 이름 변경 제거
- [x] 문서와 항목을 왼쪽으로 밀면 삭제, 오른쪽으로 밀면 수정
- [x] 메뉴를 둥근 사각형으로 변경
- [x] 일반 메모의 D-day는 상자 없이 굵고 흐린 글자로 표시 (작업 4-1의 상자 표시를 대체)
- [x] 눌러도 바뀌지 않는 위젯 항목은 반응 없음

## 작업 5: 구글 드라이브 동기화 (배포 전 마지막 단계)
- 파일: `Merge.java`, `MergeTest.java`, `DriveClient.java`, `SyncWorker.java` 생성, `MainActivity.java`, `AndroidManifest.xml`(INTERNET), `app/build.gradle` 수정
- **직접 하실 일:** Google Cloud 프로젝트에서 Drive API를 켜고, 패키지명과 서명 SHA-1로 Android OAuth 클라이언트를 만든다. 디버그와 배포 서명을 각각 등록해야 하므로 고정된 배포 키를 먼저 정한다.
- 드라이브의 앱 전용 숨김 폴더(`drive.appdata` 권한)에 `state.json` 하나를 둔다. 다른 드라이브 파일에는 접근하지 않는다.
- 제공: `Merge.merge(JSONObject local, JSONObject remote)`. 삭제는 `{uid, mod}` 기록을 남겨 다른 기기에서 되살아나지 않게 한다.
- [x] 테스트: 양쪽 추가분 보존, 같은 항목은 최신 수정 우선, 삭제 전파, 삭제 후 되돌리기, 같은 병합을 반복해도 결과 동일, 로컬 `id` 충돌 시 재발급
- [x] 구현. 앱 화면에 연결, 해제, "지금 동기화", 마지막 동기화 시각을 둔다. 변경 후 약 30초 뒤, 앱을 열 때, 6시간마다 동기화한다
- [x] 받은 파일이 깨졌거나 업로드에 실패하면 로컬 데이터를 그대로 두는지 테스트
- [ ] 기기 2대(또는 에뮬레이터 2개)에서 비행기 모드로 각각 수정한 뒤 병합 확인, 커밋

## 배포 순서
1. [ ] 사용자 확인에서 나온 수정 사항 반영
2. [ ] 고정된 배포 키를 정하고 안전한 곳에 백업
3. [ ] `docs/google-drive-setup.md`대로 Google Cloud 설정 (디버그, 배포 서명 모두)
4. [ ] 위 작업 5의 남은 항목인 기기 2대 확인
5. [ ] `main`에 병합하고 배포 서명으로 APK를 만들어 Releases에 올리기. 기존 앱과 서명이 다르면 덮어 설치되지 않아 메모가 지워질 수 있으므로 먼저 확인

## 마무리
- [x] README의 사용 방법, 데이터(동기화 시 드라이브 저장), 프로젝트 구성을 갱신하고 `versionCode`를 올린다

## 특히 살펴볼 위험
- 업데이트 때 기존 메모 유실 → 작업 1의 변환·백업 테스트
- 위젯 2개의 버튼이 서로 다른 문서를 건드림 → 작업 2의 위젯 2개 확인
- 되돌린 만료 항목이 바로 다시 삭제됨 → 작업 3 테스트
- 글자가 안 보이는 색 조합 → 작업 4의 대비 경고
- 기기 시계가 틀리면 오래된 수정이 이길 수 있음 → 이번 범위에서는 알려진 한계로 두고 README에 적는다
