package com.checkmemo.widget;

/** The memo in a widget whose target date is shown for a moment. Only one at a time, and never saved. */
final class Peek {
    /** How long the date stays, and how long the app takes to fade one into the other. Widgets change at once. */
    static final int SHOW_MS = 3000, FADE_MS = 300;

    private int widget, turn;
    private long item;
    private boolean on;

    /** Shows the date, or goes back when it is shown already. Returns the number of this tap, for its timer. */
    int tap(int widget, long item) {
        on = !shows(widget, item);
        this.widget = widget;
        this.item = item;
        return ++turn;
    }

    boolean shows(int widget, long item) {
        return on && this.widget == widget && this.item == item;
    }

    /** The time of a tap is over. Returns false when another one came after it. */
    boolean end(int turn) {
        if (turn != this.turn) return false;
        on = false;
        return true;
    }
}
