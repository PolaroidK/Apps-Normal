package de.solvex.instasave.funktionen.linkpruefung;

import de.solvex.instasave.parse.*;

import static org.junit.Assert.*;

import java.net.URI;
import org.junit.Test;

public class UrlPolicyTest {
  @Test
  public void acceptsConfiguredResolver() {
    assertTrue(UrlPolicy.isResolver(URI.create("https://saveinsta.to/api/ajaxSearch")));
  }

  @Test
  public void rejectsUnknownResolver() {
    assertFalse(UrlPolicy.isResolver(URI.create("https://example.org/api/ajaxSearch")));
  }

  @Test
  public void rejectsResolverLookalike() {
    assertFalse(UrlPolicy.isResolver(URI.create("https://saveinsta.to.example.org/")));
  }

  @Test
  public void acceptsSharedPostText() {
    assertEquals(
        "https://www.instagram.com/reel/ABC123/",
        UrlPolicy.mediaLink("Mein Video: https://www.instagram.com/reel/ABC123/"));
  }

  @Test
  public void acceptsValidMediaHost() {
    assertTrue(UrlPolicy.isMedia(URI.create("https://scontent.cdninstagram.com/video.mp4")));
  }

  @Test
  public void rejectsLookalikeHosts() {
    assertFalse(UrlPolicy.isInstagram(URI.create("https://instagram.com.example.org/p/ABC/")));
  }

  @Test
  public void rejectsCredentials() {
    assertFalse(UrlPolicy.isInstagram(URI.create("https://name@www.instagram.com/p/ABC/")));
  }

  @Test
  public void rejectsLocalNetworkMedia() {
    assertFalse(UrlPolicy.isMedia(URI.create("https://127.0.0.1/file.mp4")));
  }

  @Test
  public void rejectsInsecureMedia() {
    assertFalse(UrlPolicy.isMedia(URI.create("http://scontent.cdninstagram.com/file.mp4")));
  }

  @Test
  public void rejectsUnexpectedPorts() {
    assertFalse(UrlPolicy.isInstagram(URI.create("https://www.instagram.com:8443/p/ABC/")));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsNonUrlText() {
    UrlPolicy.mediaLink("kein Link");
  }
}
