package de.solvex.instasave.download;

import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import de.solvex.instasave.parse.MediaItem;
import de.solvex.instasave.parse.MediaPlatform;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Android verwaltet Übertragung und Dateien; gespeichert werden nur eigene Auftrags-IDs. */
public final class DownloadRepository {
  private final DownloadManager manager;
  private final SharedPreferences history;
  private final ContentResolver resolver;
  private final Context context;
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());

  public DownloadRepository(Context context) {
    this.context = context.getApplicationContext();
    resolver = context.getContentResolver();
    manager = context.getSystemService(DownloadManager.class);
    history = context.getSharedPreferences("instasave-download-history", Context.MODE_PRIVATE);
  }

  private Set<String> ids() {
    return new HashSet<>(history.getStringSet("ids", Set.of()));
  }

  public void enqueue(List<MediaItem> items, Consumer<Integer> complete) {
    worker.execute(() -> {
      Set<String> ids = ids();
      int queued = 0;
      for (MediaItem item : items) {
        long queuedId = -1;
        try {
          String extension = item.video() ? ".mp4" : ".jpg";
          String path = Uri.parse(item.url()).getPath();
          if (path != null && path.toLowerCase(java.util.Locale.ROOT).endsWith(".webp"))
            extension = ".webp";
          String name =
              "InstaSave_"
                  + (item.video() ? "Video_" : "Foto_")
                  + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                  + "_"
                  + UUID.randomUUID().toString().substring(0, 4)
                  + extension;
          DownloadManager.Request request =
              new DownloadManager.Request(Uri.parse(item.url()))
                  .setTitle(
                      context.getString(
                          item.platform() == MediaPlatform.FACEBOOK
                              ? de.solvex.instasave.R.string.facebook_video
                              : item.video()
                                  ? de.solvex.instasave.R.string.media_video
                                  : de.solvex.instasave.R.string.media_photo))
                  .setMimeType(MediaTypes.resolve(name, null))
                  .setDescription("InstaSave")
                  .setNotificationVisibility(
                      DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                  .setDestinationInExternalPublicDir(
                      Environment.DIRECTORY_DOWNLOADS, "InstaSave/" + name)
                  .addRequestHeader("Referer", item.platform().referer());
          if (item.platform() == MediaPlatform.FACEBOOK)
            request.addRequestHeader("User-Agent", "facebookexternalhit/1.1");
          queuedId = manager.enqueue(request);
          ids.add(Long.toString(queuedId));
          persist(ids, queuedId, item.platform());
          queued++;
        } catch (RuntimeException ignored) {
          if (queuedId != -1) {
            manager.remove(queuedId);
            ids.remove(Long.toString(queuedId));
          }
          /* Bereits gestartete Aufträge bleiben erhalten. */
        }
      }
      int count = queued;
      main.post(() -> complete.accept(count));
    });
  }

  @android.annotation.SuppressLint("ApplySharedPref")
  private void persist(Set<String> values, long id, MediaPlatform platform) {
    // Der eigene Worker sichert die IDs vor der Erfolgsmeldung dauerhaft.
    var edit = history.edit().putStringSet("ids", new HashSet<>(values));
    if (platform == null) edit.remove("platform." + id);
    else edit.putString("platform." + id, platform.name());
    if (!edit.commit())
      throw new IllegalStateException("Download-Verlauf konnte nicht gespeichert werden");
  }

  public void list(Consumer<List<DownloadEntry>> complete, Runnable failed) {
    worker.execute(() -> {
      List<DownloadEntry> entries = new ArrayList<>();
      try {
        long[] selected = ids().stream().mapToLong(Long::parseLong).toArray();
        if (selected.length != 0) {
          try (Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(selected))) {
            while (cursor != null && cursor.moveToNext()) {
              long id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
              String name =
                  cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
              String mime =
                  MediaTypes.resolve(
                      name,
                      cursor.getString(
                          cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)));
              int status =
                  cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
              entries.add(
                  new DownloadEntry(
                      id,
                      name,
                      mime,
                      MediaPlatform.fromStored(history.getString("platform." + id, "")),
                      status,
                      cursor.getLong(
                          cursor.getColumnIndexOrThrow(
                              DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                      cursor.getLong(
                          cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                      cursor.getLong(
                          cursor.getColumnIndexOrThrow(
                              DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)),
                      status == DownloadManager.STATUS_SUCCESSFUL && readable(id)));
            }
          }
          entries.sort((left, right) -> Long.compare(right.id(), left.id()));
        }
        main.post(() -> complete.accept(entries));
      } catch (RuntimeException error) {
        main.post(failed);
      }
    });
  }

  public Uri file(long id) {
    return manager.getUriForDownloadedFile(id);
  }

  public record FileAccess(Uri uri, String mime) {}

  public void access(long id, Consumer<FileAccess> complete) {
    worker.execute(() -> {
      FileAccess access = null;
      try {
        if (ids().contains(Long.toString(id)) && readable(id))
          access = new FileAccess(file(id), mime(id));
      } catch (RuntimeException unavailable) {
        /* Eine entfernte Datei ist kein gültiger Zugriff. */
      }
      FileAccess result = access;
      main.post(() -> complete.accept(result));
    });
  }

  public String mime(long id) {
    try (Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id))) {
      if (cursor != null && cursor.moveToFirst())
        return MediaTypes.resolve(
            cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),
            cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)));
    }
    return "application/octet-stream";
  }

  private boolean readable(long id) {
    Uri uri = file(id);
    if (uri == null) return false;
    try (var descriptor = resolver.openFileDescriptor(uri, "r")) {
      return descriptor != null;
    } catch (java.io.IOException | SecurityException missing) {
      return false;
    }
  }

  public void remove(long id, Runnable complete) {
    worker.execute(() -> {
      manager.remove(id);
      Set<String> ids = ids();
      ids.remove(Long.toString(id));
      persist(ids, id, null);
      main.post(complete);
    });
  }

  public void close() {
    worker.shutdown();
  }
}
