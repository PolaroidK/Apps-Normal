package de.solvex.instasave.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.solvex.instasave.R;
import de.solvex.instasave.download.DownloadEntry;
import de.solvex.instasave.download.MediaTypes;
import java.util.function.Consumer;

/** Medienkachel: das Motiv steht vorn, Dateiaktionen liegen in der geöffneten Ansicht. */
@android.annotation.SuppressLint("ViewConstructor")
final class DownloadCard extends LinearLayout {
  private final ImageView image;
  private final ImageView play;
  private final TextView title;
  private final TextView metadata;
  private final TextView state;
  private final TextView duration;
  private final MediaPreviewLoader previews;
  private DownloadEntry entry;
  private int generation;

  DownloadCard(Context context, MediaPreviewLoader previews, Consumer<DownloadEntry> open) {
    super(context);
    this.previews = previews;
    setOrientation(VERTICAL);
    setFocusable(true);
    setClickable(true);
    setBackground(Ui.ripple(context, android.graphics.Color.TRANSPARENT, 14));
    AspectFrame cover = new AspectFrame(context, 4f / 5f);
    cover.setBackground(Ui.surface(context, Ui.SURFACE, 14));
    cover.setClipToOutline(true);
    addView(cover, new LayoutParams(-1, -2));
    image = new ImageView(context);
    image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    cover.addView(image, new FrameLayout.LayoutParams(-1, -1));
    play = new ImageView(context);
    play.setImageResource(R.drawable.ic_play);
    play.setImageTintList(ColorStateList.valueOf(Ui.TEXT));
    play.setPadding(Ui.dp(context, 12), Ui.dp(context, 12), Ui.dp(context, 12), Ui.dp(context, 12));
    play.setBackground(Ui.surface(context, 0xAA21172B, 24));
    play.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    cover.addView(
        play, new FrameLayout.LayoutParams(Ui.dp(context, 48), Ui.dp(context, 48), Gravity.CENTER));
    duration = Ui.text(context, "", 11, Ui.TEXT, false);
    duration.setBackground(Ui.surface(context, 0xC9110D16, 6));
    duration.setPadding(Ui.dp(context, 6), Ui.dp(context, 3), Ui.dp(context, 6), Ui.dp(context, 3));
    FrameLayout.LayoutParams badge =
        new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
    badge.setMargins(Ui.dp(context, 8), Ui.dp(context, 8), Ui.dp(context, 8), Ui.dp(context, 8));
    cover.addView(duration, badge);
    title = Ui.title(context, "", 24);
    title.setMaxLines(1);
    title.setEllipsize(TextUtils.TruncateAt.END);
    addView(title, Ui.block(context, 9));
    metadata = Ui.text(context, "", 11, Ui.MUTED, false);
    addView(metadata, Ui.block(context, 3));
    state = Ui.text(context, "", 11, Ui.MUTED, false);
    addView(state, Ui.block(context, 4));
    setOnClickListener(v -> {
      if (entry != null) open.accept(entry);
    });
  }

  void bind(DownloadEntry next) {
    boolean reload =
        entry == null || entry.id() != next.id() || entry.available() != next.available();
    entry = next;
    Context context = getContext();
    title.setText(DownloadPresentation.title(context, next));
    metadata.setText(DownloadPresentation.metadata(context, next, true));
    state.setText(DownloadPresentation.state(context, next));
    state.setVisibility(next.available() ? GONE : VISIBLE);
    play.setVisibility(next.available() && MediaTypes.video(next.mime()) ? VISIBLE : GONE);
    setContentDescription(
        context.getString(
            R.string.view_media_description, title.getText(), metadata.getText(), state.getText()));
    if (reload) {
      int current = ++generation;
      image.setImageResource(R.drawable.ic_collection);
      image.setImageTintList(ColorStateList.valueOf(Ui.MUTED));
      image.setScaleType(ImageView.ScaleType.CENTER);
      duration.setVisibility(GONE);
      if (next.available()) {
        Uri uri =
            android.content.ContentUris.withAppendedId(
                Uri.parse("content://downloads/all_downloads"), next.id());
        previews.load(
            next.id(),
            uri,
            next.mime(),
            preview -> {
              if (current != generation || entry == null || entry.id() != next.id()) return;
              if (preview.image() != null) {
                image.setImageTintList(null);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setImageBitmap(preview.image());
              }
              if (MediaTypes.video(next.mime()) && preview.durationMs() > 0) {
                duration.setText(InlineVideoPlayer.time(preview.durationMs()));
                duration.setVisibility(VISIBLE);
              }
            });
      }
    }
  }

  void recycle() {
    ++generation;
    entry = null;
    image.setImageDrawable(null);
  }
}
