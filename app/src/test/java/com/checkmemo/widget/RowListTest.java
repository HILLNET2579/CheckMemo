package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RowListTest {
    /** Three rows of 100, with lines of 1 between them. */
    private static final float[] MIDDLES = {50, 151, 252};

    @Test
    public void aRowReachesTheFirstAndTheLastPlace() {
        assertEquals(2, RowList.place(MIDDLES, 0, 202, 302));
        assertEquals(2, RowList.place(MIDDLES, 1, 202, 302));
        assertEquals(0, RowList.place(MIDDLES, 2, 0, 100));
        assertEquals(0, RowList.place(MIDDLES, 1, 0, 100));
    }

    @Test
    public void aRowChangesPlaceWhenItCoversHalfOfTheNext() {
        assertEquals(0, RowList.place(MIDDLES, 0, 45, 145));
        assertEquals(1, RowList.place(MIDDLES, 0, 55, 155));
        assertEquals(1, RowList.place(MIDDLES, 1, 101, 201));
    }
}
