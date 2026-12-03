package de.solvex.instasave.funktionen.medientypen;

import de.solvex.instasave.download.*;

import static org.junit.Assert.*;

import org.junit.Test;

public class MediaTypesTest {
  @Test
  public void mp4OverridesGenericServerType() {
    assertEquals("video/mp4", MediaTypes.resolve("Clip.MP4", "application/octet-stream"));
  }

  @Test
  public void friendlyNamesKeepReportedMediaType() {
    assertEquals("video/mp4", MediaTypes.resolve("Instagram-Video", "video/mp4"));
  }

  @Test
  public void picturesKeepAnImageType() {
    assertEquals("image/webp", MediaTypes.resolve("Bild.webp", "binary/octet-stream"));
  }

  @Test
  public void unknownFilesAreNotInventedAsVideos() {
    assertEquals("application/octet-stream", MediaTypes.resolve("Datei", null));
    assertFalse(MediaTypes.video("application/octet-stream"));
  }
}
