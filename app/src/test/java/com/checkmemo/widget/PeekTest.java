package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PeekTest {
    private final Peek peek = new Peek();

    @Test
    public void aTapShowsTheDateOfOneMemoInOneWidget() {
        peek.tap(1, 5);
        assertEquals(Peek.IN, peek.of(1, 5));
        assertEquals(Peek.NONE, peek.of(1, 6));
        assertEquals("another widget with the same document", Peek.NONE, peek.of(2, 5));
    }

    @Test
    public void itStaysStillBetweenTheTwoFades() {
        int turn = peek.tap(1, 5);
        for (int phase : new int[]{Peek.SHOWN, Peek.OUT, Peek.NONE}) {
            assertTrue(peek.go(turn, phase));
            assertEquals(phase, peek.of(1, 5));
        }
    }

    @Test
    public void aSecondTapGoesBackAtOnceAndAThirdShowsItAgain() {
        peek.tap(1, 5);
        peek.tap(1, 5);
        assertEquals(Peek.OUT, peek.of(1, 5));
        int turn = peek.tap(1, 5);
        assertEquals(Peek.IN, peek.of(1, 5));
        peek.go(turn, Peek.SHOWN);
        peek.tap(1, 5);
        assertEquals("also once it stands still", Peek.OUT, peek.of(1, 5));
    }

    @Test
    public void theTimerOfAnEarlierTapDoesNothing() {
        int first = peek.tap(1, 5);
        int second = peek.tap(1, 6);
        assertEquals(Peek.NONE, peek.of(1, 5));
        assertFalse(peek.go(first, Peek.OUT));
        assertEquals(Peek.IN, peek.of(1, 6));
        assertTrue(peek.go(second, Peek.OUT));
    }

    @Test
    public void withoutMotionItIsShownOrNotAndNothingInBetween() {
        assertEquals(Peek.SHOWN, Peek.still(Peek.IN));
        assertEquals(Peek.SHOWN, Peek.still(Peek.SHOWN));
        assertEquals(Peek.NONE, Peek.still(Peek.OUT));
        assertEquals(Peek.NONE, Peek.still(Peek.NONE));
    }
}
