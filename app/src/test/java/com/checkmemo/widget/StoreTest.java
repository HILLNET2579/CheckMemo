package com.checkmemo.widget;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StoreTest {
    @Test
    public void aButtonHidesOnlyWhileASwipeDoesTheSame() {
        assertTrue(Store.shown(true, Store.SWIPE_DELETE, Store.SWIPE_EDIT, Store.SWIPE_DELETE));
        assertFalse(Store.shown(false, Store.SWIPE_DELETE, Store.SWIPE_EDIT, Store.SWIPE_DELETE));
        assertFalse(Store.shown(false, Store.SWIPE_NONE, Store.SWIPE_DELETE, Store.SWIPE_DELETE));
        assertTrue("no other way to delete", Store.shown(false, Store.SWIPE_NONE, Store.SWIPE_EDIT, Store.SWIPE_DELETE));
    }
}
