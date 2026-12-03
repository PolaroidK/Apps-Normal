package de.solvex.instasave.ui;

import android.app.DownloadManager;
import android.content.Context;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import de.solvex.instasave.R;
import de.solvex.instasave.download.DownloadEntry;
import de.solvex.instasave.download.MediaTypes;
import de.solvex.instasave.parse.MediaPlatform;
import java.util.Date;

/** Gemeinsame lesbare Titel und Statusangaben für Galerie und Medienansicht. */
final class DownloadPresentation {
  private DownloadPresentation() {}

  static String title(Context context, DownloadEntry entry) {
    return context.getString(
        entry.platform() == MediaPlatform.FACEBOOK
            ? R.string.facebook_video
            : MediaTypes.video(entry.mime()) ? R.string.media_video : R.string.media_photo);
  }

  static String metadata(Context context, DownloadEntry entry, boolean compact) {
    String date =
        compact && DateUtils.isToday(entry.updatedAt())
            ? context.getString(R.string.today)
            : (compact
                    ? DateFormat.getDateFormat(context)
                    : DateFormat.getMediumDateFormat(context))
                .format(new Date(entry.updatedAt()));
    String size =
        entry.total() > 0
            ? Formatter.formatShortFileSize(context, entry.total())
            : context.getString(R.string.size_unknown);
    if (compact) return context.getString(R.string.tile_metadata, date, size);
    return context.getString(
        R.string.download_metadata,
        date,
        DateFormat.getTimeFormat(context).format(new Date(entry.updatedAt())),
        size);
  }

  static String state(Context context, DownloadEntry entry) {
    if (entry.status() == DownloadManager.STATUS_SUCCESSFUL)
      return context.getString(entry.available() ? R.string.complete : R.string.file_missing);
    if (entry.status() == DownloadManager.STATUS_FAILED) return context.getString(R.string.failed);
    if (entry.status() == DownloadManager.STATUS_PAUSED) return context.getString(R.string.paused);
    if (entry.status() == DownloadManager.STATUS_PENDING)
      return context.getString(R.string.waiting);
    return context.getString(R.string.progress_unknown);
  }
}
