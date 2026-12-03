package de.solvex.instasave.parse;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Lokale Parser laufen in einer unsichtbaren WebView, ohne fremde Webseiten zu laden. */
public final class ParserEngine {
  public interface Callback {
    void complete(List<MediaItem> items);

    void failed();
  }

  private final Context context;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private WebView view;
  private ResolverHttp http;
  private int generation;
  private Runnable timeout;

  public ParserEngine(Context context) {
    this.context = context;
  }

  public void start(String link, Callback callback) {
    cancel();
    int current = generation;
    MediaPlatform platform = MediaPlatform.fromLink(link);
    http = new ResolverHttp(platform);
    ResolverHttp client = http;
    timeout =
        () -> {
          if (current == generation) {
            cancel();
            callback.failed();
          }
        };
    main.postDelayed(timeout, 90000);
    worker.execute(() -> {
      try {
        String resolved = link;
        if (platform == MediaPlatform.INSTAGRAM
            && java.net.URI.create(link).getPath().startsWith("/share/"))
          resolved = client.request("GET", link, new JSONObject()).getString("url");
        String address = resolved;
        List<String> sources = new ArrayList<>();
        for (String parser : platform.parsers()) {
          try (var input = context.getAssets().open("parsers/" + parser)) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) != -1; ) bytes.write(buffer, 0, count);
            sources.add(bytes.toString(StandardCharsets.UTF_8.name()));
          }
        }
        main.post(() -> {
          if (current == generation) evaluate(address, sources, 0, current, client, callback);
        });
      } catch (Exception error) {
        main.post(() -> fail(current, callback));
      }
    });
  }

  @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
  private void evaluate(
      String address,
      List<String> sources,
      int index,
      int current,
      ResolverHttp client,
      Callback callback) {
    if (view == null) {
      view = new WebView(context);
      view.getSettings().setJavaScriptEnabled(true);
      view.getSettings().setAllowFileAccess(false);
      view.getSettings().setAllowContentAccess(false);
      view.getSettings().setBlockNetworkLoads(true);
      view.addJavascriptInterface(new HttpBridge(client), "InstaSaveHttp");
      view.setWebViewClient(
          new WebViewClient() {
            private boolean started;

            @Override
            public void onPageFinished(WebView web, String url) {
              if (!started && current == generation) {
                started = true;
                evaluate(address, sources, index, current, client, callback);
              }
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                WebView web, WebResourceRequest request) {
              return new WebResourceResponse(
                  "text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView web, WebResourceRequest request) {
              return true;
            }
          });
      view.loadDataWithBaseURL(
          "https://instasave.invalid/",
          "<!doctype html><html><head><meta charset=\"utf-8\"></head><body></body></html>",
          "text/html",
          "UTF-8",
          null);
      return;
    }
    String script =
        "(function(){'use strict';var inAndroid=true;var atlasJsInput="
            + JSONObject.quote(address)
            + ";function logD(){}function logE(){}function fetch2(method,url,options){return"
            + " InstaSaveHttp.request(method,url,JSON.stringify(options||{}));}return eval("
            + JSONObject.quote(sources.get(index))
            + ");})()";
    view.evaluateJavascript(
        script,
        value -> {
          if (current != generation) return;
          android.util.Log.i(
              "InstaSaveParser", "Parser " + index + " · Ergebnislänge " + value.length());
          try {
            Object decoded = new JSONTokener(value).nextValue();
            JSONObject result =
                decoded instanceof String ? new JSONObject((String) decoded) : (JSONObject) decoded;
            JSONArray nodes = result.optJSONArray("nodes");
            List<MediaItem> media = new ArrayList<>();
            if (nodes != null)
              for (int i = 0; i < nodes.length() && i < 100; i++) {
                JSONObject node = nodes.getJSONObject(i);
                media.add(MediaItem.fromNode(node, MediaPlatform.fromLink(address)));
              }
            if (!media.isEmpty()) {
              cancel();
              callback.complete(media);
              return;
            }
          } catch (Exception ignored) {
            /* Nächsten unabhängigen Parser versuchen. */
          }
          if (index + 1 < sources.size())
            evaluate(address, sources, index + 1, current, client, callback);
          else fail(current, callback);
        });
  }

  private void fail(int current, Callback callback) {
    if (current == generation) {
      cancel();
      callback.failed();
    }
  }

  public void cancel() {
    generation++;
    if (timeout != null) main.removeCallbacks(timeout);
    if (http != null) {
      http.cancel();
      http = null;
    }
    if (view != null) {
      view.removeJavascriptInterface("InstaSaveHttp");
      view.destroy();
      view = null;
    }
  }

  public void close() {
    cancel();
    worker.shutdownNow();
  }

  public static final class HttpBridge {
    private final ResolverHttp client;

    HttpBridge(ResolverHttp client) {
      this.client = client;
    }

    @JavascriptInterface
    public String request(String method, String address, String options) {
      try {
        return client.request(method, address, new JSONObject(options)).toString();
      } catch (Exception error) {
        android.util.Log.w(
            "InstaSaveParser", "Netzwerkfehler: " + error.getClass().getSimpleName());
        return "{\"statusCode\":0,\"headers\":{},\"body\":\"\"}";
      }
    }
  }
}
