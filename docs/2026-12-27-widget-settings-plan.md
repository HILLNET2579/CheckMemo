# 위젯 설정, 날짜 표시, 문서 템플릿 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 위젯마다 글자 크기와 체크한 항목의 모습을 고르고, 날짜 표시 방식을 바꾸고, 문서를 템플릿으로 저장해 다시 쓸 수 있게 한다.

**Architecture:** 앞선 계획의 `Looks`에 보기 설정을 더하고, 템플릿은 안드로이드에 의존하지 않는 새 클래스 `Templates`가 맡는다. 위젯은 항목을 그릴 때 순서와 크기만 바꾸며, 메모 데이터는 새 문서를 만들 때만 쓴다.

**Tech Stack:** Java 17, Android SDK(minSdk 31), org.json, JUnit 4. 새 라이브러리는 넣지 않는다.

**Spec:** `docs/2026-12-27-widget-settings-design.md`. 화면 그림, 수치, 문구, 동작은 설계 문서가 기준이다. 각 작업 전에 해당 절을 읽는다.

**먼저 끝나야 하는 것:** `docs/2026-12-27-personalization-plan.md`의 모든 작업. 이 계획은 거기서 만든 `Looks`, `Store.looks/editLooks/widgetLook/setWidgetLook/look`, `Th.of`, `LookActivity`, `MemoActivity.widgetId`를 쓴다.

## Global Constraints

- 보기 설정은 저장된 항목, 순서, 체크를 바꾸지 않는다.
- 업데이트 직후의 기본값은 지금 모습이다: 보통, 그대로, 취소선 끔, D-3.
- 템플릿 20개, 문서 이름 20자까지. 내보내기 파일의 `v`는 2 그대로. `Merge.java`는 고치지 않는다.
- 단순함이 먼저다. 설계 문서에 없는 선택지, 창, 안내를 더하지 않는다.
- 화면은 `DESIGN.md`를 따른다. 문구는 설계 문서에 적힌 그대로 쓰고, 코드 주석은 짧은 영어로 쓴다.
- 커밋 메시지 끝에 `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`을 넣는다. `personalization` 브랜치에서 이어서 한다.

## Review Focus

1. 모든 항목이 체크된 채 숨기기: 빈 화면이나 *메모 없음*이 아니라 *체크한 항목 N개 보기*가 보인다. (작업 1)
2. 펼친 뒤 마지막 체크를 풂: 숨길 것이 없으면 그 줄도 사라진다. (작업 1)
3. 앞선 버전에서 저장한 설정에는 새 값이 없음: 기본값으로 읽는다. (작업 1, 5)
4. 템플릿으로 만든 직후 *되돌리기*: 만든 항목이 하나씩 사라지지 않는다. (작업 5)
5. 문서가 50개일 때 템플릿으로 만들기: 아무것도 만들지 않고 알린다. (작업 5, 6)

## 파일

| 파일 | 맡는 일 |
|---|---|
| `Looks.java`, `LooksTest.java` | 보기 설정과 위젯에 보일 순서 |
| `MemoWidget.java`, `Store.java`, `item.xml`, `item_edit.xml`, `item_fold.xml`(새로) | 위젯 그리기, 펼친 상태 `open_<위젯>` |
| `LookActivity.java`, `MenuActivity.java`, `MemoActivity.java` | 설정 창, 일괄 적용, 날짜 표시 |
| `DDay.java`, `DDayTest.java`, `AddActivity.java`, `DocActivity.java` | 날짜 이름과 표시 |
| `Templates.java`, `TemplatesTest.java` (새로) | 기본 템플릿, 저장, 문서 만들기 |
| `NewDocActivity.java` (새로) | *새 문서* 창 |
| `MainActivity.java`, `DocPickActivity.java`, `ScreenActivity.java`, `AndroidManifest.xml`, `ic_template.xml`(새로) | 새 문서 창 열기, *템플릿으로 저장* |

소스는 `app/src/main/java/com/checkmemo/widget/`, 테스트는 `app/src/test/java/com/checkmemo/widget/`에 있다.

---

### Task 0: 기본 체크 이름

**Files:** Modify `Looks.java`, `LooksTest.java`, `AddActivity.java`, `MenuActivity.java`.

**Interfaces:** Produces `static String Looks.base(JSONObject l, boolean on)`(칸 `base: {on, off}`, 없거나 한쪽이 비면 *있음/없음*), `static boolean Looks.setBase(JSONObject l, String on, String off) throws JSONException`(한쪽이 비면 `false`). `known()`은 *있음/없음* 대신 `base`와 비교한다.

- [ ] **Step 1: 실패하는 테스트** `theBasePairCanBeChanged`: 처음에는 있음/없음, 바꾸면 새 이름, 한쪽이 비면 그대로, 바꾼 뒤에는 새 이름이 `KNOWN`이고 *있음/없음*은 저장할 수 있다. `export`에 `base`가 없다.
- [ ] **Step 2: 구현한다.** `AddActivity`의 버튼, 종류 판별, 저장이 `base`를 쓴다. 긴 이름과 큰 글자에서 잘리지 않게 버튼 셋은 두 줄까지 쓰고 높이를 맞춘다.
- [ ] **Step 3: 앱 설정의 창.** *항목 버튼 표시* 아래에 둔다.
- [ ] **Step 4: 테스트, 빌드, lint 뒤 커밋.** `Let the ready-made pair of words be changed`

### Task 1: 보기 설정과 보이는 순서

**Files:** Modify `Looks.java`, `LooksTest.java`.

**Interfaces:**
- Consumes: `Looks.empty()`, `Looks.look(l, own)`, `Looks.change(l, own, key, value)`
- Produces:
  - 앱 설정의 새 칸 `size`, `checked`, `strike`, `day`. 없거나 범위를 벗어나면 기본값이다
  - `static final int SMALL = 0, NORMAL = 1, LARGE = 2`(`size`, 기본 `NORMAL`), `KEEP = 0, DOWN = 1, HIDE = 2`(`checked`, 기본 `KEEP`). `strike`는 기본 `false`
  - `look()`은 이제 `{theme, size, checked, strike}`. 묶음에 없는 칸은 앱 설정의 값
  - `static void setDefault(JSONObject l, String key, Object value) throws JSONException`: 앱 설정 하나
  - `static int checkedCount(JSONArray items)`
  - `static List<JSONObject> arrange(JSONArray items, int checked, boolean open)`: 위젯에 보일 순서. `open`은 `HIDE`에서 펼친 상태

- [ ] **Step 1: 실패하는 테스트를 `LooksTest`에 쓴다**

```java
private static JSONArray items() throws Exception {
    JSONArray a = new JSONArray();
    a.put(new JSONObject().put("text", "a").put("check", true));
    a.put(new JSONObject().put("text", "b"));
    a.put(new JSONObject().put("text", "c").put("check", false));
    a.put(new JSONObject().put("text", "d").put("check", true));
    return a;
}

private static String order(JSONArray items, int checked, boolean open) {
    StringBuilder out = new StringBuilder();
    for (JSONObject it : Looks.arrange(items, checked, open)) out.append(it.optString("text"));
    return out.toString();
}

@Test public void checkedItemsStaySinkOrHide() throws Exception {
    JSONArray items = items();
    String before = items.toString();
    assertEquals("abcd", order(items, Looks.KEEP, false));
    assertEquals("bcad", order(items, Looks.DOWN, false));
    assertEquals("bc", order(items, Looks.HIDE, false));
    assertEquals("abcd", order(items, Looks.HIDE, true));
    assertEquals(2, Looks.checkedCount(items));
    assertEquals("the memos stay as they are", before, items.toString());
}

@Test public void theLookStartsAsItWas() throws Exception {
    JSONObject look = Looks.look(Looks.empty(), null);
    assertEquals(Looks.NORMAL, look.getInt("size"));
    assertEquals(Looks.KEEP, look.getInt("checked"));
    assertFalse(look.getBoolean("strike"));
}

@Test public void aChangedWidgetTakesOverTheRestAndStaysApart() throws Exception {
    JSONObject l = Looks.empty();
    Looks.setDefault(l, "size", Looks.LARGE);
    JSONObject own = Looks.change(l, null, "checked", Looks.HIDE);
    Looks.setDefault(l, "size", Looks.SMALL);
    assertEquals(Looks.LARGE, Looks.look(l, own).getInt("size"));
    assertEquals(Looks.HIDE, Looks.look(l, own).getInt("checked"));
    assertEquals(Looks.SMALL, Looks.look(l, null).getInt("size"));
    assertEquals(Looks.KEEP, Looks.look(l, null).getInt("checked"));
}

@Test public void missingOrOddValuesFallBack() throws Exception {
    JSONObject l = Looks.empty();
    Looks.setDefault(l, "size", Looks.LARGE);
    assertEquals("saved before there were sizes", Looks.LARGE, Looks.look(l, new JSONObject().put("theme", "1")).getInt("size"));
    Looks.setDefault(l, "size", 9);
    assertEquals(Looks.NORMAL, Looks.look(l, null).getInt("size"));
}
```

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest --tests '*LooksTest'` → 컴파일 실패
- [ ] **Step 3: 위 함수를 구현한다.** 체크 여부는 `State.isCheck(it) && it.optBoolean("check")`.
- [ ] **Step 4: 통과 확인.** `./gradlew testDebugUnitTest` → `BUILD SUCCESSFUL`
- [ ] **Step 5: 커밋.** `Add text size and checked items to the look of a widget`

### Task 2: 위젯과 문서 화면에 적용

**Files:** Modify `MemoWidget.java`, `Store.java`, `DocActivity.java`, `res/layout/item.xml`, `res/layout/item_edit.xml`, `DESIGN.md`. Create `res/layout/item_fold.xml`.

**Interfaces:**
- Consumes: `Store.look(ctx, widgetId)`, 작업 1의 함수
- Produces: `static boolean Store.widgetOpen(Context, int widgetId)`, `static void Store.toggleWidgetOpen(Context, int widgetId)`(키 `open_<위젯>`, `forgetWidget`에서 지운다). 위젯의 새 동작 `"fold"`

- [ ] **Step 1: 레이아웃.** `item.xml`의 26dp로 고정된 두 상자(`dday_left`, `tag`)를 `wrap_content`와 `minHeight="26dp"`로 고친다. `item_fold.xml`은 아이콘 없는 한 줄(`row_press` 배경, `minHeight` 44dp, `SOFT` 색)이다.
- [ ] **Step 2: 크기.** 설계 문서의 표대로 `setTextViewTextSize(…, COMPLEX_UNIT_SP, …)`. 줄 높이는 `row`에 `setInt("setMinimumHeight", px)`. `item_edit.xml`은 글자 크기만 바꾼다. 보통일 때의 값은 지금 레이아웃과 같다.
- [ ] **Step 3: 순서.** 편집 모드가 아니면 `Looks.arrange`의 순서로 그린다. `HIDE`이고 `checkedCount`가 1 이상이면 끝에 `item_fold`(고정 번호 `-2`)를 넣고 `fill("fold", 0)`을 단다. 글자는 *체크한 항목 3개 보기* / *체크한 항목 숨기기*. `setViewTypeCount(4)`. 편집 모드는 지금처럼 `State.items`의 순서와 위치를 쓴다.
- [ ] **Step 4: `"fold"` 처리.** `onReceive`에서 `"edit_mode"`처럼 `Store.edit`을 거치지 않고 `toggleWidgetOpen`을 부른다.
- [ ] **Step 5: 취소선.** 체크한 항목의 글자를 `StrikethroughSpan`을 넣은 `SpannableString`으로 넣는다. 색은 지금처럼 `SOFT`다. `DocActivity.addRow`는 `Store.look(this, 0)`의 `strike`를 따른다. 글자를 고치는 중에는 긋지 않는다.
- [ ] **Step 6: `DESIGN.md`에 예외를 적는다.** *작은 글자를 고른 위젯의 줄: 36dp. 더 많이 보이게 하려고 사용자가 고른 것이고, 최소값 28은 지킨다.*
- [ ] **Step 7: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음. 에뮬레이터 위젯의 보통 크기가 바꾸기 전 화면과 같다.
- [ ] **Step 8: 커밋.** `Show widgets in their own text size, and sink or hide checked items`

### Task 3: 설정 창과 일괄 적용

**Files:** Modify `LookActivity.java`, `MenuActivity.java`, `MemoActivity.java`, `Store.java`.

**Interfaces:**
- Consumes: 작업 1의 `setDefault`, `change`, 앞선 계획의 `LookActivity`
- Produces: `static int Store.ownLooks(Context ctx, int[] widgetIds)`: 따로 정한 위젯 수. `static void Store.followAll(Context ctx, int[] widgetIds)`

- [ ] **Step 1: 줄을 더한다.** *글자 크기*, *체크한 항목*, *취소선*을 설계 문서의 그림대로 바로 보이게 둔다. `MenuActivity.choices`를 `MemoActivity`로 옮기고, 고를 때 부를 `IntConsumer`를 인자로 더해 쓴다. 앱에서 열면 글자 크기의 이름은 *위젯 글자 크기*다.
- [ ] **Step 2: 바로 적용한다.** `widgetId`가 0이면 `Store.editLooks`로 `setDefault`, 아니면 `setWidgetLook(…, Looks.change(…))`. 뒤에 `MemoWidget.updateAll`을 부르고 스위치까지 다시 그린다.
- [ ] **Step 3: *기본 설정*을 연다.** `MenuActivity`의 *테마 설정*을 *기본 설정*으로 바꾸고, 설명은 *테마, 글자 크기, 체크한 항목*, 여는 곳은 `EXTRA_WIDGET` 없는 `LookActivity`다. 이때 제목은 *기본 설정*이고 스위치가 없다.
- [ ] **Step 4: *모든 위젯에 적용*.** 앱에서 열었을 때만 버튼 줄 왼쪽에 둔다. 위젯 번호는 `AppWidgetManager.getAppWidgetIds`로 얻는다. `ownLooks`가 0이면 토스트, 아니면 설계 문서의 알림창 뒤에 `followAll`과 `updateAll`.
- [ ] **Step 5: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음
- [ ] **Step 6: 커밋.** `Set the look of one widget, or of all from the app`

### Task 4: 날짜

**Files:** Modify `DDay.java`, `DDayTest.java`, `AddActivity.java`, `DocActivity.java`, `MemoWidget.java`, `MenuActivity.java`.

**Interfaces:**
- Consumes: `Looks.setDefault`
- Produces: `static final int DDay.COUNT = 0, LEFT = 1, DATE = 2`, `static String DDay.label(LocalDate due, LocalDate today, int style)`(인자 둘짜리는 없앤다), `static int Looks.day(JSONObject l)`(칸 `day`, 기본 `COUNT`)

- [ ] **Step 1: 실패하는 테스트.** `labelCountsDays`의 호출에 `DDay.COUNT`를 더하고 아래를 쓴다.

```java
@Test public void labelCanBeWordsOrTheDate() {
    assertEquals("3일 남음", DDay.label(DUE, DUE.minusDays(3), DDay.LEFT));
    assertEquals("오늘", DDay.label(DUE, DUE, DDay.LEFT));
    assertEquals("2일 지남", DDay.label(DUE, DUE.plusDays(2), DDay.LEFT));
    assertEquals("12월 31일", DDay.label(DUE, DUE, DDay.DATE));
    assertEquals("2026년 12월 31일", DDay.label(DUE, DUE.plusDays(2), DDay.DATE));
    assertEquals("2027년 1월 2일", DDay.label(LocalDate.of(2027, 1, 2), DUE, DDay.DATE));
}
```

`LooksTest`에는 `Looks.day(Looks.empty())`가 `DDay.COUNT`이고, `setDefault(l, "day", DDay.DATE)` 뒤에는 `DDay.DATE`, `7` 뒤에는 `DDay.COUNT`인지 보는 `theDateStyleStartsAsItWas`를 더한다.

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest --tests '*DDayTest' --tests '*LooksTest'` → 컴파일 실패
- [ ] **Step 3: 구현하고 네 곳의 `DDay.label` 호출을 고친다.** 방식은 `Looks.day(Store.looks(ctx))`이고 위젯은 한 번만 읽어 넘긴다. `AddActivity`에서 날짜 줄의 괄호 안은 방식이 `DATE`이면 날짜가 겹치므로 `LEFT`로 보인다.
- [ ] **Step 4: 이름을 바꾼다.** `AddActivity`에 보이는 *D-day* 세 곳을 *날짜*로 바꾼다.
- [ ] **Step 5: 앱 설정에 *날짜 표시*를 더한다.** *기본 설정* 바로 아래에 두고 설명은 지금 방식의 예(*D-3*, *3일 남음*, *12월 31일*)다. 누르면 지금의 `window()`에 세 가지를 `choices`로 보인다. 저장 뒤 `MemoWidget.updateAll`.
- [ ] **Step 6: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음
- [ ] **Step 7: 커밋.** `Call D-day a date, and choose how it is shown`

### Task 5: 템플릿 데이터

**Files:** Create `Templates.java`, `TemplatesTest.java`. Modify `Looks.java`, `LooksTest.java`.

**Interfaces:**
- Consumes: `State.addDoc`, `State.add`, `State.doc`, `State.items`, `Looks.export`, `Looks.take`
- Produces:
  - 형식: `looks`의 새 칸 `templates: [{uid, name, items: [{text, check?, on?, off?, in?}]}]`. `in`은 만든 날부터의 날수로 기본 템플릿만 쓴다. 칸이 없으면 빈 목록이다
  - `static final int MAX = 20`
  - `enum Saved { YES, EMPTY, EXISTS, FULL }`
  - `static List<JSONObject> all(JSONObject l) throws JSONException`: 기본 두 개, 그다음 저장한 것
  - `static boolean builtIn(JSONObject t)`: `uid`가 `"cart"`, `"tour"`
  - `static Saved save(JSONObject l, JSONObject doc, boolean replace) throws JSONException`: 같은 이름의 저장한 템플릿이 있고 `replace`가 `false`면 `EXISTS`. 바꾸면 자리와 `uid`를 유지한다. 기본 템플릿과 이름이 같은 것은 `EXISTS`가 아니다
  - `static boolean remove(JSONObject l, String uid) throws JSONException`
  - `static long make(JSONObject s, String name, JSONObject template, LocalDate today, long now) throws JSONException`: 새 문서 번호. 못 만들면 `-1`. `template`이 `null`이면 빈 문서
  - `Looks.export`와 `Looks.take`가 `templates`도 다룬다

- [ ] **Step 1: 실패하는 테스트를 쓴다**

```java
private JSONObject s, l;
private long doc;

@Before public void start() throws Exception {
    s = State.open(null, 1).state;
    l = Looks.empty();
    doc = State.addDoc(s, "여행", 1);
    State.add(s, doc, State.fields("여권", true, "챙김", "아직", "2027-01-01", true), 2);
    State.add(s, doc, State.fields("일찍 출발", false, null, null), 3);
    State.apply(s, doc, "toggle", State.items(State.doc(s, doc)).getJSONObject(0).getLong("id"), 4);
}

private JSONArray made(JSONObject t) throws Exception {
    long id = Templates.make(s, "새것", t, LocalDate.of(2026, 12, 30), 10);
    return State.items(State.doc(s, id));
}

@Test public void aTemplateKeepsTheWordsButNotTheTicksOrDates() throws Exception {
    assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
    JSONArray items = made(Templates.all(l).get(2));
    JSONObject first = items.getJSONObject(0);
    assertEquals("여권", first.getString("text"));
    assertEquals("챙김", first.getString("on"));
    assertFalse(first.getBoolean("check"));
    assertFalse(first.has("due") || first.has("autoDelete"));
    assertFalse(State.isCheck(items.getJSONObject(1)));
}

@Test public void savingAgainAsksAndThenReplaces() throws Exception {
    Templates.save(l, State.doc(s, doc), false);
    String uid = Templates.all(l).get(2).getString("uid");
    State.add(s, doc, State.fields("충전기", true, null, null), 5);
    assertEquals(Templates.Saved.EXISTS, Templates.save(l, State.doc(s, doc), false));
    assertEquals(2, Templates.all(l).get(2).getJSONArray("items").length());
    assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), true));
    assertEquals(3, Templates.all(l).size());
    assertEquals(3, Templates.all(l).get(2).getJSONArray("items").length());
    assertEquals(uid, Templates.all(l).get(2).getString("uid"));
}

@Test public void emptyDocumentsAndFullListsAreRefused() throws Exception {
    long empty = State.addDoc(s, "빈 것", 5);
    assertEquals(Templates.Saved.EMPTY, Templates.save(l, State.doc(s, empty), false));
    for (int i = 0; i < Templates.MAX; i++) {
        State.renameDoc(s, doc, "t" + i, 6);
        assertEquals(Templates.Saved.YES, Templates.save(l, State.doc(s, doc), false));
    }
    assertEquals("replacing needs no room", Templates.Saved.YES, Templates.save(l, State.doc(s, doc), true));
    State.renameDoc(s, doc, "one more", 7);
    assertEquals(Templates.Saved.FULL, Templates.save(l, State.doc(s, doc), false));
}

@Test public void theBuiltInOnesStay() throws Exception {
    List<JSONObject> all = Templates.all(l);
    assertEquals("장바구니", all.get(0).getString("name"));
    assertEquals("기능 예시", all.get(1).getString("name"));
    assertFalse(Templates.remove(l, all.get(0).getString("uid")));
    assertEquals(5, made(all.get(0)).length());
    JSONArray tour = made(all.get(1));
    assertEquals("우산 (눌러서 상태를 바꿔요)", tour.getJSONObject(2).getString("text"));
    assertEquals("있음", tour.getJSONObject(2).getString("on"));
    assertEquals("여행 숙소 (눌러서 상태를 바꿔요)", tour.getJSONObject(3).getString("text"));
    assertEquals("2027-01-02", tour.getJSONObject(4).getString("due"));
    assertFalse(tour.getJSONObject(4).has("in"));
}

@Test public void aNewDocumentHasNothingToUndo() throws Exception {
    long id = Templates.make(s, "장보기", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10);
    assertFalse(State.canUndo(State.doc(s, id)));
    assertEquals(-1, Templates.make(s, " ", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10));
}

@Test public void noDocumentIsMadeWhenThereAreTooMany() throws Exception {
    while (State.addDoc(s, "d", 5) >= 0) { }
    String before = s.toString();
    assertEquals(-1, Templates.make(s, "장보기", Templates.all(l).get(0), LocalDate.of(2026, 12, 30), 10));
    assertEquals(before, s.toString());
}
```

`LooksTest`에는 다음을 더한다.
- `templatesTravelWithTheFile`: 저장한 템플릿 하나를 `export`하고 빈 `Looks`에 `take`하면 하나가 되고, 두 번 해도 하나다. 기본 템플릿은 파일에 없다.
- `brokenTemplatesAreSkipped`: 숫자, 빈 이름, `items`가 배열이 아닌 것, 항목이 빈 것, `uid`가 `"cart"`인 것은 건너뛰고 정상인 하나만 들어온다. 항목 중 `text`가 빈 것은 그 항목만 뺀다.
- `dataFromBeforeTemplatesStillWorks`: `Looks.empty()`에서 `templates`를 `remove`해도 `Templates.all`이 두 개이고 `save`가 `YES`다.

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest --tests '*TemplatesTest' --tests '*LooksTest'` → 컴파일 실패
- [ ] **Step 3: 구현한다.** 기본 템플릿의 문구는 설계 문서의 "기본 템플릿" 그대로다. `make`는 항목을 넣은 뒤 문서의 `trash`를 빈 배열로 되돌린다. 불러온 템플릿도 항목은 `State.MAX_ITEMS`개, 이름은 20자까지만 받고 `in`은 버린다.
- [ ] **Step 4: 통과 확인.** `./gradlew testDebugUnitTest` → `BUILD SUCCESSFUL`
- [ ] **Step 5: 커밋.** `Add document templates, two of them built in`

### Task 6: 새 문서 창과 템플릿으로 저장

**Files:** Create `NewDocActivity.java`, `res/drawable/ic_template.xml`. Modify `MainActivity.java`, `DocActivity.java`, `DocPickActivity.java`, `ScreenActivity.java`, `AndroidManifest.xml`.

**Interfaces:**
- Consumes: 작업 5의 `Templates`, `Store.edit`, `Store.editLooks`, `Store.setWidgetDoc`
- Produces: `NewDocActivity`(`EXTRA_WIDGET`이 있으면 위젯에서 연 것), `void ScreenActivity.saveTemplate(JSONObject doc)`

- [ ] **Step 1: `NewDocActivity`.** `AddActivity`와 같은 가운데 창이고 매니페스트 속성도 같다.
  - 맨 위는 `AddActivity`의 *일반 메모/체크리스트*와 같은 모양의 *빈 문서/템플릿*이다. 항상 *빈 문서*로 열린다.
  - *템플릿* 목록의 줄은 이름 17sp, *5개* 14sp, 고른 줄의 ✓이고 `minHeight` 48dp다. 저장한 것에만 휴지통(48dp, *여행 준비물 삭제*)이 있다. 휴지통은 *'여행 준비물' 템플릿을 삭제할까요?* / *되돌릴 수 없어요.*로 확인하고, 고른 것이 지워지면 첫 번째를 고른다.
  - 사용자가 이름을 직접 고친 적이 없을 때만 고른 템플릿의 이름을 채운다. *빈 문서*로 돌아가면 채운 이름은 비운다.
  - *만들기*: 이름이 비면 입력칸 아래에 *이름을 입력하세요*. `make`가 `-1`이면 토스트 *문서를 더 만들 수 없어요*. 성공하면 `MemoWidget.updateAll`, 앱이면 `DocActivity`를 열고, 위젯이면 `setWidgetDoc`과 `setResult(RESULT_OK)` 뒤 닫는다.
- [ ] **Step 2: 여는 곳.** `MainActivity`의 *새 문서*가 이 창을 연다. `DocPickActivity`의 입력칸은 *＋ 새 문서* 줄로 바꾸고 `startActivityForResult`로 열어, `RESULT_OK`면 자신도 닫는다. 쓰지 않게 된 `askName`과 두 `create`는 지운다.
- [ ] **Step 3: *템플릿으로 저장*.** `ScreenActivity.saveTemplate`이 저장하고 결과를 설계 문서의 문구로 알린다. `EXISTS`면 *취소*와 *바꾸기*가 있는 알림창 뒤에 `replace = true`로 다시 부른다. `MainActivity`의 ⋯ 메뉴에는 *수정*과 *삭제* 사이에 넣는다. `DocActivity`에는 되돌리기 버튼들 오른쪽에 ⋯(*문서 관리*)를 두고 이 항목 하나만 보인다. 누르면 입력 중인 글자를 먼저 저장(`stopTyping`)하고 문서를 다시 읽는다.
- [ ] **Step 4: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음
- [ ] **Step 5: 커밋.** `Make documents from templates in a window of their own`

### Task 7: 기기 확인과 문서

**Files:** Modify `README.md`, `DESIGN.md`, `체크 메모.md`, 두 설계와 계획 문서(상태, 체크 표시).

- [ ] **Step 1: 업데이트를 확인한다.** 앞선 계획까지 끝난 앱에서 위젯 두 개의 화면을 찍고, 새 앱을 덮어 설치한 뒤 다시 찍어 같은지 본다.
- [ ] **Step 2: 위젯을 확인한다.**
  - 한 위젯만 *크게*, *숨기기*로 바꾸면 그 위젯만 바뀌고 스위치가 꺼진다. 스위치를 켜면 돌아온다.
  - *기본 설정*을 바꾸면 따르는 위젯만 바뀌고, *모든 위젯에 적용*은 확인 뒤 모두 바꾼다.
  - 숨긴 항목을 펼치고, 체크를 풀고, 다시 숨긴다. 모두 체크된 문서에서도 *체크한 항목 N개 보기*가 보인다.
  - 숨기기와 아래로를 쓴 뒤 앱과 편집 모드의 순서가 처음과 같다.
  - 날짜 표시 세 가지가 앱과 위젯에서 같다.
- [ ] **Step 3: 템플릿을 확인한다.** 앱과 위젯에서 각각 새 문서 만들기, 문서 목록과 문서 화면에서 저장, 같은 이름 바꾸기, 삭제, 내보낸 뒤 앱 데이터를 지우고 불러오기.
- [ ] **Step 4: 라이트, 다크, 글자 크기 200%에서** 세 가지 크기의 위젯, 설정 창 두 개, 새 문서 창, 문서 화면 위쪽을 찍어 잘리거나 겹치는 곳이 없는지 본다. 사용자에게 보여준다.
- [ ] **Step 5: 문서를 고친다.** `README.md`의 사용 방법(위젯 설정, 날짜, 템플릿)과 프로젝트 구성, `DESIGN.md`의 용어(*날짜*, *템플릿*).
- [ ] **Step 6: 마지막 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`
- [ ] **Step 7: 커밋.** `Describe widget settings, dates and templates`
