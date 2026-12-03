package de.solvex.instasave.download;

import java.util.Locale;

/** Dateiendungen sichern die Übergabe ab, wenn ein Server einen generischen MIME-Typ liefert. */
public final class MediaTypes {
  private MediaTypes() {}

  public static String resolve(String name, String reported) {
    String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
    if (lower.endsWith(".mp4")) return "video/mp4";
    if (lower.endsWith(".webm")) return "video/webm";
    if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
    if (lower.endsWith(".png")) return "image/png";
    if (lower.endsWith(".webp")) return "image/webp";
    return reported == null || reported.isBlank() ? "application/octet-stream" : reported;
  }

  public static boolean video(String mime) {
    return mime != null && mime.startsWith("video/");
  }
}
