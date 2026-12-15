package cl.boletaprint.urovo;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Preferencias simples de impresión.
 */
public final class AppPrefs {

    private static final String NAME = "boletaprint_prefs";

    private static final String KEY_THRESHOLD = "threshold";
    private static final String KEY_FEED = "feed";
    private static final String KEY_END_FEED = "end_feed";
    private static final String KEY_AUTO_FEED = "auto_feed";
    private static final String KEY_OVERLAY_X = "overlay_x";
    private static final String KEY_OVERLAY_Y = "overlay_y";

    private AppPrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int getThreshold(Context context) {
        return prefs(context).getInt(KEY_THRESHOLD, 160);
    }

    public static void setThreshold(Context context, int value) {
        prefs(context).edit().putInt(KEY_THRESHOLD, clamp(value, 1, 254)).apply();
    }

    public static int getFeedDots(Context context) {
        return prefs(context).getInt(KEY_FEED, 16);
    }

    public static void setFeedDots(Context context, int value) {
        prefs(context).edit().putInt(KEY_FEED, clamp(value, 0, 160)).apply();
    }

    public static int getEndFeedDots(Context context) {
        return prefs(context).getInt(KEY_END_FEED, 160);
    }

    public static void setEndFeedDots(Context context, int value) {
        prefs(context).edit().putInt(KEY_END_FEED, clamp(value, 0, 400)).apply();
    }

    public static boolean isAutoFeed(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_FEED, true);
    }

    public static void setAutoFeed(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_AUTO_FEED, value).apply();
    }

    public static int getEffectiveFeedDots(Context context) {
        return isAutoFeed(context) ? getFeedDots(context) : 0;
    }

    public static int getEffectiveEndFeedDots(Context context) {
        return isAutoFeed(context) ? getEndFeedDots(context) : 0;
    }

    public static int getOverlayX(Context context) {
        return prefs(context).getInt(KEY_OVERLAY_X, -1);
    }

    public static int getOverlayY(Context context) {
        return prefs(context).getInt(KEY_OVERLAY_Y, -1);
    }

    public static void setOverlayPosition(Context context, int x, int y) {
        prefs(context).edit().putInt(KEY_OVERLAY_X, x).putInt(KEY_OVERLAY_Y, y).apply();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
