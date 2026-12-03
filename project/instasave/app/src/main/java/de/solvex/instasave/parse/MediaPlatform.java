package de.solvex.instasave.parse;

import java.net.URI;
import java.util.List;

/** Plattformzuordnung für Parserauswahl, Download-Header und gespeicherten Verlauf. */
public enum MediaPlatform {
  INSTAGRAM,
  FACEBOOK;

  public static MediaPlatform fromLink(String link) {
    URI uri = URI.create(link);
    if (UrlPolicy.isInstagram(uri)) return INSTAGRAM;
    if (UrlPolicy.isFacebookVideo(uri)) return FACEBOOK;
    throw new IllegalArgumentException("Nicht unterstützter Medienlink");
  }

  public static MediaPlatform fromStored(String value) {
    return FACEBOOK.name().equals(value) ? FACEBOOK : INSTAGRAM;
  }

  public List<String> parsers() {
    return this == FACEBOOK
        ? List.of("facebook_public.js")
        : List.of(
            "saveinsta_to_downloader.js",
            "instagram_nologin5_polaris.js",
            "instagram_shortcode_graphql.js");
  }

  public String referer() {
    return this == FACEBOOK ? "https://www.facebook.com/" : "https://www.instagram.com/";
  }
}
