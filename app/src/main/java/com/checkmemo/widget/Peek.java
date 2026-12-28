package com.checkmemo.widget;

/** The memo in a widget whose target date is shown for a moment. Only one at a time, and never saved. */
final class Peek {
    /** Fading in and out, and standing still in between, so that other changes of the widget do not fade it again. */
    static final int NONE = 0, IN = 1, SHOWN = 2, OUT = 3;
    /** How long the date stays, and how long one fades into the other, as in res/anim/peek_in and peek_out. */
    static final int SHOW_MS = 3000, FADE_MS = 300;

    private int widget, phase, turn;
    private long item;

    /** Shows the date, or goes back when it is shown already. Returns the number of this tap, for its timers. */
    int tap(int widget, long item) {
        int now = of(widget, item);
        phase = now == IN || now == SHOWN ? OUT : IN;
        this.widget = widget;
        this.item = item;
        return ++turn;
    }

    int of(int widget, long item) {
        return this.widget == widget && this.item == item ? phase : NONE;
    }

    /** What is shown without motion: the end of each fade at once. */
    static int still(int phase) {
        return phase == IN ? SHOWN : phase == OUT ? NONE : phase;
    }

    /** The next phase, when its time has come. Returns false when another tap came after this one. */
    boolean go(int turn, int phase) {
        if (turn != this.turn) return false;
        this.phase = phase;
        return true;
    }
}
