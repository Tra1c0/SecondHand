package dev.personal.secondhand.devicetest;

import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Stage 124: what the suggestion strip shows over time. A dump from the host takes about a second, so a word that stands there
 * only for a moment, or a strip that is empty for a moment, cannot be seen with it. This reads the strip on the device every few
 * milliseconds and returns every change of it together with every change of the test app's fields, on one clock.
 * Test app only; it holds fixed test words.
 */
final class StripWatch {
    private static final String STRIP = "dev.personal.agentkeyboard.debug:id/suggestion_strip_view";
    private static final int PAUSE_MS = 15;
    private static final Object LOCK = new Object();
    private static final ArrayList<Object[]> fields = new ArrayList<>();

    private StripWatch() {}

    /** A field of the test app changed (MainActivity). */
    static void onFieldChanged(String field, CharSequence text) {
        synchronized (LOCK) {
            if (fields.size() > 500) fields.clear();
            fields.add(new Object[]{SystemClock.uptimeMillis(), field, text.toString()});
        }
    }

    /** {"reads":n,"end":ms,"strip":[[ms,[text,...]],...],"fields":[[ms,field,text],...]}, in milliseconds from the start of the watch. */
    static String watch(long millis) throws JSONException {
        final ProbeAccessibilityService service = ProbeAccessibilityService.instance;
        if (service == null) return "{\"error\":\"the accessibility probe is not connected\"}";
        synchronized (LOCK) {
            fields.clear();
        }
        final long start = SystemClock.uptimeMillis();
        final JSONArray strip = new JSONArray();
        String last = null;
        int reads = 0;
        while (SystemClock.uptimeMillis() - start < millis) {
            if (android.os.Build.VERSION.SDK_INT >= 33) service.clearCache();
            final long at = SystemClock.uptimeMillis() - start; // before the read: the strip is at least this new
            final JSONArray texts = new JSONArray();
            final boolean found = readStrip(service.getWindows(), texts);
            reads++;
            final String now = found ? texts.toString() : "none";
            if (!now.equals(last)) {
                last = now;
                strip.put(new JSONArray().put(at).put(found ? texts : JSONObject.NULL));
            }
            SystemClock.sleep(PAUSE_MS);
        }
        final JSONArray changes = new JSONArray();
        synchronized (LOCK) {
            for (Object[] change : fields) changes.put(new JSONArray().put((Long) change[0] - start).put(change[1]).put(change[2]));
        }
        return new JSONObject().put("reads", reads).put("end", SystemClock.uptimeMillis() - start)
                .put("strip", strip).put("fields", changes).toString();
    }

    private static boolean readStrip(List<AccessibilityWindowInfo> windows, JSONArray texts) {
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            final AccessibilityNodeInfo root = window.getRoot();
            if (root == null) continue;
            for (AccessibilityNodeInfo view : root.findAccessibilityNodeInfosByViewId(STRIP)) {
                if (!view.isVisibleToUser()) continue;
                addTexts(view, texts, 0);
                return true;
            }
        }
        return false;
    }

    /** The words and chips: views with a text. The tools are buttons with only a description. */
    private static void addTexts(AccessibilityNodeInfo node, JSONArray texts, int depth) {
        if (depth > 20 || !node.isVisibleToUser()) return;
        final CharSequence text = node.getText();
        if (text != null && text.toString().trim().length() > 0) texts.put(text.toString());
        for (int i = 0; i < node.getChildCount(); i++) {
            final AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) addTexts(child, texts, depth + 1);
        }
    }
}
