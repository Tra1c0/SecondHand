package dev.personal.secondhand.devicetest;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebView;

/** Stage 124: a text area in a web page, as in a browser or in an app that shows web pages. The page is fixed and loads nothing. */
final class WebField {
    private static final String PAGE = "<!doctype html><html><head><meta name=viewport content='width=device-width'></head>"
            + "<body style='margin:0'><textarea id=t autocapitalize=sentences style='width:100%;height:52px;font-size:15px;border:1px solid #888;"
            + "box-sizing:border-box'></textarea><script>t.addEventListener('input',()=>host.changed(t.value))</script></body></html>";

    private WebField() {}

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    static View create(Context context, ValueCallback<String> changed) {
        final WebView view = new WebView(context);
        view.getSettings().setJavaScriptEnabled(true);
        view.addJavascriptInterface(new Host(changed), "host");
        view.loadDataWithBaseURL(null, PAGE, "text/html", "utf-8", null);
        return view;
    }

    static final class Host {
        private final ValueCallback<String> changed;

        Host(ValueCallback<String> changed) {
            this.changed = changed;
        }

        @JavascriptInterface
        public void changed(String text) {
            changed.onReceiveValue(text);
        }
    }
}
