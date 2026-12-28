# 첫 실행 튜토리얼 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 처음 설치한 사람에게 넘기는 안내 3장을 보여주고, 설정의 *가이드 다시 보기*로 다시 열 수 있게 한다.

**Architecture:** 저절로 띄울지와 *기능 예시로 시작*이 하는 일은 안드로이드 없이 시험할 수 있는 `State`와 `Templates`에 둔다. 화면은 새 `GuideActivity` 하나가 맡고, `ScreenActivity`의 부품으로 장마다 다시 그린다. 본 적이 있는지는 `Store`가 이 기기에만 저장한다.

**Tech Stack:** Java 17, Android SDK(minSdk 31), org.json, JUnit 4.

**Spec:** `docs/2026-12-28-first-run-guide-design.md`. 문구와 동작은 설계 문서가 기준이다.

## Global Constraints

- 새 라이브러리를 넣지 않는다. 저장된 메모의 형식, `Merge.java`, `Backup.java`는 고치지 않는다.
- 문구는 설계 문서에 적힌 그대로 쓴다. 화면은 `DESIGN.md`를 따른다. 코드 주석은 짧은 영어로 쓴다.
- 안내에는 위젯 추가 버튼을 넣지 않는다.
- `first-run-guide` 브랜치에서 한다. 커밋 메시지 끝에 `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`을 넣는다.
- `체크 메모.md`에는 사용자가 커밋하지 않은 글이 있다. 건드리거나 커밋하지 않는다.

## Review Focus

1. 안내가 떠 있는 동안 위젯에서 메모를 적고 *기능 예시로 시작*을 누름: 적은 메모가 남고 예시는 새 문서로 더해진다. (작업 1)
2. 문서를 모두 지운 기존 사용자가 업데이트함: 안내가 저절로 뜨지 않는다. (작업 1)
3. *기능 예시로 시작*을 빠르게 두 번 누름: 문서가 하나만 생긴다. (작업 2)
4. 2장을 보다가 화면을 돌림: 2장이 그대로 보인다. (작업 2)
5. 두 방향의 밀기를 모두 *없음*으로 한 사람이 다시 봄: 순서 변경 줄만 보인다. (작업 2)

---

### Task 1: 저절로 띄울 조건과 예시로 시작하기

**Files:**
- Modify: `app/src/main/java/com/checkmemo/widget/State.java`, `Templates.java`, `Store.java`(같은 폴더)
- Test: `app/src/test/java/com/checkmemo/widget/StateTest.java`, `TemplatesTest.java`

**Interfaces (Produces):**
- `static boolean State.untouched(JSONObject s)`
- `static long Templates.start(JSONObject s, LocalDate today, long now) throws JSONException`: 만든 문서의 id, 자리가 없으면 -1
- `static boolean Store.guideSeen(Context ctx)`, `static void Store.setGuideSeen(Context ctx)`

- [x] **Step 1: 실패하는 테스트 쓰기**

`StateTest`:

```java
@Test
public void onlyAStateThatWasNeverUsedIsUntouched() throws Exception {
    assertTrue(State.untouched(State.open(null, 1).state));

    JSONObject used = State.open(null, 1).state;
    long id = State.docs(used).getJSONObject(0).getLong("id");
    State.add(used, id, State.fields("우유", true, null, null), 2);
    assertFalse(State.untouched(used));
    State.remove(used, id, State.items(State.doc(used, id)).getJSONObject(0).getLong("id"), 3);
    assertFalse(State.untouched(used));

    JSONObject renamed = State.open(null, 1).state;
    State.renameDoc(renamed, id, "장보기", 2);
    assertFalse(State.untouched(renamed));

    JSONObject two = State.open(null, 1).state;
    State.addDoc(two, "여행", 2);
    assertFalse(State.untouched(two));

    JSONObject emptied = State.open(null, 1).state;
    State.deleteDoc(emptied, id, 2);
    assertFalse(State.untouched(emptied));
}
```

항목 삭제는 `StateTest`가 이미 쓰는 호출(`State.apply(s, docId, "delete", itemId, now)` 등)에 맞춘다.

`TemplatesTest`:

```java
@Test
public void theExamplesTakeThePlaceOfTheUntouchedDocument() throws Exception {
    JSONObject fresh = State.open(null, 1).state;
    long id = Templates.start(fresh, LocalDate.of(2026, 12, 28), 10);
    assertEquals(1, State.docs(fresh).length());
    // A widget without a document of its own shows the first one
    assertEquals(id, State.docOrFirst(fresh, -1).getLong("id"));
    assertEquals("기능 예시", State.doc(fresh, id).getString("name"));
    assertEquals(6, State.items(State.doc(fresh, id)).length());
}

@Test
public void theExamplesLeaveAMemoThatIsThere() throws Exception {
    JSONObject used = State.open(null, 1).state;
    long first = State.docs(used).getJSONObject(0).getLong("id");
    State.add(used, first, State.fields("우유", true, null, null), 2);
    Templates.start(used, LocalDate.of(2026, 12, 28), 10);
    assertEquals(2, State.docs(used).length());
    assertEquals(1, State.items(State.doc(used, first)).length());
}
```

- [x] **Step 2: 실패 확인**

Run: `./gradlew testDebugUnitTest --tests "*StateTest" --tests "*TemplatesTest"`
Expected: `untouched`, `start`가 없어 컴파일 실패

- [x] **Step 3: 구현**

- `State.untouched`: 문서가 하나이고, 그 문서의 `mod`가 0, `blank`가 아니며, 항목이 없다.
- `Templates.start`: `untouched`이면 첫 문서에 `blank`를 `true`로 적은 뒤 `make(s, "기능 예시", …)`를 부른다. `addDoc`이 이미 빈 대역 문서를 치우므로 따로 지우지 않는다. 기본 제공 템플릿은 `all()`이 쓰는 것을 같은 클래스의 작은 함수로 꺼내 함께 쓴다.
- `Store`: `memo` 설정 파일의 새 키 `guide_seen`(boolean, 기본 `false`).

- [x] **Step 4: 통과 확인**

Run: `./gradlew testDebugUnitTest`
Expected: 모두 통과(기존 121개와 새 테스트 3개)

- [x] **Step 5: 커밋**: `Know a first run, and start with the examples`

---

### Task 2: 안내 화면

**Files:**
- Create: `app/src/main/java/com/checkmemo/widget/GuideActivity.java`
- Create: `app/src/test/java/com/checkmemo/widget/GuideTest.java`
- Modify: `app/src/main/AndroidManifest.xml`(`exported="false"`), `ScreenActivity.java`, `MainActivity.java`, `MenuActivity.java`, `README.md`

**Interfaces:**
- Consumes: 작업 1의 네 함수
- Produces: `class GuideActivity extends ScreenActivity`, `static final String EXTRA_AGAIN = "again"`, `static String swipeWords(boolean left, int action)`

- [x] **Step 1: 실패하는 테스트 쓰기** (`GuideTest`)

```java
@Test
public void theGuideTellsWhatASwipeDoesNow() {
    assertEquals("왼쪽으로 밀면 삭제", GuideActivity.swipeWords(true, Store.SWIPE_DELETE));
    assertEquals("오른쪽으로 밀면 수정", GuideActivity.swipeWords(false, Store.SWIPE_EDIT));
    assertEquals("왼쪽으로 밀면 수정", GuideActivity.swipeWords(true, Store.SWIPE_EDIT));
    assertNull(GuideActivity.swipeWords(false, Store.SWIPE_NONE));
}
```

Run: `./gradlew testDebugUnitTest --tests "*GuideTest"`. Expected: 컴파일 실패

- [x] **Step 2: `GuideActivity` 구현**

- `show()`가 지금 장을 `setScreen(위, 내용, 아래)`로 만든다. 위는 오른쪽 끝의 *건너뛰기*, 아래는 고정된 영역이다: 3장의 *기능 예시로 시작*(`bigButton`), 그 밑 한 줄에 점과 *다음*/*그냥 시작*/*완료*(`button`).
- 장 번호는 `onSaveInstanceState`로 지킨다. 장을 넘기면 스크롤은 맨 위로 간다. `ScreenActivity`의 `scroll`은 private이므로 `void toTop()`을 더한다.
- 옆으로 밀어 넘기기는 `dispatchTouchEvent`에서 `GestureDetector.onFling`으로 받는다. 가로 움직임이 세로보다 크고 48dp를 넘을 때만 넘긴다. 첫 장의 앞, 마지막 장의 뒤로는 넘기지 않는다.
- 넘길 때 내용은 넘기는 쪽에서 24dp 밀려오며 150ms 동안 나타난다. 버튼은 바로 누를 수 있다.
- 뒤로 가기: 2, 3장에서는 앞 장, 1장에서는 닫기. 앱에서 뒤로 가기를 처리하는 기존 방식이 있으면 따르고, 없으면 API 33 이상은 `OnBackInvokedCallback`(2, 3장에서만 등록), 그 아래는 `onBackPressed`.
- 닫는 길(건너뛰기, 그냥 시작, 완료, 기능 예시로 시작, 1장의 뒤로 가기)은 모두 `leave()` 하나를 지나고, 여기서 `Store.setGuideSeen`과 `finish()`를 부른다.
- *기능 예시로 시작*: `isFinishing()`이면 그만둔다. `Store.edit` 안에서 `Templates.start`를 부르고, `MemoWidget.updateAll` 뒤 `DocActivity`를 `EXTRA_DOC`으로 연다. -1이면 `NewDocActivity`와 같은 *문서를 더 만들 수 없어요*를 띄우고 남는다.
- 위젯 그림은 코드로 그린다: `ground` 바탕, `track` 테두리 1dp, 모서리 20dp, 제목 *장보기 ▾* 17 굵게, 40dp의 ＋(`accent`)와 연필(`track`), 체크한 우유와 체크 안 한 달걀, 빵(15). 1장과 2장이 같은 함수를 쓰고, 2장만 ①②③을 붙인다.
- 그림 전체의 `contentDescription`은 *위젯 예시. 장보기 문서에 우유, 달걀, 빵이 있고 우유가 체크되어 있어요*이고 안쪽은 따로 읽히지 않는다. 점은 *3장 중 N장*으로 읽힌다.
- 장 제목은 22 굵게이고 `setAccessibilityHeading(true)`, 설명은 16.

- [x] **Step 3: 여는 곳 두 군데**

- `MainActivity.onCreate`: 저장된 상태가 `null`이고 `!Store.guideSeen(this) && State.untouched(Store.load(this))`이면 연다.
- `MenuActivity.show`: *백업* 묶음 아래에 *도움말* 제목과 묶음, 그 안에 `entry("가이드 다시 보기", null, …)`. `EXTRA_AGAIN`을 `true`로 넘기고, 이때 3장에는 *완료*만 있다.

- [x] **Step 4: README**: *사용 방법*에 설정의 *가이드 다시 보기* 한 줄, *프로젝트 구성*에 `GuideActivity.java` 한 줄.

- [x] **Step 5: 자동 확인**

Run: `./gradlew testDebugUnitTest assembleDebug lintDebug`
Expected: `BUILD SUCCESSFUL`, 실패한 테스트 없음, 새 lint 경고 없음

- [x] **Step 6: 에뮬레이터 확인** (`-read-only`로 띄워 기존 가상 기기를 바꾸지 않는다)

| 할 일 | 보여야 하는 것 |
|---|---|
| 새로 설치하고 열기 | 1장. 위젯 추가 버튼 없음 |
| 건너뛰고 앱 다시 열기 | 첫 화면. 안내가 뜨지 않음 |
| 2장에서 화면 돌리기 | 2장 그대로 |
| 3장에서 *기능 예시로 시작*을 두 번 빠르게 누르고, 첫 화면에서 위젯 추가 | 문서는 *기능 예시* 하나, 위젯에도 예시 |
| 버전 1.3.1에서 메모를 적고 새 버전으로 업데이트 | 안내가 뜨지 않고 메모가 그대로 |
| 설정의 *가이드 다시 보기*, 밀기는 모두 *없음* | 3장에 순서 변경 줄과 *완료*만. 문서 수 그대로 |
| 다크 모드, 글자 200%, 가로 화면에서 세 장 | 잘리거나 겹치지 않고 아래 버튼이 보임 |

- [x] **Step 7: 커밋**: `Guide the first run through three pages, and again from the settings`

---

작업 3은 첫 구현 뒤에 정한 것이다. 위의 *기능 예시로 시작*, *그냥 시작*, 움직이지 않는 그림을 대신한다.

### Task 3: 눌러 보는 예시와 위젯 추가로 끝내기

**Files:** Create `GuideDemo.java`, `GuideDemoTest.java`. Modify `GuideActivity.java`, `ScreenActivity.java`, `MainActivity.java`, `Templates.java`, `TemplatesTest.java`.

**Interfaces:**
- `static boolean Templates.start(JSONObject s, LocalDate today, long now)`: 손대지 않은 상태에서만 예시를 넣는다
- `GuideDemo`: 저장하지 않는 예시. `name()`, `items()`, `next()`, `add()`, `apply(op, id)`, `move(from, to)`
- `boolean ScreenActivity.pin()`: 확인 창을 띄웠는지

- [x] 테스트: 체크, 추가(6개까지), 삭제, 모두 지우면 다시 채움, 문서 바꾸기, 옮기기, 이미 메모가 있으면 `start`가 아무것도 바꾸지 않음
- [x] 구현, `./gradlew testDebugUnitTest assembleDebug lintDebug`
- [x] 에뮬레이터: 위젯 추가 후 홈 화면, 취소 후 첫 화면, 나중에 하기, 1~3장 눌러 보기, 3장 목록 위 밀기와 바깥 밀기, 다시 보기 뒤 실제 문서가 그대로, 다크 모드와 글자 200%
