package com.checkmemo.widget;

import android.os.Bundle;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Something that was deleted in a window, and its place, for undo until the window closes. */
final class Removed {
    final int at;
    final JSONObject what;

    Removed(int at, JSONObject what) {
        this.at = at;
        this.what = what;
    }

    static void keep(Bundle out, List<Removed> all) {
        int[] places = new int[all.size()];
        String[] gone = new String[all.size()];
        for (int i = 0; i < places.length; i++) {
            places[i] = all.get(i).at;
            gone[i] = all.get(i).what.toString();
        }
        out.putIntArray("places", places);
        out.putStringArray("removed", gone);
    }

    static List<Removed> from(Bundle state) {
        List<Removed> all = new ArrayList<>();
        int[] places = state.getIntArray("places");
        String[] gone = state.getStringArray("removed");
        for (int i = 0; i < places.length; i++) {
            try {
                all.add(new Removed(places[i], new JSONObject(gone[i])));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
        return all;
    }
}
