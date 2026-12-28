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
        assertTrue(peek.shows(1, 5));
        assertFalse(peek.shows(1, 6));
        assertFalse("another widget with the same document", peek.shows(2, 5));
    }

    @Test
    public void itGoesBackWhenItsTimeIsOver() {
        int turn = peek.tap(1, 5);
        assertTrue(peek.end(turn));
        assertFalse(peek.shows(1, 5));
    }

    @Test
    public void aSecondTapGoesBackAtOnceAndAThirdShowsItAgain() {
        int first = peek.tap(1, 5);
        peek.tap(1, 5);
        assertFalse(peek.shows(1, 5));
        peek.tap(1, 5);
        assertTrue(peek.shows(1, 5));
        assertFalse("not cut short by the first tap", peek.end(first));
        assertTrue(peek.shows(1, 5));
    }

    @Test
    public void theTimerOfAnEarlierTapDoesNothing() {
        int first = peek.tap(1, 5);
        int second = peek.tap(1, 6);
        assertFalse(peek.shows(1, 5));
        assertFalse(peek.end(first));
        assertTrue(peek.shows(1, 6));
        assertTrue(peek.end(second));
    }
}
