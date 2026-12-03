package de.solvex.instasave.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import de.solvex.instasave.download.MediaTypes;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Lokale Vorschaubilder und Metadaten werden außerhalb des UI-Threads gelesen. */
public final class MediaPreviewLoader {
  public record Preview(Bitmap image, long durationMs, int width, int height) {}

  private final Context context;
  private final ExecutorService worker = Executors.newFixedThreadPool(2);
  private final Handler main = new Handler(Looper.getMainLooper());
  private final LruCache<Long, Preview> cache =
      new LruCache<>(12 * 1024 * 1024) {
        @Override
        protected int sizeOf(Long key, Preview value) {
          return value.image() == null ? 64 : value.image().getAllocationByteCount();
        }
      };
  private volatile boolean closed;

  public MediaPreviewLoader(Context context) {
    this.context = context.getApplicationContext();
  }

  public void load(long id, Uri uri, String mime, Consumer<Preview> complete) {
    Preview known = cache.get(id);
    if (known != null) {
      complete.accept(known);
      return;
    }
    worker.execute(() -> {
      Preview preview = new Preview(null, 0, 0, 0);
      try {
        if (MediaTypes.video(mime)) {
          try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
            retriever.setDataSource(context, uri);
            int width =
                number(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int height =
                number(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            long duration =
                number(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            float scale = 640f / Math.max(1, Math.max(width, height));
            Bitmap image =
                retriever.getScaledFrameAtTime(
                    Math.min(5_000_000L, duration * 1000 / 3),
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    Math.max(1, Math.round(width * Math.min(1, scale))),
                    Math.max(1, Math.round(height * Math.min(1, scale))));
            preview =
                new Preview(
                    image,
                    duration,
                    image == null ? width : image.getWidth(),
                    image == null ? height : image.getHeight());
          }
        } else if (mime.startsWith("image/")) {
          Bitmap image =
              ImageDecoder.decodeBitmap(
                  ImageDecoder.createSource(context.getContentResolver(), uri),
                  (decoder, info, source) -> {
                    float scale =
                        Math.min(
                            1,
                            720f / Math.max(info.getSize().getWidth(), info.getSize().getHeight()));
                    decoder.setTargetSize(
                        Math.max(1, Math.round(info.getSize().getWidth() * scale)),
                        Math.max(1, Math.round(info.getSize().getHeight() * scale)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                  });
          preview = new Preview(image, 0, image.getWidth(), image.getHeight());
        }
      } catch (Exception error) {
        android.util.Log.w("InstaSaveMedia", "Vorschau: " + error.getClass().getSimpleName());
      }
      Preview result = preview;
      if (!closed) {
        cache.put(id, result);
        main.post(() -> {
          if (!closed) complete.accept(result);
        });
      }
    });
  }

  private static int number(String text) {
    try {
      return Integer.parseInt(text);
    } catch (Exception ignored) {
      return 0;
    }
  }

  public void close() {
    closed = true;
    worker.shutdownNow();
    cache.evictAll();
  }
}
