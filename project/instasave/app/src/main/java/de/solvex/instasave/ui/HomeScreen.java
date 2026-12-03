package de.solvex.instasave.ui;

import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import de.solvex.instasave.R;
import java.util.function.Consumer;

/** Ein klarer Weg vom Link zum Download, mit zurückhaltender Hilfe darunter. */
public final class HomeScreen {
  public final ScrollView view;
  private final EditText link;
  private final Button download;
  private final Button cancel;
  private final TextView status;
  private final ProgressBar progress;

  public HomeScreen(Context context, Consumer<String> start, Runnable stop) {
    view = new ScrollView(context);
    view.setFillViewport(true);
    view.setClipToPadding(false);
    LinearLayout content = Ui.column(context);
    content.setPadding(
        Ui.dp(context, 24), Ui.dp(context, 16), Ui.dp(context, 24), Ui.dp(context, 24));
    view.addView(content);
    content.addView(Ui.title(context, context.getString(R.string.home_heading), 38));
    content.addView(
        Ui.text(context, context.getString(R.string.home_intro), 14, Ui.MUTED, false),
        Ui.block(context, 10));
    LinearLayout inputHeading = Ui.row(context);
    inputHeading.setGravity(Gravity.CENTER_VERTICAL);
    TextView label = Ui.text(context, context.getString(R.string.link_label), 11, Ui.MUTED, true);
    label.setLetterSpacing(0.09f);
    inputHeading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
    Button paste = Ui.quietButton(context, context.getString(R.string.paste));
    paste.setTextColor(Ui.TEXT);
    paste.setOnClickListener(v -> {
      ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
      if (clipboard.hasPrimaryClip()
          && clipboard.getPrimaryClip() != null
          && clipboard.getPrimaryClip().getItemCount() > 0) {
        CharSequence value = clipboard.getPrimaryClip().getItemAt(0).coerceToText(context);
        if (value != null && !value.toString().trim().isEmpty()) {
          setLink(value.toString());
          return;
        }
      }
      message(context.getString(R.string.empty_clipboard));
    });
    inputHeading.addView(paste);
    content.addView(inputHeading, Ui.block(context, 24));
    link = new EditText(context);
    link.setId(R.id.instagram_link);
    link.setHint(R.string.link_hint);
    link.setTextColor(Ui.TEXT);
    link.setHintTextColor(Ui.MUTED);
    link.setTextSize(14);
    link.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
    link.setImeOptions(EditorInfo.IME_ACTION_DONE);
    link.setMaxLines(3);
    link.setMinHeight(Ui.dp(context, 68));
    StateListDrawable field = new StateListDrawable();
    var focused = Ui.surface(context, Ui.SURFACE, 14);
    focused.setStroke(Ui.dp(context, 1), Ui.ACCENT);
    var idle = Ui.surface(context, Ui.SURFACE, 14);
    idle.setStroke(Ui.dp(context, 1), Ui.OUTLINE);
    field.addState(new int[] {android.R.attr.state_focused}, focused);
    field.addState(new int[] {}, idle);
    link.setBackground(field);
    link.setPadding(Ui.dp(context, 16), Ui.dp(context, 14), Ui.dp(context, 16), Ui.dp(context, 14));
    content.addView(link);
    download = Ui.button(context, context.getString(R.string.download), true);
    download.setId(R.id.download_button);
    download.setOnClickListener(v -> start.accept(getLink()));
    content.addView(download, Ui.block(context, 12));
    link.setOnEditorActionListener((v, action, event) -> {
      if (action == EditorInfo.IME_ACTION_DONE && download.isEnabled()) {
        start.accept(getLink());
        return true;
      }
      return false;
    });
    LinearLayout feedback = Ui.row(context);
    feedback.setGravity(Gravity.CENTER_VERTICAL);
    progress = new ProgressBar(context, null, android.R.attr.progressBarStyleSmall);
    progress.setVisibility(View.GONE);
    feedback.addView(
        progress, new LinearLayout.LayoutParams(Ui.dp(context, 18), Ui.dp(context, 18)));
    status = Ui.text(context, "", 13, Ui.MUTED, false);
    status.setVisibility(View.GONE);
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(0, -2, 1);
    statusParams.setMarginStart(Ui.dp(context, 8));
    feedback.addView(status, statusParams);
    content.addView(feedback, Ui.block(context, 10));
    cancel = Ui.quietButton(context, context.getString(R.string.cancel));
    cancel.setVisibility(View.GONE);
    cancel.setOnClickListener(v -> stop.run());
    content.addView(cancel, Ui.block(context, 0));
    View divider = new View(context);
    divider.setBackgroundColor(Ui.OUTLINE);
    LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, Ui.dp(context, 1));
    dividerParams.topMargin = Ui.dp(context, 20);
    content.addView(divider, dividerParams);
    content.addView(
        Ui.title(context, context.getString(R.string.how_to), 26), Ui.block(context, 20));
    step(content, "01", R.string.step_copy);
    step(content, "02", R.string.step_save);
    step(content, "03", R.string.step_enjoy);
  }

  private void step(LinearLayout content, String number, int label) {
    Context context = content.getContext();
    LinearLayout row = Ui.row(context);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.addView(
        Ui.text(context, number, 11, Ui.MUTED, false),
        new LinearLayout.LayoutParams(Ui.dp(context, 30), -2));
    row.addView(
        Ui.text(context, context.getString(label), 13, Ui.MUTED, false),
        new LinearLayout.LayoutParams(0, -2, 1));
    content.addView(row, Ui.block(context, 12));
  }

  public void setLink(String value) {
    link.setText(value);
    link.setSelection(link.length());
  }

  public void busy(boolean busy, String message) {
    download.setEnabled(!busy);
    download.setAlpha(busy ? 0.55f : 1f);
    progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    cancel.setVisibility(busy ? View.VISIBLE : View.GONE);
    message(message);
  }

  public void message(String message) {
    status.setText(message);
    status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
  }

  public String getLink() {
    return link.getText().toString();
  }
}
