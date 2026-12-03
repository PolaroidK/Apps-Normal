package de.solvex.instasave.parse;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;

/** Begrenzte Auflösungsanfragen mit kurzlebigen Cookies je Suchvorgang. */
public final class ResolverHttp {
  private final MediaPlatform platform;

  public ResolverHttp(MediaPlatform platform) {
    this.platform = platform;
  }

  private final CookieManager cookies =
      new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);
  private volatile boolean cancelled;
  private volatile HttpURLConnection active;

  public void cancel() {
    cancelled = true;
    HttpURLConnection connection = active;
    if (connection != null) connection.disconnect();
  }

  public synchronized JSONObject request(String method, String address, JSONObject options)
      throws Exception {
    URI uri = URI.create(address);
    String body = options.optString("body", "");
    for (int redirects = 0; redirects < 6; redirects++) {
      if (cancelled) throw new InterruptedException();
      if (!UrlPolicy.isResolver(uri, platform))
        throw new IllegalArgumentException("Ungültiges Anfrageziel");
      if (!method.equals("GET") && !method.equals("POST") && !method.equals("HEAD"))
        throw new IllegalArgumentException("Ungültige Methode");
      HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
      active = connection;
      try {
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setRequestProperty("Accept-Encoding", "identity");
        JSONObject headers = options.optJSONObject("headers");
        if (headers != null) {
          var names = headers.keys();
          while (names.hasNext()) {
            String name = names.next();
            if (!name.equalsIgnoreCase("host")
                && !name.equalsIgnoreCase("content-length")
                && !name.equalsIgnoreCase("accept-encoding"))
              connection.setRequestProperty(name, headers.getString(name));
          }
        }
        if (headers == null || !headers.has("cookie")) {
          for (Map.Entry<String, List<String>> entry : cookies.get(uri, Map.of()).entrySet())
            connection.setRequestProperty(entry.getKey(), String.join("; ", entry.getValue()));
        }
        if (method.equals("POST")) {
          connection.setDoOutput(true);
          try (var output = connection.getOutputStream()) {
            output.write(body.getBytes(StandardCharsets.UTF_8));
          }
        }
        int status = connection.getResponseCode();
        android.util.Log.i("InstaSaveParser", "HTTP " + status + " · " + uri.getHost());
        cookies.put(uri, connection.getHeaderFields());
        String location = connection.getHeaderField("Location");
        if (status >= 300 && status < 400 && location != null) {
          uri = uri.resolve(location);
          if (status == 303 || ((status == 301 || status == 302) && method.equals("POST"))) {
            method = "GET";
            body = "";
          }
          continue;
        }
        JSONObject responseHeaders = new JSONObject();
        for (Map.Entry<String, List<String>> entry : connection.getHeaderFields().entrySet()) {
          if (entry.getKey() != null)
            responseHeaders.put(entry.getKey(), String.join(", ", entry.getValue()));
        }
        String responseBody = "";
        InputStream stream =
            status >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (stream != null && !method.equals("HEAD")) {
          try (InputStream input = stream;
              ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) != -1; ) {
              if (cancelled) throw new InterruptedException();
              if (output.size() + count > 12 * 1024 * 1024)
                throw new IllegalStateException("Antwort zu groß");
              output.write(buffer, 0, count);
            }
            responseBody = output.toString(StandardCharsets.UTF_8.name());
          }
        }
        return new JSONObject()
            .put("url", uri.toString())
            .put("statusCode", status)
            .put("headers", responseHeaders)
            .put("body", responseBody);
      } finally {
        connection.disconnect();
        active = null;
      }
    }
    throw new IllegalStateException("Zu viele Weiterleitungen");
  }
}
