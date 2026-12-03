package de.solvex.instasave.parse;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Unterstützte Eingabelinks und zugehörige HTTPS-Ziele an der Netzwerkgrenze prüfen. */
public final class UrlPolicy {
  private static final Pattern LINK =
      Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);

  private UrlPolicy() {}

  public static String mediaLink(String text) {
    Matcher match = LINK.matcher(text == null ? "" : text.trim());
    if (!match.find()) throw new IllegalArgumentException("invalid_link");
    String value = match.group().replaceAll("[).,;]+$", "");
    URI uri = URI.create(value);
    if (!isInstagram(uri) && !isFacebookVideo(uri))
      throw new IllegalArgumentException("invalid_link");
    return uri.toString();
  }

  public static boolean isInstagram(URI uri) {
    return secure(uri) && domain(uri, "instagram.com");
  }

  public static boolean isFacebook(URI uri) {
    if (!secure(uri)) return false;
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    return java.util.Set.of(
            "facebook.com",
            "www.facebook.com",
            "m.facebook.com",
            "web.facebook.com",
            "mbasic.facebook.com",
            "fb.watch",
            "www.fb.watch")
        .contains(host);
  }

  public static boolean isFacebookVideo(URI uri) {
    if (!isFacebook(uri)) return false;
    String path = uri.getPath() == null ? "" : uri.getPath();
    if (domain(uri, "fb.watch")) return path.matches("/[A-Za-z0-9_-]+/?");
    if (path.matches("/reels?/\\d+/?")
        || path.matches("/share/[rv]/[A-Za-z0-9_-]+/?")
        || path.matches("/[^/]+/videos/(?:[^/]+/)?\\d+/?")) return true;
    return (path.matches("/watch/?")
            || path.equals("/video.php")
            || path.equals("/video/video.php"))
        && uri.getRawQuery() != null
        && Pattern.compile("(?:^|&)v=\\d+(?:&|$)").matcher(uri.getRawQuery()).find();
  }

  public static boolean isMedia(URI uri) {
    return secure(uri)
        && (domain(uri, "cdninstagram.com")
            || domain(uri, "fbcdn.net")
            || domain(uri, "instagram.com"));
  }

  public static boolean isResolver(URI uri) {
    return isInstagram(uri) || isFacebook(uri) || (secure(uri) && domain(uri, "saveinsta.to"));
  }

  public static boolean isResolver(URI uri, MediaPlatform platform) {
    return platform == MediaPlatform.FACEBOOK
        ? isFacebook(uri)
        : isInstagram(uri) || (secure(uri) && domain(uri, "saveinsta.to"));
  }

  private static boolean secure(URI uri) {
    return "https".equalsIgnoreCase(uri.getScheme())
        && uri.getHost() != null
        && uri.getUserInfo() == null
        && (uri.getPort() == -1 || uri.getPort() == 443);
  }

  private static boolean domain(URI uri, String domain) {
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    return host.equals(domain) || host.endsWith("." + domain);
  }
}
