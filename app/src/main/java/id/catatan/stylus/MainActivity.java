package id.catatan.stylus;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.IOException;
import java.io.OutputStream;

public class MainActivity extends Activity {
    // Alamat lokal; halaman diambil dari dalam APK, tanpa internet
    private static final String HOME = "https://appassets.androidplatform.net/index.html";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.addJavascriptInterface(new Saver(), "AndroidSave");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!HOME.equals(r.getUrl().toString())) return null;
                try {
                    return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOME.equals(r.getUrl().toString());
            }
        });
        setContentView(web);
        web.loadUrl(HOME);
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    // Menyimpan JPG/PDF ke folder Download/CatatanStylus.
    // File besar (PDF banyak halaman) dikirim bertahap dari JavaScript: beginSave -> writeChunk... -> endSave
    private class Saver {
        private Uri uri;
        private OutputStream out;

        private void abort() {
            try { if (out != null) out.close(); } catch (Exception e) { }
            out = null;
            if (uri != null) {
                try { getContentResolver().delete(uri, null, null); } catch (Exception e) { }
                uri = null;
            }
        }

        @JavascriptInterface
        public synchronized boolean beginSave(String name, String mime) {
            abort();
            try {
                ContentResolver cr = getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                v.put(MediaStore.Downloads.MIME_TYPE, mime);
                v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CatatanStylus");
                uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return false;
                out = cr.openOutputStream(uri);
                if (out == null) { abort(); return false; }
                return true;
            } catch (Exception e) {
                abort();
                return false;
            }
        }

        @JavascriptInterface
        public synchronized boolean writeChunk(String base64) {
            if (out == null) return false;
            try {
                out.write(Base64.decode(base64, Base64.DEFAULT));
                return true;
            } catch (Exception e) {
                abort();
                return false;
            }
        }

        @JavascriptInterface
        public synchronized boolean endSave() {
            if (out == null) return false;
            try {
                out.close();
                out = null;
                uri = null;
                return true;
            } catch (Exception e) {
                abort();
                return false;
            }
        }
    }
}
