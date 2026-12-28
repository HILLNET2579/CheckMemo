package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class GuideDemoTest {
    private final GuideDemo demo = new GuideDemo();

    private String words() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < demo.items().length(); i++) b.append(demo.items().optJSONObject(i).optString("text")).append(' ');
        return b.toString().trim();
    }

    private long id(int i) {
        return demo.items().optJSONObject(i).optLong("id");
    }

    @Test
    public void anItemCanBeTickedAndMovedAndRemoved() {
        assertEquals("우유 달걀 빵", words());
        assertEquals(true, demo.items().optJSONObject(0).optBoolean("check"));
        demo.apply("toggle", id(0));
        assertFalse(demo.items().optJSONObject(0).optBoolean("check"));
        demo.move(0, 2);
        assertEquals("달걀 빵 우유", words());
        demo.apply("remove", id(1));
        assertEquals("달걀 우유", words());
    }

    @Test
    public void theExamplesComeBackWhenAllAreRemoved() {
        for (int i = 0; i < 3; i++) demo.apply("remove", id(0));
        assertEquals("우유 달걀 빵", words());
    }

    @Test
    public void addingStopsBeforeThePictureGrowsTooHigh() {
        for (int i = 0; i < 9; i++) demo.add();
        assertEquals("우유 달걀 빵 새 항목 새 항목 새 항목", words());
    }

    @Test
    public void theTitleGoesToTheOtherDocumentAndBack() {
        assertEquals("장보기", demo.name());
        demo.next();
        assertEquals("여행 준비", demo.name());
        assertEquals("여권 충전기 우산", words());
        demo.next();
        assertEquals("장보기", demo.name());
    }
}
