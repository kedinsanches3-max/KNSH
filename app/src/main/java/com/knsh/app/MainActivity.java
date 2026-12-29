package com.knsh.app;
import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.webkit.*;
import java.util.*;

public class MainActivity extends Activity {
  WebView web; ValueCallback<Uri[]> pick;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this); setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(false);
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        if (!"knsh.app".equals(r.getUrl().getHost())) return null;
        try { return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html")); }
        catch (Exception e) { return null; }
      }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (pick != null) pick.onReceiveValue(null);
        pick = cb;
        String[] t = p.getAcceptTypes();
        if (t.length > 0 && "folder/knsh".equals(t[0])) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 2);
        else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1);
        return true;
      }
    });
    web.addJavascriptInterface(this, "KNSH");
    MusicService.control = (c, v) -> runOnUiThread(() -> web.evaluateJavascript("knshCmd('" + c + "'," + v + ")", null));
    if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
    web.loadUrl("https://knsh.app/");
  }
  @JavascriptInterface public void update(String title, String sub, boolean playing, double pos, double dur, String art, boolean fav) {
    runOnUiThread(() -> {
      MusicService.title = title; MusicService.sub = sub; MusicService.playing = playing; MusicService.fav = fav;
      MusicService.pos = (long) (pos * 1000); MusicService.dur = (long) (dur * 1000);
      if (art != null && !"=".equals(art)) {
        MusicService.art = null;
        if (art.contains(",")) try {
          byte[] d = android.util.Base64.decode(art.substring(art.indexOf(',') + 1), 0);
          android.graphics.Bitmap x = android.graphics.BitmapFactory.decodeByteArray(d, 0, d.length);
          if (x != null) MusicService.art = android.graphics.Bitmap.createScaledBitmap(x, 512, 512, true);
        } catch (Exception e) { }
      }
      try {
        if (MusicService.me != null) MusicService.me.refresh();
        else if (playing) startForegroundService(new Intent(this, MusicService.class));
      } catch (Exception e) { }
    });
  }
  @Override protected void onDestroy() {
    MusicService.control = null; stopService(new Intent(this, MusicService.class)); web.destroy(); super.onDestroy();
  }
  void walk(Uri tree, String id, List<Uri> out) {
    String[] cols = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME};
    try (Cursor c = getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), cols, null, null, null)) {
      while (c != null && c.moveToNext()) {
        if (Document.MIME_TYPE_DIR.equals(c.getString(1))) walk(tree, c.getString(0), out);
        else if (c.getString(2).toLowerCase().matches(".*\\.(mp3|m4a|aac|flac|ogg|opus|wav)")) out.add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)));
      }
    }
  }
  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (pick == null) return;
    List<Uri> out = new ArrayList<>();
    if (res == RESULT_OK && d != null) {
      if (req == 2) {
        String id = DocumentsContract.getTreeDocumentId(d.getData());
        String name = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1);
        walk(d.getData(), id, out);
        web.evaluateJavascript("window.knshFolder=" + org.json.JSONObject.quote(name), null);
      } else if (d.getClipData() != null) {
        for (int i = 0; i < d.getClipData().getItemCount(); i++) out.add(d.getClipData().getItemAt(i).getUri());
      } else out.add(d.getData());
    }
    pick.onReceiveValue(out.toArray(new Uri[0])); pick = null;
  }
  @Override public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (!focus) return;
    if (android.os.Build.VERSION.SDK_INT >= 28) {
      android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
      lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
      getWindow().setAttributes(lp);
    }
    getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
  }
  @Override public void onBackPressed() { moveTaskToBack(true); }
}
