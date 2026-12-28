# 날짜 넣기와 날짜 자리 구현 계획

**Spec:** `docs/2026-12-28-date-input-design.md`. 이 대화에서 직접 구현한다.

## Global Constraints

- 새 라이브러리를 넣지 않는다. 화면은 `DESIGN.md`를 따른다. 코드 주석은 짧은 영어로 쓴다.
- `체크 메모.md`는 건드리거나 커밋하지 않는다.

### Task 1: 저장 (`State`, `Looks`, `DDay`)

- `State.fields(text, check, on, off, due, autoDelete, low)`: 날짜가 있을 때만 `low`를 넣는다. `FIELDS`와 `sameWords`에도 더한다.
- `Looks.day()`는 예전 값 2를 `DDay.COUNT`로 읽는다.
- `DDay.style(low, chosen, peeked)`: 머리는 고른 형식, 바닥은 `DATE`. 눌러 볼 때는 서로 반대다.
- `DDay.low(it)`, `DDay.lead(YearMonth)`: 1일 앞의 빈칸 수(일요일 시작).
- 테스트: 자리가 수정, 되돌리기, 합치기, 내보내기와 불러오기를 거쳐도 남는다. 날짜를 지우면 함께 사라진다.

### Task 2: 표시 (`DocActivity`, `MemoWidget`, `item_peek_below.xml`, `MenuActivity`)

- 아래에 둘지를 형식 대신 `DDay.low(it)`로 정한다. 형식은 `DDay.style()`이 정한다. 바닥의 날짜도 눌러 볼 수 있다.

### Task 3: 입력창 (`AddActivity`)

- 날짜 창을 없애고, 같은 창에서 달력을 보여준다.

## Review Focus

1. 자동 삭제를 켠 채 지난 날짜로 바꿈: 메모가 지워지지 않는다.
2. 달력이 보일 때 화면을 돌림, 뒤로 가기, 바깥 누름: 쓰던 내용이 남는다.
3. *12월 31일*을 쓰던 기기의 업데이트: 날짜가 *D-3*으로 보인다.
4. 자리만 바꾼 수정의 되돌리기: 자리가 돌아온다.
5. 글자 200%, 가로 화면: 달력을 끝까지 볼 수 있고 *취소*가 보인다.
