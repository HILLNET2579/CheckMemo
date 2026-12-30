# 위젯에서 글자를 눌러 바로 수정하기 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 위젯에서 상자를 누르면 체크, 글자를 누르면 바로 *항목 수정* 창이 열린다.

**Architecture:** 위젯 목록의 누름은 모두 보이지 않는 `ActionActivity`로 보낸다. 누름을 처리하는 코드는 `MemoWidget.run()` 하나로 모은다. `item.xml`의 한 줄을 상자, 글자 상자, 글자 영역으로 나누고 각각에 누름을 지정한다.

**Tech Stack:** Java, RemoteViews, minSdk 31, JUnit 4

**Spec:** `docs/2026-12-30-widget-tap-design.md`

> **구현하며 바뀐 것:** 누름은 `ActionActivity` 대신 방송으로 보내고(편집 모드 제외), 상자는 `box_zone` 대신 `CheckBox` 하나(`box`)로 만들었다. 이유는 설계 문서에 있다.

## Global Constraints

- 새 라이브러리를 넣지 않는다. 화면은 `DESIGN.md`를 따른다. 코드 주석은 짧은 영어로 쓴다.
- 체크 영역은 위아래로 항목 전체 높이를 덮고, 너비는 44dp 이상이다.
- 상자와 글자가 보이는 위치는 지금과 같다.
- 편집 모드의 모습과 동작은 그대로다.
- `Looks.noWidgetMotion()`이면 누른 표시를 넣지 않는다(`press`가 0).
- **커밋하지 않는다.** 이전 작업의 커밋하지 않은 변경이 함께 있고, 사용자가 요청할 때만 커밋한다.
- 각 Task의 끝에 `./gradlew testDebugUnitTest assembleDebug lintDebug`가 통과하고 lint 경고는 16개를 넘지 않는다.
- 위젯 화면은 JVM 단위 테스트로 확인할 수 없어 에뮬레이터에서 확인한다. 사용자가 켠 에뮬레이터는 건드리지 않는다. 떠 있는 것이 없을 때만 `-read-only`로 띄우고, 끝나면 끈다.

## Review Focus

1. 체크한 항목이 아래로 가거나 숨겨져 줄이 다시 쓰일 때: 누른 항목만 바뀌고, 너비가 이전 줄의 것으로 남지 않는다. (Task 2)
2. 앱이 꺼져 있을 때 첫 누름: 체크와 수정 창이 모두 된다. (Task 1, 2)
3. 상자의 맨 위와 맨 아래, 위아래 항목의 경계: 반응 없는 틈이 없다. (Task 2)
4. 위젯 두 개가 서로 다른 문서를 보일 때: 누른 위젯의 문서에서 열리고 바뀐다. (Task 1)
5. 다른 기기에서 이미 지운 항목의 글자를 눌렀을 때: 앱이 멈추지 않는다. (Task 1)

---

### Task 1: 누름을 한 통로로 보내기

**Files:** Modify `MemoWidget.java`, `ActionActivity.java`, `app/src/main/AndroidManifest.xml`

**Interfaces:**
- Produces: `static void MemoWidget.run(Context ctx, Intent intent)`. `EXTRA_OP`이 `peek`, `edit_mode`, `fold`, `edit_item` 또는 `State.apply`의 동작이면 처리한다. 없으면 아무 일도 하지 않는다.

- [ ] **Step 1:** `onReceive`의 `ACTION_OP` 처리를 `run()`으로 옮기고 `onReceive`는 이것을 부른다. `peek`에는 지금처럼 `getApplicationContext()`를 넘긴다.
- [ ] **Step 2:** `ActionActivity`의 `edit_item` 처리(`AddActivity` 열기)도 `run()`으로 옮긴다. `ActionActivity.onCreate`는 `run(this, getIntent())`, `finish()`, `overridePendingTransition(0, 0)`만 한다. 클래스 주석을 *편집 모드*에서 *모든 줄의 누름*으로 고친다.
- [ ] **Step 3:** `ActionActivity`의 테마를 `@android:style/Theme.NoDisplay`로 바꾼다.
- [ ] **Step 4:** `build()`의 template을 편집 모드와 상관없이 `ActionActivity`로 보내고 플래그 `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_NO_ANIMATION`을 준다. 연필 버튼(`edit_mode`)은 방송 그대로 둔다. 화면을 열 일이 없기 때문이다.
- [ ] **Step 5:** 빌드하고 에뮬레이터에서 확인한다. 이 단계에서는 모습과 동작이 이전과 같아야 한다.
  - 체크, 날짜 바꿔 보기(3초 뒤 돌아옴), 숨긴 항목 펼치기, 편집 모드의 삭제, 순서, 되돌리기, 수정
  - `am kill` 뒤의 첫 체크
  - 다른 문서를 보이는 위젯 두 개
  - 없는 항목 ID로 `edit_item`을 보냈을 때 크래시 없음

### Task 2: 한 줄을 두 영역으로 나누기

**Files:** Modify `res/layout/item.xml`, `item_edit.xml`, `item_undo.xml`, `item_fold.xml`, `widget.xml`, `MemoWidget.java`

**Interfaces:**
- Consumes: `run()`이 처리하는 `toggle`, `peek`, `edit_item`
- Produces: `item.xml`의 `box_zone`, `tag_zone`, `words`

- [ ] **Step 1:** 왼쪽 여백 18dp를 위젯 바깥에서 줄 안으로 옮긴다. `widget.xml`의 `paddingStart`는 0, 윗줄과 `empty`에는 `marginStart` 18dp. `item_edit`, `item_undo`, `item_fold`에는 `paddingStart` 18dp.
- [ ] **Step 2:** `item.xml`의 구조를 바꾼다. `row`의 위아래 여백 4dp는 각 영역 안으로 옮기고, 세 영역의 높이는 모두 `match_parent`로 한다.

  ```
  row (가로, minHeight)
  ├ box_zone (FrameLayout, 왼쪽 18 + 오른쪽 10)  └ box 22dp, 세로 가운데
  ├ tag_zone (FrameLayout, 왼쪽 18 + 오른쪽 10)  └ tag, 세로 가운데
  └ words (가로, weight 1, 세로 가운데)          ├ text / dday_below  └ dday_right
  ```

  상자와 글자 상자를 한 묶음에 넣고 안에서 바꾸면 다시 쓰인 줄이 이전 너비를 유지했다(9dbcce2). 그래서 묶음을 둘로 나누고 묶음째 보이거나 숨긴다. 이 이유를 주석에 남긴다.
- [ ] **Step 3:** `MemoWidget.row()`에서 영역마다 누름, 누른 표시(`press`), 읽을 말을 **매번 모두** 지정한다. `row` 자체에는 지정하지 않는다.

  | 항목 | `box_zone` / `tag_zone` | `words` |
  |---|---|---|
  | 체크 항목 | `toggle`, *우유 사기, 체크 안 됨* | `edit_item`, *수정, 우유 사기, D-3* |
  | 일반 메모, 날짜가 앞 | `tag_zone`: `peek`, *날짜, D-3* | `edit_item`, *수정, 우유 사기* |
  | 일반 메모, 날짜가 아래 | 숨김 | `edit_item`. `dday_below`만 `peek` |
  | 일반 메모, 날짜 없음 | 숨김 | `edit_item` |

  - 두 묶음이 모두 숨겨지면 `words`의 왼쪽 여백은 18dp, 아니면 0이다(`setViewPadding`).
  - 일반 메모의 `dday_below`는 최소 높이를 28dp로 한다. `DESIGN.md`의 위젯 최소값이다. 이 항목만 줄이 조금 높아진다.
  - 체크 항목의 `dday_below`에는 빈 누름을 두지 않고 `edit_item`을 지정한다. 다시 쓰인 줄에 `peek`이 남지 않게 하기 위해서다.
- [ ] **Step 4:** 빌드하고 에뮬레이터에서 확인한다. 이전 버전의 화면과 나란히 놓고 상자와 글자의 위치가 같은지도 본다.
  - 한 줄, 두 줄, 날짜가 아래인 항목에서 체크 영역의 네 가장자리, 글자와의 경계, 위아래 항목의 경계
  - 상자, *있음/없음*, 6자 커스텀, 일반 메모를 섞은 문서에서 체크, *아래로*, *숨기기*를 되풀이해도 너비와 누른 항목이 맞음
  - 앱이 꺼져 있을 때 글자를 누르면 창이 열리고, 저장하면 홈 화면으로 돌아옴
  - 여러 항목을 0.4초 간격으로 차례로 체크
  - 위젯 글자 크기 세 가지, 다크 모드, 시스템 글자 200%, 위젯 애니메이션 끔, 빈 곳을 눌러 앱 열기

### Task 3: 가이드 예시

**Files:** Modify `GuideActivity.java`

- [ ] **Step 1:** `item()`에서 편집 모드가 아닐 때 상자 둘레를 별도 영역으로 만들어 `toggle`, 글자에는 `edited()`를 지정한다. 영역은 줄 전체 높이, 너비 44dp 이상이고 읽을 말은 Task 2의 체크 항목과 같다. 위젯 예시와 마지막 장의 문서 예시에 모두 적용된다.
- [ ] **Step 2:** 문구를 바꾼다.
  - 1장 안내: *상자와 글자를 눌러 보세요*
  - 1장 설명: *앱을 열지 않아도 돼요. 상자를 누르면 체크, 글자를 누르면 수정할 수 있어요.*
  - 2장 연필: *연필: 삭제, 순서 바꾸기, 되돌리기와 위젯 설정이 있어요*
  - `edited()`: 위젯 예시에서는 *홈 화면에서는 '항목 수정' 창이 열려요*, 마지막 장에서는 지금 문구 그대로
- [ ] **Step 3:** 빌드하고 에뮬레이터에서 가이드 세 장을 눌러 본다. 글자 200%에서도 본다.

### Task 4: 문서

**Files:** Modify `README.md`, `DESIGN.md`, `Simplicity-review.md`

- [ ] **Step 1:** `README.md`: *체크 항목 누르기*를 *상자 누르기: 체크*와 *글자 누르기: 수정*으로 나눈다. 일반 메모는 날짜를 눌러야 바꿔 보기가 된다고 고친다. *위젯의 빈 곳*의 괄호와 연필의 *글자를 누르면*도 맞춘다. `ActionActivity` 설명에서 *편집 모드에서*를 뺀다.
- [ ] **Step 2:** `DESIGN.md`의 *위젯*: 상자는 체크, 글자는 수정이고 체크 영역은 항목 전체 높이에 44dp 이상이라는 기준을 (사용자 결정)으로 넣는다. *버튼과 체크 항목이 아닌 빈 곳*은 *버튼과 항목이 아닌 빈 곳*으로 고친다.
- [ ] **Step 3:** `Simplicity-review.md`: 위젯의 깊이를 다시 센다. 글자 수정 2, 날짜 바꾸기 5(오늘을 그대로 고르면 4), 날짜 지우기 4, 자동 삭제 바꾸기 5. 결론, 모드, 숨은 기능의 관련 줄도 맞춘다.
- [ ] **Step 4:** 남은 *편집 모드*, *연필*, *누르면 체크* 문구를 `grep`으로 찾아 새 동작과 어긋나는 곳이 없는지 확인한다.
