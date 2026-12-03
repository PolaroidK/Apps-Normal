package de.solvex.instasave.ui;

import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.solvex.instasave.R;
import de.solvex.instasave.download.DownloadEntry;
import de.solvex.instasave.download.MediaTypes;

/**
 * In die Sammlung integrierte Medienansicht mit vollständigem Bildformat und ruhiger Aktionsleiste.
 */
final class DownloadViewer {
  final LinearLayout view;
  private final InlineVideoPlayer player;
  private final TextView title;
  private final TextView metadata;
  private final TextView state;
  private final Button share;
  private final ImageButton external;
  private final MediaPreviewLoader previews;
  private DownloadEntry entry;
  private int generation;

  DownloadViewer(
      Context context,
      DownloadsScreen.Actions actions,
      MediaPreviewLoader previews,
      Runnable close) {
    this.previews = previews;
    view = Ui.column(context);
    view.setBackgroundColor(Ui.BACKGROUND);
    view.setPadding(Ui.dp(context, 20), 0, Ui.dp(context, 20), Ui.dp(context, 8));
    LinearLayout heading = Ui.row(context);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    title = Ui.title(context, "", 30);
    heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    ImageButton dismiss = Ui.iconButton(context, R.drawable.ic_close, R.string.close_preview);
    dismiss.setId(R.id.media_viewer_close);
    dismiss.setOnClickListener(v -> close.run());
    heading.addView(dismiss, new LinearLayout.LayoutParams(Ui.dp(context, 48), Ui.dp(context, 48)));
    view.addView(heading);
    metadata = Ui.text(context, "", 12, Ui.MUTED, false);
    view.addView(metadata, Ui.block(context, 2));
    player = new InlineVideoPlayer(context, active -> {});
    LinearLayout.LayoutParams mediaParams = new LinearLayout.LayoutParams(-1, 0, 1);
    mediaParams.topMargin = Ui.dp(context, 16);
    view.addView(player, mediaParams);
    state = Ui.text(context, "", 13, Ui.MUTED, false);
    view.addView(state, Ui.block(context, 12));
    LinearLayout actionsRow = Ui.row(context);
    actionsRow.setGravity(Gravity.CENTER_VERTICAL);
    share = Ui.quietButton(context, context.getString(R.string.share));
    share.setTextColor(Ui.TEXT);
    share.setOnClickListener(v -> {
      if (entry != null) actions.share(entry.id());
    });
    actionsRow.addView(share, new LinearLayout.LayoutParams(0, Ui.dp(context, 50), 1));
    external = Ui.iconButton(context, R.drawable.ic_external, R.string.open_external);
    external.setOnClickListener(v -> {
      if (entry != null) actions.open(entry.id());
    });
    actionsRow.addView(
        external, new LinearLayout.LayoutParams(Ui.dp(context, 50), Ui.dp(context, 50)));
    ImageButton remove = Ui.iconButton(context, R.drawable.ic_delete, R.string.remove);
    remove.setOnClickListener(v -> {
      if (entry != null) actions.remove(entry.id());
    });
    actionsRow.addView(
        remove, new LinearLayout.LayoutParams(Ui.dp(context, 50), Ui.dp(context, 50)));
    view.addView(actionsRow, Ui.block(context, 6));
  }

  long id() {
    return entry == null ? -1 : entry.id();
  }

  void bind(DownloadEntry next, boolean autoplay) {
    boolean reload =
        entry == null || entry.id() != next.id() || entry.available() != next.available();
    entry = next;
    title.setText(DownloadPresentation.title(view.getContext(), next));
    metadata.setText(DownloadPresentation.metadata(view.getContext(), next, false));
    state.setText(DownloadPresentation.state(view.getContext(), next));
    state.setVisibility(next.available() ? View.GONE : View.VISIBLE);
    share.setEnabled(next.available());
    external.setEnabled(next.available());
    share.setAlpha(next.available() ? 1f : .35f);
    external.setAlpha(next.available() ? 1f : .35f);
    player.setVisibility(next.available() ? View.VISIBLE : View.INVISIBLE);
    if (reload) {
      player.clear();
      int current = ++generation;
      if (next.available()) {
        Uri uri =
            android.content.ContentUris.withAppendedId(
                Uri.parse("content://downloads/all_downloads"), next.id());
        player.bind(uri, MediaTypes.video(next.mime()));
        previews.load(
            next.id(),
            uri,
            next.mime(),
            preview -> {
              if (generation == current && entry != null && entry.id() == next.id())
                player.preview(preview);
            });
        if (autoplay && MediaTypes.video(next.mime())) player.play();
      }
    }
  }

  void pause() {
    player.stop();
  }

  void clear() {
    ++generation;
    entry = null;
    player.clear();
  }
}
