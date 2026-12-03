package de.solvex.instasave.parse;

import android.util.Base64;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public record MediaItem(String url, boolean video, MediaPlatform platform) {
  public MediaItem {
    java.util.Objects.requireNonNull(platform);
    if (!UrlPolicy.isMedia(URI.create(url)))
      throw new IllegalArgumentException("Ungültige Medienadresse");
  }

  public static MediaItem fromNode(JSONObject node, MediaPlatform platform) throws Exception {
    for (String field : new String[] {"originalUrl", "mediaUrl", "downloadUrl"}) {
      String candidate = node.optString(field, "");
      if (candidate.isEmpty()) continue;
      URI uri = URI.create(candidate);
      if ("https".equalsIgnoreCase(uri.getScheme())
          && "dl.snapcdn.app".equalsIgnoreCase(uri.getHost())
          && uri.getRawQuery() != null) {
        for (String parameter : uri.getRawQuery().split("&")) {
          if (!parameter.startsWith("token=")) continue;
          String token = URLDecoder.decode(parameter.substring(6), "UTF-8");
          String[] parts = token.split("\\.");
          if (parts.length != 3) continue;
          JSONObject payload =
              new JSONObject(
                  new String(
                      Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP),
                      StandardCharsets.UTF_8));
          candidate = payload.optString("url", "");
          break;
        }
      }
      if (!candidate.isEmpty() && UrlPolicy.isMedia(URI.create(candidate)))
        return new MediaItem(candidate, node.optBoolean("isVideo"), platform);
    }
    throw new IllegalArgumentException("Keine zulässige Medienadresse");
  }
}
