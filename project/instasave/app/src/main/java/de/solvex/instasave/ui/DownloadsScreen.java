package de.solvex.instasave.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.solvex.instasave.R;
import de.solvex.instasave.download.DownloadEntry;
import java.util.List;

/** Mediengalerie und integrierte Einzelansicht mit gemeinsamem, begrenztem Vorschau-Cache. */
public final class DownloadsScreen {
  public interface Actions {
    void open(long id);

    void share(long id);

    void remove(long id);
  }

  public final FrameLayout view;
  private final Context context;
  private final MediaPreviewLoader previews;
  private final DownloadAdapter adapter;
  private final LinearLayout gallery;
  private final DownloadViewer viewer;
  private final GridView grid;
  private final LinearLayout empty;
  private final TextView summary;
  private List<DownloadEntry> entries = List.of();

  public DownloadsScreen(Context context, Actions actions) {
    this.context = context;
    previews = new MediaPreviewLoader(context);
    view = new FrameLayout(context);
    gallery = Ui.column(context);
    LinearLayout heading = Ui.column(context);
    heading.setPadding(
        Ui.dp(context, 22), Ui.dp(context, 8), Ui.dp(context, 22), Ui.dp(context, 18));
    heading.addView(Ui.title(context, context.getString(R.string.collection_title), 32));
    summary = Ui.text(context, context.getString(R.string.collection_hint), 12, Ui.MUTED, false);
    heading.addView(summary, Ui.block(context, 6));
    gallery.addView(heading);
    FrameLayout content = new FrameLayout(context);
    gallery.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
    grid = new GridView(context);
    grid.setId(R.id.download_grid);
    grid.setNumColumns(2);
    grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
    grid.setHorizontalSpacing(Ui.dp(context, 14));
    grid.setVerticalSpacing(Ui.dp(context, 22));
    grid.setClipToPadding(false);
    grid.setPadding(Ui.dp(context, 22), 0, Ui.dp(context, 22), Ui.dp(context, 22));
    grid.setSelector(android.R.color.transparent);
    adapter = new DownloadAdapter();
    grid.setAdapter(adapter);
    grid.setRecyclerListener(child -> {
      if (child instanceof DownloadCard card) card.recycle();
    });
    content.addView(grid, new FrameLayout.LayoutParams(-1, -1));
    empty = Ui.column(context);
    empty.setGravity(Gravity.CENTER);
    empty.setPadding(
        Ui.dp(context, 28), Ui.dp(context, 32), Ui.dp(context, 28), Ui.dp(context, 48));
    ImageView icon = new ImageView(context);
    icon.setImageResource(R.drawable.ic_collection);
    icon.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.MUTED));
    icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    empty.addView(icon, new LinearLayout.LayoutParams(Ui.dp(context, 32), Ui.dp(context, 32)));
    TextView emptyTitle = Ui.title(context, context.getString(R.string.empty_title), 29);
    emptyTitle.setGravity(Gravity.CENTER);
    empty.addView(emptyTitle, Ui.block(context, 18));
    TextView emptyText =
        Ui.text(context, context.getString(R.string.empty_downloads), 14, Ui.MUTED, false);
    emptyText.setGravity(Gravity.CENTER);
    empty.addView(emptyText, Ui.block(context, 10));
    content.addView(empty, new FrameLayout.LayoutParams(-1, -1));
    view.addView(gallery, new FrameLayout.LayoutParams(-1, -1));
    viewer = new DownloadViewer(context, actions, previews, this::back);
    viewer.view.setVisibility(View.GONE);
    view.addView(viewer.view, new FrameLayout.LayoutParams(-1, -1));
    updateEmpty();
  }

  public void render(List<DownloadEntry> next) {
    if (entries.equals(next)) return;
    entries = List.copyOf(next);
    int saved = (int) entries.stream().filter(DownloadEntry::available).count();
    summary.setText(
        saved == 0
            ? context.getString(R.string.collection_hint)
            : context.getResources().getQuantityString(R.plurals.saved_count, saved, saved));
    adapter.notifyDataSetChanged();
    updateEmpty();
    if (viewer.view.getVisibility() == View.VISIBLE) {
      DownloadEntry current =
          entries.stream().filter(entry -> entry.id() == viewer.id()).findFirst().orElse(null);
      if (current == null) back();
      else viewer.bind(current, false);
    }
  }

  private void updateEmpty() {
    empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    grid.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
  }

  private void open(DownloadEntry entry) {
    gallery.setVisibility(View.GONE);
    viewer.view.setVisibility(View.VISIBLE);
    viewer.bind(entry, true);
  }

  public boolean back() {
    if (viewer.view.getVisibility() != View.VISIBLE) return false;
    viewer.clear();
    viewer.view.setVisibility(View.GONE);
    gallery.setVisibility(View.VISIBLE);
    return true;
  }

  public void pause() {
    viewer.pause();
  }

  public void close() {
    viewer.clear();
    previews.close();
  }

  private final class DownloadAdapter extends BaseAdapter {
    public int getCount() {
      return entries.size();
    }

    public DownloadEntry getItem(int position) {
      return entries.get(position);
    }

    public long getItemId(int position) {
      return entries.get(position).id();
    }

    public boolean hasStableIds() {
      return true;
    }

    public View getView(int position, View recycled, ViewGroup parent) {
      DownloadCard card =
          recycled instanceof DownloadCard existing
              ? existing
              : new DownloadCard(context, previews, DownloadsScreen.this::open);
      card.bind(entries.get(position));
      return card;
    }
  }
}
