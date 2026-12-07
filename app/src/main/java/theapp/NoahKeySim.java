package com.lastnoah.theapp;

import android.util.Log;
import android.view.KeyEvent;

/** Key simulation via `input` shell command. Works without root on most devices. */
public class NoahKeySim {
    private static final String TAG = "NoahKeySim";

    private static int keyCodeFor(String action) {
        if ("UP".equals(action))        return KeyEvent.KEYCODE_DPAD_UP;
        if ("DOWN".equals(action))      return KeyEvent.KEYCODE_DPAD_DOWN;
        if ("LEFT".equals(action))      return KeyEvent.KEYCODE_DPAD_LEFT;
        if ("RIGHT".equals(action))     return KeyEvent.KEYCODE_DPAD_RIGHT;
        if ("ENTER".equals(action))    return KeyEvent.KEYCODE_DPAD_CENTER;
        if ("BACK".equals(action))      return KeyEvent.KEYCODE_BACK;
        if ("HOME".equals(action))      return KeyEvent.KEYCODE_HOME;
        if ("MENU".equals(action))     return KeyEvent.KEYCODE_MENU;
        if ("PLAY".equals(action))      return KeyEvent.KEYCODE_MEDIA_PLAY;
        if ("PAUSE".equals(action))     return KeyEvent.KEYCODE_MEDIA_PAUSE;
        if ("PLAY_PAUSE".equals(action)) return KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        if ("FF".equals(action))        return KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        if ("REW".equals(action))       return KeyEvent.KEYCODE_MEDIA_REWIND;
        if ("STOP".equals(action))      return KeyEvent.KEYCODE_MEDIA_STOP;
        if ("NEXT".equals(action))       return KeyEvent.KEYCODE_MEDIA_NEXT;
        if ("PREV".equals(action))      return KeyEvent.KEYCODE_MEDIA_PREVIOUS;
        if ("VOL_UP".equals(action))    return KeyEvent.KEYCODE_VOLUME_UP;
        if ("VOL_DOWN".equals(action))  return KeyEvent.KEYCODE_VOLUME_DOWN;
        if ("VOL_MUTE".equals(action))  return KeyEvent.KEYCODE_VOLUME_MUTE;
        if ("POWER".equals(action))     return KeyEvent.KEYCODE_POWER;
        if ("SEARCH".equals(action))     return KeyEvent.KEYCODE_SEARCH;
        if ("INFO".equals(action))      return KeyEvent.KEYCODE_INFO;
        if ("CHANNEL_UP".equals(action)) return KeyEvent.KEYCODE_CHANNEL_UP;
        if ("CHANNEL_DOWN".equals(action)) return KeyEvent.KEYCODE_CHANNEL_DOWN;
        if ("CAPTIONS".equals(action))  return KeyEvent.KEYCODE_CAPTIONS;
        if ("GUIDE".equals(action))    return KeyEvent.KEYCODE_GUIDE;
        if ("SETTINGS".equals(action))  return KeyEvent.KEYCODE_SETTINGS;
        if ("RED".equals(action))       return KeyEvent.KEYCODE_PROG_RED;
        if ("GREEN".equals(action))     return KeyEvent.KEYCODE_PROG_GREEN;
        if ("YELLOW".equals(action))    return KeyEvent.KEYCODE_PROG_YELLOW;
        if ("BLUE".equals(action))      return KeyEvent.KEYCODE_PROG_BLUE;
        if ("0".equals(action))         return KeyEvent.KEYCODE_0;
        if ("1".equals(action))         return KeyEvent.KEYCODE_1;
        if ("2".equals(action))         return KeyEvent.KEYCODE_2;
        if ("3".equals(action))         return KeyEvent.KEYCODE_3;
        if ("4".equals(action))         return KeyEvent.KEYCODE_4;
        if ("5".equals(action))         return KeyEvent.KEYCODE_5;
        if ("6".equals(action))         return KeyEvent.KEYCODE_6;
        if ("7".equals(action))         return KeyEvent.KEYCODE_7;
        if ("8".equals(action))         return KeyEvent.KEYCODE_8;
        if ("9".equals(action))         return KeyEvent.KEYCODE_9;
        if ("STAR".equals(action))       return KeyEvent.KEYCODE_STAR;
        if ("POUND".equals(action))      return KeyEvent.KEYCODE_POUND;
        return -1;
    }

    public static void send(String action) {
        if (action == null || action.isEmpty()) return;
        action = action.trim().toUpperCase();
        int code = keyCodeFor(action);
        if (code == -1) {
            Log.w(TAG, "Unknown action: " + action);
            return;
        }
        try {
            Runtime.getRuntime().exec("input keyevent " + code);
            Log.d(TAG, "sent: " + action + " (code=" + code + ")");
        } catch (Exception e) {
            Log.e(TAG, "input keyevent failed: " + e.getMessage());
        }
    }

    public static void typeText(String text) {
        if (text == null || text.isEmpty()) return;
        try {
            String escaped = text.replace("\\", "\\\\").replace("'", "\\'").replace(" ", "%s");
            Runtime.getRuntime().exec("input text '" + escaped + "'");
        } catch (Exception e) {
            Log.e(TAG, "typeText failed: " + e.getMessage());
        }
    }

    public static void tap(int x, int y) {
        try { Runtime.getRuntime().exec("input tap " + x + " " + y); }
        catch (Exception e) { Log.e(TAG, "tap failed", e); }
    }

    public static void swipe(int x1, int y1, int x2, int y2) {
        try { Runtime.getRuntime().exec("input swipe " + x1 + " " + y1 + " " + x2 + " " + y2); }
        catch (Exception e) { Log.e(TAG, "swipe failed", e); }
    }
}