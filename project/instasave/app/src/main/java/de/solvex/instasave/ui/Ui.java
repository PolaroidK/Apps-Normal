package de.solvex.instasave.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import de.solvex.instasave.R;

/** Gemeinsame Gestaltung: ruhige Flächen, klare Gewichtung und große Berührungsziele. */
public final class Ui {
  public static final int BACKGROUND = Color.rgb(18, 13, 24);
  public static final int SURFACE = Color.rgb(31, 24, 39);
  public static final int RAISED = Color.rgb(42, 32, 51);
  public static final int OUTLINE = Color.rgb(54, 43, 63);
  public static final int TEXT = Color.rgb(251, 246, 242);
  public static final int MUTED = Color.rgb(181, 166, 189);
  public static final int ACCENT = Color.rgb(228, 66, 119);

  private Ui() {}

  public static int dp(Context context, int value) {
    return Math.round(value * context.getResources().getDisplayMetrics().density);
  }

  public static LinearLayout column(Context context) {
    LinearLayout view = new LinearLayout(context);
    view.setOrientation(LinearLayout.VERTICAL);
    return view;
  }

  public static LinearLayout row(Context context) {
    LinearLayout view = new LinearLayout(context);
    view.setOrientation(LinearLayout.HORIZONTAL);
    return view;
  }

  public static GradientDrawable surface(Context context, int color, int radius) {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(dp(context, radius));
    return drawable;
  }

  public static RippleDrawable ripple(Context context, int color, int radius) {
    return new RippleDrawable(
        ColorStateList.valueOf(0x22FFFFFF),
        surface(context, color, radius),
        surface(context, Color.WHITE, radius));
  }

  public static TextView text(Context context, String text, int size, int color, boolean bold) {
    TextView view = new TextView(context);
    view.setText(text);
    view.setTextSize(size);
    view.setTextColor(color);
    if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    view.setLineSpacing(dp(context, 2), 1);
    return view;
  }

  public static TextView title(Context context, String label, int size) {
    TextView view = text(context, label, size, TEXT, false);
    view.setTypeface(context.getResources().getFont(R.font.grandhotel_regular));
    view.setIncludeFontPadding(false);
    return view;
  }

  public static Button button(Context context, String label, boolean primary) {
    Button view = quietButton(context, label);
    view.setTextSize(25);
    view.setTextColor(primary ? Color.WHITE : TEXT);
    view.setBackground(ripple(context, primary ? ACCENT : RAISED, 14));
    view.setMinHeight(dp(context, 52));
    view.setMinimumHeight(dp(context, 52));
    return view;
  }

  public static Button quietButton(Context context, String label) {
    Button view = new Button(context);
    view.setGravity(android.view.Gravity.CENTER);
    view.setText(label);
    view.setAllCaps(false);
    view.setTextSize(22);
    view.setTypeface(context.getResources().getFont(R.font.grandhotel_regular));
    view.setTextColor(MUTED);
    view.setMinHeight(dp(context, 48));
    view.setMinimumHeight(dp(context, 48));
    view.setMinWidth(0);
    view.setMinimumWidth(0);
    view.setBackground(ripple(context, Color.TRANSPARENT, 12));
    view.setPadding(dp(context, 12), dp(context, 4), dp(context, 12), dp(context, 4));
    return view;
  }

  public static ImageButton iconButton(Context context, int icon, int description) {
    ImageButton button = new ImageButton(context);
    button.setImageResource(icon);
    button.setImageTintList(ColorStateList.valueOf(MUTED));
    button.setContentDescription(context.getString(description));
    button.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12));
    button.setBackground(ripple(context, Color.TRANSPARENT, 12));
    return button;
  }

  public static LinearLayout.LayoutParams block(Context context, int top) {
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.topMargin = dp(context, top);
    return params;
  }
}
