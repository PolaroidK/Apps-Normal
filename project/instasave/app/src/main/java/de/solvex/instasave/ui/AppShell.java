package de.solvex.instasave.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.solvex.instasave.R;
import java.util.function.IntConsumer;

/** Kompakter Markenrahmen mit leiser, eindeutig ausgewählter Navigation. */
public final class AppShell {
  public final LinearLayout view;
  private final Context context;
  private final View home;
  private final View downloads;
  private final LinearLayout homeTab;
  private final LinearLayout downloadsTab;

  public AppShell(Context context, View home, View downloads, IntConsumer select) {
    this.context = context;
    this.home = home;
    this.downloads = downloads;
    view = Ui.column(context);
    view.setBackgroundColor(Ui.BACKGROUND);
    LinearLayout header = Ui.row(context);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(Ui.dp(context, 22), Ui.dp(context, 7), Ui.dp(context, 22), Ui.dp(context, 7));
    header.addView(Ui.title(context, context.getString(R.string.app_name), 33));
    view.addView(header);
    FrameLayout pages = new FrameLayout(context);
    pages.addView(home, new FrameLayout.LayoutParams(-1, -1));
    pages.addView(downloads, new FrameLayout.LayoutParams(-1, -1));
    view.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout navigation = Ui.column(context);
    navigation.setBackgroundColor(Ui.SURFACE);
    View divider = new View(context);
    divider.setBackgroundColor(Ui.OUTLINE);
    navigation.addView(divider, new LinearLayout.LayoutParams(-1, Ui.dp(context, 1)));
    LinearLayout tabs = Ui.row(context);
    tabs.setPadding(Ui.dp(context, 24), 0, Ui.dp(context, 24), Ui.dp(context, 3));
    homeTab = tab(R.string.home, R.drawable.ic_home, () -> select.accept(0));
    homeTab.setId(R.id.home_tab);
    downloadsTab = tab(R.string.downloads, R.drawable.ic_collection, () -> select.accept(1));
    downloadsTab.setId(R.id.downloads_tab);
    tabs.addView(homeTab, new LinearLayout.LayoutParams(0, Ui.dp(context, 64), 1));
    tabs.addView(downloadsTab, new LinearLayout.LayoutParams(0, Ui.dp(context, 64), 1));
    navigation.addView(tabs);
    view.addView(navigation);
    view.setOnApplyWindowInsetsListener((root, insets) -> {
      var bars =
          insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
      var keyboard = insets.getInsets(WindowInsets.Type.ime());
      navigation.setVisibility(
          insets.isVisible(WindowInsets.Type.ime()) ? View.GONE : View.VISIBLE);
      root.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
      return insets;
    });
  }

  private LinearLayout tab(int label, int icon, Runnable click) {
    LinearLayout tab = Ui.column(context);
    tab.setGravity(Gravity.CENTER);
    tab.setContentDescription(context.getString(label));
    tab.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    tab.setFocusable(true);
    tab.setClickable(true);
    tab.setBackground(Ui.ripple(context, Color.TRANSPARENT, 12));
    View marker = new View(context);
    LinearLayout.LayoutParams markerParams =
        new LinearLayout.LayoutParams(Ui.dp(context, 26), Ui.dp(context, 2));
    markerParams.bottomMargin = Ui.dp(context, 5);
    tab.addView(marker, markerParams);
    ImageView image = new ImageView(context);
    image.setImageResource(icon);
    image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    tab.addView(image, new LinearLayout.LayoutParams(Ui.dp(context, 21), Ui.dp(context, 21)));
    TextView text = Ui.title(context, context.getString(label), 21);
    text.setGravity(Gravity.CENTER);
    text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    tab.addView(text);
    tab.setOnClickListener(v -> click.run());
    return tab;
  }

  public void select(int page) {
    home.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
    downloads.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
    decorate(homeTab, page == 0);
    decorate(downloadsTab, page == 1);
  }

  private void decorate(LinearLayout tab, boolean selected) {
    tab.setSelected(selected);
    tab.getChildAt(0)
        .setBackground(Ui.surface(context, selected ? Ui.ACCENT : Color.TRANSPARENT, 1));
    ((ImageView) tab.getChildAt(1))
        .setImageTintList(ColorStateList.valueOf(selected ? Ui.ACCENT : Ui.MUTED));
    ((TextView) tab.getChildAt(2)).setTextColor(selected ? Ui.TEXT : Ui.MUTED);
  }
}
