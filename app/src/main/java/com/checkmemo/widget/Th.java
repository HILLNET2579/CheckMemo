package com.checkmemo.widget;

/** The 4 themes: drawables and colors by theme index. Night colors come from values-night. */
final class Th {
    private Th() {}

    static final String[] NAMES = {"아이보리", "화이트", "세이지", "블루"};

    static final int[] ROOT = {R.drawable.bg_root_t0, R.drawable.bg_root_t1, R.drawable.bg_root_t2, R.drawable.bg_root_t3};
    static final int[] DISC_ACC = {R.drawable.disc_acc_t0, R.drawable.disc_acc_t1, R.drawable.disc_acc_t2, R.drawable.disc_acc_t3};
    static final int[] DISC_TRK = {R.drawable.disc_trk_t0, R.drawable.disc_trk_t1, R.drawable.disc_trk_t2, R.drawable.disc_trk_t3};
    static final int[] TAG_ON = {R.drawable.tag_on_t0, R.drawable.tag_on_t1, R.drawable.tag_on_t2, R.drawable.tag_on_t3};
    static final int[] TAG_OFF = {R.drawable.tag_off_t0, R.drawable.tag_off_t1, R.drawable.tag_off_t2, R.drawable.tag_off_t3};
    static final int[] BOX_ON = {R.drawable.box_on_t0, R.drawable.box_on_t1, R.drawable.box_on_t2, R.drawable.box_on_t3};
    static final int[] BOX_OFF = {R.drawable.box_off_t0, R.drawable.box_off_t1, R.drawable.box_off_t2, R.drawable.box_off_t3};
    static final int[] CTL = {R.drawable.ctl_t0, R.drawable.ctl_t1, R.drawable.ctl_t2, R.drawable.ctl_t3};

    static final int[] GROUND = {R.color.t0_ground, R.color.t1_ground, R.color.t2_ground, R.color.t3_ground};
    static final int[] INK = {R.color.t0_ink, R.color.t1_ink, R.color.t2_ink, R.color.t3_ink};
    static final int[] SOFT = {R.color.t0_soft, R.color.t1_soft, R.color.t2_soft, R.color.t3_soft};
    static final int[] BOX = {R.color.t0_box, R.color.t1_box, R.color.t2_box, R.color.t3_box};
    static final int[] ACCENT = {R.color.t0_accent, R.color.t1_accent, R.color.t2_accent, R.color.t3_accent};
    static final int[] ON_ACCENT = {R.color.t0_on_accent, R.color.t1_on_accent, R.color.t2_on_accent, R.color.t3_on_accent};
    static final int[] TRACK = {R.color.t0_track, R.color.t1_track, R.color.t2_track, R.color.t3_track};

    static int clamp(int t) {
        return t < 0 || t >= ROOT.length ? 0 : t;
    }
}
