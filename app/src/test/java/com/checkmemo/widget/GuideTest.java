package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class GuideTest {
    @Test
    public void theGuideTellsWhatASwipeDoesNow() {
        assertEquals("왼쪽으로 밀면 삭제", GuideActivity.swipeWords(true, Store.SWIPE_DELETE));
        assertEquals("오른쪽으로 밀면 수정", GuideActivity.swipeWords(false, Store.SWIPE_EDIT));
        assertEquals("왼쪽으로 밀면 수정", GuideActivity.swipeWords(true, Store.SWIPE_EDIT));
        assertNull(GuideActivity.swipeWords(false, Store.SWIPE_NONE));
    }
}
