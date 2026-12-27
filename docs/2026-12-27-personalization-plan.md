# 테마 저장, 이름 쌍 저장, 위젯별 테마 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 커스텀 테마와 이름 쌍을 여러 개 저장해 다시 쓰고, 위젯마다 다른 테마를 고를 수 있게 한다.

**Architecture:** 안드로이드에 의존하지 않는 새 클래스 `Looks`가 테마와 이름 쌍 데이터의 모든 변경을 맡는다(`State`와 같은 방식). `Store`는 그것을 메모와 다른 키에 저장하고, `Th`는 테마 참조 하나로 색을 정한다. 위젯이 따로 정한 설정은 한 묶음이고, 묶음이 없으면 앱 설정을 따른다. 화면은 이 세 가지만 부른다.

**Tech Stack:** Java 17, Android SDK(minSdk 31), org.json, JUnit 4. 새 라이브러리는 넣지 않는다.

**Spec:** `docs/2026-12-27-personalization-design.md`. 화면 그림, 문구, 동작은 설계 문서가 기준이다. 각 작업 전에 해당 절을 읽는다.

## Global Constraints

- 메모(`state`)의 `theme`, `custom`은 읽기만 한다. 지우거나 고치지 않는다.
- 테마 30개, 이름 쌍 20개까지. 테마 이름 20자, 이름 쌍의 글자 6자까지.
- 내보내기 파일의 `v`는 2 그대로. `Merge.java`는 고치지 않는다.
- 화면은 `DESIGN.md`를 따른다. 색은 `Th`의 역할로만, 글자는 sp, 누르는 영역은 44dp 이상, 높이는 `minHeight`.
- 문구는 설계 문서에 적힌 그대로 쓴다. 코드 주석은 기존 코드처럼 짧은 영어로 쓴다.
- 커밋 메시지 끝에 `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`을 넣는다.
- 작업은 `personalization` 브랜치에서 한다. 이미 있는 드라이브 안내 변경은 이 기능의 커밋에 섞지 않는다.

## Review Focus

설계에 직접 적혀 있지 않지만 사용자가 겪을 수 있는 경우다. 각각 괄호 안의 작업에 테스트가 있다.

1. 불러온 파일의 테마 번호가 기본 테마 번호(`"2"`)와 같음: 기본 테마를 가로채지 않고 건너뛴다. (작업 3)
2. 파일의 테마 칸이 배열이 아니거나, 색이나 글자가 잘못됨: 그 부분만 건너뛰고 메모는 불러온다. (작업 3)
3. 앞뒤 빈칸만 다른 이름 쌍을 저장: 같은 쌍으로 본다. (작업 2)
4. 지운 쌍을 다시 저장한 뒤 *되돌리기*: 같은 쌍이 둘이 되지 않는다. (작업 2)
5. 위젯과 앱이 함께 쓰던 테마를 삭제: 둘 다 아이보리로 보이고 멈추지 않는다. (작업 1)

## 파일

| 파일 | 맡는 일 |
|---|---|
| `Looks.java` (새로) | 테마와 이름 쌍의 데이터, 옮기기, 내보낼 칸 |
| `LooksTest.java` (새로) | 위의 테스트 |
| `Store.java` | `looks` 키로 저장, 위젯이 따로 정한 설정 `look_<위젯>` |
| `Palette.java`, `Th.java` | 테마 하나에서 색 만들기 |
| `MemoActivity.java`, `ScreenActivity.java`, `MemoWidget.java`, `ActionActivity.java`, `DocPickActivity.java` | 앱 또는 위젯의 테마 적용 |
| `LookActivity.java` (새로) | *이 위젯 설정* 창: *앱 설정 따르기* 스위치와 *테마* |
| `ThemeActivity.java` | 테마 목록 |
| `ThemeEditActivity.java` (새로) | 새 테마와 수정 창. 지금 `ThemeActivity`의 색 고르기를 옮긴다 |
| `Backup.java`, `MenuActivity.java` | 내보내기와 불러오기 |
| `AddActivity.java`, `Wrap.java` (새로) | 이름 쌍. `Wrap`은 자리가 없으면 다음 줄로 넘기는 작은 `ViewGroup` |

소스는 `app/src/main/java/com/checkmemo/widget/`, 테스트는 `app/src/test/java/com/checkmemo/widget/`에 있다.

---

### Task 1: 테마 데이터와 옮기기

**Files:** Create `Looks.java`, `LooksTest.java`. Modify `Palette.java`, `PaletteTest.java`.

**Interfaces:**
- Consumes: `Palette.parse(String)`, `Palette.hex(int)`
- Produces:
  - 형식: `{app: ref, themes: [{uid, name, ground, ink, accent}], words: [{on, off}], last: {on, off}}`. 색은 `"#RRGGBB"`. `last`는 없을 수 있다.
  - 테마 참조 `ref`는 문자열이다. 기본 테마는 `"0"`~`"3"`, 저장한 테마는 `uid`(`UUID.randomUUID()`).
  - `static final int MAX_THEMES = 30, NAME_MAX = 20; static final String FIRST = "0"`
  - `static JSONObject from(JSONObject state) throws JSONException`: 처음 한 번 옮기기
  - `static JSONObject empty() throws JSONException`
  - `static JSONObject read(String raw)`: 읽을 수 없거나 `themes`, `words` 배열이 없으면 `null`
  - `static JSONArray themes(JSONObject l)`
  - `static JSONObject theme(JSONObject l, String ref)`: 저장한 테마, 없으면 `null`
  - `static boolean exists(JSONObject l, String ref)`: 기본 테마이거나 저장한 테마. `null`은 `false`
  - `static JSONObject look(JSONObject l, JSONObject own) throws JSONException`: 실제로 보일 설정 `{theme: ref}`. `own`은 위젯이 따로 정한 묶음이고, `null`이면 앱 설정이다. 없는 테마는 앱 테마로, 그것도 없으면 `FIRST`로 바꾼다. 인자는 고치지 않는다
  - `static JSONObject change(JSONObject l, JSONObject own, String key, Object value) throws JSONException`: `look(l, own)`에 값 하나를 바꾼 새 묶음. 나머지는 지금 보이는 값을 이어받는다
  - `static boolean setApp(JSONObject l, String ref) throws JSONException`: 없는 테마면 `false`
  - `static String nextName(JSONObject l)`
  - `static String addTheme(JSONObject l, String name, int[] colors) throws JSONException`: 새 `uid`. 이름이 비었거나 가득 차면 `null`. `colors`는 배경, 글자, 강조 순서
  - `static boolean editTheme(JSONObject l, String uid, String name, int[] colors) throws JSONException`
  - `static boolean removeTheme(JSONObject l, String uid) throws JSONException`: 앱에서 쓰던 테마면 `app`을 `FIRST`로
  - `Palette.of(JSONObject theme)`: 이제 `state`가 아니라 테마 하나를 받는다. `null`이거나 색을 읽을 수 없으면 `null`

`Palette.of`를 바꾸면 `Th`가 깨진다. 이 작업에서는 `Th`의 생성자 안에서 `Palette.of(state.optInt("theme") == Palette.CUSTOM ? state.optJSONObject("custom") : null)`로, `ThemeActivity.onCreate`에서도 같은 식으로 불러 지금 동작을 유지한다. 작업 4에서 없앤다.

- [ ] **Step 1: 실패하는 테스트를 `LooksTest`에 쓴다**

```java
private static final int[] SEA = {0xFF102030, 0xFFFFFFFF, 0xFFFFCC00};
private static final int[] RED = {0xFFFFFFFF, 0xFF111111, 0xFFCC0000};

private static JSONObject state(int theme, String ink) throws Exception {
    JSONObject s = State.open(null, 1).state.put("theme", theme);
    return ink == null ? s : s.put("custom", new JSONObject().put("ground", "#FFFFFF").put("ink", ink).put("accent", "#1E3A66"));
}

@Test public void aPresetMovesOver() throws Exception {
    JSONObject l = Looks.from(state(2, null));
    assertEquals("2", l.getString("app"));
    assertEquals(0, Looks.themes(l).length());
}

@Test public void theCustomThemeInUseMovesOver() throws Exception {
    JSONObject s = state(Palette.CUSTOM, "#111111");
    String before = s.toString();
    JSONObject l = Looks.from(s);
    JSONObject t = Looks.theme(l, l.getString("app"));
    assertEquals("내 테마 1", t.getString("name"));
    assertEquals(0xFF1E3A66, Palette.of(t).accent);
    assertEquals("the memos stay as they are", before, s.toString());
}

@Test public void anOldCustomThemeIsKeptButNotChosen() throws Exception {
    JSONObject l = Looks.from(state(1, "#111111"));
    assertEquals("1", l.getString("app"));
    assertEquals(1, Looks.themes(l).length());
}

@Test public void unreadableOldColorsGiveTheFirstPreset() throws Exception {
    JSONObject l = Looks.from(state(Palette.CUSTOM, "oops"));
    assertEquals(Looks.FIRST, l.getString("app"));
    assertEquals(0, Looks.themes(l).length());
}

@Test public void aThemeIsAddedChangedAndRemoved() throws Exception {
    JSONObject l = Looks.empty();
    String id = Looks.addTheme(l, " 밤바다 ", SEA);
    assertEquals("밤바다", Looks.theme(l, id).getString("name"));
    assertTrue(Looks.editTheme(l, id, "노을", RED));
    assertEquals("노을", Looks.theme(l, id).getString("name"));
    assertEquals(0xFFCC0000, Palette.of(Looks.theme(l, id)).accent);
    assertTrue(Looks.removeTheme(l, id));
    assertNull(Looks.theme(l, id));
    assertFalse(Looks.editTheme(l, id, "노을", RED));
    assertFalse(Looks.removeTheme(l, id));
}

@Test public void aThemeNeedsANameAndRoom() throws Exception {
    JSONObject l = Looks.empty();
    assertNull(Looks.addTheme(l, "  ", SEA));
    String id = Looks.addTheme(l, "a", SEA);
    assertFalse(Looks.editTheme(l, id, " ", RED));
    for (int i = 1; i < Looks.MAX_THEMES; i++) assertNotNull(Looks.addTheme(l, "a", SEA));
    assertNull(Looks.addTheme(l, "a", SEA));
}

@Test public void theNextNameTakesTheSmallestFreeNumber() throws Exception {
    JSONObject l = Looks.empty();
    assertEquals("내 테마 1", Looks.nextName(l));
    Looks.addTheme(l, "내 테마 1", SEA);
    Looks.addTheme(l, "내 테마 3", SEA);
    assertEquals("내 테마 2", Looks.nextName(l));
}

private static String theme(JSONObject l, JSONObject own) throws Exception {
    return Looks.look(l, own).getString("theme");
}

@Test public void aWidgetFollowsTheAppUntilItHasItsOwnTheme() throws Exception {
    JSONObject l = Looks.empty();
    String id = Looks.addTheme(l, "밤바다", SEA);
    assertTrue(Looks.setApp(l, "3"));
    assertEquals("3", theme(l, null));
    JSONObject own = Looks.change(l, null, "theme", id);
    assertEquals(id, theme(l, own));
    Looks.setApp(l, "1");
    assertEquals("its own theme stays", id, theme(l, own));
    assertEquals("1", theme(l, null));
    assertFalse(Looks.setApp(l, "9"));
    assertEquals("1", theme(l, new JSONObject().put("theme", "9")));
}

@Test public void removingAThemeInUseFallsBack() throws Exception {
    JSONObject l = Looks.empty();
    String id = Looks.addTheme(l, "밤바다", SEA);
    JSONObject own = Looks.change(l, null, "theme", id);
    Looks.setApp(l, "3");
    Looks.removeTheme(l, id);
    assertEquals("the widget shows the theme of the app", "3", theme(l, own));
    String both = Looks.addTheme(l, "노을", RED);
    own = Looks.change(l, null, "theme", both);
    Looks.setApp(l, both);
    Looks.removeTheme(l, both);
    assertEquals("used by the app too", Looks.FIRST, theme(l, own));
}

@Test public void brokenDataIsNotRead() throws Exception {
    for (String bad : new String[]{"", "oops", "{}", "{\"themes\":3,\"words\":[]}"}) assertNull(bad, Looks.read(bad));
    assertNotNull(Looks.read(Looks.empty().toString()));
}
```

`PaletteTest.customColorsAreOnlyUsedForTheCustomTheme`는 이름을 `unreadableColorsGiveNoPalette`로 바꾸고, `Palette.of(custom).accent`가 `0xFF1E3A66`인지, `ink`가 `"oops"`일 때와 `Palette.of(null)`이 `null`인지 확인한다.

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest --tests '*LooksTest' --tests '*PaletteTest'` → `Looks`가 없어 컴파일 실패
- [ ] **Step 3: `Looks`의 위 함수와 `Palette.of(JSONObject)`를 구현한다.** 이름은 `trim()`하고 20자를 넘으면 자른다. `from`에서 `theme`이 0~3을 벗어나면 `FIRST`다(지금 화면과 같다).
- [ ] **Step 4: 통과 확인.** `./gradlew testDebugUnitTest` → `BUILD SUCCESSFUL`
- [ ] **Step 5: 커밋.** `Add saved themes, apart from the memos`

### Task 2: 이름 쌍 데이터

**Files:** Modify `Looks.java`, `LooksTest.java`.

**Interfaces:**
- Consumes: 작업 1의 형식, `Looks.empty()`
- Produces:
  - `static final int MAX_WORDS = 20, WORD_MAX = 6`
  - `enum Added { YES, BLANK, KNOWN, FULL }`
  - `static JSONArray words(JSONObject l)`
  - `static Added addWords(JSONObject l, String on, String off) throws JSONException`: 끝에 더한다. `BLANK`는 한쪽이라도 빈 경우, `KNOWN`은 이미 있거나 *있음/없음*인 경우
  - `static JSONObject removeWords(JSONObject l, int at)`: 지운 쌍. 범위를 벗어나면 `null`
  - `static boolean putBack(JSONObject l, int at, JSONObject pair) throws JSONException`: 원래 자리(목록이 짧아졌으면 끝). 이미 있거나 가득 차면 `false`
  - `static void remember(JSONObject l, String on, String off) throws JSONException`: 둘 다 비었으면 아무것도 하지 않는다
  - `static String lastWord(JSONObject l, boolean on)`: 없으면 `""`

- [ ] **Step 1: 실패하는 테스트를 쓴다**

```java
private static String pairs(JSONObject l) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < Looks.words(l).length(); i++) {
        JSONObject p = Looks.words(l).optJSONObject(i);
        out.append(p.optString("on")).append('/').append(p.optString("off")).append(' ');
    }
    return out.toString().trim();
}

@Test public void aPairIsSavedOnce() throws Exception {
    JSONObject l = Looks.empty();
    assertEquals(Looks.Added.YES, Looks.addWords(l, "확정", "미정"));
    assertEquals(Looks.Added.KNOWN, Looks.addWords(l, " 확정 ", "미정"));
    assertEquals(Looks.Added.KNOWN, Looks.addWords(l, "있음", "없음"));
    assertEquals(Looks.Added.BLANK, Looks.addWords(l, "확정", " "));
    assertEquals("the other way round is another pair", Looks.Added.YES, Looks.addWords(l, "미정", "확정"));
    assertEquals("확정/미정 미정/확정", pairs(l));
}

@Test public void pairsHaveALimit() throws Exception {
    JSONObject l = Looks.empty();
    for (int i = 0; i < Looks.MAX_WORDS; i++) assertEquals(Looks.Added.YES, Looks.addWords(l, "a" + i, "b"));
    assertEquals(Looks.Added.FULL, Looks.addWords(l, "x", "y"));
}

@Test public void removedPairsComeBackToTheirPlace() throws Exception {
    JSONObject l = Looks.empty();
    for (String w : new String[]{"a", "b", "c"}) Looks.addWords(l, w, "x");
    JSONObject a = Looks.removeWords(l, 0), b = Looks.removeWords(l, 0);
    assertEquals("c/x", pairs(l));
    assertTrue(Looks.putBack(l, 0, b));
    assertTrue(Looks.putBack(l, 0, a));
    assertEquals("a/x b/x c/x", pairs(l));
    assertNull(Looks.removeWords(l, 9));
}

@Test public void aPairThatWasSavedAgainDoesNotComeBackTwice() throws Exception {
    JSONObject l = Looks.empty();
    Looks.addWords(l, "a", "x");
    JSONObject a = Looks.removeWords(l, 0);
    Looks.addWords(l, "a", "x");
    assertFalse(Looks.putBack(l, 0, a));
    assertEquals("a/x", pairs(l));
}

@Test public void theLastPairIsRemembered() throws Exception {
    JSONObject l = Looks.empty();
    assertEquals("", Looks.lastWord(l, true));
    Looks.remember(l, "확정", "");
    Looks.remember(l, " ", "");
    assertEquals("확정", Looks.lastWord(l, true));
    assertEquals("", Looks.lastWord(l, false));
}
```

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest --tests '*LooksTest'` → 컴파일 실패
- [ ] **Step 3: 위 함수를 구현한다.** 글자는 `trim()`하고 6자를 넘으면 자른다.
- [ ] **Step 4: 통과 확인.** 같은 명령 → `BUILD SUCCESSFUL`
- [ ] **Step 5: 커밋.** `Add saved word pairs`

### Task 3: 내보내기 파일의 칸

**Files:** Modify `Looks.java`, `Backup.java`, `MenuActivity.java`(호출만), `LooksTest.java`, `BackupTest.java`, `MergeTest.java:307`.

**Interfaces:**
- Consumes: 작업 1, 2의 `Looks`
- Produces:
  - `static JSONObject Looks.export(JSONObject l) throws JSONException`: `{themes, words}`만. `app`, `last`는 넣지 않는다
  - `static boolean Looks.take(JSONObject l, JSONObject part) throws JSONException`: 파일의 칸을 `l`에 더한다. 가득 차서 빠진 것이 있으면 `true`. `part`가 `null`이면 아무것도 하지 않고 `false`
  - `Backup.write(JSONObject s, JSONObject looks)`: 파일의 `looks` 칸에 `Looks.export(looks)`. 인자 하나짜리는 없앤다
  - `Backup.read`가 돌려주는 객체에 `looks` 칸이 그대로 남아 있다

- [ ] **Step 1: 실패하는 테스트를 쓴다**

`LooksTest`:

```java
@Test public void takingAddsOnlyWhatIsMissing() throws Exception {
    JSONObject from = Looks.empty(), to = Looks.empty();
    String id = Looks.addTheme(from, "밤바다", SEA);
    Looks.addWords(from, "확정", "미정");
    JSONObject part = Looks.export(from);
    assertFalse(Looks.take(to, part));
    Looks.editTheme(to, id, "내 이름", RED);
    assertFalse(Looks.take(to, part));
    assertEquals(1, Looks.themes(to).length());
    assertEquals("what is here stays", "내 이름", Looks.theme(to, id).getString("name"));
    assertEquals("확정/미정", pairs(to));
}

@Test public void takingSkipsWhatItCannotRead() throws Exception {
    JSONObject good = new JSONObject().put("uid", "u1").put("name", "밤바다").put("ground", "#102030").put("ink", "#FFFFFF").put("accent", "#FFCC00");
    JSONArray themes = new JSONArray().put(3)
            .put(new JSONObject(good.toString()).put("uid", "2"))
            .put(new JSONObject(good.toString()).put("uid", "u2").put("ink", "oops"))
            .put(new JSONObject(good.toString()).put("uid", "u3").put("name", " "))
            .put(good);
    JSONArray words = new JSONArray().put("x").put(new JSONObject().put("on", "확정")).put(new JSONObject().put("on", "O").put("off", "X"));
    JSONObject l = Looks.empty();
    assertFalse(Looks.take(l, new JSONObject().put("themes", themes).put("words", words)));
    assertEquals(1, Looks.themes(l).length());
    assertEquals("밤바다", Looks.theme(l, "u1").getString("name"));
    assertEquals("O/X", pairs(l));
    assertFalse(Looks.take(l, new JSONObject().put("themes", 5).put("words", "no")));
    assertFalse(Looks.take(l, null));
}

@Test public void takingSaysWhenItIsFull() throws Exception {
    JSONObject l = Looks.empty(), from = Looks.empty();
    for (int i = 1; i < Looks.MAX_THEMES; i++) Looks.addTheme(l, "a", SEA);
    Looks.addTheme(from, "b", SEA);
    Looks.addTheme(from, "c", SEA);
    assertTrue(Looks.take(l, Looks.export(from)));
    assertEquals(Looks.MAX_THEMES, Looks.themes(l).length());
}
```

`BackupTest`: `themeIsNotInTheFile`을 아래로 바꾸고 하나를 더한다. 나머지 `Backup.write(x)` 호출은 `Backup.write(x, Looks.empty())`로 고친다(`MergeTest`도).

```java
@Test public void theChosenThemeIsNotInTheFile() throws Exception {
    s.put("theme", 3);
    JSONObject l = Looks.empty();
    Looks.setApp(l, "3");
    JSONObject f = new JSONObject(Backup.write(s, l));
    assertFalse(f.has("theme"));
    assertFalse(f.getJSONObject("looks").has("app"));
    assertEquals(3, Backup.replace(s, file, 100).getInt("theme"));
}

@Test public void themesAndWordsAreInTheFileButNotInTheMemos() throws Exception {
    JSONObject l = Looks.empty(), back = Looks.empty();
    String id = Looks.addTheme(l, "밤바다", new int[]{0xFF102030, 0xFFFFFFFF, 0xFFFFCC00});
    Looks.addWords(l, "확정", "미정");
    JSONObject f = Backup.read(Backup.write(s, l));
    assertEquals(2, f.getInt("v"));
    Looks.take(back, f.optJSONObject("looks"));
    assertEquals("밤바다", Looks.theme(back, id).getString("name"));
    assertEquals(1, Looks.words(back).length());
    assertFalse(Backup.add(s, f).has("looks"));
    assertFalse(Backup.replace(s, f, 100).has("looks"));
}

@Test public void aFileWithBrokenLooksStillGivesTheMemos() throws Exception {
    JSONObject f = Backup.read(new JSONObject(Backup.write(s, Looks.empty())).put("looks", 7).toString());
    assertNull(f.optJSONObject("looks"));
    assertEquals("xy", texts(Backup.replace(s, f, 100)));
}
```

예전 파일은 `new JSONObject(...)`에서 `looks`를 `remove`한 뒤 `Backup.read`와 `Looks.take(l, null)`이 되는지 같은 식으로 확인한다: `aFileFromBeforeStillWorks`.

- [ ] **Step 2: 실패 확인.** `./gradlew testDebugUnitTest` → 컴파일 실패
- [ ] **Step 3: 구현한다.** `take`는 빈 `uid`와 기본 테마 번호인 `uid`를 건너뛴다. `MenuActivity.writeFile`은 작업 4까지 `Backup.write(Store.load(this), Looks.empty())`를 부른다. 클래스 주석의 "Theme and settings are not in it"도 고친다.
- [ ] **Step 4: 통과 확인.** 같은 명령 → `BUILD SUCCESSFUL`
- [ ] **Step 5: 커밋.** `Put saved themes and word pairs in the export file`

### Task 4: 저장, 위젯별 테마, 테마 창

저장 위치를 바꾸는 것과 테마 창은 나누면 중간에 테마를 바꿀 수 없는 앱이 되므로 한 작업이다.

**Files:** Modify `Store.java`, `Th.java`, `Palette.java`, `MemoActivity.java`, `ScreenActivity.java`, `MemoWidget.java`, `ActionActivity.java`, `DocPickActivity.java`, `ThemeActivity.java`, `MenuActivity.java`, `AndroidManifest.xml`, `strings.xml`, `DESIGN.md`. Create `LookActivity.java`, `ThemeEditActivity.java`.

**Interfaces:**
- Consumes: 작업 1~3의 `Looks`, `Backup`
- Produces:
  - `static synchronized JSONObject Store.looks(Context ctx)`
  - `static synchronized boolean Store.editLooks(Context ctx, Change change)`: `edit`와 같지만 `looks` 키에 쓰고 `SyncWorker`를 부르지 않는다
  - `static JSONObject Store.widgetLook(Context ctx, int widgetId)`: 따로 정한 묶음. 따르는 중이거나 읽을 수 없으면 `null`
  - `static void Store.setWidgetLook(Context ctx, int widgetId, JSONObject own)`: `null`이면 지운다(스위치 켬)
  - `static JSONObject Store.look(Context ctx, int widgetId) throws JSONException`: `Looks.look`의 결과. `widgetId`가 0이면 앱 설정
  - `Th(JSONObject looks, String ref)`, `static Th Th.of(Context ctx, int widgetId)`: `widgetId`가 0이면 앱 테마
  - `int MemoActivity.widgetId`: `EXTRA_WIDGET`에서 읽는다. 앱에서 연 창은 0

- [ ] **Step 1: `Store`를 구현한다.** `looks` 키가 없으면 `Looks.from(load(ctx))`를 저장한다. 있는데 `Looks.read`가 `null`이면 원문을 `looks_broken`에 남기고 `Looks.empty()`를 저장한다. 두 경우 모두 `commit()`한다. `forgetWidget`은 `look_<위젯>`도 지운다.
- [ ] **Step 2: 색을 연결한다.**
  - `Th`는 `Looks.theme(looks, ref)`가 있으면 그 색, 없으면 `ref` 번호의 기본 테마다. `name()`은 저장한 테마의 이름이다. 저장한 테마의 색을 읽을 수 없으면 아이보리로 한다.
  - `MemoActivity.loadColors`는 `Th.of(this, widgetId)`, `MemoWidget.build`는 `Th.of(ctx, widgetId)`를 쓴다. `DocPickActivity`의 `widgetId` 필드는 없앤다. 위젯의 팔레트 버튼은 `LookActivity`를 열고 설명은 `R.string.widget_settings`(*위젯 설정*)다.
  - `ActionActivity`는 받은 `EXTRA_WIDGET`을 `AddActivity`에 넘긴다.
  - `ScreenActivity`의 감시는 `"state"`와 `"looks"` 둘 다에 반응한다.
  - 작업 1에서 `Th`에 둔 임시 식을 없앤다. `Palette.CUSTOM`은 `Looks.from`과 테스트에서만 쓴다.
- [ ] **Step 3: `ThemeEditActivity`를 만든다.** 지금 `ThemeActivity`의 색 고르기, 색상 코드, 미리보기, 경고를 옮긴다.
  - `static final String EXTRA_THEME = "theme"`: 수정할 `uid`. 없으면 새 테마다. `EXTRA_WIDGET`도 받는다.
  - 제목은 *새 테마* / *테마 수정*. 이름 칸은 `field("테마 이름", Looks.NAME_MAX)`.
  - 새 테마의 색은 지금 창의 `ground`, `ink`, `accent`, 이름은 `Looks.nextName`.
  - 저장: 새 테마면 `addTheme`한 뒤 `widgetId`가 0이면 `setApp`, 아니면 `setWidgetLook(…, Looks.change(looks, own, "theme", uid))`. 그다음 `MemoWidget.updateAll`과 `finish()`.
  - 삭제: 수정일 때만 버튼 줄 왼쪽에 `button("삭제", error)`. 설계 문서의 알림창으로 확인하고 삭제 버튼에 `error` 색을 쓴다. 앱에서 쓰던 테마면 *앱은 아이보리로 바뀌어요*를 더한다. `danger()`는 `ScreenActivity`에 있으므로 `MemoActivity`로 옮겨 함께 쓴다.
  - 매니페스트에는 `ThemeActivity`와 같은 속성으로 넣는다.
- [ ] **Step 4: `ThemeActivity`를 목록으로 바꾼다.** 설계 문서의 "테마 창"과 "어디서 열었는지에 따라"를 그대로 따른다.
  - 줄의 색은 `new Th(looks, ref).color(this, 역할)`로 얻는다: 배경 `GROUND`, 이름 `INK` 17sp, 동그라미 `ACCENT` 24dp, ✓ `ON_ACCENT`(`ic_check`). 줄은 `minHeight` 52dp, 모서리 12dp, 테두리 1dp는 창의 `track`, 줄 사이 6dp.
  - 연필은 48dp이고, 검정과 흰색 중 줄의 배경과 `Palette.contrast`가 큰 쪽이다.
  - 고른 것은 `Store.look(this, widgetId)`의 `theme`이다. 줄을 누르면 Step 3의 저장과 같은 방법으로 적용하고 `MemoWidget.updateAll` 뒤 `loadColors()`로 창을 다시 그린다. 스크롤 위치는 유지한다. `onResume`에서도 다시 그려 수정 창에서 돌아온 결과를 보인다.
  - 고른 줄은 `setSelected(true)`이고, 줄의 `contentDescription`은 *밤바다, 선택됨* / *밤바다*, 연필은 *밤바다 수정*.
  - 테마가 30개면 *새 테마 만들기*를 눌렀을 때 토스트 *테마를 더 만들 수 없어요*.
- [ ] **Step 5: `LookActivity`를 만든다.** 위젯의 팔레트 버튼이 여는 *이 위젯 설정* 창이다. 매니페스트 속성은 `ThemeActivity`와 같다.
  - *앱 설정 따르기* 스위치는 `widgetLook`이 `null`일 때 켜져 있다. 켜면 `setWidgetLook(…, null)`, 끄면 `Looks.look(looks, null)`을 묶음으로 저장해 모습이 그대로다. 두 경우 모두 `updateAll` 뒤 다시 그린다.
  - *테마* 줄은 오른쪽에 `Th.name()`과 `›`를 보이고 `ThemeActivity`를 `EXTRA_WIDGET`과 함께 연다. 돌아오면 `onResume`에서 다시 그린다.
  - `MenuActivity`의 `toggle`과 `pill`은 `MemoActivity`로 옮겨 함께 쓴다. 버튼은 *닫기* 하나다.
- [ ] **Step 6: 내보내기와 불러오기를 연결한다.** `writeFile`은 `Store.looks(this)`를 넘긴다. `take`는 메모를 저장한 뒤 `Store.editLooks`로 `Looks.take(l, file.optJSONObject("looks"))`를 부른다. 빠진 것이 있으면 *불러왔어요* 대신 *일부 테마나 이름은 가득 차서 가져오지 못했어요*를 보인다. `askHow`의 *바꾸기* 설명 끝에 *저장한 테마와 이름은 그대로 남아요.*를 더하고, 설정의 설명을 *모든 문서와 저장한 테마를 파일로 저장*으로 바꾼다.
- [ ] **Step 7: `DESIGN.md`에 예외를 적는다.** "HIG와 일부러 다르게 하는 것"에 *테마 목록의 색: 줄마다 그 테마의 색을 보여준다. 고르기 전에 적용한 모습을 보기 위해서다.*
- [ ] **Step 8: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음
- [ ] **Step 9: 커밋.** `Let each widget have its own theme, and list the saved ones`

### Task 5: 입력창의 이름 쌍

**Files:** Modify `AddActivity.java`. Create `Wrap.java`.

**Interfaces:**
- Consumes: `Store.looks`, `Store.editLooks`, 작업 2의 함수
- Produces: `Wrap(Context ctx, int gap)`: 자식을 왼쪽부터 놓고 자리가 없으면 다음 줄로 넘기는 `ViewGroup`. 간격은 가로세로 모두 `gap` 픽셀

- [ ] **Step 1: `Wrap`을 만든다.** `onMeasure`와 `onLayout`만 둔다. 자식 하나가 줄보다 넓으면 그 줄의 폭으로 줄인다. `supportsRtl`이 켜져 있으므로 오른쪽부터 쓰는 언어에서는 반대로 놓는다.
- [ ] **Step 2: 저장한 이름 줄을 `customSection`에 넣는다.** 설계 문서의 "이름 쌍" 그림 순서다: 제목 줄, 쌍 목록, 두 입력칸, *＋ 이 이름 저장*. 지금 가로인 `custom`을 세로로 감싼다.
  - 쌍은 `choice(on + "/" + off, 13)`이고 좌우 여백은 12dp다. 두 칸의 `trim()`한 글자와 같으면 `paintChoice(…, true, false)`. 칸의 글자가 바뀔 때마다 다시 칠한다.
  - *편집* 중에는 쌍 뒤에 ` ✕`를 붙이고 `contentDescription`을 *확정/미정 삭제*로 한다. 누르면 `removeWords`하고 `(자리, 쌍)`을 창 안의 목록에 쌓는다.
  - 쌓인 것이 있으면 제목 줄에 *되돌리기*를 보인다. 누르면 마지막 것부터 `putBack`한다. 쌍이 모두 지워져도 쌓인 것이 있으면 제목 줄은 남긴다.
  - *편집*, *완료*, *되돌리기*, *＋ 이 이름 저장*은 `button(…, soft)`에 14sp다.
- [ ] **Step 3: 저장 결과를 알린다.** `BLANK`는 버튼 아래 `error` 색 12sp로 *두 이름을 모두 입력하세요*(칸을 고치면 사라진다), `KNOWN`은 토스트 *이미 있는 이름이에요*, `FULL`은 토스트 *이름을 더 저장할 수 없어요*.
- [ ] **Step 4: 마지막에 쓴 쌍을 채우고 기억한다.** `onText`와 `offText`가 둘 다 비었으면 `Looks.lastWord`로 채운다. `save()`에서 `style == STYLE_CUSTOM`인 체크리스트면 `Store.editLooks`로 `Looks.remember`를 부른다.
- [ ] **Step 5: 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`, 새 lint 오류 없음
- [ ] **Step 6: 커밋.** `Save word pairs in the input window`

### Task 6: 기기 확인과 문서

**Files:** Modify `README.md`, `docs/2026-12-27-personalization-design.md`(상태), 이 문서(체크 표시).

- [ ] **Step 1: 에뮬레이터에서 업데이트를 확인한다.** 지금 `main`의 앱을 설치해 메모 두 개와 커스텀 테마를 만들고, 새 앱을 덮어 설치한다. 메모와 색이 그대로이고 목록에 *내 테마 1*이 ✓로 보여야 한다.
- [ ] **Step 2: 기능을 확인한다.**
  - 위젯 두 개에 다른 테마를 고르면 각각만 바뀐다. 앱 테마를 바꾸면 *앱 설정 따르기*가 켜진 위젯만 따라 바뀐다. 스위치를 끄면 모습이 그대로이고, 다시 켜면 앱 테마로 돌아온다.
  - 두 위젯이 쓰는 테마를 고치면 둘 다 바뀌고, 지우면 둘 다 앱 테마가 된다.
  - 위젯에서 연 입력창(＋, 편집 모드의 글자), 문서 선택, 테마 창이 그 위젯의 색이다.
  - 배경과 글자가 같은 색인 테마를 저장한 뒤 연필로 다시 고칠 수 있다.
  - 이름 쌍의 저장, 채우기, 삭제, *되돌리기*, 다음 새 항목에 미리 채우기.
  - 내보낸 뒤 앱 데이터를 지우고 불러오면 메모, 테마, 이름 쌍이 돌아온다.
- [ ] **Step 3: 라이트, 다크, 글자 크기 200%에서** 테마 창, 수정 창, 입력창의 화면을 찍어 잘리거나 겹치는 곳이 없는지 본다. 테마 목록 화면은 사용자에게 보여 화려한 정도를 정하게 한다.
- [ ] **Step 4: `README.md`를 고친다.** 사용 방법(테마 목록, 위젯별 테마, 이름 쌍 저장), 내보내기에 담기는 것, *테마와 위젯별 문서 선택은 기기마다 따로 저장* 문장, 프로젝트 구성의 새 파일.
- [ ] **Step 5: 마지막 확인.** `./gradlew testDebugUnitTest assembleDebug lintDebug` → `BUILD SUCCESSFUL`
- [ ] **Step 6: 커밋.** `Describe saved themes and word pairs`
