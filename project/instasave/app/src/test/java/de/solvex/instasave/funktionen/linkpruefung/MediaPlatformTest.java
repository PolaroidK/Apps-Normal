package de.solvex.instasave.funktionen.linkpruefung;

import de.solvex.instasave.parse.*;

import static org.junit.Assert.*;

import java.net.URI;
import org.junit.Test;

public class MediaPlatformTest {
  @Test
  public void acceptsPublicFacebookVideoShapes() {
    for (String link :
        new String[] {
          "https://www.facebook.com/reel/123456789/",
          "https://www.facebook.com/share/r/ExampleCode/",
          "https://fb.watch/ExampleCode/",
          "https://m.facebook.com/watch/?v=123456789&tracking=example",
          "https://www.facebook.com/Page/videos/123456789/",
          "https://www.facebook.com/Page/videos/example-title/123456789/"
        }) {
      assertEquals(link, UrlPolicy.mediaLink(link));
      assertEquals(MediaPlatform.FACEBOOK, MediaPlatform.fromLink(link));
    }
  }

  @Test
  public void rejectsNonVideoFacebookLinks() {
    for (String link :
        new String[] {
          "https://www.facebook.com/",
          "https://www.facebook.com/profile.php?id=123",
          "https://www.facebook.com/reel/123/not-a-video",
          "https://facebook.com.example.org/reel/123/",
          "https://www.facebook.com@127.0.0.1/reel/123/",
          "http://www.facebook.com/reel/123/"
        }) {
      assertFalse(UrlPolicy.isFacebookVideo(URI.create(link)));
      assertThrows(IllegalArgumentException.class, () -> UrlPolicy.mediaLink(link));
    }
  }

  @Test
  public void facebookNeverUsesInstagramResolver() {
    assertEquals(java.util.List.of("facebook_public.js"), MediaPlatform.FACEBOOK.parsers());
    assertFalse(
        UrlPolicy.isResolver(
            URI.create("https://saveinsta.to/api/ajaxSearch"), MediaPlatform.FACEBOOK));
    assertFalse(
        UrlPolicy.isResolver(URI.create("https://www.instagram.com/"), MediaPlatform.FACEBOOK));
    assertTrue(
        UrlPolicy.isResolver(
            URI.create("https://www.facebook.com/watch/?v=123"), MediaPlatform.FACEBOOK));
  }

  @Test
  public void existingHistoryDefaultsToInstagram() {
    assertEquals(MediaPlatform.INSTAGRAM, MediaPlatform.fromStored(""));
    assertEquals(MediaPlatform.INSTAGRAM, MediaPlatform.fromStored("unknown"));
    assertEquals(MediaPlatform.FACEBOOK, MediaPlatform.fromStored("FACEBOOK"));
  }

  @Test
  public void facebookUsesItsOwnDownloadReferer() {
    assertEquals("https://www.facebook.com/", MediaPlatform.FACEBOOK.referer());
    assertEquals("https://www.instagram.com/", MediaPlatform.INSTAGRAM.referer());
  }
}
